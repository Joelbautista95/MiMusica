package com.joel.mimusica.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Paleta minimalista: blanco, negro y un solo rojo de acento.
val Red = Color(0xFFD7192F)
private val RedNight = Color(0xFFEF3B4F)

private val LightColors = lightColorScheme(
    primary = Red,
    onPrimary = Color.White,
    background = Color.White,
    onBackground = Color(0xFF111111),
    surface = Color.White,
    onSurface = Color(0xFF111111),
    surfaceVariant = Color(0xFFF4F4F4),
    onSurfaceVariant = Color(0xFF6B6B6B),
    outlineVariant = Color(0xFFECECEC),
    surfaceContainerLow = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = RedNight,
    onPrimary = Color.White,
    background = Color(0xFF111111),
    onBackground = Color(0xFFF3F3F3),
    surface = Color(0xFF111111),
    onSurface = Color(0xFFF3F3F3),
    surfaceVariant = Color(0xFF1E1E1E),
    onSurfaceVariant = Color(0xFFA3A3A3),
    outlineVariant = Color(0xFF2A2A2A),
    surfaceContainerLow = Color(0xFF161616),
)

@Composable
fun MiMusicaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
