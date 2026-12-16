package com.herambh.cardsp.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.audiofx.AudioEffect
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DiscoveredAudioSession(
    val packageName: String,
    val sessionId: Int,
    val isOpen: Boolean,
    val timestampMs: Long
)

data class ActivePlaybackSummary(
    val usage: String,
    val contentType: String
)

/**
 * Monitors third-party audio effect session broadcasts (EXP-03) and
 * AudioManager active playback configurations.
 */
class AudioSessionMonitor(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _discoveredSessions = MutableStateFlow<List<DiscoveredAudioSession>>(emptyList())
    val discoveredSessions: StateFlow<List<DiscoveredAudioSession>> = _discoveredSessions.asStateFlow()

    private val _activePlaybacks = MutableStateFlow<List<ActivePlaybackSummary>>(emptyList())
    val activePlaybacks: StateFlow<List<ActivePlaybackSummary>> = _activePlaybacks.asStateFlow()

    private var registered = false

    private val sessionReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent == null) return
            val action = intent.action ?: return
            val sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
            val pkg = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME) ?: "unknown"
            val isOpen = action == AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION

            val entry = DiscoveredAudioSession(
                packageName = pkg,
                sessionId = sessionId,
                isOpen = isOpen,
                timestampMs = System.currentTimeMillis()
            )
            val filtered = _discoveredSessions.value.filterNot {
                it.packageName == pkg && it.sessionId == sessionId
            }
            _discoveredSessions.value = (listOf(entry) + filtered).take(15)
        }
    }

    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            updatePlaybacks(configs.orEmpty())
        }
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        ContextCompat.registerReceiver(
            context,
            sessionReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        audioManager.registerAudioPlaybackCallback(playbackCallback, null)
        updatePlaybacks(audioManager.activePlaybackConfigurations)
        registered = true
    }

    fun stop() {
        if (!registered) return
        runCatching { context.unregisterReceiver(sessionReceiver) }
        runCatching { audioManager.unregisterAudioPlaybackCallback(playbackCallback) }
        registered = false
    }

    fun refreshPlaybacks() {
        updatePlaybacks(audioManager.activePlaybackConfigurations)
    }

    private fun updatePlaybacks(configs: List<AudioPlaybackConfiguration>) {
        _activePlaybacks.value = configs.map { cfg ->
            val attrs = cfg.audioAttributes
            ActivePlaybackSummary(
                usage = describeUsage(attrs.usage),
                contentType = describeContentType(attrs.contentType)
            )
        }
    }

    private fun describeUsage(usage: Int): String = when (usage) {
        AudioAttributes.USAGE_MEDIA -> "USAGE_MEDIA"
        AudioAttributes.USAGE_GAME -> "USAGE_GAME"
        AudioAttributes.USAGE_VOICE_COMMUNICATION -> "USAGE_VOICE_COMMUNICATION"
        AudioAttributes.USAGE_ALARM -> "USAGE_ALARM"
        AudioAttributes.USAGE_NOTIFICATION -> "USAGE_NOTIFICATION"
        AudioAttributes.USAGE_ASSISTANT -> "USAGE_ASSISTANT"
        AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE -> "USAGE_NAVIGATION"
        else -> "USAGE($usage)"
    }

    private fun describeContentType(type: Int): String = when (type) {
        AudioAttributes.CONTENT_TYPE_MUSIC -> "MUSIC"
        AudioAttributes.CONTENT_TYPE_SPEECH -> "SPEECH"
        AudioAttributes.CONTENT_TYPE_MOVIE -> "MOVIE"
        AudioAttributes.CONTENT_TYPE_SONIFICATION -> "SONIFICATION"
        else -> "UNKNOWN($type)"
    }
}
