# DEVICE COMPATIBILITY MATRIX

**Project:** DSP Sound for Car  
**Last Updated:** 2026-12-15

> Policy: Only physically inspected and tested devices may be marked as Verified / Supported. Do not populate device specs from online assumptions.

---

## 1. Initial Target Device: iQOO Z7 Pro 5G

| Property | Value | Verification Source |
|---|---|---|
| Device Model | `vivo I2301` (iQOO Z7 Pro 5G, SoC `mt6886`) | ADB `getprop` & `DeviceAudioInfo` |
| Android Version | `15` | `ro.build.version.release` |
| API Level | `35` | `ro.build.version.sdk` |
| Funtouch OS Version | `Funtouch OS 15` (`ro.vivo.os.version = 6.0`) | `ro.vivo.os.build.display.id` |
| Firmware Build | `PD2285CF_EX_A_15.2.21.3.W30` | `ro.build.display.id` |
| Security Patch | `2026-09-01` | `ro.build.version.security_patch` |
| Native Sample Rate / Buffer Frames | `48000 Hz` / `256 frames` (`LowLatency=true`, `ProAudio=false`, `USBHost=true`) | `AudioManager.PROPERTY_OUTPUT_*` |
| Available `AudioEffect` Descriptors | `26` queried effects (incl. AOSP `Dynamics Processing`, NXP `Equalizer`/`BassBoost`, Vivo `VAFX_*`, `Awinic SKTune`) | `AudioEffect.queryEffects()` & `AudioFlinger` |
| Session `0` `DynamicsProcessing` | Attaches (`Attached=true, Enabled=true, HasControl=true`) on `AudioOut_D` (`PRIMARY`) when idle; **pending audible & `DEEP_BUFFER`/BT verification during Spotify/YT Music playback** | Phase 1 EXP-01 (2026-12-15) |
| Bluetooth Codecs & A2DP Routing | **Verified (`bt_a2dp`, `AUDIO_FORMAT_SBC`, AVRCP absolute volume)** — live music + connect/disconnect (`ACTION_AUDIO_BECOMING_NOISY`) passed on BT earphones; *car head-unit & call-interruption test pending* | Phase 5 (`dumpsys audio` + user test, 2026-12-15) |
| USB Audio Host / DAC Output | `android.hardware.usb.host` supported; *pending physical USB DAC test* | Phase 1 EXP-06 / Phase 5 |

---

## 2. Third-Party Music App Compatibility (on iQOO Z7 Pro 5G)

| Application | Playback Normal | Broadcasts Audio Session ID | Session `0` `DynamicsProcessing` Audible & In-Place | Per-Session `AudioEffect` Attach Works | `AudioPlaybackCapture` Valid PCM | Original Audio Isolated | Overall Status |
|---|---|---|---|---|---|---|---|
| Spotify (`com.spotify.music`) | **PASS** | **YES** (`session=23865`) | **PASS** (verified audibly + `AudioOut_15 DEEP_BUFFER`) | **PASS** (`Effect ID 18139`, `hasControl=true`) | Pending EXP-04 | **YES** (via Session `0` / Session attach) | **Supported (via `DynamicsProcessing`)** |
| YouTube Music (`com.google.android.apps.youtube.music`) | **PASS** | **YES** (`session=23905`) | **PASS** (verified audibly + `AudioOut_15 DEEP_BUFFER`) | Not tested individually (Session `0` worked directly) | Pending EXP-04 | **YES** (via Session `0`) | **Supported (via `DynamicsProcessing`)** |
| Amazon Music | Not installed on device | — | — | — | — | — | Not tested |
| VLC | Not installed on device | — | — | — | — | — | Not tested |

---

## 3. Compatibility Classification Definitions

- **Supported:** Verified on hardware; meets processed-only audio requirement and stability targets.
- **Partially supported:** Works only for subset of apps (e.g., session-broadcasting apps) or subset of routes.
- **Device-specific:** Depends on OEM HAL / firmware behavior (not guaranteed across Android OEMs).
- **Unsupported:** Blocked by OS, DRM, or causes unresolvable duplicate audio.
- **Requires OEM/system privileges:** Needs `CAPTURE_AUDIO_OUTPUT`, `MODIFY_AUDIO_ROUTING`, or system signature.
- **Requires additional hardware:** Requires external USB DAC/loopback or dedicated DSP interface.
