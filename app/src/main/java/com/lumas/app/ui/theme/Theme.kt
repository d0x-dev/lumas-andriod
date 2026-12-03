package com.lumas.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class LumasPalette(
    val app: Color,
    val sidebar: Color,
    val panel: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceSoft: Color,
    val line: Color,
    val lineStrong: Color,
    val text: Color,
    val textSoft: Color,
    val muted: Color,
    val dim: Color,
    val accent: Color,
    val accentStrong: Color,
    val accentInk: Color,
    val danger: Color,
    val warning: Color
)

val LumasDarkPalette = LumasPalette(
    app = Color(0xFF1D1D1C),
    sidebar = Color(0xFF161615),
    panel = Color(0xFF1E1E1D),
    surface = Color(0xFF262625),
    surfaceRaised = Color(0xFF323231),
    surfaceSoft = Color(0xFF222221),
    line = Color(0xFF323231),
    lineStrong = Color(0xFF454544),
    text = Color(0xFFECECEB),
    textSoft = Color(0xFFCCCAC9),
    muted = Color(0xFFA09F9B),
    dim = Color(0xFF868581),
    accent = Color(0xFFC4A6EF),
    accentStrong = Color(0xFFB081F5),
    accentInk = Color(0xFF27212D),
    danger = Color(0xFFE5A19C),
    warning = Color(0xFFE6B984)
)

val LumasLightPalette = LumasPalette(
    app = Color(0xFFFAFAF9),
    sidebar = Color(0xFFF1F1EF),
    panel = Color(0xFFF6F6F4),
    surface = Color(0xFFEFEFED),
    surfaceRaised = Color(0xFFE5E4E2),
    surfaceSoft = Color(0xFFF4F4F2),
    line = Color(0xFFDEDEDB),
    lineStrong = Color(0xFFC8C7C4),
    text = Color(0xFF262624),
    textSoft = Color(0xFF474744),
    muted = Color(0xFF63635F),
    dim = Color(0xFF74746F),
    accent = Color(0xFF7650AA),
    accentStrong = Color(0xFF6D43AA),
    accentInk = Color(0xFFF5EFFE),
    danger = Color(0xFF943C3B),
    warning = Color(0xFF885722)
)

val LocalLumasPalette = staticCompositionLocalOf { LumasDarkPalette }

@Composable
fun LumasTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) LumasDarkPalette else LumasLightPalette
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.accentInk,
            secondary = palette.accentStrong,
            background = palette.app,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surfaceRaised,
            onSurfaceVariant = palette.textSoft,
            outline = palette.line,
            outlineVariant = palette.lineStrong,
            error = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.accentInk,
            secondary = palette.accentStrong,
            background = palette.app,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surfaceRaised,
            onSurfaceVariant = palette.textSoft,
            outline = palette.line,
            outlineVariant = palette.lineStrong,
            error = palette.danger
        )
    }

    CompositionLocalProvider(LocalLumasPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
