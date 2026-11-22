package com.sub37.synth.preset

import android.content.Context
import android.os.Environment
import com.sub37.synth.audio.ParamId
import com.sub37.synth.audio.SeqStepData
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SynthPreset(
    val name: String,
    val category: String,
    val params: FloatArray,
    val seqSteps: List<SeqStepData>? = null,
    val isFactory: Boolean = true
)

class PresetRepository(private val context: Context) {
    private val userFile: File
        get() = File(context.filesDir, "sub37_user_presets.json")

    fun loadAllPresets(): List<SynthPreset> {
        return factoryPresets() + loadUserPresets()
    }

    fun saveUserPreset(name: String, params: FloatArray, seqSteps: List<SeqStepData>): List<SynthPreset> {
        val existing = loadUserPresets().toMutableList()
        val cleanName = name.trim().ifEmpty { "User ${existing.size + 1}" }
        existing.removeAll { it.name.equals(cleanName, ignoreCase = true) }
        existing.add(SynthPreset(cleanName, "USER", params.copyOf(ParamId.COUNT), seqSteps.toList(), isFactory = false))

        val arr = JSONArray()
        for (p in existing) {
            arr.put(serializePreset(p))
        }
        userFile.writeText(arr.toString())
        return factoryPresets() + existing
    }

    fun exportPresetJson(name: String, params: FloatArray, seqSteps: List<SeqStepData>): File {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
        dir.mkdirs()
        val safe = name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifEmpty { "SubPocket_Patch" }
        val file = File(dir, "$safe.subpocket.json")
        val preset = SynthPreset(name, "EXPORT", params.copyOf(ParamId.COUNT), seqSteps, isFactory = false)
        file.writeText(serializePreset(preset).toString(2))
        return file
    }

    fun deleteUserPreset(name: String): List<SynthPreset> {
        val existing = loadUserPresets().toMutableList()
        existing.removeAll { it.name.equals(name, ignoreCase = true) }
        val arr = JSONArray()
        for (p in existing) arr.put(serializePreset(p))
        userFile.writeText(arr.toString())
        return factoryPresets() + existing
    }

    fun importPresetJson(jsonText: String): Pair<List<SynthPreset>, SynthPreset?> {
        return try {
            val obj = JSONObject(jsonText)
            val name = obj.optString("name", "Imported Patch")
            val vals = obj.getJSONArray("params")
            val params = defaultParams()
            val n = minOf(vals.length(), ParamId.COUNT)
            for (k in 0 until n) params[k] = vals.getDouble(k).toFloat()
            val stepsArr = obj.optJSONArray("seqSteps")
            val seqSteps = if (stepsArr != null && stepsArr.length() == 64) {
                List(64) { idx -> SeqStepData.fromPacked(stepsArr.getInt(idx)) }
            } else emptyList()
            val updated = saveUserPreset(name, params, seqSteps)
            updated to updated.lastOrNull()
        } catch (_: Throwable) {
            loadAllPresets() to null
        }
    }

    private fun serializePreset(p: SynthPreset): JSONObject {
        val obj = JSONObject()
        obj.put("name", p.name)
        val vals = JSONArray()
        for (v in p.params) vals.put(v.toDouble())
        obj.put("params", vals)
        if (p.seqSteps != null) {
            val stepsArr = JSONArray()
            for (s in p.seqSteps) {
                val packed = (s.note and 0x7F) or
                    (if (s.active) 1 shl 7 else 0) or
                    (if (s.tie) 1 shl 8 else 0) or
                    (if (s.accent) 1 shl 9 else 0) or
                    ((s.modVal and 0xFF) shl 10)
                stepsArr.put(packed)
            }
            obj.put("seqSteps", stepsArr)
        }
        return obj
    }

