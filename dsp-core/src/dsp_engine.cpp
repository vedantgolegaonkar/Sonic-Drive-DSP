#include "cardsp/dsp_engine.h"
#include <math.h>

namespace cardsp {

constexpr float DspEngine::kEqBandFrequencies[DspEngine::kNumEqBands];

DspEngine::DspEngine() {
    configure(48000.0f, 2);
}

void DspEngine::configure(float sampleRate, int32_t channelCount) {
    sampleRate_ = (sampleRate >= 8000.0f && sampleRate <= 384000.0f) ? sampleRate : 48000.0f;
    channelCount_ = (channelCount >= 1 && channelCount <= kMaxChannels) ? channelCount : 2;

    inputGainSmoother_.configure(sampleRate_, 12.0f);
    outputGainSmoother_.configure(sampleRate_, 12.0f);
    inputGainSmoother_.setTargetDb(inputGainDb_);
    outputGainSmoother_.setTargetDb(outputGainDb_);
    inputGainSmoother_.snapToTarget();
    outputGainSmoother_.snapToTarget();

    // 10-band octave graphic EQ (constant Q = sqrt(2))
    for (int32_t i = 0; i < kNumEqBands; ++i) {
        const float currentGain = eqBands_[i].targetGainDb();
        eqBands_[i].configure(sampleRate_, channelCount_);
        eqBands_[i].setParams(BiquadType::Peaking, kEqBandFrequencies[i], 1.41421356f, currentGain);
        eqBands_[i].snapToTarget();
    }

    // Tone controls: Bass 100 Hz shelf, Mid 1000 Hz broad bell, Treble 8000 Hz shelf
    const float bassGain = bassShelf_.targetGainDb();
    const float midGain = midBell_.targetGainDb();
    const float trebleGain = trebleShelf_.targetGainDb();

    bassShelf_.configure(sampleRate_, channelCount_);
    bassShelf_.setParams(BiquadType::LowShelf, 100.0f, 0.70710678f, bassGain);
    bassShelf_.snapToTarget();

    midBell_.configure(sampleRate_, channelCount_);
    midBell_.setParams(BiquadType::Peaking, 1000.0f, 0.70710678f, midGain);
    midBell_.snapToTarget();

    trebleShelf_.configure(sampleRate_, channelCount_);
    trebleShelf_.setParams(BiquadType::HighShelf, 8000.0f, 0.70710678f, trebleGain);
    trebleShelf_.snapToTarget();

    limiter_.configure(sampleRate_, channelCount_);
    limiter_.setParams(-0.3f, 80.0f, true);

    telemetry_.sampleRate = sampleRate_;
    telemetry_.channelCount = channelCount_;
    telemetry_.bypassed = bypassed_;
}

void DspEngine::resetState() {
    for (int32_t i = 0; i < kNumEqBands; ++i) {
        eqBands_[i].reset();
    }
    bassShelf_.reset();
    midBell_.reset();
    trebleShelf_.reset();
    limiter_.reset();
}

void DspEngine::setBypass(bool bypass) {
    bypassed_ = bypass;
    telemetry_.bypassed = bypass;
}

void DspEngine::setInputGainDb(float db) {
    inputGainDb_ = clampFloat(db, -18.0f, 18.0f);
    inputGainSmoother_.setTargetDb(inputGainDb_);
}

void DspEngine::setOutputGainDb(float db) {
    outputGainDb_ = clampFloat(db, -18.0f, 12.0f);
    outputGainSmoother_.setTargetDb(outputGainDb_);
}

void DspEngine::setBandGainDb(int32_t bandIndex, float db) {
    if (bandIndex < 0 || bandIndex >= kNumEqBands) {
        return;
    }
    eqBands_[bandIndex].setTargetGainDb(clampFloat(db, -12.0f, 12.0f));
}

void DspEngine::setToneControlsDb(float bassDb, float midDb, float trebleDb) {
    bassShelf_.setTargetGainDb(clampFloat(bassDb, -12.0f, 12.0f));
    midBell_.setTargetGainDb(clampFloat(midDb, -12.0f, 12.0f));
    trebleShelf_.setTargetGainDb(clampFloat(trebleDb, -12.0f, 12.0f));
}

void DspEngine::setLimiterParams(float ceilingDb, float releaseMs, bool enabled) {
    limiter_.setParams(ceilingDb, releaseMs, enabled);
}

void DspEngine::snapAllParameters() {
    inputGainSmoother_.snapToTarget();
    outputGainSmoother_.snapToTarget();
    for (int32_t i = 0; i < kNumEqBands; ++i) {
        eqBands_[i].snapToTarget();
    }
    bassShelf_.snapToTarget();
    midBell_.snapToTarget();
    trebleShelf_.snapToTarget();
}

float DspEngine::bandGainDb(int32_t bandIndex) const {
    if (bandIndex < 0 || bandIndex >= kNumEqBands) {
        return 0.0f;
    }
    return eqBands_[bandIndex].targetGainDb();
}

void DspEngine::processInterleaved(float* buffer, int32_t numFrames) {
    if (!buffer || numFrames <= 0) {
        return;
    }

    float peakIn = 0.0f;
    double sumSqIn = 0.0;
    const int32_t totalSamples = numFrames * channelCount_;

    for (int32_t i = 0; i < totalSamples; ++i) {
        const float s = sanitizeSample(buffer[i]);
        buffer[i] = s;
        const float absS = fabsf(s);
        if (absS > peakIn) peakIn = absS;
        sumSqIn += static_cast<double>(s) * static_cast<double>(s);
    }

    telemetry_.peakInputDb = (peakIn > 1e-9f) ? linearToDb(peakIn) : -120.0f;
    const double rmsIn = sqrt(sumSqIn / static_cast<double>(totalSamples));
    telemetry_.rmsInputDb = (rmsIn > 1e-9) ? linearToDb(static_cast<float>(rmsIn)) : -120.0f;
    telemetry_.sampleRate = sampleRate_;
    telemetry_.channelCount = channelCount_;
    telemetry_.bypassed = bypassed_;

    if (bypassed_) {
        telemetry_.peakOutputDb = telemetry_.peakInputDb;
        telemetry_.rmsOutputDb = telemetry_.rmsInputDb;
        telemetry_.limiterGainReductionDb = 0.0f;
        telemetry_.clippedSampleCount = 0;
        return;
    }

    // Sub-block smoothing every 32 frames (~0.67 ms at 48 kHz) keeps EQ transitions click-free
    constexpr int32_t kSubBlockFrames = 32;
    int32_t frameCursor = 0;

    while (frameCursor < numFrames) {
        const int32_t subFrames = (numFrames - frameCursor < kSubBlockFrames)
            ? (numFrames - frameCursor)
            : kSubBlockFrames;

        for (int32_t b = 0; b < kNumEqBands; ++b) {
            eqBands_[b].advanceSmoothing(subFrames);
        }
        bassShelf_.advanceSmoothing(subFrames);
        midBell_.advanceSmoothing(subFrames);
        trebleShelf_.advanceSmoothing(subFrames);

        for (int32_t f = 0; f < subFrames; ++f) {
            const float inGain = inputGainSmoother_.next();
            const float outGain = outputGainSmoother_.next();
            const int32_t base = (frameCursor + f) * channelCount_;

            for (int32_t ch = 0; ch < channelCount_; ++ch) {
                float s = buffer[base + ch] * inGain;

                for (int32_t b = 0; b < kNumEqBands; ++b) {
                    s = eqBands_[b].processSample(ch, s);
                }

                s = bassShelf_.processSample(ch, s);
                s = midBell_.processSample(ch, s);
                s = trebleShelf_.processSample(ch, s);

                buffer[base + ch] = s * outGain;
            }
        }

        frameCursor += subFrames;
    }

    float limiterGrDb = 0.0f;
    int32_t clippedCount = 0;
    limiter_.processInterleaved(buffer, numFrames, limiterGrDb, clippedCount);

    float peakOut = 0.0f;
    double sumSqOut = 0.0;
    for (int32_t i = 0; i < totalSamples; ++i) {
        const float s = buffer[i];
        const float absS = fabsf(s);
        if (absS > peakOut) peakOut = absS;
        sumSqOut += static_cast<double>(s) * static_cast<double>(s);
    }

    telemetry_.peakOutputDb = (peakOut > 1e-9f) ? linearToDb(peakOut) : -120.0f;
    const double rmsOut = sqrt(sumSqOut / static_cast<double>(totalSamples));
    telemetry_.rmsOutputDb = (rmsOut > 1e-9) ? linearToDb(static_cast<float>(rmsOut)) : -120.0f;
    telemetry_.limiterGainReductionDb = limiterGrDb;
    telemetry_.clippedSampleCount = clippedCount;
}

} // namespace cardsp
