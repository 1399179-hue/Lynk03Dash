package com.lynk03.dash.ui.theme

import androidx.compose.ui.graphics.Color
import com.lynk03.dash.data.DashThemeMode

data class DashPalette(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val warning: Color,
    val danger: Color,
    val textPrimary: Color,
    val textMuted: Color,
)

fun paletteFor(mode: DashThemeMode): DashPalette = when (mode) {
    DashThemeMode.LYNK_SPORT -> DashPalette(
        background = Color(0xFF07090E),
        surface = Color(0xFF111622),
        surfaceElevated = Color(0xFF171E2E),
        border = Color(0xFF28324A),
        primaryAccent = Color(0xFFFF3B30),
        secondaryAccent = Color(0xFF38BDF8),
        warning = Color(0xFFF59E0B),
        danger = Color(0xFFFF2D55),
        textPrimary = Color(0xFFF8FAFC),
        textMuted = Color(0xFF8B99B5),
    )
    DashThemeMode.NORDIC_MINIMAL -> DashPalette(
        background = Color(0xFF080D12),
        surface = Color(0xFF101923),
        surfaceElevated = Color(0xFF162230),
        border = Color(0xFF25374B),
        primaryAccent = Color(0xFF2DD4BF),
        secondaryAccent = Color(0xFF60A5FA),
        warning = Color(0xFFFBBF24),
        danger = Color(0xFFFB7185),
        textPrimary = Color(0xFFF1F5F9),
        textMuted = Color(0xFF7FA0BE),
    )
    DashThemeMode.TRACK_TELEMETRY -> DashPalette(
        background = Color(0xFF05070A),
        surface = Color(0xFF0E131B),
        surfaceElevated = Color(0xFF151C28),
        border = Color(0xFF233044),
        primaryAccent = Color(0xFFF97316),
        secondaryAccent = Color(0xFFA3E635),
        warning = Color(0xFFFACC15),
        danger = Color(0xFFEF4444),
        textPrimary = Color(0xFFF8FAFC),
        textMuted = Color(0xFF8CA0B8),
    )
}
