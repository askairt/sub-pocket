#pragma once

#include <cstdint>

namespace sub37 {

enum class ParamId : uint32_t {
    // Master / Voice
    MasterVolume = 0,
    DuoMode,           // 0 = Mono, 1 = Duo-Mode (Paraphonic)
    NotePriority,      // 0 = Low, 1 = High, 2 = Last
    GlideTime,         // 0..1 (maps to 0..2.0s)
    GlideType,         // 0 = LCR, 1 = LCT, 2 = EXP
    GlideLegato,       // 0 = Always, 1 = Legato only
    KbOctave,          // -2..+2 (normalized or direct integer)
    PitchBendRange,    // semitones (default 2)

    // Oscillator 1
    Osc1Octave,        // 0=16', 1=8', 2=4', 3=2'
    Osc1Wave,          // 0..1 (Tri -> Saw -> Square -> Narrow Pulse)
    Osc1Level,         // 0..1

    // Oscillator 2
    Osc2Octave,        // 0=16', 1=8', 2=4', 3=2'
    Osc2Wave,          // 0..1 (Tri -> Saw -> Square -> Narrow Pulse)
    Osc2Freq,          // -7..+7 semitones (stored as 0..1, 0.5 = 0st)
    Osc2Beat,          // -1..+1 -> -5..+5 Hz detune (stored as 0..1, 0.5 = 0Hz)
    Osc2HardSync,      // 0 = Off, 1 = Hard Sync to Osc 1
    Osc2Level,         // 0..1

    // Sub, Noise, Feedback
    SubLevel,          // 0..1 (Square -1 oct from Osc 1)
    NoiseLevel,        // 0..1
    FeedbackLevel,     // 0..1 (Post-filter feedback into mixer)
    KbReset,           // 0 = Free-run, 1 = Reset phase on note-on

    // Ladder Filter & Multidrive
    FilterCutoff,      // 0..1 (20 Hz .. 20 kHz exponential)
    FilterResonance,   // 0..1 (self-oscillates > ~0.88)
    FilterSlope,       // 0=6dB, 1=12dB, 2=18dB, 3=24dB
    FilterMultidrive,  // 0..1 (post-filter asymmetric overdrive)
    FilterKbTrack,     // 0..1 (0% .. 200% keyboard tracking)
    FilterEgAmount,    // 0..1 (bipolar: 0.5 = 0, 0 = -100%, 1 = +100%)

    // Filter Envelope (DAHDSR)
    FEnvDelay,         // 0..1
    FEnvAttack,        // 0..1
    FEnvHold,          // 0..1
    FEnvDecay,         // 0..1
    FEnvSustain,       // 0..1
    FEnvRelease,       // 0..1
    FEnvVelAmt,        // 0..1
    FEnvLoop,          // 0 = Off, 1 = Loop
    FEnvMultiTrig,     // 0 = Single, 1 = Multi

    // Amp Envelope (DAHDSR)
    AEnvDelay,         // 0..1
    AEnvAttack,        // 0..1
    AEnvHold,          // 0..1
    AEnvDecay,         // 0..1
    AEnvSustain,       // 0..1
    AEnvRelease,       // 0..1
    AEnvVelAmt,        // 0..1
    AEnvLoop,          // 0 = Off, 1 = Loop
    AEnvMultiTrig,     // 0 = Single, 1 = Multi

    // Mod Bus 1
    Mod1Rate,          // 0..1 (0.1 Hz .. 40 Hz)
    Mod1Source,        // 0=Tri, 1=Sq, 2=Saw, 3=Ramp, 4=S&H, 5=FilterEnv
    Mod1PitchAmt,      // 0..1
    Mod1FilterAmt,     // 0..1
    Mod1WaveAmt,       // 0..1
    Mod1Amount,        // 0..1 (base depth + mod wheel)

    // Mod Bus 2
    Mod2Rate,          // 0..1 (0.1 Hz .. 40 Hz)
    Mod2Source,        // 0=Tri, 1=Sq, 2=Saw, 3=Ramp, 4=S&H, 5=FilterEnv
    Mod2PitchAmt,      // 0..1
    Mod2FilterAmt,     // 0..1
    Mod2WaveAmt,       // 0..1
    Mod2Amount,        // 0..1

    // 64-Step Sequencer
    SeqRun,            // 0 = Stop, 1 = Run
    SeqBpm,            // 40..240 BPM (stored directly as BPM float)
    SeqClockDiv,       // 0=1/4, 1=1/8, 2=1/16, 3=1/32
    SeqLength,         // 1..64 (stored directly as integer float)
    SeqGateLength,     // 0..1 (10%..95%)
    SeqSwing,          // 0..1 (50%..72%)
    SeqDirection,      // 0=FWD, 1=REV, 2=PINGPONG, 3=RAND

    // Classic Sub 37 Arpeggiator
    ArpRun,            // 0 = Off, 1 = On
    ArpLatch,          // 0 = Off, 1 = Latch held notes
    ArpMode,           // 0=UP, 1=DOWN, 2=UP/DOWN, 3=ORDER, 4=RAND
    ArpOctaves,        // 1..4 (stored directly as float 1..4)

    // Analog Stereo FX (BBD Chorus + Ping-Pong Tape Delay)
    ChorusMix,         // 0..1
    ChorusRate,        // 0..1
    ChorusDepth,       // 0..1
    DelayMix,          // 0..1
    DelayTime,         // 0..1 (free or BPM-synced)
    DelayFeedback,     // 0..1
    DelaySync,         // 0 = Free, 1 = BPM Sync
    ReverbMix,         // 0..1
    ReverbDecay,       // 0..1
    ReverbDamp,        // 0..1
    ExtInLevel,        // 0..1 (External audio / mic into pre-filter mixer)

