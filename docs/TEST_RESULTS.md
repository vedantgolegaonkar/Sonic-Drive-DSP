# TEST RESULTS LOG

**Project:** DSP Sound for Car  
**Last Updated:** 2026-12-15

> Policy: Only tests actually executed after the latest edit are recorded as passing. Untested features must never be marked verified.

---

## 1. Environment & Toolchain Verification (2026-12-15)

| Check | Result | Observed Output / Notes |
|---|---|---|
| Java Runtime | PASS | OpenJDK 25.0.5 (`/usr/lib/jvm/java-25-openjdk`) |
| Gradle | PASS | Gradle 9.5.1 (cached in `~/.gradle/wrapper/dists`) |
| Android SDK Platforms | PRESENT | `android-34`, `android-35`, `android-36` in `~/Android/platforms` |
| Android Build Tools | PRESENT | `34.0.0`, `35.0.0`, `35.0.1` |
| Android NDK | PRESENT | `26.3.11579264`, `27.0.12077973` (Clang 18) |
| CMake / Ninja | PRESENT | CMake `3.22.1`, Ninja in `~/Android/cmake/3.22.1/bin` |
| ADB Device Connection | NO DEVICE | `adb devices -l` returned empty device list |

---

## 2. Native C++ DSP Engine & Android Build Verification (2026-12-15)

### 2.1 Host C++17 `dsp_engine_tests` (`dsp-core/build/dsp_engine_tests`)
- **Compiler:** Android NDK 27.0.12077973 `clang++` (`-std=c++17 -O2 -fno-exceptions -fno-rtti -nostdlib++`)
- **Result:** **PASS — 35 assertions run, 0 failed**

| Test Case | Result | Observed Output |
|---|---|---|
| `testImpulseStability` | PASS | Finite response, `tail=0.00000068` after 4096 frames |
| `testGainAndBypassAccuracy` | PASS | Exact bypass unity, +6.02 dB gain, +6/-6 dB unity restoration |
| `testTenBandEqFrequencyResponse` | PASS | All 10 bands (`31.25 Hz`–`16 kHz`) verified at +6 dB and -6 dB |
| `testFrequencySweepResponse` | PASS | 20 Hz–20 kHz chirp: `flatRms=0.17742`, `maxAbs=0.60302` |
| `testStereoChannelIsolation` | PASS | `maxL=0.9528`, `maxR=0.00000000` (zero crosstalk) |
| `testLimiterAndClippingProtection` | PASS | +12 dB hot input held to `maxAbs=0.96605` (`ceiling=0.96605`), `gr=-9.20 dB` |
| `testWhiteNoiseAndNonFiniteSanitization` | PASS | White noise + injected `NaN`/`Inf` outputs finite bounded PCM |
| `testParameterSmoothingNoStepPop` | PASS | Sudden +12 dB step `boundary delta=0.00282` |
| `benchmarkProcessing` | PASS | 1000 × 512 frames (10.67s @ 48 kHz stereo): `81.25 ms` total, `81.25 us/block` (budget `10.67 ms`), `0.762%` CPU |

### 2.2 Android Build & JVM Unit Tests (`./gradlew :app:testDebugUnitTest :app:assembleDebug`)
- **Result:** **BUILD SUCCESSFUL in 2m 24s** (0 errors, 0 Kotlin warnings)
- Native NDK CMake targets compiled: `arm64-v8a`, `armeabi-v7a`, `x86_64` (`libcardsp_native.so`)
- JVM Unit Tests (`EqFrequenciesTest` + `DspProfileTest`): **5 tests completed, 0 failed** (including 8 built-in presets, parameter clamping, and JSON round-trip)

---

## 3. Phase 1 Audio Feasibility Experiments (iQOO Z7 Pro 5G — `vivo I2301`, Android 15 / API 35)

