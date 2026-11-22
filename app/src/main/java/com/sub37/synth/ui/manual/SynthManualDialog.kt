package com.sub37.synth.ui.manual

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sub37.synth.ui.components.LedToggleButton
import com.sub37.synth.ui.theme.Sub37Colors

data class ChangelogRelease(
    val version: String,
    val title: String,
    val highlights: List<String>
)

private val APP_CHANGELOG = listOf(
    ChangelogRelease(
        version = "v1.1.1",
        title = "Live Analog Boot Sound Synced to Splash",
        highlights = listOf(
            "Added a real-time synthesized Sub Pocket boot chord (Duo-Mode C3+G3 paraphonic fifth) played directly through our C++20 Moog Ladder Filter, BBD Chorus, Tape Delay, and Plate Reverb.",
            "Synced live Filter Cutoff sweep directly to the opening 3D knob animation before fading cleanly into Preset 0 (zero audio asset overhead)."
        )
    ),
    ChangelogRelease(
        version = "v1.1.0",
        title = "Stranger Things Arp, Seq Presets & In-App Changelog",
        highlights = listOf(
            "Default 64-Step Sequencer pattern set to the iconic Stranger Things intro arpeggio (Cmaj7 up-down 16th notes at 84 BPM).",
            "Added standalone Sequencer Preset Save / Load / Delete (SAV SEQ & LOAD SEQ) storing all 64 steps, BPM, clock div, gate, swing, and direction.",
            "Added in-app Changelog & version tracking inside the Manual (?) modal."
        )
    ),
    ChangelogRelease(
        version = "v1.0.4",
        title = "Sub Pocket Rebrand & Analog Warm-Up Splash",
        highlights = listOf(
            "Rebranded app to Sub Pocket with custom walnut/gunmetal adaptive hardware icon.",
            "Added Analog Warm-Up opening splash animation with 3D knob sweep, CRT waveform pulse, and Moog Sub 37 reference credit.",
            "Enabled R8 minification & resource shrinking (23 MB -> 2.6 MB release APK)."
        )
    ),
    ChangelogRelease(
        version = "v1.0.3",
        title = "EXT IN, Patch Bank Browser, Filter Curve & Deep Manual",
        highlights = listOf(
            "Added EXT IN low-latency Oboe mono input routing external audio/mic into the Moog Ladder Filter & FX.",
            "Added 3-column categorized Patch Bank Browser with .subpocket.json import/export and user patch deletion.",
            "Added interactive Live Filter Frequency-Response Curve (tap CRT display to toggle Scope <-> Filter Curve).",
            "Added searchable Owner's Manual & Signal Guide with Moog sound design tips."
        )
    ),
    ChangelogRelease(
        version = "v1.0.2",
        title = "3D Moog Tribute Hardware UI & Ergonomics",
        highlights = listOf(
            "Full 3D hardware UI overhaul: walnut side cheeks, brushed gunmetal plates with rack screws, fluted knobs with calibration ticks, and live Osc 1/2 wave previews.",
            "Matched equal-height 2x2 plates on the SYNTH page and pinned KEYS/XY on a no-swipe top bar.",
            "Expanded multi-touch keyboard (+25% wider 12-key zero-alloc layout) and taller plasma XY Pad."
        )
    ),
    ChangelogRelease(
        version = "v1.0.1",
        title = "Stereo FX, Arpeggiator, MIDI Learn & WAV Recorder",
        highlights = listOf(
            "Added BBD Stereo Chorus, BPM-synced Ping-Pong Tape Delay, and 4-Comb Stereo Plate Reverb (< 1.0% single-core ARM64 CPU).",
            "Added Classic Sub 37 Arpeggiator + Latch, MIDI CC Learn, Lock-Free 16-bit WAV Jam Recorder, Tap Tempo, Patch Mutator, and 16 Factory Patches.",
            "Fixed ZDF Ladder feedback (1-G) math and NoteStack tie leak for crisp sequencer playback."
        )
    ),
    ChangelogRelease(
        version = "v1.0.0",
        title = "Initial Native C++20 + Oboe Engine",
        highlights = listOf(
            "Built C++20 NDK + Google Oboe AAudio exclusive low-latency audio engine with ADPF & ARM64 FTZ/DAZ.",
            "Implemented PolyBLEP morphing oscillators, 2x oversampled ZDF Moog Ladder Filter + Multidrive, Duo-Mode paraphonic stack, 64-Step Sequencer, and zero-JNI NDK AMidi."
        )
    )
)