    private fun loadUserPresets(): List<SynthPreset> {
        if (!userFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(userFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val name = obj.optString("name", "User $i")
                    val vals = obj.getJSONArray("params")
                    val params = defaultParams()
                    val n = minOf(vals.length(), ParamId.COUNT)
                    for (k in 0 until n) params[k] = vals.getDouble(k).toFloat()
                    val stepsArr = obj.optJSONArray("seqSteps")
                    val seqSteps = if (stepsArr != null && stepsArr.length() == 64) {
                        List(64) { idx -> SeqStepData.fromPacked(stepsArr.getInt(idx)) }
                    } else null
                    add(SynthPreset(name, "USER", params, seqSteps, isFactory = false))
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    companion object {
        fun defaultParams(): FloatArray = FloatArray(ParamId.COUNT).apply {
            this[ParamId.MASTER_VOLUME] = 0.78f
            this[ParamId.DUO_MODE] = 0f
            this[ParamId.NOTE_PRIORITY] = 2f
            this[ParamId.GLIDE_TIME] = 0f
            this[ParamId.GLIDE_TYPE] = 0f
            this[ParamId.GLIDE_LEGATO] = 0f
            this[ParamId.KB_OCTAVE] = 0f
            this[ParamId.PITCH_BEND_RANGE] = 2f

            this[ParamId.OSC1_OCTAVE] = 1f
            this[ParamId.OSC1_WAVE] = 0.34f
            this[ParamId.OSC1_LEVEL] = 0.85f

            this[ParamId.OSC2_OCTAVE] = 1f
            this[ParamId.OSC2_WAVE] = 0.34f
            this[ParamId.OSC2_FREQ] = 0.5f
            this[ParamId.OSC2_BEAT] = 0.53f
            this[ParamId.OSC2_HARD_SYNC] = 0f
            this[ParamId.OSC2_LEVEL] = 0.65f

            this[ParamId.SUB_LEVEL] = 0.45f
            this[ParamId.NOISE_LEVEL] = 0f
            this[ParamId.FEEDBACK_LEVEL] = 0.15f
            this[ParamId.KB_RESET] = 1f

            this[ParamId.FILTER_CUTOFF] = 0.62f
            this[ParamId.FILTER_RESONANCE] = 0.22f
            this[ParamId.FILTER_SLOPE] = 3f
            this[ParamId.FILTER_MULTIDRIVE] = 0.25f
            this[ParamId.FILTER_KB_TRACK] = 0.35f
            this[ParamId.FILTER_EG_AMOUNT] = 0.72f

            this[ParamId.FENV_DELAY] = 0f
            this[ParamId.FENV_ATTACK] = 0.02f
            this[ParamId.FENV_HOLD] = 0f
            this[ParamId.FENV_DECAY] = 0.38f
            this[ParamId.FENV_SUSTAIN] = 0.25f
            this[ParamId.FENV_RELEASE] = 0.28f
            this[ParamId.FENV_VEL_AMT] = 0.4f
            this[ParamId.FENV_LOOP] = 0f
            this[ParamId.FENV_MULTI_TRIG] = 1f

            this[ParamId.AENV_DELAY] = 0f
            this[ParamId.AENV_ATTACK] = 0.01f
            this[ParamId.AENV_HOLD] = 0f
            this[ParamId.AENV_DECAY] = 0.30f
            this[ParamId.AENV_SUSTAIN] = 0.85f
            this[ParamId.AENV_RELEASE] = 0.22f
            this[ParamId.AENV_VEL_AMT] = 0.35f
            this[ParamId.AENV_LOOP] = 0f
            this[ParamId.AENV_MULTI_TRIG] = 1f

            this[ParamId.MOD1_RATE] = 0.35f
            this[ParamId.MOD1_SOURCE] = 0f
            this[ParamId.MOD1_PITCH_AMT] = 0.15f
            this[ParamId.MOD1_FILTER_AMT] = 0.25f
            this[ParamId.MOD1_WAVE_AMT] = 0f
            this[ParamId.MOD1_AMOUNT] = 0f

            this[ParamId.MOD2_RATE] = 0.22f
            this[ParamId.MOD2_SOURCE] = 0f
            this[ParamId.MOD2_PITCH_AMT] = 0f
            this[ParamId.MOD2_FILTER_AMT] = 0f
            this[ParamId.MOD2_WAVE_AMT] = 0.35f
            this[ParamId.MOD2_AMOUNT] = 0f

            this[ParamId.SEQ_RUN] = 0f
            this[ParamId.SEQ_BPM] = 84f
            this[ParamId.SEQ_CLOCK_DIV] = 2f
            this[ParamId.SEQ_LENGTH] = 16f
            this[ParamId.SEQ_GATE_LENGTH] = 0.55f
            this[ParamId.SEQ_SWING] = 0f
            this[ParamId.SEQ_DIRECTION] = 0f

            this[ParamId.ARP_RUN] = 0f
            this[ParamId.ARP_LATCH] = 0f
            this[ParamId.ARP_MODE] = 0f
            this[ParamId.ARP_OCTAVES] = 2f

            this[ParamId.CHORUS_MIX] = 0f
            this[ParamId.CHORUS_RATE] = 0.25f
            this[ParamId.CHORUS_DEPTH] = 0.45f
            this[ParamId.DELAY_MIX] = 0f
            this[ParamId.DELAY_TIME] = 0.45f
            this[ParamId.DELAY_FEEDBACK] = 0.38f
            this[ParamId.DELAY_SYNC] = 1f
            this[ParamId.REVERB_MIX] = 0f
            this[ParamId.REVERB_DECAY] = 0.55f
            this[ParamId.REVERB_DAMP] = 0.45f
            this[ParamId.EXT_IN_LEVEL] = 0f
        }

        private fun patch(name: String, cat: String, block: FloatArray.() -> Unit): SynthPreset {
            val arr = defaultParams()
            arr.block()
            return SynthPreset(name, cat, arr, isFactory = true)
        }

        fun factoryPresets(): List<SynthPreset> = listOf(
            patch("01 Sub 37 Bass", "BASS") {
                this[ParamId.OSC1_OCTAVE] = 0f
                this[ParamId.OSC2_OCTAVE] = 0f
                this[ParamId.OSC1_WAVE] = 0.35f
                this[ParamId.OSC2_WAVE] = 0.65f
                this[ParamId.OSC2_BEAT] = 0.54f
                this[ParamId.SUB_LEVEL] = 0.72f
                this[ParamId.FEEDBACK_LEVEL] = 0.30f
                this[ParamId.FILTER_CUTOFF] = 0.36f
                this[ParamId.FILTER_RESONANCE] = 0.28f
                this[ParamId.FILTER_MULTIDRIVE] = 0.42f
                this[ParamId.FILTER_EG_AMOUNT] = 0.82f
                this[ParamId.FENV_DECAY] = 0.34f
                this[ParamId.FENV_SUSTAIN] = 0.12f
                this[ParamId.AENV_RELEASE] = 0.16f
            },
            patch("02 Duo Paraphonic", "DUO") {
                this[ParamId.DUO_MODE] = 1f
                this[ParamId.OSC1_WAVE] = 0.36f
                this[ParamId.OSC2_WAVE] = 0.58f
                this[ParamId.OSC1_LEVEL] = 0.85f
                this[ParamId.OSC2_LEVEL] = 0.85f
                this[ParamId.SUB_LEVEL] = 0.18f
                this[ParamId.FILTER_CUTOFF] = 0.52f
                this[ParamId.FILTER_RESONANCE] = 0.32f
                this[ParamId.FILTER_SLOPE] = 1f // 12dB silky
                this[ParamId.FILTER_MULTIDRIVE] = 0.18f
                this[ParamId.FENV_ATTACK] = 0.24f
                this[ParamId.FENV_DECAY] = 0.55f
                this[ParamId.FENV_SUSTAIN] = 0.55f
                this[ParamId.AENV_ATTACK] = 0.18f
                this[ParamId.AENV_RELEASE] = 0.48f
                this[ParamId.MOD2_AMOUNT] = 0.28f
                this[ParamId.MOD2_WAVE_AMT] = 0.45f
            },
            patch("03 Hard Sync Lead", "LEAD") {
                this[ParamId.GLIDE_TIME] = 0.22f
                this[ParamId.GLIDE_LEGATO] = 1f
                this[ParamId.OSC2_HARD_SYNC] = 1f
                this[ParamId.OSC2_FREQ] = 0.78f
                this[ParamId.OSC2_LEVEL] = 0.90f
                this[ParamId.OSC1_LEVEL] = 0.40f
                this[ParamId.SUB_LEVEL] = 0.20f
                this[ParamId.FILTER_CUTOFF] = 0.70f
                this[ParamId.FILTER_RESONANCE] = 0.40f
                this[ParamId.FILTER_MULTIDRIVE] = 0.55f
                this[ParamId.MOD1_SOURCE] = 5f // Filter Env
                this[ParamId.MOD1_AMOUNT] = 0.45f
                this[ParamId.MOD1_PITCH_AMT] = 0.38f
            },
            patch("04 Acid Ladder", "BASS") {
                this[ParamId.OSC1_OCTAVE] = 0f
                this[ParamId.OSC1_WAVE] = 0.34f
                this[ParamId.OSC2_LEVEL] = 0.0f
                this[ParamId.SUB_LEVEL] = 0.25f
                this[ParamId.FILTER_CUTOFF] = 0.26f
                this[ParamId.FILTER_RESONANCE] = 0.78f
                this[ParamId.FILTER_SLOPE] = 2f // 18dB acid slope
                this[ParamId.FILTER_MULTIDRIVE] = 0.62f
                this[ParamId.FILTER_EG_AMOUNT] = 0.92f
                this[ParamId.FENV_DECAY] = 0.28f
                this[ParamId.FENV_SUSTAIN] = 0.05f
                this[ParamId.AENV_DECAY] = 0.32f
                this[ParamId.AENV_SUSTAIN] = 0.40f
            },
            patch("05 Taurus Sub", "BASS") {
                this[ParamId.OSC1_OCTAVE] = 0f
                this[ParamId.OSC2_OCTAVE] = 0f
                this[ParamId.OSC1_WAVE] = 0.12f
                this[ParamId.OSC2_WAVE] = 0.35f
                this[ParamId.OSC2_BEAT] = 0.56f
                this[ParamId.SUB_LEVEL] = 0.95f
                this[ParamId.FEEDBACK_LEVEL] = 0.40f
                this[ParamId.FILTER_CUTOFF] = 0.30f
                this[ParamId.FILTER_RESONANCE] = 0.18f
                this[ParamId.FILTER_MULTIDRIVE] = 0.50f
                this[ParamId.AENV_RELEASE] = 0.35f
            },
            patch("06 Moog Brass", "KEYS") {
                this[ParamId.DUO_MODE] = 1f
                this[ParamId.OSC1_WAVE] = 0.34f
                this[ParamId.OSC2_WAVE] = 0.34f
                this[ParamId.OSC2_BEAT] = 0.55f
                this[ParamId.SUB_LEVEL] = 0.15f
                this[ParamId.FILTER_CUTOFF] = 0.42f
                this[ParamId.FILTER_RESONANCE] = 0.15f
                this[ParamId.FILTER_EG_AMOUNT] = 0.78f
                this[ParamId.FENV_ATTACK] = 0.18f
                this[ParamId.FENV_DECAY] = 0.42f
                this[ParamId.FENV_SUSTAIN] = 0.52f
                this[ParamId.AENV_ATTACK] = 0.10f
                this[ParamId.AENV_RELEASE] = 0.32f
            },
            patch("07 Percussive Pluck", "PLUCK") {
                this[ParamId.OSC1_WAVE] = 0.74f
                this[ParamId.OSC2_WAVE] = 0.34f
                this[ParamId.OSC2_OCTAVE] = 2f
                this[ParamId.NOISE_LEVEL] = 0.18f
                this[ParamId.FILTER_CUTOFF] = 0.24f
                this[ParamId.FILTER_RESONANCE] = 0.36f
                this[ParamId.FILTER_EG_AMOUNT] = 0.90f
                this[ParamId.FENV_ATTACK] = 0.005f
                this[ParamId.FENV_DECAY] = 0.22f
                this[ParamId.FENV_SUSTAIN] = 0.0f
                this[ParamId.AENV_DECAY] = 0.26f
                this[ParamId.AENV_SUSTAIN] = 0.0f
                this[ParamId.AENV_RELEASE] = 0.24f
            },
            patch("08 Feedback Growl", "FX") {
                this[ParamId.OSC1_OCTAVE] = 0f
                this[ParamId.OSC2_OCTAVE] = 1f
                this[ParamId.OSC2_FREQ] = 0.22f
                this[ParamId.FEEDBACK_LEVEL] = 0.88f
                this[ParamId.FILTER_CUTOFF] = 0.45f
                this[ParamId.FILTER_RESONANCE] = 0.65f
                this[ParamId.FILTER_MULTIDRIVE] = 0.85f
                this[ParamId.MOD1_RATE] = 0.48f
                this[ParamId.MOD1_AMOUNT] = 0.38f
                this[ParamId.MOD1_FILTER_AMT] = 0.60f
            },
            patch("09 Sci-Fi S&H", "FX") {
                this[ParamId.OSC1_WAVE] = 0.66f
                this[ParamId.OSC2_WAVE] = 0.0f
                this[ParamId.FILTER_CUTOFF] = 0.48f
                this[ParamId.FILTER_RESONANCE] = 0.84f
                this[ParamId.MOD1_SOURCE] = 4f // Sample & Hold
                this[ParamId.MOD1_RATE] = 0.62f
                this[ParamId.MOD1_AMOUNT] = 0.72f
                this[ParamId.MOD1_FILTER_AMT] = 0.85f
                this[ParamId.MOD1_PITCH_AMT] = 0.18f
            },
            patch("10 Init Saw", "INIT") {
                // Clean default sawtooth patch
            },
            patch("11 Juno-Moog Pad", "PAD") {
                this[ParamId.DUO_MODE] = 1f
                this[ParamId.OSC1_WAVE] = 0.55f
                this[ParamId.OSC2_WAVE] = 0.34f
                this[ParamId.OSC2_BEAT] = 0.56f
                this[ParamId.SUB_LEVEL] = 0.25f
                this[ParamId.FILTER_CUTOFF] = 0.46f
                this[ParamId.FILTER_RESONANCE] = 0.24f
                this[ParamId.FILTER_SLOPE] = 1f // 12dB
                this[ParamId.FENV_ATTACK] = 0.35f
                this[ParamId.FENV_DECAY] = 0.65f
                this[ParamId.FENV_SUSTAIN] = 0.60f
                this[ParamId.AENV_ATTACK] = 0.30f
                this[ParamId.AENV_RELEASE] = 0.58f
                this[ParamId.CHORUS_MIX] = 0.72f
                this[ParamId.CHORUS_RATE] = 0.22f
                this[ParamId.CHORUS_DEPTH] = 0.65f
                this[ParamId.DELAY_MIX] = 0.35f
                this[ParamId.DELAY_FEEDBACK] = 0.42f
                this[ParamId.REVERB_MIX] = 0.45f
                this[ParamId.REVERB_DECAY] = 0.68f
            },
            patch("12 Dub Tape Chord", "DUB") {
                this[ParamId.DUO_MODE] = 1f
                this[ParamId.OSC1_WAVE] = 0.34f
                this[ParamId.OSC2_WAVE] = 0.66f
                this[ParamId.OSC2_FREQ] = 0.75f // +3.5st / minor 3rd-ish
                this[ParamId.FILTER_CUTOFF] = 0.30f
                this[ParamId.FILTER_RESONANCE] = 0.48f
                this[ParamId.FILTER_EG_AMOUNT] = 0.85f
                this[ParamId.FENV_DECAY] = 0.22f
                this[ParamId.FENV_SUSTAIN] = 0.0f
                this[ParamId.AENV_DECAY] = 0.25f
                this[ParamId.AENV_SUSTAIN] = 0.0f
                this[ParamId.AENV_RELEASE] = 0.22f
                this[ParamId.CHORUS_MIX] = 0.35f
                this[ParamId.DELAY_MIX] = 0.65f
                this[ParamId.DELAY_TIME] = 0.48f // Dotted 8th
                this[ParamId.DELAY_FEEDBACK] = 0.68f
                this[ParamId.DELAY_SYNC] = 1f
            },
            patch("13 Blade Arp", "ARP") {
                this[ParamId.ARP_RUN] = 1f
                this[ParamId.ARP_LATCH] = 1f
                this[ParamId.ARP_MODE] = 2f // Up/Down
                this[ParamId.ARP_OCTAVES] = 3f
                this[ParamId.OSC1_WAVE] = 0.34f
                this[ParamId.OSC2_WAVE] = 0.36f
                this[ParamId.OSC2_BEAT] = 0.55f
                this[ParamId.FILTER_CUTOFF] = 0.44f
                this[ParamId.FILTER_RESONANCE] = 0.35f
                this[ParamId.FILTER_EG_AMOUNT] = 0.78f
                this[ParamId.FENV_DECAY] = 0.28f
                this[ParamId.FENV_SUSTAIN] = 0.15f
                this[ParamId.CHORUS_MIX] = 0.55f
                this[ParamId.DELAY_MIX] = 0.48f
                this[ParamId.DELAY_FEEDBACK] = 0.52f
            },
            patch("14 Sub 37 Funk", "BASS") {
                this[ParamId.OSC1_OCTAVE] = 0f
                this[ParamId.OSC2_OCTAVE] = 1f
                this[ParamId.OSC1_WAVE] = 0.35f
                this[ParamId.OSC2_WAVE] = 0.72f
                this[ParamId.SUB_LEVEL] = 0.55f
                this[ParamId.FILTER_CUTOFF] = 0.24f
                this[ParamId.FILTER_RESONANCE] = 0.52f
                this[ParamId.FILTER_MULTIDRIVE] = 0.38f
                this[ParamId.FILTER_EG_AMOUNT] = 0.94f
                this[ParamId.FENV_ATTACK] = 0.008f
                this[ParamId.FENV_DECAY] = 0.24f
                this[ParamId.FENV_SUSTAIN] = 0.08f
                this[ParamId.AENV_RELEASE] = 0.14f
            },
            patch("15 Liquid 303", "ACID") {
                this[ParamId.GLIDE_TIME] = 0.24f
                this[ParamId.GLIDE_LEGATO] = 1f
                this[ParamId.OSC1_WAVE] = 0.34f
                this[ParamId.OSC2_LEVEL] = 0.0f
                this[ParamId.SUB_LEVEL] = 0.15f
                this[ParamId.FILTER_CUTOFF] = 0.28f
                this[ParamId.FILTER_RESONANCE] = 0.82f
                this[ParamId.FILTER_SLOPE] = 2f
                this[ParamId.FILTER_MULTIDRIVE] = 0.68f
                this[ParamId.FILTER_EG_AMOUNT] = 0.92f
                this[ParamId.FENV_DECAY] = 0.22f
                this[ParamId.FENV_SUSTAIN] = 0.04f
                this[ParamId.DELAY_MIX] = 0.28f
                this[ParamId.DELAY_FEEDBACK] = 0.40f
            },
            patch("16 Industrial Sync", "LEAD") {
                this[ParamId.OSC2_HARD_SYNC] = 1f
                this[ParamId.OSC2_FREQ] = 0.84f
                this[ParamId.OSC1_LEVEL] = 0.50f
                this[ParamId.OSC2_LEVEL] = 0.95f
                this[ParamId.FEEDBACK_LEVEL] = 0.72f
                this[ParamId.FILTER_CUTOFF] = 0.58f
                this[ParamId.FILTER_RESONANCE] = 0.54f
                this[ParamId.FILTER_MULTIDRIVE] = 0.88f
                this[ParamId.MOD1_RATE] = 0.52f
                this[ParamId.MOD1_AMOUNT] = 0.35f
                this[ParamId.MOD1_PITCH_AMT] = 0.28f
                this[ParamId.CHORUS_MIX] = 0.40f
                this[ParamId.DELAY_MIX] = 0.35f
            }
        )

        // Musical 1-tap patch mutator: nudges timbral parameters by ±14% without breaking volume/routing
        fun mutateParams(current: FloatArray): FloatArray {
            val out = current.copyOf()
            val rng = java.util.Random()
            fun nudge(id: Int, span: Float = 0.16f) {
                if (id in out.indices) {
                    val delta = (rng.nextFloat() * 2f - 1f) * span
                    out[id] = (out[id] + delta).coerceIn(0f, 1f)
                }
            }
            nudge(ParamId.OSC1_WAVE, 0.20f)
            nudge(ParamId.OSC2_WAVE, 0.20f)
            nudge(ParamId.OSC2_BEAT, 0.08f)
            nudge(ParamId.SUB_LEVEL, 0.18f)
            nudge(ParamId.FEEDBACK_LEVEL, 0.18f)
            nudge(ParamId.FILTER_CUTOFF, 0.22f)
            nudge(ParamId.FILTER_RESONANCE, 0.18f)
            nudge(ParamId.FILTER_MULTIDRIVE, 0.20f)
            nudge(ParamId.FILTER_EG_AMOUNT, 0.16f)
            nudge(ParamId.FENV_DECAY, 0.18f)
            nudge(ParamId.FENV_SUSTAIN, 0.16f)
            nudge(ParamId.CHORUS_MIX, 0.18f)
            nudge(ParamId.DELAY_MIX, 0.15f)
            return out
        }
    }
}
