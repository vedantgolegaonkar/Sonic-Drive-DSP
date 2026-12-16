# TECHNICAL ARCHITECTURE

**Project:** DSP Sound for Car  
**Document Version:** 1.1  
**Last Updated:** 2026-12-15  
**Architecture Status:** Phase 1 Speaker Validation Complete — Recommended Hybrid Production Architecture Ready for Bluetooth A2DP Check & Phase 3 Implementation

---

## 1. Phase 1 Feasibility Classification (iQOO Z7 Pro 5G — `vivo I2301`, Android 15 / Funtouch OS 15)

| Approach | Classification | Empirical Evidence on Target Device | Duplication Risk | Custom C++ DSP Execution |
|---|---|---|---|---|
| `AudioEffect` Session `0` (`DynamicsProcessing`) | **Supported (Speaker Verified; BT Pending)** | Attaches (`hasControl=true`, `enabled=true`), migrates onto `AudioOut_15 DEEP_BUFFER`, and audibly processes **both Spotify and YouTube Music** in-place alongside Vivo `VAFX` effects. | **None** (in-place HAL effect) | No — runs in AOSP `libdynproc.so` (supports Pre/Post EQ, Input Gain, MBC, Limiter, Per-Channel Gain) |
| Session-Based `AudioEffect` (`OPEN_AUDIO_EFFECT_CONTROL_SESSION`) | **Supported (for broadcasting apps)** | Both Spotify (`23865`) and YouTube Music (`23905`) broadcast session open/close; `DynamicsProcessing` attached directly to Spotify `session=23865` (`Effect ID 18139`). | **None** (in-place HAL effect) | No — runs in AOSP `libdynproc.so` |
| `MediaProjection` + `AudioPlaybackCapture` + `AudioTrack` | **Unsupported as Final Output Path** | Copies `USAGE_MEDIA` PCM without muting original app; causes simultaneous original + delayed processed playback. Retained strictly for diagnostics/metering. | **CRITICAL (Duplicate Audio)** | Yes (`dsp-core` C++17) |
| Native C++ `dsp-core` (`libcardsp_native.so`) | **Supported (Compute / Diagnostic / Calibration Engine)** | Verified on ARM64 JNI (`114.8 us` per 2048f) and host (`81.66 us` per 512f, `0.766%` CPU). Ready for signal analysis, calibration, and any future exclusive audio sink. | N/A | Yes (`dsp-core` C++17) |
| Time Alignment / Discrete 4+ Channel Crossovers over BT A2DP | **Unsupported without Additional Hardware / Exclusive Sink** | `DynamicsProcessing` has no per-channel delay line; standard Bluetooth A2DP is 2-channel stereo only. | N/A | Requires exclusive PCM sink or external DSP hardware |

---

## 2. Recommended Production Architecture (Phase 3 & Phase 4)

To satisfy the non-negotiable **processed-only audio requirement** (zero duplicate audio, zero root, works with Spotify and YouTube Music without turning into a music player):

```
+-------------------------------------------------------------------+
|  :app (Kotlin / Jetpack Compose Material 3)                       |
|  - Automotive Dashboard, 10-Band EQ, Profiles, Tone, MBC/Limiter  |
|  - Honest Multi-Stage Diagnostics (Session 0 / App Session /      |
|    Output Route / Active Playback / Duplication Guard)            |
+---------------------------------+---------------------------------+
                                  | Service Binding / StateFlow
                                  v
+-------------------------------------------------------------------+
|  CarDspForegroundService (Audio Lifecycle & Route Manager)        |
|  - AudioRouteMonitor (Bluetooth A2DP, USB Audio, Wired, Speaker)  |
|  - AudioSessionMonitor (tracks Spotify/YT Music/VLC sessions)     |
|  - Backend Strategy:                                              |
|      Primary: DynamicsProcessing on Session 0 (Global Mix)        |
|      Fallback/Targeted: Per-app session DynamicsProcessing        |
|      Maps: Input Gain, 10-Band EQ, Bass/Mid/Treble contour,       |
|            Multi-Band Compressor, Output Gain, Peak Limiter       |
+---------------------------------+---------------------------------+
                                  | Optional Diagnostics / Calibration
                                  v
+-------------------------------------------------------------------+
|  dsp-core (Native C++17 Engine via JNI)                           |
|  - Real-time metering/analysis (when diagnostic probe active)     |
|  - Acoustic test signal generator & calibration solver (Phase 6)  |
|  - Ready for exclusive USB/playback paths if supported later      |
+-------------------------------------------------------------------+
```

### Critical Architectural Boundary (Transparency Commitment)
- **What works with zero duplication via `DynamicsProcessing`:**
  Input Gain (preamp), 10-band Graphic EQ, Bass/Mid/Treble shelf/contour shaping, Multi-Band Compressor, Output Gain, Peak Limiter, and Left/Right channel-specific EQ/gain.
- **What cannot be performed on third-party apps (Spotify / YouTube Music) via `DynamicsProcessing`:**
  Per-channel millisecond **Time Alignment** (delay lines) and custom C++ non-linear synthesis, because Android does not allow unprivileged third-party apps to intercept, mute, and replace another app's PCM stream in user space.
- **Bluetooth A2DP Verification Gate:**
  Before finalizing Phase 3, we must verify on the iQOO Z7 Pro 5G that Session `0` `DynamicsProcessing` continues to attach and audibly process Spotify and YouTube Music when routed over **Bluetooth A2DP** (to ensure A2DP hardware offload does not bypass Session `0`).
