package com.sub37.synth.ui.manual

data class ManualEntry(
    val category: String,
    val title: String,
    val spec: String,
    val description: String,
    val moogTip: String
)

object SynthManualData {
    val categories = listOf(
        "ALL", "OSC", "MIXER", "FILTER", "ENV", "MOD", "GLIDE", "SEQ/ARP", "FX", "PERF/MIDI"
    )

    const val SIGNAL_FLOW =
        "OSC 1/2 + SUB + NOISE  →  SATURATING MIXER (+ FEEDBACK)  →  2× ZDF MOOG LADDER FILTER  →  MULTIDRIVE  →  AMP VCA  →  BBD CHORUS  →  TAPE DELAY  →  PLATE REVERB  →  SOFT LIMITER"

    val entries: List<ManualEntry> = listOf(
        // --- OSCILLATORS ---
        ManualEntry(
            category = "OSC",
            title = "OSC 1 & OSC 2 OCTAVE (16' / 8' / 4' / 2')",
            spec = "4-Position Organ Footage (-1 / 0 / +1 / +2 Oct)",
            description = "Sets the fundamental pitch register of each oscillator using classic Moog organ-footage notation. 16' is deep bass (-12 st), 8' is unison (0 st), 4' is +1 octave, and 2' is +2 octaves.",
            moogTip = "Set Osc 1 to 16' and Osc 2 to 8' (or 4') for massive octave-stacked Moog basslines that cut through phone and club speakers alike."
        ),
        ManualEntry(
            category = "OSC",
            title = "WAVE 1 & WAVE 2 (Continuous Morph)",
            spec = "0–100% | PolyBLEP Anti-Aliased (Tri → Saw → Sq → 10% Pulse)",
            description = "Just like the Moog Sub 37, each oscillator smoothly morphs continuously from Triangle (0%) → Sawtooth (33%) → 50% Square (66%) → Narrow 10% Pulse (100%) without clicks or aliasing.",
            moogTip = "Park WAVE around 75–90% and route Mod Bus 2 (LFO) to WAVE for lush vintage analog Pulse-Width Modulation (PWM)."
        ),
        ManualEntry(
            category = "OSC",
            title = "OSC 2 FREQ & BEAT",
            spec = "FREQ: ±7 Semitones | BEAT: ±5 Hz Linear Detune",
            description = "FREQ tunes Oscillator 2 up or down by up to a fifth (±7 semitones) for power chords or sync sweeps. BEAT applies a constant-Hz linear frequency offset, creating a consistent analog chorus beating speed across the entire keyboard.",
            moogTip = "A tiny BEAT nudge (+0.5 to +1.5 Hz) gives instant analog warmth and movement without losing low-end phase punch."
        ),
        ManualEntry(
            category = "OSC",
            title = "HARD SYNC (OSC 2 → OSC 1)",
            spec = "Sub-Sample Accurate Phase Reset",
            description = "Forces Oscillator 2's phase to reset every time Oscillator 1 completes a cycle. Raising Osc 2 FREQ above Osc 1 creates screaming harmonic overtones locked to Osc 1's fundamental pitch.",
            moogTip = "Turn SYNC on, raise Osc 2 FREQ to +5..+7 st, and route Filter Env (F.EG) in Mod Bus 1 to PITCH for the signature tearing Sub 37 sync lead."
        ),
        ManualEntry(
            category = "OSC",
            title = "DUO-MODE (2-Note Paraphonic)",
            spec = "Osc 1 = Low Note | Osc 2 = High Note",
            description = "Authentic Sub 37 Duo-Mode: holding 2 keys splits Oscillator 1 to the lowest note and Oscillator 2 to the highest note, both flowing through the single shared Moog Ladder Filter and Amp Envelope.",
            moogTip = "Use DUO-MODE with 12 dB filter slope and BBD Chorus for creamy 2-note paraphonic pads and minor-third dub stabs."
        ),

        // --- MIXER & FEEDBACK ---
        ManualEntry(
            category = "MIXER",
            title = "OSC 1 / OSC 2 / SUB / NOISE LEVELS",
            spec = "Saturating Pre-Filter Analog Mixer",
            description = "Blends the two main oscillators, the phase-locked Square Sub Oscillator (-1 octave below Osc 1), and the white Noise generator. Pushing multiple sources past ~65% gently drives the pre-filter mixer into warm analog saturation.",
            moogTip = "Keep Osc 1 around 80% and Sub around 45–60% for weighty bass; add 10–20% Noise with a snappy Filter Decay for percussive acoustic attack."
        ),
        ManualEntry(
            category = "MIXER",
            title = "FEEDBACK (External/Filter Overload)",
            spec = "0–100% | Post-Filter Tap → Pre-Filter Mixer",
            description = "Recreates the famous Minimoog headphone-to-Ext-In trick built into the Sub 37: routes the ladder filter's output back into the mixer input through a soft saturator, thickening low-mids and adding aggressive harmonic growl.",
            moogTip = "Push FEEDBACK to 50–80% with Cutoff around 11 o'clock and Resonance low for thick, woolly vintage saturation."
        ),

        // --- MOOG LADDER FILTER ---
        ManualEntry(
            category = "FILTER",
            title = "CUTOFF",
            spec = "18 Hz – 19 kHz | 2× Oversampled Zero-Delay Feedback (ZDF)",
            description = "Controls the corner frequency of the 4-pole transistor Moog Ladder Filter. Runs at 2× internal oversampling with per-sample coefficient interpolation for silky, zipper-free sweeps.",
            moogTip = "Double-tap any knob to snap it back to its default sweet spot."
        ),
        ManualEntry(
            category = "FILTER",
            title = "RESONANCE (RES)",
            spec = "0–100% | Self-Oscillates > ~85% + Bass Compensation",
            description = "Emphasizes frequencies right at the Cutoff point. Above ~85%, the filter breaks into pure sine-wave self-oscillation that tracks the keyboard when KB TRK is raised. Includes Moog bass-loss compensation to keep sub-bass punchy.",
            moogTip = "Turn Osc levels to 0%, set RES to 95%, and KB TRK to 50% (100% tracking) to play the Ladder Filter itself as a pure analog sine lead or 808 kick!"
        ),
        ManualEntry(
            category = "FILTER",
            title = "MULTIDRIVE (DRIVE)",
            spec = "0–100% | Post-Filter Asymmetric OTA/FET Overdrive",
            description = "Modeled on the Sub 37's signature Multidrive circuit. Introduces warm even-order tube-like saturation at low settings and fierce, screaming fuzz distortion when cranked—especially when combined with high Resonance.",
            moogTip = "For classic acid squelch, set Slope to 18 dB, RES to 75%, DRIVE to 60%, and EG AMT to +85%."
        ),
        ManualEntry(
            category = "FILTER",
            title = "SLOPE (6 / 12 / 18 / 24 dB/oct)",
            spec = "1-Pole / 2-Pole / 3-Pole / 4-Pole Ladder Tap",
            description = "Selects the steepness of the low-pass filter roll-off. 24 dB is the classic punchy Moog sound; 18 dB gives biting 303-style acid; 12 dB is airy and bright for brass/pads; 6 dB is a gentle tone-shaping tilt.",
            moogTip = "Switch to 12 dB when playing Duo-Mode chords so both voices stay clear and open."
        ),
        ManualEntry(
            category = "FILTER",
            title = "EG AMT & KB TRK",
            spec = "EG AMT: Bipolar (±6.5 Oct) | KB TRK: 0–200%",
            description = "EG AMT sets how strongly the Filter Envelope sweeps Cutoff (center = 0, right = positive sweep, left = inverted sweep). KB TRK opens the filter proportionally as you play higher notes (center = 100% / 1V per octave).",
            moogTip = "Try negative EG AMT (knob left of noon) with high Cutoff and slow Attack for dramatic reverse-suction filter swells."
        ),

        // --- ENVELOPES ---
        ManualEntry(
            category = "ENV",
            title = "FILTER ENV & AMP ENV (DAHDSR)",
            spec = "ATK / DEC / SUS / REL + Velocity & Loop",
            description = "Dual analog-curved envelopes shaping Filter Cutoff and VCA Amplitude. Exponential attack/decay curves give the Sub 37 its snappy, punchy percussive transient response.",
            moogTip = "Enable F.ENV LOOP in the FX/MOD tab to turn the Filter Envelope into an extra rhythmic LFO that retriggers on every note!"
        ),

        // --- MOD BUSES ---
        ManualEntry(
            category = "MOD",
            title = "MOD BUS 1 & MOD BUS 2",
            spec = "Rate: 0.1–40 Hz | Sources: TRI, SQ, SAW, RMP, S&H, F.EG",
            description = "Two independent modulation routers that send an LFO or the Filter Envelope to Pitch, Filter Cutoff, and Oscillator Wave simultaneously. Mod Bus 1 depth is also dynamically scaled by the on-screen or MIDI Mod Wheel (CC #1).",
            moogTip = "Select S&H (Sample & Hold) on Mod Bus 1, route to FILTER, and crank Resonance for classic sci-fi modular computer bleeps."
        ),

        // --- GLIDE & VOICE ---
        ManualEntry(
            category = "GLIDE",
            title = "GLIDE (LCR / LCT / EXP) & LEGATO",
            spec = "0–2.0s | Linear Rate, Linear Time, Exponential",
            description = "Slides pitch smoothly between notes. LCR glides at a constant semitones/sec rate; LCT takes the exact same time regardless of interval width; EXP curves logarithmically like vintage analog portamento. LEGATO glides only when notes overlap (or on tied sequencer steps).",
            moogTip = "Enable LEGATO + Glide ~22% when running the ACID sequencer pattern so tied steps slide smoothly like a TB-303."
        ),
        ManualEntry(
            category = "GLIDE",
            title = "NOTE PRIORITY & KB RESET",
            spec = "LOW / HIGH / LAST | Oscillator Phase Sync",
            description = "Determines which held key wins in Monophonic mode. KB RESET resets Osc 1 & Osc 2 phase to zero on every note-on for consistent, punchy bass transients; turn off for looser free-running vintage analog drift.",
            moogTip = "Keep KB RESET on for tight electronic kick/bass patterns; turn it off for organic pads and brass."
        ),

        // --- SEQUENCER & ARPEGGIATOR ---
        ManualEntry(
            category = "SEQ/ARP",
            title = "64-STEP SEQUENCER (4 Pages × 16 Steps)",
            spec = "40–240 BPM | 1/4–1/32 Div | FWD / REV / P-P / RND",
            description = "Lock-free real-time 64-step sequencer with per-step Note/Rest, TIE (legato glide), ACCENT (boosted velocity + filter punch), and bipolar STEP CUTOFF modulation. Tap any step to select it; tap again to toggle Note/Rest.",
            moogTip = "While the sequencer is playing, tapping keys on the keyboard (or external MIDI) transposes the entire sequence live relative to C3—just like the hardware Sub 37!"
        ),
        ManualEntry(
            category = "SEQ/ARP",
            title = "STEP REC & TAP TEMPO",
            spec = "Instant Keyboard Entry + 4-Tap BPM Averaging",
            description = "Turn on STEP REC on the SEQ page, then play notes on the keyboard to enter melodies step-by-step with auto-advance. Tap TAP rhythmically to lock BPM to any live track.",
            moogTip = "Use SAV in the top bar to save your custom 64-step sequence right inside your user preset!"
        ),
        ManualEntry(
            category = "SEQ/ARP",
            title = "ARPEGGIATOR + LATCH",
            spec = "UP / DOWN / U-D / ORDER / RAND | 1–4 Octaves",
            description = "Shares the Sequencer's BPM, Clock Div, Gate, and Swing. Hold a chord to arpeggiate across 1–4 octaves; enable LATCH to keep the arpeggio running hands-free so you can sculpt the Filter and FX.",
            moogTip = "Try Preset 13 (Blade Arp) with LATCH on, then switch the bottom strip to XY PAD (FILT XY) to sweep Cutoff and Resonance live!"
        ),

        // --- STEREO FX ---
        ManualEntry(
            category = "FX",
            title = "BBD STEREO CHORUS",
            spec = "Quadrature Dual-Tap Bucket-Brigade Chorus",
            description = "Transforms the mono Moog Ladder output into a wide, lush stereo image using 90°-offset modulated delay lines with warm analog bucket-brigade roll-off.",
            moogTip = "Set CHR MIX to 40–65% and slow CHR RATE (~20%) for classic Juno/Moog stereo width."
        ),
        ManualEntry(
            category = "FX",
            title = "PING-PONG TAPE DELAY",
            spec = "Free (50–900ms) or BPM-Synced | Warm Tape Feedback",
            description = "Cross-fed L↔R ping-pong delay with analog low-pass damping and soft tape saturation in the feedback loop. When SYNC is on, DLY TIME snaps to 1/16, 1/8, dotted 1/8, 1/4, and dotted 1/4 divisions of BPM.",
            moogTip = "Dotted 1/8th synced delay (DLY TIME ~45%, SYNC ON) turns simple 16th-note basslines into hypnotic dub techno grooves."
        ),
        ManualEntry(
            category = "FX",
            title = "STEREO PLATE REVERB",
            spec = "4-Comb + 2-Allpass Damped Stereo Plate",
            description = "Ultra-low-CPU stereo plate reverb placed after the Tape Delay. REV DEC controls tail length and REV DMP rolls off high frequencies for dark, cinematic warmth.",
            moogTip = "Pair Plate Reverb (40% Mix, 70% Decay) with Duo-Mode pads for huge ambient soundscapes."
        ),

        // --- PERFORMANCE, MIDI & RECORDING ---
        ManualEntry(
            category = "PERF/MIDI",
            title = "XY EXPRESSIVE PAD (FILT XY & PLAY XY)",
            spec = "Cycle Top-Right KEYS → XY → HIDE",
            description = "FILT XY lets one finger sweep Filter Cutoff (X) and Resonance + Multidrive (Y) simultaneously. PLAY XY turns the pad into a 2-octave scale-quantized ribbon controller (MIN, PENTA, MAJ, DOR, PHRYG) with Y-axis Cutoff.",
            moogTip = "Run the 64-step sequencer, switch to XY (FILT XY), and perform live builds and drops with one thumb."
        ),
        ManualEntry(
            category = "PERF/MIDI",
            title = "PATCH MUTATOR (⚡), WAV REC (●REC) & EXPORT",
            spec = "16-Bit 48kHz Stereo WAV | .sub37.json Presets",
            description = "⚡ gently mutates timbral knobs by ±15% for instant sound-design inspiration. ●REC streams lock-free stereo WAV recordings to Android/data/com.sub37.synth/files/Music/. EXPORT .JSON saves your current patch + 64-step sequence to the same folder.",
            moogTip = "Hit ⚡ a couple times on any bass patch until you land on a fresh texture, then hit SAV to keep it."
        ),
        ManualEntry(
            category = "PERF/MIDI",
            title = "USB / BLE MIDI & MIDI CC LEARN",
            spec = "Zero-JNI NDK AMidi | Persisted CC Bindings",
            description = "Plug in any class-compliant USB-MIDI or BLE-MIDI controller—it connects automatically. Default Sub 37 CCs: CC1 Mod Wheel, CC5 Glide, CC7 Volume, CC18 Drive, CC19/74 Cutoff, CC21/71 Resonance. Use MIDI LEARN in the FX tab to map any CC to any knob.",
            moogTip = "Tap MIDI LEARN, wiggle a knob on screen, then turn any hardware knob—your binding is saved automatically across restarts."
        ),
        ManualEntry(
            category = "PERF/MIDI",
            title = "EXT IN (External Audio → Moog Ladder Filter)",
            spec = "Low-Latency Oboe Mono Input → Pre-Filter Mixer",
            description = "Just like the Sub 37's EXT AUDIO IN jack, routes your device mic or USB audio interface straight into the saturating mixer, 2× ZDF Moog Ladder Filter, Multidrive, and Stereo FX. Tap the CRT display in the Filter plate to toggle between Oscilloscope and Live Filter Curve.",
            moogTip = "Use headphones when enabling EXT IN to avoid acoustic feedback, then sweep Cutoff & Multidrive over vocals, guitars, or drum machines!"
        )
    )
}
