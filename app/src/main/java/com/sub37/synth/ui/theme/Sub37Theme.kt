package com.sub37.synth.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object Sub37Colors {
    // Brushed gunmetal chassis & modules
    val ChassisTop = Color(0xFF1E222A)
    val ChassisMid = Color(0xFF14171D)
    val ChassisBottom = Color(0xFF0C0E12)

    val PanelBg = Color(0xFF121419)
    val ModuleBgTop = Color(0xFF21252E)
    val ModuleBg = Color(0xFF191C23)
    val ModuleBgBottom = Color(0xFF13151B)
    val ModuleHighlight = Color(0xFF39404F)
    val ModuleBorder = Color(0xFF2C313C)
    val ModuleShadow = Color(0xFF07080B)
    val HeaderBg = Color(0xFF0D0F14)

    // Classic Moog Walnut Wood Side Cheeks
    val WoodLight = Color(0xFF6B381B)
    val WoodMid = Color(0xFF472310)
    val WoodDark = Color(0xFF261106)
    val WoodGrain = Color(0xFF1A0A03)

    // 3D Metallic Knurled Knob palette
    val KnobSkirt = Color(0xFF0E1015)
    val KnobCapLight = Color(0xFF474E5D)
    val KnobCap = Color(0xFF232730)
    val KnobCapDark = Color(0xFF12141A)
    val KnobRing = Color(0xFF565F70)
    val KnobTrack = Color(0xFF262B35)
    val ScrewMetal = Color(0xFF4B5260)

    // Glowing Analog LEDs
    val AmberLed = Color(0xFFFFA51F)
    val AmberGlow = Color(0x77FF9800)
    val AmberDeep = Color(0xFFD97706)
    val RedLed = Color(0xFFFF3B30)
    val RedGlow = Color(0x77FF2D20)
    val GreenLed = Color(0xFF10E88A)
    val GreenGlow = Color(0x6610E88A)
    val CyanLed = Color(0xFF38BDF8)
    val CyanGlow = Color(0x6638BDF8)

    // Silkscreen typography
    val TextPrimary = Color(0xFFF3F4F6)
    val TextMuted = Color(0xFFA6B0C2)
    val TextDim = Color(0xFF6B7487)

    // 3D Ivory & Ebony Keys
    val WhiteKeyTop = Color(0xFFF8F6EF)
    val WhiteKey = Color(0xFFE6E2D6)
    val WhiteKeyBottom = Color(0xFFC7C2B4)
    val WhiteKeyPressed = Color(0xFFFFD166)
    val BlackKeyTop = Color(0xFF2C303A)
    val BlackKey = Color(0xFF14161C)
    val BlackKeyPressed = Color(0xFFFF8C1A)

    val ChassisBrush = Brush.verticalGradient(listOf(ChassisTop, ChassisMid, ChassisBottom))
    val ModuleBrush = Brush.verticalGradient(listOf(ModuleBgTop, ModuleBg, ModuleBgBottom))
    val HeaderBrush = Brush.verticalGradient(listOf(Color(0xFF1C2029), Color(0xFF0D0F14)))
    val WoodBrush = Brush.horizontalGradient(listOf(WoodDark, WoodLight, WoodMid, WoodDark))
}
