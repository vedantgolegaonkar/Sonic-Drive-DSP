# DSP ENGINE DESIGN (`dsp-core`)

**Project:** DSP Sound for Car  
**Document Version:** 1.0  
**Last Updated:** 2026-12-15

---

## 1. Design Principles

1. **Real-Time Safety:** Zero heap allocations, zero mutex blocking, zero file/network/JNI calls inside `processInterleaved()` / `processPlanar()`.
2. **Sample-Rate Independence:** All filter coefficients and smoothing constants recompute cleanly on `configure(sampleRate, channelCount, maxBlockFrames)`.
3. **Click-Free Parameter Updates:** Input gain, EQ band gains, tone controls, and output gain use per-sample exponential/linear smoothing; biquad parameters smooth toward target coefficients or target dB gains cleanly.
4. **Denormal Protection:** Flush-to-zero / tiny DC anti-denormal bias or IEEE flush guard inside biquad feedback state updates so CPU usage never spikes on silence.
5. **Proper Gain Staging & Limiter:**
   - Signal operates in 32-bit float (`[-1.0, +1.0]` nominal, with internal headroom for +12 dB EQ boosts).
   - Final stage uses a lookahead/attack-release envelope Peak Limiter + soft-clip safety ceiling rather than naive sample hard-clamping.

---

## 2. Signal Flow (Phase 2 Basic DSP Engine)

```
Input PCM (float32, N channels)
   |
   v
[1] Input Gain (Preamp: -18 dB .. +18 dB, smoothed)
   |
   v
[2] 10-Band Graphic Equalizer (RBJ Peaking Biquads)
    Bands: 31.25 Hz, 62.5 Hz, 125 Hz, 250 Hz, 500 Hz,
           1 kHz, 2 kHz, 4 kHz, 8 kHz, 16 kHz
    Gain range: -12 dB .. +12 dB (Q ~ 1.414, constant-Q / octave spacing)
   |
   v
[3] Bass / Mid / Treble Quick Tone Stage
    - Bass: Low-Shelf (~100 Hz)
    - Mid:  Broad Peaking (~1000 Hz, Q=0.707)
    - Treble: High-Shelf (~8000 Hz)
   |
   v
[4] Output Gain (-18 dB .. +12 dB, smoothed)
   |
   v
[5] Lookahead / Envelope Peak Limiter + Clipping Guard
    - Configurable ceiling (default -0.3 dBFS / ~0.966 linear)
    - Fast attack (e.g. 0.5–1 ms), smooth release (e.g. 50–100 ms)
    - Tracks peak gain reduction (dB) for honest UI metering
   |
   v
Output PCM (float32, bounded safely within [-1.0, +1.0])
```

---

## 3. Planned Phase 6 Extensions (Not Yet Exposed in UI)

- Parametric EQ (variable `f0`, `Q`, filter type per band)
- Linkwitz-Riley / Butterworth LPF & HPF crossovers
- Single-band & 3-band Compressor
- Per-channel fractional/integer sample Delay Line (Time Alignment)
- Dedicated Subwoofer channel / summing matrix
- Acoustic measurement & auto-EQ calibration solver

---

## 4. Telemetry Exposed by `dsp-core`

- `lastProcessDurationNs` (actual DSP callback compute time)
- `peakInputDb`, `peakOutputDb`
- `limiterGainReductionDb`
- `clippedSampleCount` (safety counter; expected `0` when limiter is active)
- `sampleRate`, `channelCount`, `isBypassed`
