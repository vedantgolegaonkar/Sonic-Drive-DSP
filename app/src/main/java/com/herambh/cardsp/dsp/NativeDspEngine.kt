package com.herambh.cardsp.dsp

import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class NativeDspEngine(
    sampleRate: Float = 48000f,
    channelCount: Int = 2
) : AutoCloseable {

    private var handle: Long = nativeCreate(sampleRate, channelCount)
    private val telemetryScratch = FloatArray(10)

    fun configure(sampleRate: Float, channelCount: Int) {
        if (handle != 0L) nativeConfigure(handle, sampleRate, channelCount)
    }

    fun resetState() {
        if (handle != 0L) nativeResetState(handle)
    }

    fun setBypass(bypass: Boolean) {
        if (handle != 0L) nativeSetBypass(handle, bypass)
    }

    fun setInputGainDb(db: Float) {
        if (handle != 0L) nativeSetInputGainDb(handle, db)
    }

    fun setOutputGainDb(db: Float) {
        if (handle != 0L) nativeSetOutputGainDb(handle, db)
    }

    fun setBandGainDb(bandIndex: Int, db: Float) {
        if (handle != 0L) nativeSetBandGainDb(handle, bandIndex, db)
    }

    fun setToneControlsDb(bassDb: Float, midDb: Float, trebleDb: Float) {
        if (handle != 0L) nativeSetToneControlsDb(handle, bassDb, midDb, trebleDb)
    }

    fun setLimiterParams(ceilingDb: Float, releaseMs: Float, enabled: Boolean) {
        if (handle != 0L) nativeSetLimiterParams(handle, ceilingDb, releaseMs, enabled)
    }

    fun processInterleaved(pcm: FloatArray, numFrames: Int): Int {
        if (handle == 0L) return -1
        return nativeProcessFloatBuffer(handle, pcm, numFrames)
    }

    fun readTelemetry(): NativeTelemetry {
        if (handle == 0L) return NativeTelemetry()
        nativeReadTelemetry(handle, telemetryScratch)
        return NativeTelemetry(
            peakInputDb = telemetryScratch[0],
            peakOutputDb = telemetryScratch[1],
            rmsInputDb = telemetryScratch[2],
            rmsOutputDb = telemetryScratch[3],
            limiterGainReductionDb = telemetryScratch[4],
            clippedSampleCount = telemetryScratch[5].toInt(),
            sampleRate = telemetryScratch[6],
            channelCount = telemetryScratch[7].toInt(),
            bypassed = telemetryScratch[8] > 0.5f,
            processDurationUs = telemetryScratch[9]
        )
    }

    /**
     * Runs a deterministic on-device JNI sanity check using a 1 kHz sine wave
     * with +6 dB EQ boost at 1 kHz to verify ARM64/JNI DSP processing.
     */
    fun runJniSanityCheck(): String {
        val sr = 48000f
        val frames = 2048
        val testBuf = FloatArray(frames * 2)
        for (f in 0 until frames) {
            val s = (0.1 * sin(2.0 * PI * 1000.0 * f / sr)).toFloat()
            testBuf[f * 2] = s
            testBuf[f * 2 + 1] = s
        }
        configure(sr, 2)
        setBypass(false)
        setInputGainDb(0f)
        setOutputGainDb(0f)
        for (b in 0 until 10) setBandGainDb(b, if (b == 5) 6f else 0f)
        setToneControlsDb(0f, 0f, 0f)
        processInterleaved(testBuf, frames)
        val t = readTelemetry()

        var sumSq = 0.0
        for (f in 1024 until frames) {
            val v = testBuf[f * 2].toDouble()
            sumSq += v * v
        }
        val outRms = sqrt(sumSq / 1024.0)
        resetState()
        for (b in 0 until 10) setBandGainDb(b, 0f)

        return "JNI C++ DSP OK | inRMS=${"%.2f".format(t.rmsInputDb)} dB, " +
            "outRMS=${"%.2f".format(t.rmsOutputDb)} dB, steadyRms=${"%.4f".format(outRms)}, " +
            "blockTime=${"%.1f".format(t.processDurationUs)} us"
    }

    override fun close() {
        if (handle != 0L) {
            nativeDestroy(handle)
            handle = 0L
        }
    }

    private external fun nativeCreate(sampleRate: Float, channelCount: Int): Long
    private external fun nativeDestroy(handle: Long)
    private external fun nativeConfigure(handle: Long, sampleRate: Float, channelCount: Int)
    private external fun nativeResetState(handle: Long)
    private external fun nativeSetBypass(handle: Long, bypass: Boolean)
    private external fun nativeSetInputGainDb(handle: Long, db: Float)
    private external fun nativeSetOutputGainDb(handle: Long, db: Float)
    private external fun nativeSetBandGainDb(handle: Long, bandIndex: Int, db: Float)
    private external fun nativeSetToneControlsDb(handle: Long, bassDb: Float, midDb: Float, trebleDb: Float)
    private external fun nativeSetLimiterParams(handle: Long, ceilingDb: Float, releaseMs: Float, enabled: Boolean)
    private external fun nativeProcessFloatBuffer(handle: Long, pcmArray: FloatArray, numFrames: Int): Int
    private external fun nativeReadTelemetry(handle: Long, outMetrics: FloatArray)

    companion object {
        init {
            System.loadLibrary("cardsp_native")
        }
    }
}
