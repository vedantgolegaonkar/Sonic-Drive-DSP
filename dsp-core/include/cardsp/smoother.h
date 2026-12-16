#pragma once

#include <math.h>
#include <stdint.h>

namespace cardsp {

inline float clampFloat(float v, float lo, float hi) {
    return (v < lo) ? lo : ((v > hi) ? hi : v);
}

inline float dbToLinear(float db) {
    return powf(10.0f, db * 0.05f);
}

inline float linearToDb(float lin) {
    const float safe = (lin < 1e-9f) ? 1e-9f : lin;
    return 20.0f * log10f(safe);
}

inline float sanitizeSample(float s) {
    if (!isfinite(s)) {
        return 0.0f;
    }
    return s;
}

/**
 * Per-sample one-pole exponential smoother for click-free linear gain changes.
 */
class LinearGainSmoother {
public:
    void configure(float sampleRate, float smoothingTimeMs = 15.0f) {
        const float sr = (sampleRate > 1000.0f) ? sampleRate : 48000.0f;
        const float timeSec = (smoothingTimeMs > 0.1f ? smoothingTimeMs : 0.1f) * 0.001f;
        coeff_ = 1.0f - expf(-1.0f / (sr * timeSec));
    }

    void setTargetDb(float db) {
        target_ = dbToLinear(db);
    }

    void setTargetLinear(float lin) {
        target_ = (lin >= 0.0f) ? lin : 0.0f;
    }

    void snapToTarget() {
        current_ = target_;
    }

    inline float next() {
        current_ += (target_ - current_) * coeff_;
        if (fabsf(target_ - current_) < 1e-7f) {
            current_ = target_;
        }
        return current_;
    }

    float current() const { return current_; }
    float target() const { return target_; }

private:
    float current_ = 1.0f;
    float target_ = 1.0f;
    float coeff_ = 0.0015f;
};

} // namespace cardsp
