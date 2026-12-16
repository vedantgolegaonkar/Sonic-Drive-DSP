#pragma once

#include <stdint.h>

namespace cardsp {

enum class BiquadType : int32_t {
    Bypass = 0,
    Peaking = 1,
    LowShelf = 2,
    HighShelf = 3,
    LowPass = 4,
    HighPass = 5
};

/**
 * Real-time safe stereo/multi-channel RBJ biquad filter using Transposed Direct Form II
 * with double-precision internal state to avoid low-frequency limit-cycle noise.
 * Contains zero dynamic allocations.
 */
class BiquadFilter {
public:
    static constexpr int32_t kMaxChannels = 8;

    BiquadFilter() = default;

    void configure(float sampleRate, int32_t channels);
    void setParams(BiquadType type, float freqHz, float q, float gainDb);
    void setTargetGainDb(float gainDb);
    void snapToTarget();
    void reset();

    /// Updates coefficient smoothing for a sub-block of `frames` samples.
    void advanceSmoothing(int32_t frames);

    /// Processes a single sample on the specified channel.
    inline float processSample(int32_t ch, float input) {
        if (bypassed_ || ch < 0 || ch >= channels_) {
            return input;
        }
        const double x = static_cast<double>(input);
        const double y = b0_ * x + z1_[ch];
        double nz1 = b1_ * x - a1_ * y + z2_[ch];
        double nz2 = b2_ * x - a2_ * y;

        // Denormal flush guard to prevent CPU spikes on silence
        if (nz1 > -1e-18 && nz1 < 1e-18) nz1 = 0.0;
        if (nz2 > -1e-18 && nz2 < 1e-18) nz2 = 0.0;

        z1_[ch] = nz1;
        z2_[ch] = nz2;
        return static_cast<float>(y);
    }

    float currentGainDb() const { return currentGainDb_; }
    float targetGainDb() const { return targetGainDb_; }
    bool isBypassed() const { return bypassed_; }

private:
    void recomputeCoefficients();

    float sampleRate_ = 48000.0f;
    int32_t channels_ = 2;
    BiquadType type_ = BiquadType::Bypass;
    float freqHz_ = 1000.0f;
    float q_ = 1.41421356f;
    float currentGainDb_ = 0.0f;
    float targetGainDb_ = 0.0f;
    bool bypassed_ = true;

    double b0_ = 1.0, b1_ = 0.0, b2_ = 0.0;
    double a1_ = 0.0, a2_ = 0.0;
    double z1_[kMaxChannels]{};
    double z2_[kMaxChannels]{};
};

} // namespace cardsp
