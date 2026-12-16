# ENGINEERING DECISIONS LOG (ADR)

**Project:** DSP Sound for Car  
**Last Updated:** 2026-12-15

---

## ADR-001: Separate Pure C++17 `dsp-core` From Android JNI & UI
- **Date:** 2026-12-15
- **Status:** Approved (Phase 0)
- **Context:** The DSP engine must be real-time safe, independent of Jetpack Compose/Android UI, and testable with mathematical signals (impulses, sweeps, noise, clipping signals) without requiring a physical phone for DSP algorithm verification.
- **Decision:** Build `dsp-core` as a standalone C++17 library with zero Android SDK dependencies, zero STL heap allocations in the audio callback, and a standalone host test executable compiled alongside the Android NDK JNI wrapper (`libcardsp_native.so`).
- **Consequences:** Enables deterministic DSP unit tests and benchmarks on both host Linux and Android ARM64.

## ADR-002: Validate Audio Interception Feasibility Before Building Production UI
- **Date:** 2026-12-15
- **Status:** Approved (Phase 0)
- **Context:** `AudioPlaybackCapture` copies audio without muting the original app, and `AudioEffect` session `0` / session-based effects vary widely across Android OEMs and music apps. Building a full automotive UI before proving a valid processed-only audio path risks delivering a broken or non-compliant product.
- **Decision:** Phase 1 builds a focused **Audio Feasibility Lab** inside the app skeleton to empirically test Session 0, Session-based `AudioEffect`, `AudioPlaybackCapture`, and BT/USB routing on the actual **iQOO Z7 Pro 5G** before committing to the Phase 3 production audio backend.
- **Consequences:** Eliminates guesswork and ensures honest architectural reporting.

## ADR-003: Avoid Host `libstdc++` Dependency in `dsp-core`
- **Date:** 2026-12-15
- **Status:** Approved (Phase 0)
- **Context:** Host Linux environment has `gcc` (C) and Android NDK `clang++`, without system `libstdc++-devel` installed. Furthermore, real-time audio DSP callbacks must not use heap-allocating STL containers (`std::vector`, `std::string`).
- **Decision:** Write `dsp-core` using fixed-capacity C++17 structures, standard C math (`<cmath>`/`<math.h>`), and `<cstdint>`/`<cstring>` without requiring dynamic C++ STL allocations. Link host test binaries cleanly with `-lm` (no `libstdc++` runtime needed).
- **Consequences:** Enforces real-time memory discipline at compile/link time and guarantees identical behavior on host and Android NDK.

## ADR-004: Honest Multi-Stage Diagnostics Model
- **Date:** 2026-12-15
- **Status:** Approved (Phase 0)
- **Context:** A single "DSP ON" indicator misleads users when audio capture is blocked by DRM, no session ID is attached, or duplicate playback is occurring.
- **Decision:** Track and expose pipeline stages independently:
  1. Source Capture / Session Attachment State
  2. Native DSP / Effect Engine State
  3. Output Route State (BT / USB / Wired / Speaker)
  4. Duplication Risk / Isolation Status
- **Consequences:** UI and logs always reflect ground truth.

## ADR-005: `DynamicsProcessing.Config.Builder` Must Explicitly Enable `postEqInUse`
- **Date:** 2026-12-15
- **Status:** Verified on Hardware
- **Context:** Initial Session `0` test on iQOO Z7 Pro 5G attached `DynamicsProcessing` with `preEqInUse=true` and `postEqInUse=false`, while writing bands via `setPostEqBandAllChannelsTo()`, resulting in 0 dB flat audio despite `enabled=true`.
- **Decision:** Explicitly enable `postEqInUse=true` (10 bands) with geometric octave upper cutoff frequencies (`44`–`20000 Hz`), read back band gains from the HAL (`getPostEqBandByChannelIndex`), and apply negative input headroom when boosting bass.
- **Consequences:** Verified audibly on iQOO Z7 Pro 5G for both Spotify and YouTube Music.

## ADR-006: Adopt `DynamicsProcessing` (Session `0` + Per-Session Fallback) as Primary Processed-Only Backend
- **Date:** 2026-12-15
- **Status:** Approved by User (2026-12-15) — Pending Bluetooth A2DP Hardware Validation
- **Context:** `AudioPlaybackCapture` duplicates original + processed audio and cannot mute the source app without prohibited workarounds. Conversely, on iQOO Z7 Pro 5G (Android 15), Session `0` `DynamicsProcessing` migrates onto `AudioOut_15 (DEEP_BUFFER)` and audibly processes both Spotify and YouTube Music in-place with zero duplication.
- **Decision:** Use `DynamicsProcessing` (Session `0`, with per-session attachment where appropriate) as the primary real-time third-party app DSP backend for Input Gain, 10-band EQ, Tone shaping, Multi-Band Compressor, Output Gain, and Limiter; retain `dsp-core` C++17 for diagnostics, telemetry, signal generation/calibration, and future exclusive-sink paths. Do not expose Time Alignment in UI unless a true delay-capable exclusive path exists.
- **Consequences:** Delivers genuine processed-only audio for Spotify and YouTube Music without root or hacks, while staying 100% honest about platform limits on custom delay lines.

