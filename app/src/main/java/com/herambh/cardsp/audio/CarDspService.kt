package com.herambh.cardsp.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.herambh.cardsp.MainActivity
import com.herambh.cardsp.R
import com.herambh.cardsp.data.BuiltInProfiles
import com.herambh.cardsp.data.DspPreferencesRepository
import com.herambh.cardsp.data.PersistedDspState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class CarDspService : Service() {

    inner class LocalBinder : Binder() {
        fun getService(): CarDspService = this@CarDspService
    }

    private val binder = LocalBinder()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var repository: DspPreferencesRepository
    lateinit var routeMonitor: AudioRouteMonitor
        private set
    lateinit var sessionMonitor: AudioSessionMonitor
        private set
    val dspController = DynamicsDspController()

    val dspStatus: StateFlow<DspEngineStatus>
        get() = dspController.status

    private var latestState = PersistedDspState()
    private var foregroundActive = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                routeMonitor.refresh()
                dspController.refreshHealth()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        repository = DspPreferencesRepository(applicationContext)
        routeMonitor = AudioRouteMonitor(applicationContext).apply { start() }
        sessionMonitor = AudioSessionMonitor(applicationContext).apply { start() }

        ContextCompat.registerReceiver(
            this,
            noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        serviceScope.launch {
            combine(
                repository.stateFlow,
                sessionMonitor.discoveredSessions,
                routeMonitor.routes
            ) { persisted, sessions, routes ->
                Triple(persisted, sessions, routes)
            }.collect { (persisted, sessions, routes) ->
                latestState = persisted
                val latestOpen = sessions.firstOrNull { it.isOpen && it.sessionId > 0 }
                dspController.applyState(
                    enableDsp = persisted.dspEnabled,
                    mode = persisted.backendMode,
                    params = persisted.activeParameters,
                    latestOpenSession = latestOpen
                )

                val profileName = (BuiltInProfiles.ALL + persisted.customProfiles)
                    .firstOrNull { it.id == persisted.activeProfileId }?.name ?: "Custom"
                val deviceName = routes.preferredRoute()?.userDisplayName() ?: "Detecting..."

                if (persisted.dspEnabled) {
                    promoteForeground(profileName, deviceName)
                } else {
                    demoteForeground()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISABLE_DSP -> {
                serviceScope.launch {
                    repository.setDspEnabled(false)
                }
            }
            ACTION_ENABLE_DSP -> {
                serviceScope.launch {
                    repository.setDspEnabled(true)
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(noisyReceiver) }
        dspController.release()
        routeMonitor.stop()
        sessionMonitor.stop()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun promoteForeground(profileName: String, routeSummary: String) {
        val status = dspController.status.value
        val stateLabel = if (status.effectEnabled && status.hasControl) {
            "Active • $profileName"
        } else {
            "Attention Needed • $profileName"
        }
        val notification = buildNotification(stateLabel, routeSummary)
        if (!foregroundActive) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            foregroundActive = true
        } else {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun demoteForeground() {
        if (foregroundActive) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            foregroundActive = false
        }
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "SonicDrive DSP Processing Service",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps real-time automotive audio DSP active across apps and screen lock"
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(title: String, subtitle: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val disableIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, CarDspService::class.java).apply { action = ACTION_DISABLE_DSP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("SonicDrive DSP — $title")
            .setContentText(subtitle)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF00E5FF.toInt())
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_media_pause, "Turn Off DSP", disableIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "cardsp_production_channel"
        const val NOTIFICATION_ID = 1002
        const val ACTION_ENABLE_DSP = "com.herambh.cardsp.ACTION_ENABLE_DSP"
        const val ACTION_DISABLE_DSP = "com.herambh.cardsp.ACTION_DISABLE_DSP"
    }
}