| Exp # | Experiment | Target | Status | Observed Result |
|---|---|---|---|---|
| JNI-01 | On-device ARM64 JNI `NativeDspEngine` 1 kHz +6 dB sine self-test | iQOO Z7 Pro 5G | **PASS** | `inRMS=-23.02 dB`, `outRMS=-18.96 dB`, `steadyRms=0.1283`, `blockTime=114.8 us` (2048 frames @ 48 kHz) |
| EXP-01 | `AudioEffect` query & Session `0` attach (`DynamicsProcessing` PostEQ + Limiter) | iQOO Z7 Pro 5G (Spotify & YT Music) | **PASS (Speaker)** | `Attached=true, Enabled=true, HasControl=true`, `postEQ[62Hz=15.0dB, 125Hz=14.0dB]`. `AudioFlinger` migrated Session `0` onto `AudioOut_15 DEEP_BUFFER`. **User audibly confirmed working on both Spotify and YouTube Music with zero duplicate audio.** |
| EXP-02 | Session-based `AudioEffect` attach via `OPEN_AUDIO_EFFECT_CONTROL_SESSION` | Spotify (`session=23865`), YT Music (`session=23905`) | **PASS (Broadcasts verified; Spotify attached)** | Both apps broadcast open/close session IDs. Spotify `session=23865` attached `Effect ID 18139` (`hasControl=true`, `48000 Hz PCM_FLOAT`). |
| EXP-03 | `AudioPlaybackCapture` PCM capture validity & DRM check | Spotify, YT Music | Pending Capture Tap | `AudioFlinger` log shows `PlaybackCaptureProtectSupport=com.google.android.youtube`. |
| EXP-04 | Original vs processed audio duplication behavior | System playback path | **Analysed / Verified for `AudioEffect`** | `AudioEffect` (Session `0` & Session attach) processes in-place with zero duplication. `AudioPlaybackCapture` remains diagnostic-only due to unmuted original stream. |
| EXP-05 | Bluetooth A2DP output routing & stability | BT A2DP Earphones (`XX:XX:XX:XX:0E:E8`, `AUDIO_FORMAT_SBC`) | **PASS (Earphones); Car Head-Unit Pending** | `dumpsys audio` confirmed `bt_a2dp` active (`20:03:37`–`20:06:50`), AVRCP absolute volume, clean `ACTION_AUDIO_BECOMING_NOISY` disconnect. User confirmed live music DSP worked very well; `CarDspService` (`foregroundId=1002`) and `Effect ID 18923` remained healthy across connect/disconnect. |
| EXP-06 | USB audio output routing | USB-C DAC / Car | Pending USB DAC | `android.hardware.usb.host` present; no USB DAC attached yet. |

---

## 4. Phase 3, 4 & 5 On-Device Verification (iQOO Z7 Pro 5G, 2026-12-15)

| Check | Result | Observed Evidence |
|---|---|---|
| APK Install & Launch (`app-debug.apk`) | **PASS** | Streamed install succeeded on `10BDCM03NP000LY`; `MainActivity` launched cleanly |
| `CarDspService` Foreground Service | **PASS** | `dumpsys activity services` confirmed `isForeground=true foregroundId=1002 types=0x00000002` (`MEDIA_PLAYBACK`) with ongoing notification |
| Session `0` `DynamicsProcessing` Attach | **PASS** | `AudioFlinger` showed `Effect ID 18923` (`Dynamics Processing`, `Priority 200`, `Ctrl yes`, `Enabled y`, `48000 Hz PCM_FLOAT`); Dashboard showed `HAL Active (hasControl=true)` and `In-Place HAL (Zero Duplication)` |
| Profile Switching & HAL Readback | **PASS** | Switched `Normal` (`Post62=2.0dB`) → `Bass Boost` (`PreBass=2.0dB \| Post62=8.5dB \| Post1k=-1.0dB \| Lim=-0.5dB \| Out=0.0dB`) |
| UI Navigation (`Dashboard`, `Equalizer`, `Profiles`, `Diagnostics`) | **PASS** | All 4 tabs rendered without errors; `logcat -d -s AndroidRuntime:E` empty |
| Diagnostics Tab JNI C++ Self-Test | **PASS** | `JNI C++ DSP OK \| inRMS=-23.02 dB, outRMS=-18.96 dB, steadyRms=0.1283, blockTime=109.0 us` |
| Live Music on Bluetooth A2DP Earphones | **PASS** | User confirmed live music over BT earphones (`bt_a2dp`, `AUDIO_FORMAT_SBC`) worked very well; service and `Effect ID 18923` survived BT disconnect cleanly |

