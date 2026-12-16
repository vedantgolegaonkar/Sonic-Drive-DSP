#include "cardsp/biquad.h"
#include "cardsp/smoother.h"
#include <math.h>
#include <string.h>

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif

namespace cardsp {

void BiquadFilter::configure(float sampleRate, int32_t channels) {
    sampleRate_ = (sampleRate >= 8000.0f && sampleRate <= 384000.0f) ? sampleRate : 48000.0f;
    channels_ = (channels >= 1 && channels <= kMaxChannels) ? channels : 2;
    reset();
    recomputeCoefficients();
}

void BiquadFilter::setParams(BiquadType type, float freqHz, float q, float gainDb) {
    type_ = type;
    freqHz_ = clampFloat(freqHz, 10.0f, 0.45f * sampleRate_);
    q_ = clampFloat(q, 0.1f, 24.0f);
    targetGainDb_ = clampFloat(gainDb, -24.0f, 24.0f);
    if (type_ == BiquadType::LowPass || type_ == BiquadType::HighPass) {
        currentGainDb_ = targetGainDb_;
        recomputeCoefficients();
    } else if (fabsf(targetGainDb_ - currentGainDb_) < 1e-4f) {
        currentGainDb_ = targetGainDb_;
        recomputeCoefficients();
    }
}

void BiquadFilter::setTargetGainDb(float gainDb) {
    targetGainDb_ = clampFloat(gainDb, -24.0f, 24.0f);
}

void BiquadFilter::snapToTarget() {
    currentGainDb_ = targetGainDb_;
    recomputeCoefficients();
}

void BiquadFilter::reset() {
    memset(z1_, 0, sizeof(z1_));
    memset(z2_, 0, sizeof(z2_));
}

void BiquadFilter::advanceSmoothing(int32_t frames) {
    if (type_ == BiquadType::Bypass ||
        type_ == BiquadType::LowPass ||
        type_ == BiquadType::HighPass) {
        return;
    }

    const float diff = targetGainDb_ - currentGainDb_;
    if (fabsf(diff) < 0.002f) {
        if (currentGainDb_ != targetGainDb_) {
            currentGainDb_ = targetGainDb_;
            recomputeCoefficients();
        }
        return;
    }

    // Smooth gain transition (~15 ms time constant)
    const float tauSec = 0.015f;
    const float alpha = 1.0f - expf(-static_cast<float>(frames) / (sampleRate_ * tauSec));
    currentGainDb_ += diff * alpha;
    recomputeCoefficients();
}

void BiquadFilter::recomputeCoefficients() {
    if (type_ == BiquadType::Bypass ||
        ((type_ == BiquadType::Peaking ||
          type_ == BiquadType::LowShelf ||
          type_ == BiquadType::HighShelf) &&
         fabsf(currentGainDb_) < 0.005f && fabsf(targetGainDb_) < 0.005f)) {
        bypassed_ = true;
        b0_ = 1.0; b1_ = 0.0; b2_ = 0.0;
        a1_ = 0.0; a2_ = 0.0;
        return;
    }

    bypassed_ = false;
    const double sr = static_cast<double>(sampleRate_);
    const double f0 = static_cast<double>(clampFloat(freqHz_, 10.0f, 0.45f * sampleRate_));
    const double Q = static_cast<double>(clampFloat(q_, 0.1f, 24.0f));
    const double w0 = 2.0 * M_PI * f0 / sr;
    const double cosw0 = cos(w0);
    const double sinw0 = sin(w0);
    const double alpha = sinw0 / (2.0 * Q);
    const double A = pow(10.0, static_cast<double>(currentGainDb_) / 40.0);

    double b0 = 1.0, b1 = 0.0, b2 = 0.0;
    double a0 = 1.0, a1 = 0.0, a2 = 0.0;

    switch (type_) {
        case BiquadType::Peaking: {
            b0 = 1.0 + alpha * A;
            b1 = -2.0 * cosw0;
            b2 = 1.0 - alpha * A;
            a0 = 1.0 + alpha / A;
            a1 = -2.0 * cosw0;
            a2 = 1.0 - alpha / A;
            break;
        }
        case BiquadType::LowShelf: {
            const double twoSqrtAAlpha = 2.0 * sqrt(A) * alpha;
            b0 = A * ((A + 1.0) - (A - 1.0) * cosw0 + twoSqrtAAlpha);
            b1 = 2.0 * A * ((A - 1.0) - (A + 1.0) * cosw0);
            b2 = A * ((A + 1.0) - (A - 1.0) * cosw0 - twoSqrtAAlpha);
            a0 = (A + 1.0) + (A - 1.0) * cosw0 + twoSqrtAAlpha;
            a1 = -2.0 * ((A - 1.0) + (A + 1.0) * cosw0);
            a2 = (A + 1.0) + (A - 1.0) * cosw0 - twoSqrtAAlpha;
            break;
        }
        case BiquadType::HighShelf: {
            const double twoSqrtAAlpha = 2.0 * sqrt(A) * alpha;
            b0 = A * ((A + 1.0) + (A - 1.0) * cosw0 + twoSqrtAAlpha);
            b1 = -2.0 * A * ((A - 1.0) + (A + 1.0) * cosw0);
            b2 = A * ((A + 1.0) + (A - 1.0) * cosw0 - twoSqrtAAlpha);
            a0 = (A + 1.0) - (A - 1.0) * cosw0 + twoSqrtAAlpha;
            a1 = 2.0 * ((A - 1.0) - (A + 1.0) * cosw0);
            a2 = (A + 1.0) - (A - 1.0) * cosw0 - twoSqrtAAlpha;
            break;
        }
        case BiquadType::LowPass: {
            b0 = (1.0 - cosw0) * 0.5;
            b1 = 1.0 - cosw0;
            b2 = (1.0 - cosw0) * 0.5;
            a0 = 1.0 + alpha;
            a1 = -2.0 * cosw0;
            a2 = 1.0 - alpha;
            break;
        }
        case BiquadType::HighPass: {
            b0 = (1.0 + cosw0) * 0.5;
            b1 = -(1.0 + cosw0);
            b2 = (1.0 + cosw0) * 0.5;
            a0 = 1.0 + alpha;
            a1 = -2.0 * cosw0;
            a2 = 1.0 - alpha;
            break;
        }
        case BiquadType::Bypass:
        default:
            break;
    }

    const double invA0 = 1.0 / a0;
    b0_ = b0 * invA0;
    b1_ = b1 * invA0;
    b2_ = b2 * invA0;
    a1_ = a1 * invA0;
    a2_ = a2 * invA0;
}

} // namespace cardsp
