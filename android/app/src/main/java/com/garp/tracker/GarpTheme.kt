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
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val track: Color,
    val ink: Color,
    val slate: Color,
    val muted: Color,
    val faint: Color,
    val border: Color,
    val borderSoft: Color,
    val green: Color,
    val greenDark: Color,
    val greenTint: Color,
    val onGreen: Color,
    val mint: Color,
    val orange: Color,
    val orangeTint: Color,
    val orangeInk: Color,
    val coral: Color,
    val coralTint: Color,
    val coralInk: Color,
    val sunflower: Color,
    val blue: Color,
    val blueTint: Color,
    val mapCasing: Color,
    val mapDash: Color,
    val mapBg: Color,
)

val LightGarpColors = GarpColors(
    dark = false,
    bg = Color(0xFFF1F3F5),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF5F6F8),
    track = Color(0xFFE9EDF2),
    ink = Color(0xFF161A1D),
    slate = Color(0xFF383E43),
    muted = Color(0xFF697078),
    faint = Color(0xFF9AA1A9),
    border = Color(0xFFE5E9F0),
    borderSoft = Color(0xFFF0F2F5),
    green = Color(0xFF00B14F),
    greenDark = Color(0xFF00804A),
    greenTint = Color(0xFFE6F8EE),
    onGreen = Color(0xFFFFFFFF),
    mint = Color(0xFFCCEFDC),
    orange = Color(0xFFF38522),
    orangeTint = Color(0xFFFEF1E4),
    orangeInk = Color(0xFFC46A0E),
    coral = Color(0xFFEE6352),
    coralTint = Color(0xFFFDECEA),
    coralInk = Color(0xFFC9473A),
    sunflower = Color(0xFFF7C942),
    blue = Color(0xFF2F6FED),
    blueTint = Color(0xFFEAF1FE),
    mapCasing = Color(0xFFFFFFFF),
    mapDash = Color(0xFFFFFFFF),
    mapBg = Color(0xFFF0F1F3),
)

val DarkGarpColors = GarpColors(
    dark = true,
    bg = Color(0xFF0E1216),
    surface = Color(0xFF14191F),
    surface2 = Color(0xFF1A2027),
    track = Color(0xFF232A33),
    ink = Color(0xFFF2F5F8),
    slate = Color(0xFFCBD2DA),
    muted = Color(0xFF8B949E),
    faint = Color(0xFF5E6771),
    border = Color(0xFF262D36),
    borderSoft = Color(0xFF1E252D),
    green = Color(0xFF00C15A),
    greenDark = Color(0xFF5BE38F),
    greenTint = Color(0xFF1B3A2A),
    onGreen = Color(0xFF06130C),
    mint = Color(0xFF1F4A32),
    orange = Color(0xFFF38522),
    orangeTint = Color(0xFF3A2A1A),
    orangeInk = Color(0xFFFFA94D),
    coral = Color(0xFFEE6352),
    coralTint = Color(0xFF3A2220),
    coralInk = Color(0xFFFF8A7A),
    sunflower = Color(0xFFF7C942),
    blue = Color(0xFF6EA0FF),
    blueTint = Color(0xFF1B2A45),
    mapCasing = Color(0xFF0E1216),
    mapDash = Color(0xFFE6FFF0),
    mapBg = Color(0xFF14181D),
)

val LocalGarpColors = staticCompositionLocalOf { LightGarpColors }

val GarpDisplay = FontFamily(
    Font(R.font.inter_regular, FontWeight.W400),
    Font(R.font.inter_medium, FontWeight.W500),
    Font(R.font.inter_semibold, FontWeight.W600),
    Font(R.font.inter_bold, FontWeight.W700),
    Font(R.font.inter_extrabold, FontWeight.W800),
)

val GarpMono = FontFamily(
    Font(R.font.jbmono_medium, FontWeight.W500),
    Font(R.font.jbmono_semibold, FontWeight.W600),
    Font(R.font.jbmono_bold, FontWeight.W700),
)

fun garpMaterialScheme(c: GarpColors): ColorScheme {
    return if (c.dark) {
        darkColorScheme(
            primary = c.green,
            onPrimary = c.onGreen,
            primaryContainer = c.greenTint,
            onPrimaryContainer = c.ink,
            secondary = c.blue,
            onSecondary = Color.White,
            background = c.bg,
            onBackground = c.ink,
            surface = c.surface,
            onSurface = c.ink,
            surfaceVariant = c.surface2,
            onSurfaceVariant = c.muted,
            outline = c.border,
            error = c.coral,
            onError = Color.White,
        )
    } else {
        lightColorScheme(
            primary = c.green,
            onPrimary = c.onGreen,
            primaryContainer = c.greenTint,
            onPrimaryContainer = c.ink,
            secondary = c.blue,
            onSecondary = Color.White,
            background = c.bg,
            onBackground = c.ink,
            surface = c.surface,
            onSurface = c.ink,
            surfaceVariant = c.surface2,
            onSurfaceVariant = c.muted,
            outline = c.border,
            error = c.coral,
            onError = Color.White,
        )
    }
}

fun parseHexColor(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    Color(0xFF00B14F)
}
