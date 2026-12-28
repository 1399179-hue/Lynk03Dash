package com.lynk03.dash.ui.theme

import androidx.compose.ui.graphics.Color
import com.lynk03.dash.data.DashThemeMode

data class DashPalette(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val dialFace: Color,
    val border: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val needleColor: Color,
    val warning: Color,
    val danger: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val onPrimaryAccent: Color,
    val isLight: Boolean,
    val stripeColors: List<Color> = emptyList(),
)

/**
 * Curated 8-theme palette inspired by top community favorites (酷安 / 懂车帝 / Reddit)
 * and open-source cluster repositories (`ALMSTRA/idv7lol`, `zakwakian/obd2-reader`).
 */
fun paletteFor(mode: DashThemeMode): DashPalette = when (mode) {
    // 1. Porsche 911/GT3 ceramic white dial + Guards Red needle (default)
    DashThemeMode.PORSCHE_WHITE -> DashPalette(
        background = Color(0xFFF1F3F6),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFE7EBF1),
        dialFace = Color(0xFFFFFFFF),
        border = Color(0xFFCBD2DD),
        primaryAccent = Color(0xFFD91E18),
        secondaryAccent = Color(0xFF1F2937),
        needleColor = Color(0xFFDC2626),
        warning = Color(0xFFD97706),
        danger = Color(0xFFDC2626),
        textPrimary = Color(0xFF0F172A),
        textMuted = Color(0xFF475569),
        onPrimaryAccent = Color.White,
        isLight = true,
    )
    // 2. Classic Night Performance: matte obsidian black dial + Guards Red needle (user request & #1 night favorite)
    DashThemeMode.BLACK_RED_CLASSIC -> DashPalette(
        background = Color(0xFF050608),
        surface = Color(0xFF0D1016),
        surfaceElevated = Color(0xFF161B24),
        dialFace = Color(0xFF07090D),
        border = Color(0xFF28303E),
        primaryAccent = Color(0xFFEF233C),
        secondaryAccent = Color(0xFFE2E8F0),
        needleColor = Color(0xFFFF2A3C),
        warning = Color(0xFFF59E0B),
        danger = Color(0xFFFF1F3D),
        textPrimary = Color(0xFFF8FAFC),
        textMuted = Color(0xFF94A3B8),
        onPrimaryAccent = Color.White,
        isLight = false,
    )
    // 3. Touring monochrome: ceramic white dial + jet-black precision needle
    DashThemeMode.WHITE_BLACK_CLASSIC -> DashPalette(
        background = Color(0xFFF4F6F9),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFE9EDF3),
        dialFace = Color(0xFFFFFFFF),
        border = Color(0xFFCBD5E1),
        primaryAccent = Color(0xFF0F172A),
        secondaryAccent = Color(0xFFDC2626),
        needleColor = Color(0xFF0F172A),
        warning = Color(0xFFD97706),
        danger = Color(0xFFDC2626),
        textPrimary = Color(0xFF0F172A),
        textMuted = Color(0xFF475569),
        onPrimaryAccent = Color.White,
        isLight = true,
    )
    // 4. Lynk & Co 03+ Track Mode: dark slate + racing red + cyan shift accent
    DashThemeMode.LYNK_SPORT -> DashPalette(
        background = Color(0xFF07090E),
        surface = Color(0xFF111622),
        surfaceElevated = Color(0xFF171E2E),
        dialFace = Color(0xFF0B0F18),
        border = Color(0xFF28324A),
        primaryAccent = Color(0xFFFF3B30),
        secondaryAccent = Color(0xFF38BDF8),
        needleColor = Color(0xFFFF3B30),
        warning = Color(0xFFF59E0B),
        danger = Color(0xFFFF2D55),
        textPrimary = Color(0xFFF8FAFC),
        textMuted = Color(0xFF8B99B5),
        onPrimaryAccent = Color.White,
        isLight = false,
    )
    // 5. Lexus LFA moving-ring homage: brushed titanium + ice-white/crimson shift halo
    DashThemeMode.LEXUS_LFA -> DashPalette(
        background = Color(0xFF06080C),
        surface = Color(0xFF0E121A),
        surfaceElevated = Color(0xFF1B2230),
        dialFace = Color(0xFF090C12),
        border = Color(0xFF3B4659),
        primaryAccent = Color(0xFFE5E7EB),
        secondaryAccent = Color(0xFFEF4444),
        needleColor = Color(0xFFEF4444),
        warning = Color(0xFFF59E0B),
        danger = Color(0xFFFF1E27),
        textPrimary = Color(0xFFFFFFFF),
        textMuted = Color(0xFF9CA3AF),
        onPrimaryAccent = Color(0xFF090C12),
        isLight = false,
    )
    // 6. Audi Virtual Cockpit inspiration: graphite dark + electric ice-blue/amber telemetry
    DashThemeMode.AUDI_VIRTUAL -> DashPalette(
        background = Color(0xFF070A10),
        surface = Color(0xFF101622),
        surfaceElevated = Color(0xFF182233),
        dialFace = Color(0xFF0B1019),
        border = Color(0xFF293850),
        primaryAccent = Color(0xFF38BDF8),
        secondaryAccent = Color(0xFFF43F5E),
        needleColor = Color(0xFFF43F5E),
        warning = Color(0xFFFBBF24),
        danger = Color(0xFFFB7185),
        textPrimary = Color(0xFFF8FAFC),
        textMuted = Color(0xFF8FA3BF),
        onPrimaryAccent = Color(0xFF07131E),
        isLight = false,
    )
    // 7. BMW M Motorsport inspiration (from ALMSTRA/idv7lol & classic E46 M3 clarity)
    DashThemeMode.BMW_M_SPORT -> DashPalette(
        background = Color(0xFF06090F),
        surface = Color(0xFF0F141F),
        surfaceElevated = Color(0xFF182032),
        dialFace = Color(0xFF0A0E17),
        border = Color(0xFF2B364C),
        primaryAccent = Color(0xFF00A0E9),
        secondaryAccent = Color(0xFFE30613),
        needleColor = Color(0xFFFF4D2E),
        warning = Color(0xFFF59E0B),
        danger = Color(0xFFE30613),
        textPrimary = Color(0xFFF8FAFC),
        textMuted = Color(0xFF94A3B8),
        onPrimaryAccent = Color.White,
        isLight = false,
        stripeColors = listOf(Color(0xFF00A0E9), Color(0xFF2E3192), Color(0xFFE30613)),
    )
    // 8. British Racing Green heritage (from zakwakian/obd2-reader community favorite)
    DashThemeMode.BRITISH_RACING -> DashPalette(
        background = Color(0xFF071A14),
        surface = Color(0xFF0D2820),
        surfaceElevated = Color(0xFF14382D),
        dialFace = Color(0xFF0A211A),
        border = Color(0xFF2E5949),
        primaryAccent = Color(0xFFD9B44A),
        secondaryAccent = Color(0xFFDC2626),
        needleColor = Color(0xFFE63946),
        warning = Color(0xFFEAB308),
        danger = Color(0xFFEF4444),
        textPrimary = Color(0xFFFAF3E0),
        textMuted = Color(0xFFA7BFA9),
        onPrimaryAccent = Color(0xFF0A1F18),
        isLight = false,
    )
}