@Composable
fun SynthManualDialog(
    onDismiss: () -> Unit
) {
    var activeSection by remember { mutableStateOf(0) } // 0 = MANUAL, 1 = CHANGELOG
    var selectedCat by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }

    val filtered = remember(selectedCat, searchQuery) {
        val q = searchQuery.trim().lowercase()
        SynthManualData.entries.filter { entry ->
            val catOk = (selectedCat == "ALL") || (entry.category == selectedCat)
            val qOk = q.isEmpty() ||
                entry.title.lowercase().contains(q) ||
                entry.description.lowercase().contains(q) ||
                entry.moogTip.lowercase().contains(q) ||
                entry.spec.lowercase().contains(q)
            catOk && qOk
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.92f)
                .clip(RoundedCornerShape(10.dp))
                .background(Sub37Colors.ChassisBrush)
                .border(1.5.dp, Sub37Colors.AmberLed.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                .padding(10.dp)
        ) {
            // Header + Search + Close
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "SUB POCKET  v1.1.1",
                    color = Sub37Colors.AmberLed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp,
                    maxLines = 1
                )

                LedToggleButton("MANUAL", active = activeSection == 0, onToggle = { activeSection = 0 })
                LedToggleButton("CHANGELOG", active = activeSection == 1, onToggle = { activeSection = 1 }, ledColor = Sub37Colors.GreenLed)

                // Compact search box (visible in Manual tab)
                if (activeSection == 0) {
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF0B0D11))
                            .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp)
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search knobs, FX, MIDI, Sync...",
                                color = Sub37Colors.TextDim,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            cursorBrush = SolidColor(Sub37Colors.AmberLed),
                            textStyle = TextStyle(
                                color = Sub37Colors.TextPrimary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF2B1D1D))
                        .border(1.dp, Sub37Colors.RedLed.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "CLOSE ✕",
                        color = Sub37Colors.TextPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            if (activeSection == 1) {
                // --- CHANGELOG VIEW ---
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    items(APP_CHANGELOG) { rel ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(Sub37Colors.ModuleBrush)
                                .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = rel.version,
                                    color = Sub37Colors.GreenLed,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = rel.title,
                                    color = Sub37Colors.TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            rel.highlights.forEach { bullet ->
                                Text(
                                    text = "• $bullet",
                                    color = Sub37Colors.TextMuted,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                    modifier = Modifier.padding(vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                // Signal Flow Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF0A0C10))
                        .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(5.dp))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "SIGNAL FLOW:  ${SynthManualData.SIGNAL_FLOW}",
                        color = Sub37Colors.CyanLed,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Spacer(Modifier.height(6.dp))

                // Category Filter Chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    SynthManualData.categories.forEach { cat ->
                        LedToggleButton(
                            label = cat,
                            active = selectedCat == cat,
                            onToggle = { selectedCat = cat },
                            ledColor = Sub37Colors.AmberLed
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Manual Entries List
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    items(filtered) { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(Sub37Colors.ModuleBrush)
                                .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = item.title,
                                    color = Sub37Colors.TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "[${item.category}]  ${item.spec}",
                                    color = Sub37Colors.CyanLed,
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = item.description,
                                color = Sub37Colors.TextMuted,
                                fontSize = 10.sp,
                                lineHeight = 14.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "MOOG TIP: ${item.moogTip}",
                                color = Sub37Colors.AmberLed,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
