# API AND PERMISSION MATRIX

**Project:** DSP Sound for Car  
**Last Updated:** 2026-12-15

---

## 1. Android Permissions Matrix

| Permission / Consent | Protection Level | Purpose | Required When | User-Facing Rationale Required |
|---|---|---|---|---|
| `MODIFY_AUDIO_SETTINGS` | Normal | Query/modify audio settings, attach `AudioEffect` | Always | No (auto-granted) |
| `RECORD_AUDIO` | Dangerous (Runtime) | Required by Android framework alongside `AudioPlaybackCapture` / `AudioRecord` | Only if using `AudioRecord` / `AudioPlaybackCapture` probe or calibration mic | Yes — must clearly explain local-only processing |
| `MediaProjection` (`createScreenCaptureIntent`) | User Consent Dialog per session | Required by Android 10+ for `AudioPlaybackCaptureConfiguration` | Only for `AudioPlaybackCapture` diagnostic probe | Yes — explain why Android asks for screen/audio capture consent |
| `FOREGROUND_SERVICE` | Normal | Keep audio engine service alive when screen locks or switching to Spotify/YT Music | Whenever DSP engine service runs | No |
| `FOREGROUND_SERVICE_MEDIA_PROJECTION` | Normal (API 34+) | Required for Foreground Service holding active `MediaProjection` | API 34+ when `MediaProjection` is active | No |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Normal (API 34+) | Required for Foreground Service running audio output (`AudioTrack` / `Oboe`) | API 34+ when audio output engine runs | No |
| `BLUETOOTH_CONNECT` | Dangerous (API 31+) | Read connected Bluetooth device name / profile metadata | API 31+ for BT diagnostics | Yes — explain Bluetooth head-unit detection |
| `POST_NOTIFICATIONS` | Dangerous (API 33+) | Display persistent foreground service status notification | API 33+ | Yes — explain background DSP status & quick stop |
| `CAPTURE_AUDIO_OUTPUT` | Signature / Privileged | Exclusive system-wide internal audio capture | **NOT AVAILABLE** to third-party apps (not requested) | N/A |
| `MODIFY_AUDIO_ROUTING` | Signature / Privileged | System-wide audio routing control | **NOT AVAILABLE** to third-party apps (not requested) | N/A |

---

## 2. Android Audio APIs Under Phase 1 Evaluation

| API | Min API | Role in Project | Duplication Risk | Runs Custom C++ DSP? | Status |
|---|---|---|---|---|---|
| `AudioEffect` (`Equalizer` / `DynamicsProcessing`) on Session `0` | API 9 / 28 | Global mix effect test | None if supported | No (Android HAL effect) | Pending iQOO Z7 Pro test |
| `AudioEffect` on App Session (`OPEN_AUDIO_EFFECT_CONTROL_SESSION`) | API 9 / 28 | Per-app session effect | None if supported | No (Android HAL effect) | Pending iQOO Z7 Pro test |
| `AudioPlaybackCapture` + `AudioRecord` | API 29 | Captures permitted app PCM | **HIGH** — copies without muting original app | Yes (C++ `dsp-core`) | Diagnostic probe only |
| `AudioTrack` / `Oboe` (`AAudio`) | API 26 / 29 | Low-latency PCM output | N/A (output stage) | Feeds from C++ `dsp-core` | Phase 1 / Phase 2 |
| `AudioManager.registerAudioDeviceCallback` | API 23 | Detect BT A2DP, USB DAC, Wired, Speaker | None | N/A (routing telemetry) | Phase 1 |
