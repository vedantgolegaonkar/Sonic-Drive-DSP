#include "cardsp/limiter.h"
#include "cardsp/smoother.h"
#include <math.h>
#include <string.h>

namespace cardsp {

void PeakLimiter::configure(float sampleRate, int32_t channels) {
    sampleRate_ = (sampleRate >= 8000.0f && sampleRate <= 384000.0f) ? sampleRate : 48000.0f;
    channels_ = (channels >= 1 && channels <= kMaxChannels) ? channels : 2;

    // ~1.33 ms lookahead (64 samples at 48 kHz), bounded to preallocated ring size
    int32_t targetLookahead = static_cast<int32_t>(sampleRate_ * 0.001333f);
    if (targetLookahead < 16) targetLookahead = 16;
    if (targetLookahead > kMaxLookaheadSamples) targetLookahead = kMaxLookaheadSamples;
    lookaheadSamples_ = targetLookahead;

    attackCoeff_ = 1.0f - expf(-5.0f / static_cast<float>(lookaheadSamples_));
    setParams(linearToDb(ceilingLinear_), releaseMs_, enabled_);
    reset();
}

void PeakLimiter::setParams(float ceilingDb, float releaseMs, bool enabled) {
    const float clampedCeilingDb = clampFloat(ceilingDb, -12.0f, -0.05f);
    ceilingLinear_ = dbToLinear(clampedCeilingDb);
    releaseMs_ = clampFloat(releaseMs, 10.0f, 1000.0f);
    enabled_ = enabled;

    const float releaseSamples = (releaseMs_ * 0.001f) * sampleRate_;
    releaseCoeff_ = 1.0f - expf(-1.0f / (releaseSamples > 1.0f ? releaseSamples : 1.0f));
}

void PeakLimiter::reset() {
    memset(delayLine_, 0, sizeof(delayLine_));
    writeIndex_ = 0;
    envelope_ = 0.0f;
    gain_ = 1.0f;
}

void PeakLimiter::processInterleaved(
    float* buffer,
    int32_t numFrames,
    float& outGainReductionDb,
    int32_t& outClippedSamples) {
    outGainReductionDb = 0.0f;
    outClippedSamples = 0;

    if (!buffer || numFrames <= 0) {
        return;
    }

    if (!enabled_) {
        // Even with limiter disabled, maintain safety bounds against non-finite/extreme values
        for (int32_t f = 0; f < numFrames; ++f) {
            for (int32_t c = 0; c < channels_; ++c) {
                const int32_t idx = f * channels_ + c;
                float s = sanitizeSample(buffer[idx]);
                if (s > 1.0f) {
                    s = 1.0f;
                    ++outClippedSamples;
                } else if (s < -1.0f) {
                    s = -1.0f;
                    ++outClippedSamples;
                }
                buffer[idx] = s;
            }
        }
        return;
    }

    float minGainObserved = 1.0f;

    for (int32_t f = 0; f < numFrames; ++f) {
        float incomingPeak = 0.0f;
        const int32_t frameOffset = f * channels_;
        const int32_t ringOffset = writeIndex_ * channels_;

        // 1. Measure incoming multi-channel peak and swap with delayed frame
        for (int32_t c = 0; c < channels_; ++c) {
            const float inSample = sanitizeSample(buffer[frameOffset + c]);
            const float absIn = fabsf(inSample);
            if (absIn > incomingPeak) {
                incomingPeak = absIn;
            }
            const float delayedSample = delayLine_[ringOffset + c];
            delayLine_[ringOffset + c] = inSample;
            buffer[frameOffset + c] = delayedSample;
        }

        writeIndex_ = (writeIndex_ + 1) % lookaheadSamples_;

        // 2. Fast-attack, smooth-release peak envelope follower on lookahead input
        if (incomingPeak > envelope_) {
            envelope_ += (incomingPeak - envelope_) * attackCoeff_;
        } else {
            envelope_ += (incomingPeak - envelope_) * releaseCoeff_;
        }
        if (envelope_ < 1e-9f) {
            envelope_ = 0.0f;
        }

        // 3. Compute target gain from envelope
        const float targetGain = (envelope_ > ceilingLinear_)
            ? (ceilingLinear_ / envelope_)
            : 1.0f;

        if (targetGain < gain_) {
            gain_ += (targetGain - gain_) * attackCoeff_;
        } else {
            gain_ += (targetGain - gain_) * releaseCoeff_;
        }

        // 4. Measure delayed peak to ensure strict lookahead ceiling compliance
        float delayedPeak = 0.0f;
        for (int32_t c = 0; c < channels_; ++c) {
            const float absDelayed = fabsf(buffer[frameOffset + c]);
            if (absDelayed > delayedPeak) {
                delayedPeak = absDelayed;
            }
        }
        if (delayedPeak * gain_ > ceilingLinear_ && delayedPeak > 1e-9f) {
            gain_ = ceilingLinear_ / delayedPeak;
        }

        if (gain_ < minGainObserved) {
            minGainObserved = gain_;
        }

        // 5. Apply linked multi-channel gain reduction + safety ceiling
        for (int32_t c = 0; c < channels_; ++c) {
            float out = buffer[frameOffset + c] * gain_;
            if (out > ceilingLinear_) {
                out = ceilingLinear_;
                ++outClippedSamples;
            } else if (out < -ceilingLinear_) {
                out = -ceilingLinear_;
                ++outClippedSamples;
            }
            buffer[frameOffset + c] = out;
        }
    }

    if (minGainObserved < 1.0f) {
        outGainReductionDb = linearToDb(minGainObserved);
    }
}

} // namespace cardsp
