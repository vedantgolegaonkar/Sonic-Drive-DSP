# KNOWN LIMITATIONS

**Project:** DSP Sound for Car  
**Last Updated:** 2026-12-15

> Every discovered technical or platform limitation is documented here explicitly rather than hidden or silently worked around.

---

## KL-001: `AudioPlaybackCapture` Does Not Mute or Intercept Original Playback
- **Category:** Android Platform Architecture (API 29+)
- **Severity:** Critical
- **Details:** `AudioRecord` configured with `AudioPlaybackCaptureConfiguration` receives a mixed copy of permitted playback audio from other apps. It does **not** pause, mute, duck, or redirect the source app's original audio stream. Playing the DSP-processed PCM through `AudioTrack` / `Oboe` while the source app continues playing produces **simultaneous original + delayed processed audio** (comb filtering / echo / duplication).
- **Compliance Note:** Per project rules, lowering the media stream volume as a workaround is prohibited, and duplicate audio is unacceptable in the final product.
- **Next Investigation:** Phase 1 experiments will test whether `AudioEffect` (`DynamicsProcessing` / `Equalizer`) via Session `0` or per-app session IDs provides processed-only audio on iQOO Z7 Pro 5G, and whether any OEM or supported routing mechanism exists.

## KL-002: Target Device (iQOO Z7 Pro 5G) Not Yet Connected
- **Category:** Test Environment
- **Severity:** Blocker for Phase 1 Hardware Validation
- **Details:** As of 2026-12-15, `adb devices -l` reports zero attached devices. Device OS version, Funtouch OS build, `AudioEffect` descriptors, third-party app session broadcasts (Spotify, YouTube Music, Amazon Music, VLC), Bluetooth codecs, and USB audio behavior on the physical iQOO Z7 Pro 5G cannot be verified until the device is connected over ADB.
- **Next Action:** Connect iQOO Z7 Pro 5G with USB Debugging enabled to execute Phase 1 feasibility tests.

## KL-003: Standard Android Bluetooth A2DP Provides Stereo (2-Channel) Transport Only
- **Category:** Bluetooth / Automotive Hardware
- **Severity:** Architectural Constraint (Phase 6 Impact)
- **Details:** Standard Bluetooth A2DP transmits stereo (L/R) PCM/encoded audio to the car head unit. Independent per-speaker active crossovers and time alignment for 4+ discrete car speakers (Front L/R, Rear L/R, Sub) cannot address individual physical speakers over a 2-channel A2DP link unless the vehicle/DAC exposes multi-channel USB audio or the smartphone only applies 2-channel L/R time alignment / stereo processing.
- **Next Action:** Keep Phase 2 focused on stereo DSP; investigate multi-channel USB audio capability in Phase 1/6.

## KL-004: Third-Party Apps May Opt Out of `AudioPlaybackCapture` or Use Protected Audio
- **Category:** Android DRM / Capture Policy
- **Severity:** High
- **Details:** Apps may set `android:allowAudioPlaybackCapture="false"` or play DRM-protected streams (`USAGE_MEDIA` with protected content), causing `AudioPlaybackCapture` to receive silence or fail. Must be tested individually on Spotify, YouTube Music, Amazon Music, and VLC.
