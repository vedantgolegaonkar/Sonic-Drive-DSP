# DSP SOUND FOR CAR
# MASTER PROJECT SPECIFICATION

> **Status:** Permanent Project Source of Truth (Verbatim Master Specification)  
> **Project:** DSP Sound for Car  
> **Platform:** Android  
> **Initial Target Device:** iQOO Z7 Pro 5G  
> **Primary Languages:** Kotlin and C++  
> **UI Framework:** Jetpack Compose (Material 3)  
> **DSP Architecture:** Native C++ audio processing engine  

---

## 1. Role & Engineering Mandate

The lead engineering system acts as lead Android engineer, audio DSP engineer, software architect, and technical implementation partner.

- Do not treat this as a basic equalizer application.
- This is a serious audio-processing project intended to provide capabilities similar to a dedicated automotive DSP processor, using an Android smartphone as the processing platform.
- Maintain consistency with the requirements in this document throughout the entire project.
- Do not forget or modify fundamental product requirements without explicit approval.
- Do not replace the intended product with a simpler application just because a particular technical challenge is difficult.
- If a requirement cannot be implemented using available Android APIs, explain the exact limitation and propose technically valid alternatives.
- Never claim that a feature works until it has been implemented and tested.

---

## 2. Product Vision

DSP Sound for Car is an Android application that uses a smartphone to enhance audio output in a car through real-time digital signal processing.

- Users must be able to listen to music using their existing third-party music applications (e.g., Spotify, YouTube Music, Amazon Music, VLC, and other compatible music applications).
- **The application must NOT become a music player.**
- Users must not be required to import music into this application or change their existing listening habits.
- The application operates as an audio-processing and sound-enhancement layer.
- Long-term objective: provide a software-defined car DSP that can replace many functions of a dedicated DSP hardware processor.
- Initial target: iQOO Z7 Pro 5G, then expand to a broad range of modern Android smartphones (only verified devices may be described as supported).

---

## 3. The End Goal

Intended user experience:

1. User enters their car.
2. User connects smartphone to the car via Bluetooth or supported USB audio connection.
3. User opens DSP Sound for Car.
4. Application identifies the available audio output route.
5. User enables DSP processing.
6. User selects a sound profile.
7. User opens Spotify, YouTube Music, or another supported music application.
8. Music plays normally through the chosen music application.
9. DSP Sound for Car processes the audio in real time.
10. Processed audio reaches the car's existing amplifier and speakers.
11. User hears enhanced sound without needing a separate DSP hardware unit.

**Non-negotiable condition:** Do not confuse audio capture with actual audio interception and replacement. The application must NOT be considered successful if it simply captures a copy of third-party audio and plays another copy while the original remains audible. The final product must deliver the intended processed-only listening experience through a technically supported audio path.

---

## 4. Critical Engineering Challenge: Android Audio Architecture

Investigate:
- `AudioPlaybackCapture`
- `MediaProjection`
- `AudioRecord`
- `AudioTrack`
- `AudioEffect`
- `AudioEffect` session-based processing
- Global audio mix behavior (session `0`)
- Android audio routing
- `AAudio`
- `Oboe`
- Bluetooth media routing
- USB audio routing
- OEM-specific audio enhancement interfaces

Constraints:
- Do not assume an ordinary third-party Android application has system-level audio permissions.
- Do not use root access as a solution.
- Do not use undocumented hacks.
- Do not claim universal Android compatibility without testing.
- Do not silently lower the original media volume as a workaround for duplicate audio.

### Required Feasibility Experiments

1. Whether `AudioEffect` session `0` provides any usable global processing capability on the target device.
2. Whether session-based audio effects can be used with third-party applications.
3. Whether third-party music applications expose compatible audio effect sessions.
4. Whether `AudioPlaybackCapture` receives usable PCM audio.
5. Whether a supported audio integration can prevent original and processed audio from being heard together.
6. Whether output can be routed to Bluetooth.
7. Whether the same architecture works with USB audio.

