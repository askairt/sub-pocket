package com.sub37.synth.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sub37.synth.preset.SynthPreset
import com.sub37.synth.ui.theme.Sub37Colors

@Composable
fun PatchBrowserDialog(
    presets: List<SynthPreset>,
    currentIndex: Int,
    onSelectPreset: (Int) -> Unit,
    onDeleteUserPreset: (String) -> Unit,
    onImportJsonClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val categories = remember(presets) {
        listOf("ALL") + presets.map { it.category }.distinct()
    }
    var selectedCat by remember { mutableStateOf("ALL") }

    val indexed = remember(presets, selectedCat) {
        presets.mapIndexed { idx, p -> idx to p }
            .filter { (_, p) -> selectedCat == "ALL" || p.category == selectedCat }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(10.dp))
                .background(Sub37Colors.ChassisBrush)
                .border(1.5.dp, Sub37Colors.AmberLed.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                .padding(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "SUB POCKET PATCH BANK (${presets.size})",
                    color = Sub37Colors.AmberLed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF1A2836))
                        .border(1.dp, Sub37Colors.CyanLed.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                        .clickable(onClick = onImportJsonClick)
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text("IMPORT .JSON", color = Sub37Colors.CyanLed, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF2B1D1D))
                        .border(1.dp, Sub37Colors.RedLed.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text("CLOSE ✕", color = Sub37Colors.TextPrimary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                categories.forEach { cat ->
                    LedToggleButton(
                        label = cat,
                        active = selectedCat == cat,
                        onToggle = { selectedCat = cat }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(indexed) { (origIdx, preset) ->
                    val selected = origIdx == currentIndex
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) Color(0xFF332815) else Sub37Colors.ModuleBg)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) Sub37Colors.AmberLed else Sub37Colors.ModuleBorder,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable {
                                onSelectPreset(origIdx)
                                onDismiss()
                            }
                            .padding(horizontal = 8.dp, vertical = 7.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.name,
                                color = if (selected) Sub37Colors.AmberLed else Sub37Colors.TextPrimary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = if (preset.seqSteps != null) "${preset.category} • +SEQ" else preset.category,
                                color = Sub37Colors.TextDim,
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        if (!preset.isFactory) {
                            Text(
                                text = "🗑",
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .clickable { onDeleteUserPreset(preset.name) }
                                    .padding(start = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
