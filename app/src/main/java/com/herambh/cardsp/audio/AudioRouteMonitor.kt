package com.herambh.cardsp.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class OutputRouteInfo(
    val id: Int,
    val typeName: String,
    val productName: String,
    val address: String,
    val sampleRates: List<Int>,
    val channelCounts: List<Int>,
    val isBluetoothA2dp: Boolean,
    val isUsbAudio: Boolean
) {
    fun userDisplayName(): String = when {
        isBluetoothA2dp -> productName.ifBlank { "Bluetooth" }
        isUsbAudio -> productName.ifBlank { "USB Audio" }
        typeName == "Built-in Speaker" -> "Phone Speaker"
        else -> productName.ifBlank { typeName }
    }
}

fun List<OutputRouteInfo>.preferredRoute(): OutputRouteInfo? =
    firstOrNull { it.isUsbAudio }
        ?: firstOrNull { it.isBluetoothA2dp }
        ?: firstOrNull {
            it.typeName == "Wired Headset" || it.typeName == "Wired Headphones" || it.typeName == "Line Analog"
        }
        ?: firstOrNull { it.typeName == "Built-in Speaker" }
        ?: firstOrNull()

class AudioRouteMonitor(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _routes = MutableStateFlow<List<OutputRouteInfo>>(emptyList())
    val routes: StateFlow<List<OutputRouteInfo>> = _routes.asStateFlow()

    private val _primaryRouteSummary = MutableStateFlow("Detecting...")
    val primaryRouteSummary: StateFlow<String> = _primaryRouteSummary.asStateFlow()

    private val _routeEvents = MutableStateFlow<List<String>>(emptyList())
    val routeEvents: StateFlow<List<String>> = _routeEvents.asStateFlow()

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            addedDevices.filter { it.isSink }.forEach { dev ->
                appendEvent("+ Output added: ${describeType(dev.type)} (${dev.productName})")
            }
            refresh()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            removedDevices.filter { it.isSink }.forEach { dev ->
                appendEvent("- Output removed: ${describeType(dev.type)} (${dev.productName})")
            }
            refresh()
        }
    }

    fun start() {
        audioManager.registerAudioDeviceCallback(callback, null)
        refresh()
    }

    fun stop() {
        try {
            audioManager.unregisterAudioDeviceCallback(callback)
        } catch (_: Throwable) {
        }
    }

    fun refresh() {
        val sinks = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .map { dev ->
                val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    runCatching { dev.address }.getOrDefault("")
                } else ""
                val isBtA2dp = dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET) ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
                val isUsb = dev.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                    dev.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                    dev.type == AudioDeviceInfo.TYPE_USB_ACCESSORY

                OutputRouteInfo(
                    id = dev.id,
                    typeName = describeType(dev.type),
                    productName = dev.productName?.toString().orEmpty(),
                    address = address,
                    sampleRates = dev.sampleRates.toList(),
                    channelCounts = dev.channelCounts.toList(),
                    isBluetoothA2dp = isBtA2dp,
                    isUsbAudio = isUsb
                )
            }
        _routes.value = sinks

        val preferred = sinks.preferredRoute()

        _primaryRouteSummary.value = if (preferred == null) {
            "No output sink detected"
        } else {
            val name = preferred.productName.ifBlank { preferred.typeName }
            val sr = preferred.sampleRates.joinToString("/").ifBlank { "default" }
            "${preferred.typeName} ($name) | SR: $sr"
        }
    }

    private fun appendEvent(msg: String) {
        val updated = (listOf(msg) + _routeEvents.value).take(25)
        _routeEvents.value = updated
    }

    private fun describeType(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Built-in Speaker"
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
        AudioDeviceInfo.TYPE_LINE_ANALOG -> "Line Analog"
        AudioDeviceInfo.TYPE_LINE_DIGITAL -> "Line Digital"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth SCO"
        AudioDeviceInfo.TYPE_USB_DEVICE -> "USB Audio Device"
        AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Headset"
        AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB Accessory"
        AudioDeviceInfo.TYPE_HDMI -> "HDMI"
        else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            type == AudioDeviceInfo.TYPE_BLE_HEADSET
        ) {
            "BLE Audio Headset"
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            type == AudioDeviceInfo.TYPE_BLE_SPEAKER
        ) {
            "BLE Audio Speaker"
        } else {
            "AudioType($type)"
        }
    }
}
