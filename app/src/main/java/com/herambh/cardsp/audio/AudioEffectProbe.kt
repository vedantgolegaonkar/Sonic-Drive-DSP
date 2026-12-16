package com.herambh.cardsp.audio

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EffectProbeState(
    val targetLabel: String = "None",
    val sessionId: Int = -1,
    val attached: Boolean = false,
    val enabled: Boolean = false,
    val hasControl: Boolean = false,
    val backendType: String = "None",
    val testCurveActive: Boolean = false,
    val detailMessage: String = "Not tested yet"
)

/**
 * Tests Android AudioEffect attachment on Session 0 (Global Mix) or a discovered
 * third-party app audioSessionId using DynamicsProcessing (API 28+) with Equalizer fallback.
 */
class AudioEffectProbe {

    private val _sessionZeroState = MutableStateFlow(EffectProbeState(targetLabel = "Session 0 (Global Mix)"))
    val sessionZeroState: StateFlow<EffectProbeState> = _sessionZeroState.asStateFlow()

    private val _appSessionState = MutableStateFlow(EffectProbeState(targetLabel = "App Session"))
    val appSessionState: StateFlow<EffectProbeState> = _appSessionState.asStateFlow()

    private var sessionZeroDp: DynamicsProcessing? = null
    private var sessionZeroEq: Equalizer? = null

    private var appSessionDp: DynamicsProcessing? = null
    private var appSessionEq: Equalizer? = null

    fun probeSessionZero(enableTestCurve: Boolean) {
        releaseSessionZero()
        val result = attachToSession(
            sessionId = 0,
            label = "Session 0 (Global Mix)",
            enableTestCurve = enableTestCurve,
            onDpCreated = { sessionZeroDp = it },
            onEqCreated = { sessionZeroEq = it }
        )
        _sessionZeroState.value = result
    }

    fun releaseSessionZero() {
        runCatching { sessionZeroDp?.enabled = false }
        runCatching { sessionZeroDp?.release() }
        sessionZeroDp = null
        runCatching { sessionZeroEq?.enabled = false }
        runCatching { sessionZeroEq?.release() }
        sessionZeroEq = null
        _sessionZeroState.value = EffectProbeState(
            targetLabel = "Session 0 (Global Mix)",
            detailMessage = "Released"
        )
    }

    fun probeAppSession(sessionId: Int, packageName: String, enableTestCurve: Boolean) {
        releaseAppSession()
        if (sessionId <= 0) {
            _appSessionState.value = EffectProbeState(
                targetLabel = packageName,
                sessionId = sessionId,
                detailMessage = "Invalid session ID ($sessionId). Wait for a player to broadcast OPEN_AUDIO_EFFECT_CONTROL_SESSION."
            )
            return
        }
        val result = attachToSession(
            sessionId = sessionId,
            label = "$packageName (session=$sessionId)",
            enableTestCurve = enableTestCurve,
            onDpCreated = { appSessionDp = it },
            onEqCreated = { appSessionEq = it }
        )
        _appSessionState.value = result
    }

    fun releaseAppSession() {
        runCatching { appSessionDp?.enabled = false }
        runCatching { appSessionDp?.release() }
        appSessionDp = null
        runCatching { appSessionEq?.enabled = false }
        runCatching { appSessionEq?.release() }
        appSessionEq = null
        _appSessionState.value = EffectProbeState(
            targetLabel = "App Session",
            detailMessage = "Released"
        )
    }

    fun releaseAll() {
        releaseSessionZero()
        releaseAppSession()
    }

    private fun attachToSession(
        sessionId: Int,
        label: String,
        enableTestCurve: Boolean,
        onDpCreated: (DynamicsProcessing) -> Unit,
        onEqCreated: (Equalizer) -> Unit
    ): EffectProbeState {
        // 1. Try DynamicsProcessing (API 28+, 10-band post-EQ + Limiter)
        val dpError: String
        try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                false, 0,
                false, 0,
                true, 10,
                true
            ).build()

            val dp = DynamicsProcessing(100, sessionId, config)
            onDpCreated(dp)

            val cutoffs = floatArrayOf(
                44f, 88f, 177f, 354f, 707f,
                1414f, 2828f, 5657f, 11314f, 20000f
            )

            val gains = if (enableTestCurve) {
                // Heavy unmistakable bass test curve: +12/+15/+14/+10 dB sub-to-upper-bass, -6 dB mids
                floatArrayOf(12f, 15f, 14f, 10f, 2f, -6f, -6f, 0f, 3f, 3f)
            } else {
                FloatArray(10) { 0f }
            }

            dp.setInputGainAllChannelsTo(if (enableTestCurve) -5f else 0f)
            dp.setPostEqAllChannelsTo(
                DynamicsProcessing.Eq(true, true, 10).apply {
                    for (i in 0 until 10) {
                        getBand(i).apply {
                            isEnabled = true
                            cutoffFrequency = cutoffs[i]
                            gain = gains[i]
                        }
                    }
                }
            )

            val limiter = DynamicsProcessing.Limiter(true, true, 0, 1f, 80f, 4f, -0.3f, 0f)
            dp.setLimiterAllChannelsTo(limiter)

            val res = dp.setEnabled(true)
            val isEnabled = dp.enabled
            val hasCtrl = dp.hasControl()
            val readBand1 = dp.getPostEqBandByChannelIndex(0, 1).gain
            val readBand2 = dp.getPostEqBandByChannelIndex(0, 2).gain
            return EffectProbeState(
                targetLabel = label,
                sessionId = sessionId,
                attached = true,
                enabled = isEnabled,
                hasControl = hasCtrl,
                backendType = "DynamicsProcessing (10-band PostEQ + Limiter)",
                testCurveActive = enableTestCurve,
                detailMessage = "DP attached: setEnabled=$res, enabled=$isEnabled, hasControl=$hasCtrl, " +
                    "postEQ[62Hz=${readBand1}dB, 125Hz=${readBand2}dB]. Verify audibly!"
            )
        } catch (t: Throwable) {
            dpError = "${t.javaClass.simpleName}: ${t.message}"
        }

        // 2. Fallback to legacy Equalizer API
        return try {
            val eq = Equalizer(100, sessionId)
            onEqCreated(eq)
            val bands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            if (enableTestCurve && bands >= 3) {
                eq.setBandLevel(0, (range[1] * 0.8f).toInt().toShort())
                eq.setBandLevel((bands / 2).toShort(), (range[0] * 0.8f).toInt().toShort())
                eq.setBandLevel((bands - 1).toShort(), (range[1] * 0.7f).toInt().toShort())
            } else {
                for (b in 0 until bands) {
                    eq.setBandLevel(b.toShort(), 0.toShort())
                }
            }
            val res = eq.setEnabled(true)
            EffectProbeState(
                targetLabel = label,
                sessionId = sessionId,
                attached = true,
                enabled = eq.enabled,
                hasControl = eq.hasControl(),
                backendType = "Legacy Equalizer ($bands bands)",
                testCurveActive = enableTestCurve,
                detailMessage = "DP failed ($dpError); Equalizer attached: setEnabled=$res, enabled=${eq.enabled}, hasControl=${eq.hasControl()}"
            )
        } catch (t: Throwable) {
            EffectProbeState(
                targetLabel = label,
                sessionId = sessionId,
                attached = false,
                enabled = false,
                hasControl = false,
                backendType = "Failed",
                testCurveActive = false,
                detailMessage = "DP failed ($dpError) | Equalizer failed (${t.javaClass.simpleName}: ${t.message})"
            )
        }
    }
}
