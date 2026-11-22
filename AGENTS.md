# Sub Pocket — Agent Handoff & Engineering Contract

**Sub Pocket** is a performance-first native Android paraphonic analog synthesizer (**C++20 NDK + Google Oboe + Jetpack Compose**), inspired by the architecture and sound reference of the **Moog Sub 37**.

- **Repository:** `https://github.com/askairt/sub-pocket.git`
- **Current Version:** `v1.1.1` (`versionCode = 3`)
- **Target:** Android API 29+ (`compileSdk = 35`, `minSdk = 29`, `arm64-v8a`, `AGP 8.7.3`, `Kotlin 2.0.21`)

## Architecture Map
- `dsp/include/sub37/` & `dsp/src/SynthEngine.cpp` — Pure C++20 DSP engine (builds on both Android NDK and host Linux/macOS):
  - `PolyBlepOsc.h` (morphing Tri → Saw → Square → 10% Pulse, Hard Sync, Sub Osc, Noise)
  - `ZdfLadderFilter.h` (2× oversampled Zero-Delay Feedback Moog Ladder, 6/12/18/24 dB/oct, exact `(1-G)` TPT feedback, per-sample `g` interpolation, asymmetric Multidrive)
  - `NoteStack.h` (Mono + 2-note Paraphonic Duo-Mode + Glide LCR/LCT/EXP)
  - `DahdsrEnvelope.h` (Filter & Amp DAHDSR envelopes)
  - `ModBus.h` (2 Mod Buses)
  - `StepSequencer.h` (64-step lock-free sequencer, default = *Stranger Things* 84 BPM Cmaj7 intro arp)
  - `Arpeggiator.h` (Arp + Latch sharing sequencer clock)
  - `StereoFx.h` (BBD Stereo Chorus + BPM-synced Ping-Pong Tape Delay + 4-Comb Stereo Plate Reverb)
- `app/src/main/cpp/` — Android native layer:
  - `AudioEngine.h/.cpp` (Oboe AAudio LowLatency Exclusive output + optional `EXT IN` mono input + ARM64 FTZ/DAZ)
  - `AdpfHelper.h/.cpp` (Android ADPF `APerformanceHintManager` on API 31+)
  - `MidiReceiver.h/.cpp` (Zero-JNI NDK `AMidi` + lock-free MIDI CC Learn)
  - `WavRecorder.h` (Lock-free SPSC 16-bit 48 kHz stereo WAV recorder)
- `app/src/main/java/com/sub37/synth/` — Jetpack Compose 3D Hardware UI:
  - `ui/screens/SynthScreen.kt` (Walnut wood cheeks, equal-height 2×2 `SYNTH` plates, pinned no-swipe top bar with `KEYS`/`XY`, `SEQ`, `FX/MOD`)
  - `ui/components/SplashOverlay.kt` (Analog Warm-Up splash with live synthesized C3+G3 boot sweep)
  - `ui/components/RotaryKnob.kt`, `TouchKeyboard.kt`, `XyExpressivePad.kt`, `SequencerRack.kt`, `MiniOscilloscope.kt`, `PatchBrowserDialog.kt`
  - `ui/manual/ManualData.kt` & `SynthManualDialog.kt` (Searchable Owner's Manual + In-App Changelog)
  - `preset/PresetRepository.kt` & `SeqPresetRepository.kt` (16 factory patches, user patches + `.subpocket.json`, standalone sequencer presets)

## Non-Negotiable Rules for Future Updates
1. **Real-Time Audio Safety:** Zero heap allocations, zero locks, zero JNI calls, zero syscalls inside `SynthEngine::renderBlock()` and Oboe callbacks. Keep host DSP CPU < 2% single-core.
2. **UI Layout Contract:** Keep the 2×2 `SYNTH` plates equal height and keep `KEYS`/`XY` pinned visible in the top bar without horizontal swiping.
3. **Version Bumping:** On every update, increment `versionCode` & `versionName` in `app/build.gradle.kts`, update the version string in `SplashOverlay.kt` and `SynthManualDialog.kt`, and prepend a new entry to `APP_CHANGELOG`.
4. **Always Verify Before Release:**
   - Host C++ DSP tests: `clang++ -std=c++20 -O3 -ffast-math -Idsp/include dsp/src/SynthEngine.cpp dsp/tests/test_dsp.cpp -o test_dsp && ./test_dsp`
   - Android Release APK: `gradle assembleRelease` (debug-signed R8-minified ~2.6 MB APK).
