# DEVELOPMENT ROADMAP

**Project:** DSP Sound for Car  
**Last Updated:** 2026-12-15

Status Legend: `[COMPLETED]` | `[IN PROGRESS]` | `[PENDING]` | `[PENDING VALIDATION]` | `[BLOCKED]` | `[APPROVED]`

---

## Phase 0 — Project Setup
- `[COMPLETED]` Inspect host development environment (Android SDK, NDK 27, CMake 3.22.1, Gradle 9.5.1, Java 25, ADB).
- `[COMPLETED]` Create permanent project documentation suite (`docs/*.md`).
- `[COMPLETED]` Initialize Git repository & `.gitignore`.
- `[COMPLETED]` Create Android application skeleton (Kotlin + Jetpack Compose + Material 3).
- `[COMPLETED]` Configure native C++ (`dsp-core`), CMake, and JNI bridge (`libcardsp_native.so` for `arm64-v8a`, `armeabi-v7a`, `x86_64`).
- `[COMPLETED]` Build isolated host-runnable C++ DSP test module and verify compilation + tests (35/35 assertions passed).
- `[COMPLETED]` Verify Android debug APK (`:app:assembleDebug`) and JVM unit tests (`:app:testDebugUnitTest`) build cleanly with Gradle.

## Phase 1 — Audio Feasibility (HIGHEST PRIORITY GATE)
- `[COMPLETED]` Implement Phase 1 Audio Feasibility Probe inside app (`FeasibilityLabScreen`, `FeasibilityViewModel`, `FeasibilityService`):
  - Device & OS telemetry inspector (`DeviceAudioInfo`).
  - `AudioEffect` query (`AudioEffect.queryEffects()`) & Session `0` attachment probe (`AudioEffectProbe`).
  - Session-based `AudioEffect` listener (`OPEN_AUDIO_EFFECT_CONTROL_SESSION`) + active playback session detection (`AudioSessionMonitor`).
  - `MediaProjection` + `AudioPlaybackCapture` PCM capture probe (`PlaybackCaptureProbe`, diagnostic only).
  - Output route monitor (`AudioRouteMonitor` via `AudioDeviceCallback`: Speaker, Wired, Bluetooth A2DP, USB Audio).
- `[IN PROGRESS]` Run Phase 1 feasibility experiments on **iQOO Z7 Pro 5G**:
  - `[COMPLETED]` Speaker validation: Session `0` `DynamicsProcessing` verified audibly on both **Spotify** and **YouTube Music** (zero duplication).
  - `[COMPLETED]` Session broadcast validation: Spotify (`23865`) and YT Music (`23905`) broadcast `OPEN_AUDIO_EFFECT_CONTROL_SESSION`.
  - `[PENDING]` Bluetooth A2DP routing check (verify Session `0` works on BT car/speaker without offload bypass).
  - `[PENDING]` Optional EXP-04 `AudioPlaybackCapture` PCM/DRM check & USB audio check (when USB DAC/BT sink available).
- `[COMPLETED]` Produce Technical Feasibility Report classifying approaches (`TECHNICAL_ARCHITECTURE.md`).
- `[APPROVED]` **GATE:** User approved `DynamicsProcessing` (Session `0` + per-session fallback) + `dsp-core` hybrid architecture for Phase 3/4.

