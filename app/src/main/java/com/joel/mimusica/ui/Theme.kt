package com.joel.mimusica.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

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

/** theme: "auto" (sigue al teléfono), "light" o "dark". */
@Composable
fun isDark(theme: String): Boolean = when (theme) {
    "light" -> false
    "dark" -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun MiMusicaTheme(theme: String = "auto", content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isDark(theme)) DarkColors else LightColors,
        content = content,
    )
}