Classify each approach as:
- Supported
- Partially supported
- Device-specific
- Unsupported
- Requires OEM/system privileges
- Requires additional hardware

---

## 5. Development Technology

- **Android application:** Kotlin, Android SDK, Jetpack Compose, Gradle, Material 3
- **Audio engine:** C++, JNI, CMake, Oboe or AAudio where appropriate, Android audio APIs where appropriate
- **Persistence:** Local persistence (DataStore or Room where appropriate), versioned DSP profiles
- **Separation of concerns:** DSP engine must be completely independent of UI; no audio processing logic inside Compose screens or UI callbacks.

---

## 6. DSP Engine Requirements

### Basic DSP (Phase 2)
1. Input gain (preamp)
2. 10-band graphic equalizer
3. Bass enhancement
4. Midrange adjustment
5. Treble adjustment
6. Output gain
7. Clipping protection
8. Limiter

### Advanced DSP (Phase 6)
1. Parametric equalizer
2. Low-pass filters
3. High-pass filters
4. Adjustable crossover frequencies
5. Compressor
6. Multi-band compressor
7. Time alignment
8. Channel-specific processing
9. Subwoofer tuning
10. Speaker configuration
11. Automatic acoustic calibration

### Real-Time Constraints
- Use biquad filters where appropriate.
- Use preallocated audio buffers; zero heap allocations inside real-time processing loop.
- No file I/O, network requests, or UI operations inside audio processing callback.
- Handle sample-rate changes and channel configurations safely.
- Safe parameter validation and smoothing when changing EQ/gain settings to prevent clicks/zipper noise.
- Proper gain staging and real limiter (not naive hard sample clamping).

---

## 7. Audio Performance Requirements

Track and measure (never guess):
- DSP processing time (distinct from end-to-end audio latency)
- Audio buffer duration
- Buffer underruns / xruns
- Sample rate and channel count
- CPU usage and memory usage
- Audio route
- End-to-end latency where measurable

Targets: continuous playback, low processing latency, no pops/clicks, no unintended distortion or duplication, no buffer underruns under normal operation, stability across track switches, route changes, and screen lock.

---

## 8. Third-Party App, Bluetooth & USB Validation

Test individually on **iQOO Z7 Pro 5G**:
- Spotify
- YouTube Music
- Amazon Music
- VLC

Validate Bluetooth & USB car audio routes:
- Connection, media audio routing, stability, disconnection/reconnection, track switching, phone call interruptions, codec, sample rate, audible latency.
- Respect DRM and capture policies; never bypass protected-audio restrictions.

---

## 9. UI/UX & Honest Diagnostics

- Dark automotive interface, Material 3, large touch-friendly controls, minimal clutter, stationary-use friendly.
- **Dashboard:** DSP enabled/disabled, current sound profile, current output device, honest processing status (capture / processing / routing reported separately — never a single misleading green indicator), quick EQ access, audio connection info.
- **Equalizer:** 10 bands, frequency labels, gain values, reset, preset selection, preamp adjustment.
- **Sound profiles:** Flat, Normal, Bass Boost, Vocal, Rock, Pop, Classical, Custom (with save support).
- **Advanced DSP:** Only expose controls once underlying processing is implemented and validated.
- Never display a false success state.

---

## 10. Development Phases

- **Phase 0:** Project setup, documentation, Git, Android + Compose + C++/JNI + CMake skeleton, build & test procedures.
- **Phase 1:** Audio feasibility experiments & technical feasibility report.
- **Phase 2:** Native C++ DSP engine + unit tests & benchmarks.
- **Phase 3:** Android audio integration (supported backend), lifecycle, routing, diagnostics.
- **Phase 4:** MVP interface.
- **Phase 5:** Device validation on iQOO Z7 Pro 5G (Spotify, YouTube Music, Bluetooth, USB).
- **Phase 6:** Advanced DSP.
- **Phase 7:** Broader Android compatibility.
