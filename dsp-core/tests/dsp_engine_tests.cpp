#include "cardsp/dsp_engine.h"
#include "cardsp/smoother.h"
#include <math.h>
#include <stdint.h>
#include <stdio.h>
#include <string.h>
#include <time.h>

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif

namespace {

int gTestsRun = 0;
int gTestsFailed = 0;

#define ASSERT_TRUE(cond, msg)                                                 \
    do {                                                                       \
        ++gTestsRun;                                                           \
        if (!(cond)) {                                                         \
            ++gTestsFailed;                                                    \
            fprintf(stderr, "[FAIL] %s:%d: %s\n", __FILE__, __LINE__, (msg));  \
        }                                                                      \
    } while (0)

#define ASSERT_NEAR(actual, expected, tol, msg)                                \
    do {                                                                       \
        ++gTestsRun;                                                           \
        const double a_ = static_cast<double>(actual);                         \
        const double e_ = static_cast<double>(expected);                       \
        if (fabs(a_ - e_) > static_cast<double>(tol)) {                        \
            ++gTestsFailed;                                                    \
            fprintf(stderr,                                                    \
                    "[FAIL] %s:%d: %s (actual=%.6f expected=%.6f tol=%.6f)\n", \
                    __FILE__, __LINE__, (msg), a_, e_, static_cast<double>(tol)); \
        }                                                                      \
    } while (0)

double measureRmsSingleChannel(const float* interleaved, int32_t frames, int32_t chCount, int32_t ch, int32_t skipFrames) {
    double sumSq = 0.0;
    int32_t count = 0;
    for (int32_t f = skipFrames; f < frames; ++f) {
        const double s = static_cast<double>(interleaved[f * chCount + ch]);
        sumSq += s * s;
        ++count;
    }
    return (count > 0) ? sqrt(sumSq / static_cast<double>(count)) : 0.0;
}

void generateSine(float* interleaved, int32_t frames, float sampleRate, float freqHz, float amp, int32_t chCount, bool leftOnly = false) {
    for (int32_t f = 0; f < frames; ++f) {
        const float val = amp * sinf(static_cast<float>(2.0 * M_PI * freqHz * f / sampleRate));
        for (int32_t c = 0; c < chCount; ++c) {
            interleaved[f * chCount + c] = (leftOnly && c != 0) ? 0.0f : val;
        }
    }
}

void testImpulseStability() {
    cardsp::DspEngine engine;
    engine.configure(48000.0f, 2);
    engine.setBandGainDb(1, 6.0f);  // 62.5 Hz +6 dB
    engine.setBandGainDb(6, -6.0f); // 2 kHz -6 dB
    engine.setToneControlsDb(3.0f, 0.0f, 3.0f);
    engine.snapAllParameters();

    constexpr int32_t kFrames = 4096;
    float buf[kFrames * 2]{};
    buf[0] = 0.5f;
    buf[1] = 0.5f;

    engine.processInterleaved(buf, kFrames);

    bool allFinite = true;
    for (int32_t i = 0; i < kFrames * 2; ++i) {
        if (!isfinite(buf[i])) {
            allFinite = false;
            break;
        }
    }
    ASSERT_TRUE(allFinite, "Impulse response produced only finite samples");

    // Tail after 4000 frames must decay close to zero
    const float tailL = fabsf(buf[(kFrames - 1) * 2]);
    const float tailR = fabsf(buf[(kFrames - 1) * 2 + 1]);
    ASSERT_TRUE(tailL < 1e-4f && tailR < 1e-4f, "Impulse response decayed cleanly");
    printf("[PASS] testImpulseStability (tail=%.8f)\n", tailL);
}

void testGainAndBypassAccuracy() {
    cardsp::DspEngine engine;
    engine.configure(48000.0f, 2);
    engine.setLimiterParams(-0.3f, 80.0f, false); // Isolate pure gain math

    constexpr int32_t kFrames = 4800;
    float buf[kFrames * 2];

    // 1. Bypass must be exact unity (delayed 0 samples when limiter off/bypassed)
    generateSine(buf, kFrames, 48000.0f, 1000.0f, 0.25f, 2);
    engine.setBypass(true);
    engine.processInterleaved(buf, kFrames);
    const double rmsIn = 0.25 / sqrt(2.0);
    const double rmsBypass = measureRmsSingleChannel(buf, kFrames, 2, 0, 0);
    ASSERT_NEAR(rmsBypass, rmsIn, 1e-6, "Bypass output matches unity input");

    // 2. +6.02 dB input gain -> 2x amplitude
    engine.setBypass(false);
    engine.setInputGainDb(6.0205999f);
    engine.setOutputGainDb(0.0f);
    engine.snapAllParameters();
    generateSine(buf, kFrames, 48000.0f, 1000.0f, 0.25f, 2);
    engine.processInterleaved(buf, kFrames);
    const double rmsPlus6 = measureRmsSingleChannel(buf, kFrames, 2, 0, 512);
    ASSERT_NEAR(rmsPlus6, rmsIn * 2.0, 1e-3, "+6.02 dB input gain doubles RMS");

    // 3. +6 dB input + (-6 dB) output -> unity
    engine.setOutputGainDb(-6.0205999f);
    engine.snapAllParameters();
    generateSine(buf, kFrames, 48000.0f, 1000.0f, 0.25f, 2);
    engine.processInterleaved(buf, kFrames);
    const double rmsUnity = measureRmsSingleChannel(buf, kFrames, 2, 0, 512);
    ASSERT_NEAR(rmsUnity, rmsIn, 1e-3, "+6 dB input and -6 dB output restore unity");
    printf("[PASS] testGainAndBypassAccuracy\n");
}

void testTenBandEqFrequencyResponse() {
    constexpr float sr = 48000.0f;
    constexpr int32_t kFrames = 9600; // 200 ms settling for low frequencies
    float buf[kFrames * 2];
    const double baseRms = 0.1 / sqrt(2.0);

    for (int32_t b = 0; b < cardsp::DspEngine::kNumEqBands; ++b) {
        const float freq = cardsp::DspEngine::kEqBandFrequencies[b];

        cardsp::DspEngine boostEngine;
        boostEngine.configure(sr, 2);
        boostEngine.setLimiterParams(-0.3f, 80.0f, false);
        boostEngine.setBandGainDb(b, 6.0f);
        boostEngine.snapAllParameters();

        generateSine(buf, kFrames, sr, freq, 0.1f, 2);
        boostEngine.processInterleaved(buf, kFrames);
        const double boostedRms = measureRmsSingleChannel(buf, kFrames, 2, 0, 4800);
        const double boostDb = 20.0 * log10(boostedRms / baseRms);
        ASSERT_NEAR(boostDb, 6.0, 0.45, "EQ band +6 dB boost accuracy at center frequency");

        cardsp::DspEngine cutEngine;
        cutEngine.configure(sr, 2);
        cutEngine.setLimiterParams(-0.3f, 80.0f, false);
        cutEngine.setBandGainDb(b, -6.0f);
        cutEngine.snapAllParameters();

        generateSine(buf, kFrames, sr, freq, 0.1f, 2);
        cutEngine.processInterleaved(buf, kFrames);
        const double cutRms = measureRmsSingleChannel(buf, kFrames, 2, 0, 4800);
        const double cutDb = 20.0 * log10(cutRms / baseRms);
        ASSERT_NEAR(cutDb, -6.0, 0.45, "EQ band -6 dB cut accuracy at center frequency");
    }
    printf("[PASS] testTenBandEqFrequencyResponse (all 10 bands verified)\n");
}

void testStereoChannelIsolation() {
    cardsp::DspEngine engine;
    engine.configure(48000.0f, 2);
    engine.setInputGainDb(6.0f);
    engine.setBandGainDb(2, 9.0f);
    engine.setToneControlsDb(4.0f, -3.0f, 5.0f);
    engine.snapAllParameters();

    constexpr int32_t kFrames = 2048;
    float buf[kFrames * 2];
    generateSine(buf, kFrames, 48000.0f, 440.0f, 0.4f, 2, true); // Left channel only

    engine.processInterleaved(buf, kFrames);

    double maxRight = 0.0;
    double maxLeft = 0.0;
    for (int32_t f = 0; f < kFrames; ++f) {
        const double l = fabs(static_cast<double>(buf[f * 2]));
        const double r = fabs(static_cast<double>(buf[f * 2 + 1]));
        if (l > maxLeft) maxLeft = l;
        if (r > maxRight) maxRight = r;
    }

    ASSERT_TRUE(maxLeft > 0.2, "Left channel carries processed signal");
    ASSERT_NEAR(maxRight, 0.0, 1e-7, "Right channel remains strictly isolated (0.0)");
    printf("[PASS] testStereoChannelIsolation (maxL=%.4f, maxR=%.8f)\n", maxLeft, maxRight);
}

void testLimiterAndClippingProtection() {
    cardsp::DspEngine engine;
    engine.configure(48000.0f, 2);
    engine.setInputGainDb(12.0f); // Push 0.7 amp sine to ~2.79 peak (+8.9 dBFS)
    engine.setLimiterParams(-0.3f, 80.0f, true);
    engine.snapAllParameters();

    constexpr int32_t kFrames = 4800;
    float buf[kFrames * 2];
    generateSine(buf, kFrames, 48000.0f, 500.0f, 0.7f, 2);

    engine.processInterleaved(buf, kFrames);
    const auto telem = engine.lastTelemetry();

    float maxAbs = 0.0f;
    for (int32_t i = 0; i < kFrames * 2; ++i) {
        const float a = fabsf(buf[i]);
        if (a > maxAbs) maxAbs = a;
    }

    const float ceilingLin = cardsp::dbToLinear(-0.3f);
    ASSERT_TRUE(maxAbs <= ceilingLin + 1e-5f, "Limiter keeps peak within -0.3 dBFS ceiling");
    ASSERT_TRUE(telem.limiterGainReductionDb < -5.0f, "Limiter reports genuine gain reduction");
    printf("[PASS] testLimiterAndClippingProtection (maxAbs=%.5f ceiling=%.5f gr=%.2f dB)\n",
           maxAbs, ceilingLin, telem.limiterGainReductionDb);
}

void testWhiteNoiseAndNonFiniteSanitization() {
    cardsp::DspEngine engine;
    engine.configure(44100.0f, 2);
    engine.setBandGainDb(0, 6.0f);
    engine.setBandGainDb(9, -6.0f);
    engine.snapAllParameters();

    constexpr int32_t kFrames = 4096;
    float buf[kFrames * 2];
    uint32_t rng = 0x12345678u;
    for (int32_t i = 0; i < kFrames * 2; ++i) {
        rng = rng * 1664525u + 1013904223u;
        const float u = static_cast<float>(static_cast<int32_t>(rng)) / 2147483648.0f;
        buf[i] = u * 0.25f;
    }
    // Inject NaN and Inf to verify sanitization
    buf[100] = NAN;
    buf[101] = INFINITY;

    engine.processInterleaved(buf, kFrames);

    bool allFinite = true;
    for (int32_t i = 0; i < kFrames * 2; ++i) {
        if (!isfinite(buf[i]) || fabsf(buf[i]) > 1.0f) {
            allFinite = false;
            break;
        }
    }
    ASSERT_TRUE(allFinite, "White noise + NaN/Inf input produces finite bounded output");
    printf("[PASS] testWhiteNoiseAndNonFiniteSanitization\n");
}

void testParameterSmoothingNoStepPop() {
    cardsp::DspEngine engine;
    engine.configure(48000.0f, 2);
    engine.setLimiterParams(-0.3f, 80.0f, false);

    // DC-like slow low-freq signal or 100 Hz sine; sudden +12 dB gain change mid-stream
    constexpr int32_t kFrames = 1024;
    float buf[kFrames * 2];
    generateSine(buf, kFrames, 48000.0f, 100.0f, 0.2f, 2);

    engine.processInterleaved(buf, 512);
    const float lastBefore = buf[511 * 2];

    engine.setInputGainDb(12.0f); // Sudden +12 dB step
    engine.processInterleaved(buf + 512 * 2, 512);
    const float firstAfter = buf[512 * 2];

    // Without smoothing, amplitude would jump 4x (~0.8 vs ~0.2). With smoothing, jump is tiny.
    const float delta = fabsf(firstAfter - lastBefore);
    ASSERT_TRUE(delta < 0.05f, "Sudden +12 dB gain change is smoothed without step pop");
    printf("[PASS] testParameterSmoothingNoStepPop (boundary delta=%.5f)\n", delta);
}

void testFrequencySweepResponse() {
    constexpr float sr = 48000.0f;
    constexpr int32_t kFrames = 24000; // 0.5 s log sweep 20 Hz -> 20 kHz
    float buf[kFrames * 2];

    // Logarithmic chirp phase: phi(t) = 2*pi*f0*T/ln(f1/f0) * ((f1/f0)^(t/T) - 1)
    constexpr double f0 = 20.0;
    constexpr double f1 = 20000.0;
    constexpr double T = static_cast<double>(kFrames) / sr;
    const double k = log(f1 / f0);

    auto generateChirp = [&]() {
        for (int32_t n = 0; n < kFrames; ++n) {
            const double t = static_cast<double>(n) / sr;
            const double phase = 2.0 * M_PI * f0 * T / k * (exp(k * t / T) - 1.0);
            const float s = 0.25f * static_cast<float>(sin(phase));
            buf[n * 2] = s;
            buf[n * 2 + 1] = s;
        }
    };

    // 1. Flat EQ chirp should remain near unity RMS and strictly finite
    cardsp::DspEngine flatEngine;
    flatEngine.configure(sr, 2);
    flatEngine.setLimiterParams(-0.3f, 80.0f, false);
    generateChirp();
    flatEngine.processInterleaved(buf, kFrames);
    const double flatRms = measureRmsSingleChannel(buf, kFrames, 2, 0, 256);
    ASSERT_NEAR(flatRms, 0.25 / sqrt(2.0), 1e-3, "Flat EQ frequency sweep preserves unity RMS");

    // 2. Sculpted EQ + Limiter sweep remains bounded and finite
    cardsp::DspEngine eqEngine;
    eqEngine.configure(sr, 2);
    eqEngine.setBandGainDb(1, 8.0f);  // +8 dB @ 62.5 Hz
    eqEngine.setBandGainDb(5, -6.0f); // -6 dB @ 1 kHz
    eqEngine.setBandGainDb(8, 6.0f);  // +6 dB @ 8 kHz
    eqEngine.snapAllParameters();
    generateChirp();
    eqEngine.processInterleaved(buf, kFrames);

    bool allFinite = true;
    float maxAbs = 0.0f;
    for (int32_t i = 0; i < kFrames * 2; ++i) {
        if (!isfinite(buf[i])) {
            allFinite = false;
            break;
        }
        const float a = fabsf(buf[i]);
        if (a > maxAbs) maxAbs = a;
    }
    ASSERT_TRUE(allFinite, "Sculpted EQ sweep stays finite");
    ASSERT_TRUE(maxAbs <= cardsp::dbToLinear(-0.3f) + 1e-5f, "Sculpted EQ sweep respects limiter ceiling");
    printf("[PASS] testFrequencySweepResponse (flatRms=%.5f maxAbs=%.5f)\n", flatRms, maxAbs);
}

void benchmarkProcessing() {
    cardsp::DspEngine engine;
    engine.configure(48000.0f, 2);
    for (int32_t b = 0; b < cardsp::DspEngine::kNumEqBands; ++b) {
        engine.setBandGainDb(b, (b % 2 == 0) ? 3.5f : -2.5f);
    }
    engine.setToneControlsDb(2.0f, 1.0f, 2.5f);
    engine.snapAllParameters();

    constexpr int32_t kFramesPerBlock = 512;
    constexpr int32_t kBlocks = 1000; // ~10.67 seconds of 48 kHz stereo audio
    float buf[kFramesPerBlock * 2];
    generateSine(buf, kFramesPerBlock, 48000.0f, 1000.0f, 0.4f, 2);

    struct timespec t0{}, t1{};
    clock_gettime(CLOCK_MONOTONIC, &t0);
    for (int32_t k = 0; k < kBlocks; ++k) {
        engine.processInterleaved(buf, kFramesPerBlock);
        // Prevent dead-code elimination while staying realistic
        if (buf[0] > 10.0f) buf[0] = 0.0f;
    }
    clock_gettime(CLOCK_MONOTONIC, &t1);

    const double elapsedMs =
        static_cast<double>(t1.tv_sec - t0.tv_sec) * 1000.0 +
        static_cast<double>(t1.tv_nsec - t0.tv_nsec) * 1e-6;
    const double usPerBlock = (elapsedMs * 1000.0) / kBlocks;
    const double audioBlockMs = (static_cast<double>(kFramesPerBlock) / 48000.0) * 1000.0;
    const double cpuPct = (elapsedMs / (kBlocks * audioBlockMs)) * 100.0;

    printf("[BENCH] %d blocks x %d frames (10.67s audio): total=%.2f ms, %.2f us/block (budget=%.2f ms), CPU=%.3f%%\n",
           kBlocks, kFramesPerBlock, elapsedMs, usPerBlock, audioBlockMs, cpuPct);
    ASSERT_TRUE(cpuPct < 20.0, "Host DSP CPU usage well below real-time budget");
}

} // namespace

int main() {
    printf("=== Car DSP Core C++17 Test Suite ===\n");
    testImpulseStability();
    testGainAndBypassAccuracy();
    testTenBandEqFrequencyResponse();
    testFrequencySweepResponse();
    testStereoChannelIsolation();
    testLimiterAndClippingProtection();
    testWhiteNoiseAndNonFiniteSanitization();
    testParameterSmoothingNoStepPop();
    benchmarkProcessing();

    printf("=== Summary: %d assertions run, %d failed ===\n", gTestsRun, gTestsFailed);
    return (gTestsFailed == 0) ? 0 : 1;
}
