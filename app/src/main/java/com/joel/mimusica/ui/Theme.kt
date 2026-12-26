package com.joel.mimusica.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

// Paleta de Disco: negro, blanco y un solo rojo de acento.
private val LightColors = lightColorScheme(
    primary = Color(0xFFD7192F),
    onPrimary = Color.White,
    background = Color.White,
    onBackground = Color(0xFF111111),
    surface = Color.White,
    onSurface = Color(0xFF111111),
    surfaceVariant = Color(0xFFF2F2F2),
    onSurfaceVariant = Color(0xFF6B6B6B),
    outlineVariant = Color(0xFFE6E6E6),
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF7F7F7),
    inverseSurface = Color(0xFF111111),
    inverseOnSurface = Color.White,
    primaryContainer = Color(0xFFFDE3E6),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFEF3B4F),
    onPrimary = Color.White,
    background = Color(0xFF111111),
    onBackground = Color(0xFFF3F3F3),
    surface = Color(0xFF111111),
    onSurface = Color(0xFFF3F3F3),
    surfaceVariant = Color(0xFF1E1E1E),
    onSurfaceVariant = Color(0xFFA3A3A3),
    outlineVariant = Color(0xFF262626),
    surfaceContainerLow = Color(0xFF1A1A1A),
    surfaceContainer = Color(0xFF1A1A1A),
    inverseSurface = Color(0xFFF3F3F3),
    inverseOnSurface = Color(0xFF111111),
    primaryContainer = Color(0xFF3A1218),
)

/** Un color para toda la app, en claro y en oscuro. */
class Palette(val key: String, val name: String, private val light: ColorScheme, private val dark: ColorScheme) {
    fun scheme(isDark: Boolean) = if (isDark) dark else light
}

/** Orden: fondo, texto, texto suave, superficie, barra, línea, acento, texto sobre el acento. */
private fun make(base: ColorScheme, vararg v: Long): ColorScheme {
    val (bg, ink, mut, soft, bar) = v.map { Color(it) }
    val line = Color(v[5])
    val accent = Color(v[6])
    return base.copy(
        primary = accent, onPrimary = Color(v[7]), background = bg, onBackground = ink, surface = bg, onSurface = ink,
        surfaceVariant = soft, onSurfaceVariant = mut, outlineVariant = line, surfaceContainerLow = bar, surfaceContainer = bar,
        surfaceContainerHigh = bar, inverseSurface = ink, inverseOnSurface = bg, primaryContainer = accent.copy(alpha = 0.18f).compositeOver(bg),
    )
}

val PALETTES = listOf(
    Palette("rojo", "Rojo Disco", LightColors, DarkColors),
    Palette(
        "noche", "Medianoche",
        make(LightColors, 0xFFF7F9FF, 0xFF0B1020, 0xFF55617D, 0xFFE6EDFC, 0xFFEDF2FE, 0xFFD3DEF5, 0xFF2563EB, 0xFFFFFFFF),
        make(DarkColors, 0xFF0B1020, 0xFFEEF2FF, 0xFF94A0BF, 0xFF18203A, 0xFF141B2E, 0xFF1F2845, 0xFF3B82F6, 0xFFFFFFFF),
    ),
    Palette(
        "menta", "Menta",
        make(LightColors, 0xFFF5FCFA, 0xFF0C1F1B, 0xFF4C6A64, 0xFFE0F1ED, 0xFFEAF6F3, 0xFFCCE4DE, 0xFF0F766E, 0xFFFFFFFF),
        make(DarkColors, 0xFF0C1413, 0xFFECFDF8, 0xFF93B3AD, 0xFF182624, 0xFF14201E, 0xFF1D2E2B, 0xFF14B8A6, 0xFF0C1413),
    ),
    Palette(
        "uva", "Uva",
        make(LightColors, 0xFFFBF8FF, 0xFF1E1030, 0xFF675880, 0xFFEDE3FC, 0xFFF4EDFE, 0xFFDDCFF3, 0xFF7E22CE, 0xFFFFFFFF),
        make(DarkColors, 0xFF120D1B, 0xFFF5F0FF, 0xFFAFA0C6, 0xFF22192F, 0xFF1C1528, 0xFF291F39, 0xFFA855F7, 0xFFFFFFFF),
    ),
    Palette(
        "tarde", "Atardecer",
        make(LightColors, 0xFFFFF9F5, 0xFF2A1710, 0xFF7A5D4F, 0xFFFCE7D9, 0xFFFEF0E7, 0xFFF2D6C3, 0xFFC2410C, 0xFFFFFFFF),
        make(DarkColors, 0xFF17100E, 0xFFFFF4EE, 0xFFBCA296, 0xFF291D18, 0xFF231915, 0xFF30231D, 0xFFF97316, 0xFF17100E),
    ),
    Palette(
        "vino", "Crema y vino",
        make(LightColors, 0xFFFBF6EE, 0xFF2A1A14, 0xFF6F5D52, 0xFFF0E6D8, 0xFFF6EEE2, 0xFFE5D8C6, 0xFF9F1239, 0xFFFFFFFF),
        make(DarkColors, 0xFF190F11, 0xFFFBF0EC, 0xFFC2A5A9, 0xFF2B1C20, 0xFF24171A, 0xFF352328, 0xFFE0466B, 0xFFFFFFFF),
    ),
)

fun paletteOf(key: String): Palette = PALETTES.find { it.key == key } ?: PALETTES[0]

/** theme: "auto" (sigue al teléfono), "light" o "dark". */
@Composable
fun isDark(theme: String): Boolean = when (theme) {
    "light" -> false
    "dark" -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun MiMusicaTheme(theme: String = "auto", color: String = "rojo", content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = paletteOf(color).scheme(isDark(theme)),
        content = content,
    )
}
