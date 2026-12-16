# PRODUCT REQUIREMENTS DOCUMENT (PRD)

**Product:** DSP Sound for Car  
**Document Version:** 1.0  
**Last Updated:** 2026-12-15  
**Source of Truth:** [PROJECT_MASTER_SPECIFICATION.md](PROJECT_MASTER_SPECIFICATION.md)

---

## 1. Core Functional Requirements

| ID | Requirement | Priority | Status | Notes |
|---|---|---|---|---|
| FR-01 | Operate as an audio-processing layer for third-party music apps (NOT a music player) | P0 | Pending Architecture Validation | No local file library / media player UI |
| FR-02 | Deliver processed-only audio output without simultaneous original + processed duplication | P0 | Blocked / Investigation (Phase 1) | Requires Android audio feasibility experiments on target device |
| FR-03 | Detect active audio output route (Speaker, Wired, Bluetooth A2DP, USB Audio) | P0 | Pending | Phase 1 / Phase 3 |
| FR-04 | Native C++ DSP engine with Input Gain, 10-band Graphic EQ, Bass/Mid/Treble, Output Gain, Clipping Protection, Limiter | P0 | Pending (Phase 2) | Real-time safe, lock-free/preallocated buffers |
| FR-05 | Parameter smoothing on EQ and gain updates to prevent audible clicks/pops | P0 | Pending (Phase 2) | Per-sample or block-interpolated smoothing |
| FR-06 | Sound Profiles: Flat, Normal, Bass Boost, Vocal, Rock, Pop, Classical, Custom (save/load) | P1 | Pending (Phase 4) | Versioned local persistence (DataStore/Room) |
| FR-07 | Honest multi-stage diagnostics (Capture / Effect Attach / DSP Processing / Output Routing) | P0 | Pending (Phase 1/3/4) | Never show false "DSP Active" indicator |
| FR-08 | Third-party app compatibility verification (Spotify, YouTube Music, Amazon Music, VLC) | P0 | Pending Device (Phase 1/5) | Must respect DRM & capture policies |
| FR-09 | Bluetooth A2DP stability (connect, disconnect, reconnect, track switch, phone call interruption) | P0 | Pending Device (Phase 5) | Test on actual car head unit |
| FR-10 | USB audio output investigation and validation | P1 | Pending Device (Phase 1/5) | Hardware/vehicle dependent |
| FR-11 | Advanced DSP: Parametric EQ, HPF/LPF, Crossovers, Compressor/MBC, Time Alignment, Channel Config, Sub Tuning, Auto Calibration | P2 | Pending (Phase 6) | UI controls hidden/disabled until DSP implemented & tested |
| FR-12 | Automotive dark UI (Jetpack Compose, Material 3, large touch targets) | P1 | Pending (Phase 4) | Only built after audio architecture validated |

---

## 2. Non-Functional Requirements

| ID | Requirement | Target / Constraint | Status |
|---|---|---|---|
| NFR-01 | No root access | Strictly standard Android permissions | Mandatory |
| NFR-02 | No undocumented hacks / no volume muting workarounds | Clean, supported APIs only | Mandatory |
| NFR-03 | Real-time audio safety | Zero allocations, zero file/network/UI I/O in DSP callback | Mandatory |
| NFR-04 | Low processing latency | Measured DSP block time << audio buffer duration | Pending Benchmark |
| NFR-05 | Continuous stability | Stable across screen lock, track switch, route switch | Pending Validation |
| NFR-06 | Privacy | 100% local processing; no audio upload or storage recording by default | Mandatory |

---

## 3. Explicit Non-Goals (Guardrails)

- NOT a standalone music player or media browser.
- NOT a root-only Magisk/ViPER4Android clone.
- NOT a fake UI equalizer whose sliders don't alter actual audio.
- NOT acceptable to ship `AudioPlaybackCapture` + `AudioTrack` if original audio plays simultaneously with processed audio.
