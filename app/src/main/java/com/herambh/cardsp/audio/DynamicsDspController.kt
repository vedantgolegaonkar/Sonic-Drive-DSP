package com.herambh.cardsp.audio

import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import com.herambh.cardsp.data.AudioBackendMode
import com.herambh.cardsp.data.DspParameters
import com.herambh.cardsp.dsp.DspSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DspEngineStatus(
    val enabledRequested: Boolean = false,
    val activeBackendMode: AudioBackendMode = AudioBackendMode.AUTO_SESSION_0,
    val activeSessionId: Int = -1,
    val targetPackageLabel: String = "None",
    val effectAttached: Boolean = false,
    val effectEnabled: Boolean = false,
    val hasControl: Boolean = false,
    val halReadbackSummary: String = "Inactive",
    val lastError: String? = null
)

/**
 * Production real-time audio effect controller backed by Android DynamicsProcessing (API 28+).
 * Executes in-place inside AudioFlinger (zero duplicate audio) and maps:
 *   - Input Gain + L/R Channel Balance -> DynamicsProcessing InputGain per channel
 *   - Bass / Mid / Treble Tone Stage   -> 3-band Pre-EQ
 *   - Multi-Band Compressor (MBC)      -> 3-band MBC
 *   - 10-Band Graphic Equalizer        -> 10-band Post-EQ
 *   - Output Gain + Clipping Limiter   -> Limiter (postGain + threshold + release)
 */
class DynamicsDspController {

    private val _status = MutableStateFlow(DspEngineStatus())
    val status: StateFlow<DspEngineStatus> = _status.asStateFlow()

    private var dp: DynamicsProcessing? = null
    private var currentSessionId: Int = -1
    private var currentPackageLabel: String = "None"
    private var currentMode: AudioBackendMode = AudioBackendMode.AUTO_SESSION_0
    private var lastParams: DspParameters = DspParameters()
    private var enabledRequested: Boolean = false

    fun applyState(
        enableDsp: Boolean,
        mode: AudioBackendMode,
        params: DspParameters,
        latestOpenSession: DiscoveredAudioSession?
    ) {
        val clamped = params.clamped()
        lastParams = clamped
        enabledRequested = enableDsp
        currentMode = mode

        if (!enableDsp) {
            release()
            _status.value = DspEngineStatus(
                enabledRequested = false,
                activeBackendMode = mode,
                halReadbackSummary = "DSP disabled by user"
            )
            return
        }

        val targetSessionId: Int
        val targetLabel: String
        when (mode) {
            AudioBackendMode.AUTO_SESSION_0 -> {
                targetSessionId = 0
                targetLabel = "Global Output Mix (Session 0)"
            }
            AudioBackendMode.PER_APP_SESSION -> {
                if (latestOpenSession != null && latestOpenSession.isOpen && latestOpenSession.sessionId > 0) {
                    targetSessionId = latestOpenSession.sessionId
                    targetLabel = "${latestOpenSession.packageName} (session=${latestOpenSession.sessionId})"
                } else {
                    release()
                    _status.value = DspEngineStatus(
                        enabledRequested = true,
                        activeBackendMode = mode,
                        targetPackageLabel = "Waiting for media app session",
                        halReadbackSummary = "Waiting for Spotify / YT Music / VLC session broadcast",
                        lastError = "No active third-party audio session detected yet. Start music playback or switch to Session 0 mode."
                    )
                    return
                }
            }
        }

        if (dp == null || currentSessionId != targetSessionId) {
            if (!createDynamicsProcessing(targetSessionId, targetLabel)) {
                return
            }
        }

        applyParametersToHal(clamped)
    }

    fun refreshHealth() {
        val effect = dp ?: return
        val isEn = runCatching { effect.enabled }.getOrDefault(false)
        val ctrl = runCatching { effect.hasControl() }.getOrDefault(false)
        _status.value = _status.value.copy(
            effectEnabled = isEn,
            hasControl = ctrl,
            lastError = if (enabledRequested && (!isEn || !ctrl)) {
                "Effect lost control or was disabled by system/another EQ app (enabled=$isEn, hasControl=$ctrl)."
            } else null
        )
    }

    fun release() {
        val existing = dp
        dp = null
        currentSessionId = -1
        currentPackageLabel = "None"
        if (existing != null) {
            runCatching { existing.enabled = false }
            runCatching { existing.release() }
        }
    }

    private fun createDynamicsProcessing(sessionId: Int, label: String): Boolean {
        release()
        return try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                true, 3,    // Pre-EQ: 3-band Tone Stage (Bass / Mid / Treble)
                true, 3,    // MBC: 3-band Multi-Band Compressor
                true, 10,   // Post-EQ: 10-band Graphic EQ
                true        // Limiter + Output Gain
            ).build()

            val instance = DynamicsProcessing(200, sessionId, config)
            instance.setControlStatusListener { _, controlGranted ->
                _status.value = _status.value.copy(
                    hasControl = controlGranted,
                    lastError = if (!controlGranted && enabledRequested) {
                        "Control taken by another audio effect or OEM service"
                    } else null
                )
            }
            instance.setEnableStatusListener { _, enabled ->
                _status.value = _status.value.copy(
                    effectEnabled = enabled,
                    lastError = if (!enabled && enabledRequested) {
                        "DynamicsProcessing disabled by system"
                    } else null
                )
            }

