package com.herambh.cardsp

import com.herambh.cardsp.dsp.DspSpec
import com.herambh.cardsp.dsp.NativeTelemetry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class EqFrequenciesTest {

    @Test
    fun eqBandFrequenciesMatchTenBandStandard() {
        val freqs = DspSpec.EQ_FREQUENCIES_HZ
        assertEquals(10, freqs.size)
        assertEquals(31.25f, freqs[0], 0.001f)
        assertEquals(1000f, freqs[5], 0.001f)
        assertEquals(16000f, freqs[9], 0.001f)
    }

    @Test
    fun defaultNativeTelemetryIsHonestIdleState() {
        val t = NativeTelemetry()
        assertEquals(-120f, t.peakInputDb, 0.001f)
        assertEquals(0f, t.limiterGainReductionDb, 0.001f)
        assertEquals(0, t.clippedSampleCount)
        assertFalse(t.bypassed)
    }
}
