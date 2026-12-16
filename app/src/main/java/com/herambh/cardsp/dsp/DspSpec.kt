package com.herambh.cardsp.dsp

data class NativeTelemetry(
    val peakInputDb: Float = -120f,
    val peakOutputDb: Float = -120f,
    val rmsInputDb: Float = -120f,
    val rmsOutputDb: Float = -120f,
    val limiterGainReductionDb: Float = 0f,
    val clippedSampleCount: Int = 0,
    val sampleRate: Float = 48000f,
    val channelCount: Int = 2,
    val bypassed: Boolean = false,
    val processDurationUs: Float = 0f
)

object DspSpec {
    const val NUM_EQ_BANDS = 10

    val EQ_FREQUENCIES_HZ = floatArrayOf(
        31.25f, 62.5f, 125f, 250f, 500f,
        1000f, 2000f, 4000f, 8000f, 16000f
    )

    val EQ_LABELS = listOf(
        "31Hz", "62Hz", "125Hz", "250Hz", "500Hz",
        "1kHz", "2kHz", "4kHz", "8kHz", "16kHz"
    )

    // Geometric octave upper cutoffs for DynamicsProcessing Pre/Post EQ bands
    val EQ_OCTAVE_CUTOFFS_HZ = floatArrayOf(
        44f, 88f, 177f, 354f, 707f,
        1414f, 2828f, 5657f, 11314f, 20000f
    )
}