            dp = instance
            currentSessionId = sessionId
            currentPackageLabel = label
            true
        } catch (t: Throwable) {
            dp = null
            currentSessionId = -1
            _status.value = DspEngineStatus(
                enabledRequested = enabledRequested,
                activeBackendMode = currentMode,
                activeSessionId = sessionId,
                targetPackageLabel = label,
                effectAttached = false,
                effectEnabled = false,
                hasControl = false,
                halReadbackSummary = "Attachment failed",
                lastError = "Failed to attach DynamicsProcessing to $label: ${t.javaClass.simpleName}: ${t.message}"
            )
            false
        }
    }

    private fun applyParametersToHal(p: DspParameters) {
        val effect = dp ?: return
        try {
            // 1. Input Gain + L/R Channel Balance
            val bal = p.balanceLeftRight
            val leftTrimDb = if (bal > 0f) -12f * bal else 0f
            val rightTrimDb = if (bal < 0f) -12f * (-bal) else 0f
            effect.setInputGainbyChannel(0, p.inputGainDb + leftTrimDb)
            effect.setInputGainbyChannel(1, p.inputGainDb + rightTrimDb)

            // 2. Pre-EQ (3-band Bass / Mid / Treble Quick Tone Stage)
            val preCutoffs = floatArrayOf(160f, 2400f, 20000f)
            val preGains = floatArrayOf(p.bassDb, p.midDb, p.trebleDb)
            val preEq = DynamicsProcessing.Eq(true, true, 3).apply {
                for (i in 0 until 3) {
                    getBand(i).apply {
                        isEnabled = true
                        cutoffFrequency = preCutoffs[i]
                        gain = preGains[i]
                    }
                }
            }
            effect.setPreEqAllChannelsTo(preEq)

            // 3. 3-band Multi-Band Compressor (Low < 200 Hz, Mid 200-3000 Hz, High > 3000 Hz)
            val mbcCutoffs = floatArrayOf(200f, 3000f, 20000f)
            val mbc = DynamicsProcessing.Mbc(true, p.mbcEnabled, 3).apply {
                for (i in 0 until 3) {
                    getBand(i).apply {
                        isEnabled = p.mbcEnabled
                        cutoffFrequency = mbcCutoffs[i]
                        attackTime = 5f
                        releaseTime = 80f
                        ratio = if (p.mbcEnabled) p.mbcRatio else 1f
                        threshold = p.mbcThresholdDb
                        kneeWidth = 6f
                        noiseGateThreshold = -90f
                        expanderRatio = 1f
                        preGain = 0f
                        postGain = 0f
                    }
                }
            }
            effect.setMbcAllChannelsTo(mbc)

            // 4. Post-EQ (10-band Graphic Equalizer)
            val postEq = DynamicsProcessing.Eq(true, true, DspSpec.NUM_EQ_BANDS).apply {
                for (i in 0 until DspSpec.NUM_EQ_BANDS) {
                    getBand(i).apply {
                        isEnabled = true
                        cutoffFrequency = DspSpec.EQ_OCTAVE_CUTOFFS_HZ[i]
                        gain = p.eqBandsDb[i]
                    }
                }
            }
            effect.setPostEqAllChannelsTo(postEq)

            // 5. Limiter + Output Gain
            val lim = DynamicsProcessing.Limiter(
                true,
                p.limiterEnabled,
                0,
                1f,
                p.limiterReleaseMs,
                if (p.limiterEnabled) 10f else 1f,
                p.limiterThresholdDb,
                p.outputGainDb
            )
            effect.setLimiterAllChannelsTo(lim)

            val res = effect.setEnabled(true)
            val isEnabled = effect.enabled
            val hasCtrl = effect.hasControl()

            // Read back actual HAL values to confirm real hardware state
            val rbBass = effect.getPreEqBandByChannelIndex(0, 0).gain
            val rb62 = effect.getPostEqBandByChannelIndex(0, 1).gain
            val rb1k = effect.getPostEqBandByChannelIndex(0, 5).gain
            val rbLim = effect.getLimiterByChannelIndex(0)

            val errorMsg = when {
                res != AudioEffect.SUCCESS && !isEnabled -> "AudioEffect.setEnabled(true) returned code $res"
                !hasCtrl -> "DynamicsProcessing attached without control priority (check OEM audio effects)"
                !isEnabled -> "DynamicsProcessing failed to stay enabled"
                else -> null
            }

            _status.value = DspEngineStatus(
                enabledRequested = enabledRequested,
                activeBackendMode = currentMode,
                activeSessionId = currentSessionId,
                targetPackageLabel = currentPackageLabel,
                effectAttached = true,
                effectEnabled = isEnabled,
                hasControl = hasCtrl,
                halReadbackSummary = "PreBass=${"%.1f".format(rbBass)}dB | Post62=${"%.1f".format(rb62)}dB | " +
                    "Post1k=${"%.1f".format(rb1k)}dB | Lim=${if (rbLim.isEnabled) "${"%.1f".format(rbLim.threshold)}dB" else "OFF"} | " +
                    "Out=${"%.1f".format(rbLim.postGain)}dB",
                lastError = errorMsg
            )
        } catch (t: Throwable) {
            _status.value = DspEngineStatus(
                enabledRequested = enabledRequested,
                activeBackendMode = currentMode,
                activeSessionId = currentSessionId,
                targetPackageLabel = currentPackageLabel,
                effectAttached = dp != null,
                effectEnabled = runCatching { effect.enabled }.getOrDefault(false),
                hasControl = runCatching { effect.hasControl() }.getOrDefault(false),
                halReadbackSummary = "Parameter update error",
                lastError = "HAL parameter error: ${t.javaClass.simpleName}: ${t.message}"
            )
        }
    }
}
