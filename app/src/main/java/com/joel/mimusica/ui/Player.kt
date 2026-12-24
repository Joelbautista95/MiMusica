package com.joel.mimusica.ui

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import com.joel.mimusica.CoverTint
import com.joel.mimusica.Covers

/** Colores de la portada; null mientras no haya portada. Guarda los anteriores hasta tener los nuevos. */
@Composable
fun rememberCoverTint(uri: Uri?): CoverTint? {
    val context = LocalContext.current.applicationContext
    var tint by remember { mutableStateOf<CoverTint?>(null) }
    LaunchedEffect(uri) { tint = uri?.let { Covers.tint(context, it) } }
    return tint
}

/** Pinta el reproductor con los colores de la portada (o con el tema normal si no hay). */
@Composable
fun PlayerTheme(tint: CoverTint?, content: @Composable (Brush) -> Unit) {
    val base = MaterialTheme.colorScheme
    val fade = tween<Color>(600)
    val top by animateColorAsState(tint?.let { Color(it.top) } ?: base.background, fade, label = "top")
    val mid by animateColorAsState(tint?.let { Color(it.mid) } ?: base.background, fade, label = "mid")
    val bottom by animateColorAsState(tint?.let { Color(it.bottom) } ?: base.background, fade, label = "bottom")
    val accent by animateColorAsState(tint?.let { Color(it.accent) } ?: base.primary, fade, label = "accent")
    val ink = Color(0xFFF7F5F7)
    val scheme = if (tint == null) base else base.copy(
        primary = accent,
        onPrimary = Color(tint.onAccent),
        background = bottom,
        onBackground = ink,
        onSurface = ink,
        onSurfaceVariant = Color(tint.muted),
        surfaceVariant = Color.White.copy(alpha = 0.10f),
        outlineVariant = Color.White.copy(alpha = 0.20f),
        primaryContainer = accent.copy(alpha = 0.20f),
    )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalContentColor provides scheme.onBackground) {
            content(Brush.verticalGradient(listOf(top, mid, bottom)))
        }
    }
}

/** Vinil grande con la portada al centro; gira mientras suena. */
@Composable
fun CoverVinyl(modifier: Modifier, art: Uri?, spinning: Boolean, label: Color) {
    val angle = remember { Animatable(0f) }
    LaunchedEffect(spinning) {
        while (spinning) {
            if (angle.value >= 360f) angle.snapTo(angle.value % 360f)
            angle.animateTo(angle.value + 360f, tween(9000, easing = LinearEasing))
        }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(Color(0xFF0B0B0C), r, c)
            for (i in 0..20) {
                drawCircle(
                    Color.White.copy(alpha = if (i % 5 == 0) 0.10f else 0.055f),
                    r * (0.44f + i * 0.0265f), c, style = Stroke(r * 0.006f),
                )
            }
            // Brillo fijo, como luz sobre el vinil.
            val shine = Color.White.copy(alpha = 0.13f)
            drawCircle(
                Brush.sweepGradient(
                    0f to shine, 0.09f to Color.Transparent, 0.41f to Color.Transparent, 0.5f to shine,
                    0.59f to Color.Transparent, 0.91f to Color.Transparent, 1f to shine, center = c,
                ),
                r, c,
            )
        }
        Box(
            Modifier.fillMaxSize(0.4f).graphicsLayer { rotationZ = angle.value }.clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(label)
                drawCircle(Color.White, size.minDimension * 0.035f, Offset(size.width / 2f, size.height * 0.18f))
            }
            if (art != null) AsyncImage(
                model = art, contentDescription = "Portada de la canción",
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
        }
        Canvas(Modifier.fillMaxSize(0.035f)) { drawCircle(Color(0xFF0B0B0C)) }
    }
}
