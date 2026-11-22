# Sub Pocket

**Sub Pocket** is a performance-first, native Android paraphonic analog synthesizer built with **C++20 (NDK)**, **Google Oboe (AAudio)**, and **Jetpack Compose**, inspired by the architecture and sound character of the **Moog Sub 37**.

> **CPU Footprint:** ~1.0% single-core ARM64 CPU at 48 kHz stereo with full 2× oversampled ladder filtering and all three stereo FX active.

## Highlights
- **Real-Time C++20 DSP Engine (`dsp/`)**:
  - 2 PolyBLEP anti-aliased morphing oscillators (`Tri → Saw → Square → 10% Pulse`), Hard Sync (`Osc 2 → Osc 1`), phase-locked Square Sub Oscillator (`-1 oct`), Noise, and post-filter Feedback.
  - **2× Oversampled Zero-Delay Feedback (ZDF) Moog Ladder Filter** (selectable 6/12/18/24 dB/oct slopes, self-oscillation, bass compensation) + asymmetric **Multidrive**.
  - **Monophonic + 2-Note Paraphonic (Duo-Mode)** note stack + Glide (`LCR`/`LCT`/`EXP`, Legato).
  - Dual **DAHDSR** envelopes (Filter & Amp) + 2 **Modulation Buses**.
  - **64-Step Sequencer** (default *Stranger Things* 84 BPM Cmaj7 intro arpeggio, Tie/Slide, Accent, per-step Cutoff Mod, Step Record, live keyboard transposition, standalone Save/Load) + **Arpeggiator with Latch**.
  - **Analog Stereo FX Strip**: BBD Stereo Chorus, BPM-synced Ping-Pong Tape Delay, and 4-Comb Stereo Plate Reverb.
- **Ultra-Low-Latency Android Audio & MIDI (`app/src/main/cpp/`)**:
  - Google Oboe `AAudio` Exclusive LowLatency stream with ARM64 FTZ/DAZ and Android ADPF (`PerformanceHintManager`).
  - Zero-JNI **NDK `AMidi`** USB/BLE MIDI input with persisted **MIDI CC Learn**.
  - Optional **`EXT IN`** low-latency mono input routing external audio/mic into the Moog Ladder Filter.
  - Lock-free 16-bit 48 kHz stereo **WAV Jam Recorder**.
- **3D Hardware Tribute UI (`app/src/main/java/com/sub37/synth/`)**:
  - Walnut wood cheeks, brushed gunmetal plates, fluted rotary knobs, live Osc 1/2 wave previews, toggleable **CRT Oscilloscope / Filter Curve**, multi-touch keyboard & **XY Expression Pad**, 16 factory patches, categorized Patch Bank Browser (`.subpocket.json` import/export), and searchable in-app **Owner's Manual & Changelog**.

## Building
### Host C++20 DSP Tests & Benchmark (Linux / ARM64)
```bash
clang++ -std=c++20 -O3 -ffast-math -Idsp/include dsp/src/SynthEngine.cpp dsp/tests/test_dsp.cpp -o test_dsp
./test_dsp
```

### Android Release APK
1. Ensure Android SDK 35, NDK, and CMake are configured in `local.properties`.
2. Build:
```bash
gradle assembleRelease
```

## License
Inspired by the architecture and sound reference of the Moog Sub 37. Not affiliated with Moog Music Inc.
