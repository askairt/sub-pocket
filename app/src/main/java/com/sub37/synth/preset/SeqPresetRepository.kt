package com.sub37.synth.preset

import android.content.Context
import com.sub37.synth.audio.SeqStepData
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SeqPreset(
    val name: String,
    val bpm: Float = 84f,
    val clockDiv: Int = 2,
    val length: Int = 16,
    val gateLength: Float = 0.55f,
    val swing: Float = 0f,
    val direction: Int = 0,
    val steps: List<SeqStepData>
)

class SeqPresetRepository(private val context: Context) {
    private val seqFile: File
        get() = File(context.filesDir, "subpocket_seq_presets.json")

    fun loadAll(): List<SeqPreset> {
        if (!seqFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(seqFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val stepsArr = obj.getJSONArray("steps")
                    val steps = List(64) { idx ->
                        if (idx < stepsArr.length()) SeqStepData.fromPacked(stepsArr.getInt(idx))
                        else SeqStepData(48, false, false, false, 128)
                    }
                    add(
                        SeqPreset(
                            name = obj.optString("name", "Seq ${i + 1}"),
                            bpm = obj.optDouble("bpm", 84.0).toFloat(),
                            clockDiv = obj.optInt("clockDiv", 2),
                            length = obj.optInt("length", 16),
                            gateLength = obj.optDouble("gateLength", 0.55).toFloat(),
                            swing = obj.optDouble("swing", 0.0).toFloat(),
                            direction = obj.optInt("direction", 0),
                            steps = steps
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun save(preset: SeqPreset): List<SeqPreset> {
        val list = loadAll().toMutableList()
        val cleanName = preset.name.trim().ifEmpty { "Seq ${list.size + 1}" }
        list.removeAll { it.name.equals(cleanName, ignoreCase = true) }
        list.add(preset.copy(name = cleanName))
        writeAll(list)
        return list
    }

    fun delete(name: String): List<SeqPreset> {
        val list = loadAll().toMutableList()
        list.removeAll { it.name.equals(name, ignoreCase = true) }
        writeAll(list)
        return list
    }

    private fun writeAll(list: List<SeqPreset>) {
        val arr = JSONArray()
        for (p in list) {
            val obj = JSONObject()
            obj.put("name", p.name)
            obj.put("bpm", p.bpm.toDouble())
            obj.put("clockDiv", p.clockDiv)
            obj.put("length", p.length)
            obj.put("gateLength", p.gateLength.toDouble())
            obj.put("swing", p.swing.toDouble())
            obj.put("direction", p.direction)
            val stepsArr = JSONArray()
            for (s in p.steps) {
                val packed = (s.note and 0x7F) or
                    (if (s.active) 1 shl 7 else 0) or
                    (if (s.tie) 1 shl 8 else 0) or
                    (if (s.accent) 1 shl 9 else 0) or
                    ((s.modVal and 0xFF) shl 10)
                stepsArr.put(packed)
            }
            obj.put("steps", stepsArr)
            arr.put(obj)
        }
        seqFile.writeText(arr.toString())
    }
}
