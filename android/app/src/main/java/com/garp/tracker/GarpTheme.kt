package com.garp.tracker

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

data class GarpColors(
    val dark: Boolean,
    val paper: Color,
    val paper2: Color,
    val card: Color,
    val ink: Color,
    val ink2: Color,
    val ink3: Color,
    val line: Color,
    val line2: Color,
    val green: Color,
    val greenSoft: Color,
    val red: Color,
    val redSoft: Color,
    val amber: Color,
    val amberSoft: Color,
    val blue: Color,
    val blueSoft: Color,
    val purple: Color,
    val onRed: Color,
    val onInkAccent: Color,
    val mapCasing: Color,
    val mapBg: Color,
)

val LightGarpColors = GarpColors(
    dark = false,
    paper = Color(0xFFF3EDE0),
    paper2 = Color(0xFFE9E1CF),
    card = Color(0xFFFBF7EC),
    ink = Color(0xFF1B1712),
    ink2 = Color(0xFF4B4235),
    ink3 = Color(0xFF7C705D),
    line = Color(0x241B1712),
    line2 = Color(0x571B1712),
    green = Color(0xFF0E7A4E),
    greenSoft = Color(0xFFDCE8D6),
    red = Color(0xFFC93F1B),
    redSoft = Color(0xFFF4D8CD),
    amber = Color(0xFFA86C08),
    amberSoft = Color(0xFFF1E0B8),
    blue = Color(0xFF2B5EA8),
    blueSoft = Color(0xFFD8E1EF),
    purple = Color(0xFF6B4FA3),
    onRed = Color(0xFFFFF6EE),
    onInkAccent = Color(0xFF7FD6A8),
    mapCasing = Color(0xFFFBF7EC),
    mapBg = Color(0xFFEFE8D8),
)

val DarkGarpColors = GarpColors(
    dark = true,
    paper = Color(0xFF15120E),
    paper2 = Color(0xFF1D1913),
    card = Color(0xFF221D16),
    ink = Color(0xFFF3EAD8),
    ink2 = Color(0xFFC8BCA5),
    ink3 = Color(0xFF91846E),
    line = Color(0x24F3EAD8),
    line2 = Color(0x57F3EAD8),
    green = Color(0xFF5BC98F),
    greenSoft = Color(0x295BC98F),
    red = Color(0xFFF07B57),
    redSoft = Color(0x29F07B57),
    amber = Color(0xFFE5AE4C),
    amberSoft = Color(0x29E5AE4C),
    blue = Color(0xFF84ABE8),
    blueSoft = Color(0x2984ABE8),
    purple = Color(0xFFB49CE8),
    onRed = Color(0xFF1D0F09),
    onInkAccent = Color(0xFF0B6A43),
    mapCasing = Color(0xFF15120E),
    mapBg = Color(0xFF12100C),
)

val LocalGarpColors = staticCompositionLocalOf { LightGarpColors }

val GarpDisplay = FontFamily(
    Font(R.font.bricolage_regular, FontWeight.W400),
    Font(R.font.bricolage_semibold, FontWeight.W600),
    Font(R.font.bricolage_bold, FontWeight.W700),
    Font(R.font.bricolage_extrabold, FontWeight.W800),
)

val GarpMono = FontFamily(
    Font(R.font.dm_mono_regular, FontWeight.W400),
    Font(R.font.dm_mono_medium, FontWeight.W500),
)

fun garpMaterialScheme(c: GarpColors): ColorScheme {
    return if (c.dark) {
        darkColorScheme(
            primary = c.green,
            onPrimary = c.paper,
            primaryContainer = c.greenSoft,
            onPrimaryContainer = c.ink,
            secondary = c.blue,
            onSecondary = c.paper,
            background = c.paper,
            onBackground = c.ink,
            surface = c.card,
            onSurface = c.ink,
            surfaceVariant = c.paper2,
            onSurfaceVariant = c.ink2,
            outline = c.ink3,
            error = c.red,
            onError = c.onRed,
        )
    } else {
        lightColorScheme(
            primary = c.green,
            onPrimary = c.paper,
            primaryContainer = c.greenSoft,
            onPrimaryContainer = c.ink,
            secondary = c.blue,
            onSecondary = c.paper,
            background = c.paper,
            onBackground = c.ink,
            surface = c.card,
            onSurface = c.ink,
            surfaceVariant = c.paper2,
            onSurfaceVariant = c.ink2,
            outline = c.ink3,
            error = c.red,
            onError = c.onRed,
        )
    }
}

fun parseHexColor(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    Color(0xFF0E7A4E)
}
