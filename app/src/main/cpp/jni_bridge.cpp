#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <time.h>
#include "cardsp/dsp_engine.h"

namespace {

struct EngineWrapper {
    cardsp::DspEngine engine;
    int64_t lastProcessDurationNs = 0;
    int64_t totalProcessedFrames = 0;
};

inline EngineWrapper* fromHandle(jlong handle) {
    return reinterpret_cast<EngineWrapper*>(static_cast<uintptr_t>(handle));
}

} // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_herambh_cardsp_dsp_NativeDspEngine_nativeCreate(
    JNIEnv*, jobject, jfloat sampleRate, jint channelCount) {
    auto* wrapper = static_cast<EngineWrapper*>(calloc(1, sizeof(EngineWrapper)));
    if (!wrapper) return 0;
    // Placement-free deterministic initialization via configure()
    wrapper->engine = cardsp::DspEngine();
    wrapper->engine.configure(sampleRate, channelCount);
    wrapper->lastProcessDurationNs = 0;
    wrapper->totalProcessedFrames = 0;
    return static_cast<jlong>(reinterpret_cast<uintptr_t>(wrapper));
}

JNIEXPORT void JNICALL
Java_com_herambh_cardsp_dsp_NativeDspEngine_nativeDestroy(
    JNIEnv*, jobject, jlong handle) {
    auto* wrapper = fromHandle(handle);
    if (wrapper) {
        free(wrapper);
    }
}

JNIEXPORT void JNICALL
Java_com_herambh_cardsp_dsp_NativeDspEngine_nativeConfigure(
    JNIEnv*, jobject, jlong handle, jfloat sampleRate, jint channelCount) {
    if (auto* w = fromHandle(handle)) {
        w->engine.configure(sampleRate, channelCount);
    }
}

JNIEXPORT void JNICALL
Java_com_herambh_cardsp_dsp_NativeDspEngine_nativeResetState(
    JNIEnv*, jobject, jlong handle) {
    if (auto* w = fromHandle(handle)) {
        w->engine.resetState();
        w->totalProcessedFrames = 0;
        w->lastProcessDurationNs = 0;
    }
}

JNIEXPORT void JNICALL
Java_com_herambh_cardsp_dsp_NativeDspEngine_nativeSetBypass(
    JNIEnv*, jobject, jlong handle, jboolean bypass) {
    if (auto* w = fromHandle(handle)) {
        w->engine.setBypass(bypass == JNI_TRUE);
    }
}

JNIEXPORT void JNICALL
Java_com_herambh_cardsp_dsp_NativeDspEngine_nativeSetInputGainDb(
    JNIEnv*, jobject, jlong handle, jfloat db) {
    if (auto* w = fromHandle(handle)) {
        w->engine.setInputGainDb(db);
    }
}

JNIEXPORT void JNICALL
Java_com_herambh_cardsp_dsp_NativeDspEngine_nativeSetOutputGainDb(
    JNIEnv*, jobject, jlong handle, jfloat db) {
    if (auto* w = fromHandle(handle)) {
        w->engine.setOutputGainDb(db);
    }
}

JNIEXPORT void JNICALL
Java_com_herambh_cardsp_dsp_NativeDspEngine_nativeSetBandGainDb(
    JNIEnv*, jobject, jlong handle, jint bandIndex, jfloat db) {
    if (auto* w = fromHandle(handle)) {
        w->engine.setBandGainDb(bandIndex, db);
    }
}

JNIEXPORT void JNICALL
Java_com_herambh_cardsp_dsp_NativeDspEngine_nativeSetToneControlsDb(
    JNIEnv*, jobject, jlong handle, jfloat bassDb, jfloat midDb, jfloat trebleDb) {
    if (auto* w = fromHandle(handle)) {
        w->engine.setToneControlsDb(bassDb, midDb, trebleDb);
    }
}

JNIEXPORT void JNICALL
Java_com_herambh_cardsp_dsp_NativeDspEngine_nativeSetLimiterParams(
    JNIEnv*, jobject, jlong handle, jfloat ceilingDb, jfloat releaseMs, jboolean enabled) {
    if (auto* w = fromHandle(handle)) {
        w->engine.setLimiterParams(ceilingDb, releaseMs, enabled == JNI_TRUE);
    }
}

JNIEXPORT jint JNICALL
Java_com_herambh_cardsp_dsp_NativeDspEngine_nativeProcessFloatBuffer(
    JNIEnv* env, jobject, jlong handle, jfloatArray pcmArray, jint numFrames) {
    auto* w = fromHandle(handle);
    if (!w || !pcmArray || numFrames <= 0) return -1;

    jfloat* ptr = static_cast<jfloat*>(env->GetPrimitiveArrayCritical(pcmArray, nullptr));
    if (!ptr) return -2;

    struct timespec t0{}, t1{};
    clock_gettime(CLOCK_MONOTONIC, &t0);
    w->engine.processInterleaved(ptr, numFrames);
    clock_gettime(CLOCK_MONOTONIC, &t1);

    env->ReleasePrimitiveArrayCritical(pcmArray, ptr, 0);

    w->lastProcessDurationNs =
        (static_cast<int64_t>(t1.tv_sec - t0.tv_sec) * 1000000000LL) +
        static_cast<int64_t>(t1.tv_nsec - t0.tv_nsec);
    w->totalProcessedFrames += numFrames;
    return 0;
}

JNIEXPORT void JNICALL
Java_com_herambh_cardsp_dsp_NativeDspEngine_nativeReadTelemetry(
    JNIEnv* env, jobject, jlong handle, jfloatArray outMetrics) {
    auto* w = fromHandle(handle);
    if (!w || !outMetrics) return;
    if (env->GetArrayLength(outMetrics) < 10) return;

    const auto t = w->engine.lastTelemetry();
    jfloat buf[10] = {
        t.peakInputDb,
        t.peakOutputDb,
        t.rmsInputDb,
        t.rmsOutputDb,
        t.limiterGainReductionDb,
        static_cast<jfloat>(t.clippedSampleCount),
        t.sampleRate,
        static_cast<jfloat>(t.channelCount),
        t.bypassed ? 1.0f : 0.0f,
        static_cast<jfloat>(w->lastProcessDurationNs) / 1000.0f // microseconds
    };
    env->SetFloatArrayRegion(outMetrics, 0, 10, buf);
}

} // extern "C"
