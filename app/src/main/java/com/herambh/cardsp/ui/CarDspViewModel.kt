package com.herambh.cardsp.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.herambh.cardsp.audio.ActivePlaybackSummary
import com.herambh.cardsp.audio.AudioRouteMonitor
import com.herambh.cardsp.audio.AudioSessionMonitor
import com.herambh.cardsp.audio.CarDspService
import com.herambh.cardsp.audio.DeviceAudioInfo
import com.herambh.cardsp.audio.DeviceInspectionReport
import com.herambh.cardsp.audio.DiscoveredAudioSession
import com.herambh.cardsp.audio.DspEngineStatus
import com.herambh.cardsp.audio.OutputRouteInfo
import com.herambh.cardsp.data.AudioBackendMode
import com.herambh.cardsp.data.BuiltInProfiles
import com.herambh.cardsp.data.DspParameters
import com.herambh.cardsp.data.DspPreferencesRepository
import com.herambh.cardsp.data.DspProfile
import com.herambh.cardsp.data.PersistedDspState
import com.herambh.cardsp.dsp.DspSpec
import com.herambh.cardsp.dsp.NativeDspEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CarDspViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext
    private val repository = DspPreferencesRepository(appContext)
    private val fallbackRouteMonitor = AudioRouteMonitor(appContext)
    private val fallbackSessionMonitor = AudioSessionMonitor(appContext)

    val persistedState: StateFlow<PersistedDspState> = repository.stateFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, PersistedDspState())

    private val _dspStatus = MutableStateFlow(DspEngineStatus())
    val dspStatus: StateFlow<DspEngineStatus> = _dspStatus.asStateFlow()

    private val _routes = MutableStateFlow<List<OutputRouteInfo>>(emptyList())
    val routes: StateFlow<List<OutputRouteInfo>> = _routes.asStateFlow()

    private val _primaryRouteSummary = MutableStateFlow("Detecting...")
    val primaryRouteSummary: StateFlow<String> = _primaryRouteSummary.asStateFlow()

    private val _routeEvents = MutableStateFlow<List<String>>(emptyList())
    val routeEvents: StateFlow<List<String>> = _routeEvents.asStateFlow()

    private val _discoveredSessions = MutableStateFlow<List<DiscoveredAudioSession>>(emptyList())
    val discoveredSessions: StateFlow<List<DiscoveredAudioSession>> = _discoveredSessions.asStateFlow()

    private val _activePlaybacks = MutableStateFlow<List<ActivePlaybackSummary>>(emptyList())
    val activePlaybacks: StateFlow<List<ActivePlaybackSummary>> = _activePlaybacks.asStateFlow()

    private val _deviceReport = MutableStateFlow(DeviceAudioInfo.inspect(appContext))
    val deviceReport: StateFlow<DeviceInspectionReport> = _deviceReport.asStateFlow()

    private val _jniSelfTestResult = MutableStateFlow("Not executed yet")
    val jniSelfTestResult: StateFlow<String> = _jniSelfTestResult.asStateFlow()

    private var dspService: CarDspService? = null
    private val serviceCollectJobs = mutableListOf<Job>()

    private val dspServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val svc = (service as? CarDspService.LocalBinder)?.getService() ?: return
            dspService = svc
            fallbackRouteMonitor.stop()
            fallbackSessionMonitor.stop()

            serviceCollectJobs.forEach { it.cancel() }
            serviceCollectJobs.clear()

            serviceCollectJobs += viewModelScope.launch {
                svc.dspStatus.collectLatest { _dspStatus.value = it }
            }
            serviceCollectJobs += viewModelScope.launch {
                svc.routeMonitor.routes.collectLatest { _routes.value = it }
            }
            serviceCollectJobs += viewModelScope.launch {
                svc.routeMonitor.primaryRouteSummary.collectLatest { _primaryRouteSummary.value = it }
            }
            serviceCollectJobs += viewModelScope.launch {
                svc.routeMonitor.routeEvents.collectLatest { _routeEvents.value = it }
            }
            serviceCollectJobs += viewModelScope.launch {
                svc.sessionMonitor.discoveredSessions.collectLatest { _discoveredSessions.value = it }
            }
            serviceCollectJobs += viewModelScope.launch {
                svc.sessionMonitor.activePlaybacks.collectLatest { _activePlaybacks.value = it }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            dspService = null
            serviceCollectJobs.forEach { it.cancel() }
            serviceCollectJobs.clear()
        }
    }

    init {
        fallbackRouteMonitor.start()
        fallbackSessionMonitor.start()
        viewModelScope.launch {
            fallbackRouteMonitor.routes.collectLatest { if (dspService == null) _routes.value = it }
        }
        viewModelScope.launch {
            fallbackRouteMonitor.primaryRouteSummary.collectLatest {
                if (dspService == null) _primaryRouteSummary.value = it
            }
        }

        appContext.bindService(
            Intent(appContext, CarDspService::class.java),
            dspServiceConnection,
            Context.BIND_AUTO_CREATE
        )
    }

    fun setDspEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDspEnabled(enabled)
            val intent = Intent(appContext, CarDspService::class.java).apply {
                action = if (enabled) CarDspService.ACTION_ENABLE_DSP else CarDspService.ACTION_DISABLE_DSP
            }
            if (enabled) {
                ContextCompat.startForegroundService(appContext, intent)
            } else {
                appContext.startService(intent)
            }
        }
    }

    fun setBackendMode(mode: AudioBackendMode) {
        viewModelScope.launch { repository.setBackendMode(mode) }
    }

    fun selectProfile(profile: DspProfile) {
        viewModelScope.launch { repository.selectProfile(profile) }
    }

    fun updateParameters(markCustom: Boolean = true, transform: (DspParameters) -> DspParameters) {
        val current = persistedState.value.activeParameters
        val updated = transform(current).clamped()
        viewModelScope.launch {
            repository.updateActiveParameters(updated, markCustomIfPreset = markCustom)
        }
    }

    fun setEqBand(bandIndex: Int, gainDb: Float) {
        if (bandIndex !in 0 until DspSpec.NUM_EQ_BANDS) return
        updateParameters { params ->
            val mutable = params.eqBandsDb.toMutableList()
            while (mutable.size < DspSpec.NUM_EQ_BANDS) mutable.add(0f)
            mutable[bandIndex] = gainDb
            params.copy(eqBandsDb = mutable)
        }
    }

    fun resetEqFlat() {
        viewModelScope.launch {
            repository.selectProfile(BuiltInProfiles.FLAT)
        }
    }

    fun saveCustomProfile(name: String) {
        val params = persistedState.value.activeParameters
        viewModelScope.launch {
            repository.saveCustomProfile(name, params)
        }
    }

    fun deleteCustomProfile(profileId: String) {
        viewModelScope.launch {
            repository.deleteCustomProfile(profileId)
        }
    }

    fun refreshDeviceInspection() {
        _deviceReport.value = DeviceAudioInfo.inspect(appContext)
        dspService?.routeMonitor?.refresh() ?: fallbackRouteMonitor.refresh()
        dspService?.sessionMonitor?.refreshPlaybacks() ?: fallbackSessionMonitor.refreshPlaybacks()
        dspService?.dspController?.refreshHealth()
    }

    fun runJniSelfTest() {
        _jniSelfTestResult.value = try {
            NativeDspEngine(48000f, 2).use { it.runJniSanityCheck() }
        } catch (t: Throwable) {
            "JNI Test FAILED: ${t.javaClass.simpleName}: ${t.message}"
        }
    }

    fun buildDiagnosticsReport(): String {
        val d = _deviceReport.value
        val s = _dspStatus.value
        val p = persistedState.value
        return buildString {
            appendLine("# SonicDrive DSP — Diagnostics Report")
            appendLine("Device: ${d.manufacturer} ${d.model} (${d.device})")
            appendLine("Android: ${d.androidVersion} (API ${d.sdkInt}) | OS: ${d.osFlavorProp} | Build: ${d.buildDisplay}")
            appendLine("Native SR: ${d.nativeOutputSampleRate} Hz | Frames/Buf: ${d.nativeFramesPerBuffer}")
            appendLine("DSP Requested=${p.dspEnabled} | Mode=${s.activeBackendMode.displayName}")
            appendLine("Effect Attached=${s.effectAttached} | Enabled=${s.effectEnabled} | HasControl=${s.hasControl}")
            appendLine("Target=${s.targetPackageLabel} | HAL=${s.halReadbackSummary}")
            s.lastError?.let { appendLine("Error: $it") }
            appendLine("Primary Route: ${_primaryRouteSummary.value}")
            appendLine("Routes (${_routes.value.size}):")
            _routes.value.forEach {
                appendLine("- ${it.typeName}: ${it.productName} | SR=${it.sampleRates} | Ch=${it.channelCounts}")
            }
            appendLine("Discovered App Sessions (${_discoveredSessions.value.size}):")
            _discoveredSessions.value.forEach {
                appendLine("- ${it.packageName} session=${it.sessionId} open=${it.isOpen}")
            }
            appendLine("JNI C++ Self-Test: ${_jniSelfTestResult.value}")
        }
    }

    override fun onCleared() {
        serviceCollectJobs.forEach { it.cancel() }
        fallbackRouteMonitor.stop()
        fallbackSessionMonitor.stop()
        runCatching { appContext.unbindService(dspServiceConnection) }
        super.onCleared()
    }
}
