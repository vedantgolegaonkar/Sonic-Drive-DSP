package com.herambh.cardsp.audio

import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.os.Build

data class DeviceInspectionReport(
    val manufacturer: String,
    val model: String,
    val device: String,
    val androidVersion: String,
    val sdkInt: Int,
    val buildDisplay: String,
    val securityPatch: String,
    val osFlavorProp: String,
    val nativeOutputSampleRate: String,
    val nativeFramesPerBuffer: String,
    val hasLowLatencyAudio: Boolean,
    val hasProAudio: Boolean,
    val hasUsbHost: Boolean,
    val hasBluetoothA2dp: Boolean,
    val queriedEffects: List<String>
)

object DeviceAudioInfo {

    fun inspect(context: Context): DeviceInspectionReport {
        val pm = context.packageManager
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

        val nativeSr = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE) ?: "unknown"
        val nativeFrames = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER) ?: "unknown"

        val effects = try {
            AudioEffect.queryEffects()?.map { desc ->
                "${desc.name} | type=${desc.type} | impl=${desc.implementor} | mode=${desc.connectMode}"
            } ?: emptyList()
        } catch (t: Throwable) {
            listOf("AudioEffect.queryEffects() failed: ${t.javaClass.simpleName}: ${t.message}")
        }

        return DeviceInspectionReport(
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            device = Build.DEVICE,
            androidVersion = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
            buildDisplay = Build.DISPLAY,
            securityPatch = Build.VERSION.SECURITY_PATCH,
            osFlavorProp = readSystemProp("ro.vivo.os.build.display.id")
                .ifEmpty { readSystemProp("ro.vivo.os.version") }
                .ifEmpty { "N/A" },
            nativeOutputSampleRate = nativeSr,
            nativeFramesPerBuffer = nativeFrames,
            hasLowLatencyAudio = pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_LOW_LATENCY),
            hasProAudio = pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_PRO),
            hasUsbHost = pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST),
            hasBluetoothA2dp = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH),
            queriedEffects = effects
        )
    }

    private fun readSystemProp(key: String): String {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("getprop", key))
            process.inputStream.bufferedReader().use { it.readText().trim() }
        } catch (_: Throwable) {
            ""
        }
    }
}