## Phase 2 — Native DSP Engine (`dsp-core`)
- `[COMPLETED]` Implement biquad filter bank (`BiquadFilter`: peaking, low-shelf, high-shelf, LPF/HPF primitives, double-precision DF2T state, denormal guard).
- `[COMPLETED]` Implement parameter smoother (`LinearGainSmoother` + sub-block biquad gain smoothing).
- `[COMPLETED]` Implement Input Gain (preamp), 10-band Graphic EQ, Bass/Mid/Treble tone stage, Output Gain (`DspEngine`).
- `[COMPLETED]` Implement lookahead/envelope Peak Limiter & clipping protection (`PeakLimiter` with -0.3 dBFS ceiling, stereo-linked gain reduction).
- `[COMPLETED]` Implement automated C++ DSP test suite (`dsp_engine_tests.cpp`: impulse, sine, 10-band response, 20Hz–20kHz sweep, white noise, clipping/limiter, stereo isolation, NaN sanitization, smoothing).
- `[COMPLETED]` Benchmark DSP block processing time & CPU overhead on host (`81.25 us` per 512-frame block @ 48 kHz, `0.762%` CPU).
- `[COMPLETED]` Verify on-device ARM64 JNI execution on **iQOO Z7 Pro 5G** (`114.8 us` per 2048-frame block @ 48 kHz).

## Phase 3 — Android Audio Integration
- `[COMPLETED]` Implement `DynamicsDspController` (Session `0` Global Mix + Per-App Session fallback: Input Gain, L/R Balance, 3-band Pre-EQ tone stage, 3-band MBC, 10-band Post-EQ, Output Gain + Limiter).
- `[COMPLETED]` Implement `CarDspService` Foreground Service (`mediaPlayback`) with persistent notification & `ACTION_AUDIO_BECOMING_NOISY` handling.
- `[COMPLETED]` Implement `AudioRouteMonitor` & `AudioSessionMonitor` live route/session tracking.
- `[COMPLETED]` Implement honest multi-stage telemetry diagnostics (`DspEngineStatus` + HAL readback verification).
- `[COMPLETED]` Install & validate Phase 3/4 APK on **iQOO Z7 Pro 5G** (`CarDspService` foreground `mediaPlayback`, Session `0` `DynamicsProcessing` HAL attach + `Bass Boost` readback verified, all 4 tabs & Diagnostics JNI self-test passed with zero `AndroidRuntime` errors).

## Phase 4 — MVP Automotive Interface (Compose Material 3)
- `[COMPLETED]` Dark automotive dashboard (`DashboardScreen`: master toggle, honest pipeline status, active profile, output route, quick tone/balance, quick EQ link).
- `[COMPLETED]` 10-band Equalizer & Dynamics screen (`EqualizerScreen`: live curve canvas, 10 bands `31Hz–16kHz`, Reset Flat, Limiter & 3-band MBC controls).
- `[COMPLETED]` Versioned sound profiles (`ProfilesScreen` + `DspPreferencesRepository`: Flat, Normal, Bass Boost, Vocal, Rock, Pop, Classical, Custom + DataStore persistence).
- `[COMPLETED]` Diagnostics & Feasibility Lab tab (`DiagnosticsLabScreen`) + clear actionable error banners.

## Phase 5 — iQOO Z7 Pro 5G & Car Validation
- `[COMPLETED - EARPHONES]` End-to-end Phase 3/4 app validation with live music on Bluetooth A2DP earphones (`AUDIO_FORMAT_SBC`, connect + playback + disconnect survived cleanly).
- `[PENDING]` Amazon Music & VLC validation (if installed).
- `[PENDING]` Actual **car head-unit** Bluetooth validation (reconnect, phone call interruptions, track skip, audible latency, AAC/SBC).
- `[PENDING]` USB audio validation (where supported).
- `[PENDING]` Long-duration soak test (CPU, memory, battery, thermal, xruns).

## Phase 6 — Advanced DSP
- `[PENDING]` Parametric EQ (adjustable frequency, Q, gain).
- `[PENDING]` Adjustable LPF / HPF crossovers.
- `[PENDING]` Compressor & Multi-band Compressor.
- `[PENDING]` Per-channel Time Alignment (delay lines).
- `[PENDING]` Subwoofer tuning & speaker configuration.
- `[PENDING]` Automatic acoustic calibration.

## Phase 7 — Broader Android Compatibility
- `[PENDING]` Multi-OEM & multi-API compatibility matrix and device-specific handling.