    Count
};

constexpr uint32_t kParamCount = static_cast<uint32_t>(ParamId::Count);

inline float defaultParamValue(ParamId id) noexcept {
    switch (id) {
        case ParamId::MasterVolume:     return 0.78f;
        case ParamId::DuoMode:          return 0.0f;
        case ParamId::NotePriority:     return 2.0f; // Last
        case ParamId::GlideTime:        return 0.0f;
        case ParamId::GlideType:        return 0.0f; // LCR
        case ParamId::GlideLegato:      return 0.0f;
        case ParamId::KbOctave:         return 0.0f;
        case ParamId::PitchBendRange:   return 2.0f;

        case ParamId::Osc1Octave:       return 1.0f; // 8'
        case ParamId::Osc1Wave:         return 0.34f; // Saw
        case ParamId::Osc1Level:        return 0.85f;

        case ParamId::Osc2Octave:       return 1.0f; // 8'
        case ParamId::Osc2Wave:         return 0.34f; // Saw
        case ParamId::Osc2Freq:         return 0.5f;  // 0 st
        case ParamId::Osc2Beat:         return 0.53f; // Slight warm detune
        case ParamId::Osc2HardSync:     return 0.0f;
        case ParamId::Osc2Level:        return 0.65f;

        case ParamId::SubLevel:         return 0.45f;
        case ParamId::NoiseLevel:       return 0.0f;
        case ParamId::FeedbackLevel:    return 0.15f;
        case ParamId::KbReset:          return 1.0f;

        case ParamId::FilterCutoff:     return 0.62f;
        case ParamId::FilterResonance:  return 0.22f;
        case ParamId::FilterSlope:      return 3.0f;  // 24dB/oct
        case ParamId::FilterMultidrive: return 0.25f;
        case ParamId::FilterKbTrack:    return 0.35f;
        case ParamId::FilterEgAmount:   return 0.72f; // Positive EG sweep

        case ParamId::FEnvDelay:        return 0.0f;
        case ParamId::FEnvAttack:       return 0.02f;
        case ParamId::FEnvHold:         return 0.0f;
        case ParamId::FEnvDecay:        return 0.38f;
        case ParamId::FEnvSustain:      return 0.25f;
        case ParamId::FEnvRelease:      return 0.28f;
        case ParamId::FEnvVelAmt:       return 0.4f;
        case ParamId::FEnvLoop:         return 0.0f;
        case ParamId::FEnvMultiTrig:    return 1.0f;

        case ParamId::AEnvDelay:        return 0.0f;
        case ParamId::AEnvAttack:       return 0.01f;
        case ParamId::AEnvHold:         return 0.0f;
        case ParamId::AEnvDecay:        return 0.30f;
        case ParamId::AEnvSustain:      return 0.85f;
        case ParamId::AEnvRelease:      return 0.22f;
        case ParamId::AEnvVelAmt:       return 0.35f;
        case ParamId::AEnvLoop:         return 0.0f;
        case ParamId::AEnvMultiTrig:    return 1.0f;

        case ParamId::Mod1Rate:         return 0.35f;
        case ParamId::Mod1Source:       return 0.0f;  // Tri
        case ParamId::Mod1PitchAmt:     return 0.15f;
        case ParamId::Mod1FilterAmt:    return 0.25f;
        case ParamId::Mod1WaveAmt:      return 0.0f;
        case ParamId::Mod1Amount:       return 0.0f;

        case ParamId::Mod2Rate:         return 0.22f;
        case ParamId::Mod2Source:       return 0.0f;
        case ParamId::Mod2PitchAmt:     return 0.0f;
        case ParamId::Mod2FilterAmt:    return 0.0f;
        case ParamId::Mod2WaveAmt:      return 0.35f;
        case ParamId::Mod2Amount:       return 0.0f;

        case ParamId::SeqRun:           return 0.0f;
        case ParamId::SeqBpm:           return 84.0f; // Stranger Things intro tempo
        case ParamId::SeqClockDiv:      return 2.0f;  // 1/16
        case ParamId::SeqLength:        return 16.0f;
        case ParamId::SeqGateLength:    return 0.55f;
        case ParamId::SeqSwing:         return 0.0f;
        case ParamId::SeqDirection:     return 0.0f; // FWD

        case ParamId::ArpRun:           return 0.0f;
        case ParamId::ArpLatch:         return 0.0f;
        case ParamId::ArpMode:          return 0.0f; // UP
        case ParamId::ArpOctaves:       return 2.0f;

        case ParamId::ChorusMix:        return 0.0f;
        case ParamId::ChorusRate:       return 0.25f;
        case ParamId::ChorusDepth:      return 0.45f;
        case ParamId::DelayMix:         return 0.0f;
        case ParamId::DelayTime:        return 0.45f; // Dotted 8th when synced
        case ParamId::DelayFeedback:    return 0.38f;
        case ParamId::DelaySync:        return 1.0f;
        case ParamId::ReverbMix:        return 0.0f;
        case ParamId::ReverbDecay:      return 0.55f;
        case ParamId::ReverbDamp:       return 0.45f;
        case ParamId::ExtInLevel:       return 0.0f;

        case ParamId::Count:            return 0.0f;
    }
    return 0.0f;
}

} // namespace sub37
