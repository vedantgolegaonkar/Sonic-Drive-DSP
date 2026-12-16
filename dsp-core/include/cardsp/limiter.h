#pragma once

#include <stdint.h>

namespace cardsp {

/**
 * Stereo/multi-channel linked lookahead peak limiter + soft ceiling guard.
 * Preallocated ring buffer (zero dynamic allocations).
 */
class PeakLimiter {
public:
    static constexpr int32_t kMaxChannels = 8;
    static constexpr int32_t kMaxLookaheadSamples = 256;

    void configure(float sampleRate, int32_t channels);
    void setParams(float ceilingDb, float releaseMs, bool enabled);
    void reset();

    /// Processes interleaved frames in place; returns max gain reduction (negative dB) and clip count.
    void processInterleaved(
        float* buffer,
        int32_t numFrames,
        float& outGainReductionDb,
        int32_t& outClippedSamples);

    int32_t lookaheadSamples() const { return lookaheadSamples_; }
    bool isEnabled() const { return enabled_; }

private:
    float sampleRate_ = 48000.0f;
    int32_t channels_ = 2;
    bool enabled_ = true;

    float ceilingLinear_ = 0.96605088f; // -0.3 dBFS
    float releaseMs_ = 80.0f;
    float attackCoeff_ = 0.1f;
    float releaseCoeff_ = 0.001f;

    int32_t lookaheadSamples_ = 72; // ~1.5 ms at 48 kHz
    int32_t writeIndex_ = 0;

    float envelope_ = 0.0f;
    float gain_ = 1.0f;
    float delayLine_[kMaxLookaheadSamples * kMaxChannels]{};
};

} // namespace cardsp
