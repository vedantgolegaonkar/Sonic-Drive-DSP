#pragma once

#include "cardsp/biquad.h"
#include "cardsp/limiter.h"
#include "cardsp/smoother.h"
#include <stdint.h>

namespace cardsp {

struct DspTelemetry {
    float peakInputDb = -120.0f;
    float peakOutputDb = -120.0f;
    float rmsInputDb = -120.0f;
    float rmsOutputDb = -120.0f;
    float limiterGainReductionDb = 0.0f;
    int32_t clippedSampleCount = 0;
    float sampleRate = 48000.0f;
    int32_t channelCount = 2;
    bool bypassed = false;
};

/**
 * Pure C++17 Real-Time Automotive DSP Engine (Phase 2 Basic Engine).
 * Signal chain:
 *   Input Gain -> 10-Band Graphic EQ -> Bass/Mid/Treble Tone Stage ->
 *   Output Gain -> Lookahead Peak Limiter & Safety Guard
 *
 * Guarantees:
 *   - Zero heap allocations
 *   - Zero locks or I/O in processInterleaved()
 *   - Sample-rate independent coefficient calculation
 */
class DspEngine {
public:
    static constexpr int32_t kNumEqBands = 10;
    static constexpr int32_t kMaxChannels = 8;
    static constexpr float kEqBandFrequencies[kNumEqBands] = {
        31.25f, 62.5f, 125.0f, 250.0f, 500.0f,
        1000.0f, 2000.0f, 4000.0f, 8000.0f, 16000.0f
    };

    DspEngine();

    void configure(float sampleRate, int32_t channelCount);
    void resetState();

    void setBypass(bool bypass);
    void setInputGainDb(float db);
    void setOutputGainDb(float db);
    void setBandGainDb(int32_t bandIndex, float db);
    void setToneControlsDb(float bassDb, float midDb, float trebleDb);
    void setLimiterParams(float ceilingDb, float releaseMs, bool enabled);
    void snapAllParameters();

    /// Processes interleaved float32 PCM frames in-place.
    void processInterleaved(float* buffer, int32_t numFrames);

    DspTelemetry lastTelemetry() const { return telemetry_; }
    float bandGainDb(int32_t bandIndex) const;
    float inputGainDb() const { return inputGainDb_; }
    float outputGainDb() const { return outputGainDb_; }
    bool isBypassed() const { return bypassed_; }

private:
    float sampleRate_ = 48000.0f;
    int32_t channelCount_ = 2;
    bool bypassed_ = false;

    float inputGainDb_ = 0.0f;
    float outputGainDb_ = 0.0f;
    LinearGainSmoother inputGainSmoother_;
    LinearGainSmoother outputGainSmoother_;

    BiquadFilter eqBands_[kNumEqBands];
    BiquadFilter bassShelf_;
    BiquadFilter midBell_;
    BiquadFilter trebleShelf_;
    PeakLimiter limiter_;

    DspTelemetry telemetry_;
};

} // namespace cardsp
