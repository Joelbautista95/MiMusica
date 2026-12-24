package com.joel.mimusica.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val Ink = Color(0xFF111111)
private val Paper = Color(0xFFF3F2EF)
private val LogoRed = Color(0xFFD7192F)

/** Ángulo que gira sin parar mientras [spinning] es true y se queda quieto en pausa. */
@Composable
private fun rememberSpin(spinning: Boolean, msPerTurn: Int): Float {
    val angle = remember { Animatable(0f) }
    LaunchedEffect(spinning) {
        while (spinning) {
            if (angle.value > 3600f) angle.snapTo(angle.value % 360f)
            angle.animateTo(angle.value + 360f, tween(msPerTurn, easing = LinearEasing))
        }
    }
    return angle.value
}

/** Logo de Disco: vinil girando con la J como brazo del tocadiscos. */
@Composable
fun DiscLogo(size: Dp, spinning: Boolean = true) {
    val deg = rememberSpin(spinning, 2400)
    Canvas(Modifier.size(size).semantics { contentDescription = "Logo de Disco" }) {
        val u = this.size.minDimension / 100f
        fun o(x: Float, y: Float) = Offset(x * u, y * u)
        drawRoundRect(Paper, cornerRadius = CornerRadius(24 * u, 24 * u))
        rotate(deg, pivot = o(48f, 54f)) {
            drawCircle(Ink, 30 * u, o(48f, 54f))
            drawCircle(Color.White.copy(alpha = 0.16f), 24 * u, o(48f, 54f), style = Stroke(1 * u))
            drawCircle(Color.White.copy(alpha = 0.16f), 18 * u, o(48f, 54f), style = Stroke(1 * u))
            drawArc(
                Color.White.copy(alpha = 0.55f), -90f, 60f, false,
                topLeft = o(22f, 28f), size = Size(52 * u, 52 * u), style = Stroke(2.4f * u, cap = StrokeCap.Round),
            )
            drawCircle(LogoRed, 11 * u, o(48f, 54f))
            drawCircle(Color.White, 1.8f * u, o(48f, 45.5f))
        }
        val arm = Path().apply {
            moveTo(82 * u, 14 * u)
            lineTo(82 * u, 46 * u)
            arcTo(Rect(64 * u, 37 * u, 82 * u, 55 * u), 0f, 180f, false)
        }
        drawPath(arm, Ink, style = Stroke(7 * u, cap = StrokeCap.Round))
        drawCircle(Ink, 5.5f * u, o(82f, 14f))
    }
}

private fun DrawScope.vinyl(label: Color, deg: Float) {
    val r = size.minDimension / 2f
    val c = Offset(size.width / 2f, size.height / 2f)
    rotate(deg, pivot = c) {
        drawCircle(Color(0xFF0A0A0A), r, c)
        listOf(0.87f, 0.75f, 0.63f, 0.51f).forEach {
            drawCircle(Color.White.copy(alpha = 0.07f), r * it, c, style = Stroke(r * 0.014f))
        }
        drawArc(
            Color.White.copy(alpha = 0.22f), -90f, 60f, false,
            topLeft = Offset(c.x - r * 0.87f, c.y - r * 0.87f), size = Size(r * 1.74f, r * 1.74f),
            style = Stroke(r * 0.04f, cap = StrokeCap.Round),
        )
        drawCircle(label, r * 0.34f, c)
        drawCircle(Color.White, r * 0.027f, Offset(c.x, c.y - r * 0.22f))
        drawCircle(Color(0xFF0A0A0A), r * 0.04f, c)
    }
}

/** Vinil grande de la pantalla Reproduciendo; gira mientras suena. */
@Composable
fun SpinningVinyl(modifier: Modifier, spinning: Boolean, label: Color) {
    val deg = rememberSpin(spinning, 4000)
    Canvas(modifier) { vinyl(label, deg) }
}

/** Botón redondo del centro de la barra: un disco que gira y abre el reproductor. */
@Composable
fun CenterDisc(spinning: Boolean, ring: Color, red: Color, description: String, onClick: () -> Unit) {
    val deg = rememberSpin(spinning, 3000)
    Box(
        Modifier
            .size(72.dp)
            .shadow(12.dp, CircleShape, ambientColor = red, spotColor = red)
            .clip(CircleShape)
            .background(red)
            .border(4.dp, ring, CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(54.dp)) { vinyl(red, deg) }
    }
}

// ---------- Íconos del menú (dibujados para Disco) ----------

enum class NavIcon { Inicio, Buscar, Biblioteca, Ajustes }

private fun paths(kind: NavIcon): Pair<List<String>, List<String>> = when (kind) {
    // (trazos, círculos rellenos con el color de fondo)
    NavIcon.Inicio -> listOf(
        "M3.5 10.5L12 4l8.5 6.5V20a1 1 0 0 1-1 1h-15a1 1 0 0 1-1-1z",
        "M8.8 15a3.2 3.2 0 1 0 6.4 0a3.2 3.2 0 1 0 -6.4 0",
    ) to emptyList()
    NavIcon.Buscar -> listOf(
        "M3.5 10.5a7 7 0 1 0 14 0a7 7 0 1 0 -14 0",
        "M20 20l-4.5-4.5",
        "M9.5 13V8.2l3-0.7v4.3",
    ) to emptyList()
    NavIcon.Biblioteca -> listOf(
        "M4.5 5h8a1.5 1.5 0 0 1 1.5 1.5v11a1.5 1.5 0 0 1 -1.5 1.5h-8A1.5 1.5 0 0 1 3 17.5v-11A1.5 1.5 0 0 1 4.5 5z",
        "M14 7.2a5.5 5.5 0 1 1 0 9.6",
        "M15.3 12a1.2 1.2 0 1 0 2.4 0a1.2 1.2 0 1 0 -2.4 0",
    ) to emptyList()
    NavIcon.Ajustes -> listOf("M6 4v16M12 4v16M18 4v16") to listOf(
        "M3.8 9a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0",
        "M9.8 15a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0",
        "M15.8 7a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0",
    )
}

@Composable
fun NavGlyph(kind: NavIcon, color: Color, background: Color, bold: Boolean) {
    val vector = remember(kind, color, background, bold) {
        val (strokes, knobs) = paths(kind)
        val b = ImageVector.Builder(
            defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
        )
        strokes.forEach { d ->
            b.addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                fill = null,
                stroke = SolidColor(color),
                strokeLineWidth = if (bold) 2.1f else 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        knobs.forEach { d ->
            b.addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                fill = SolidColor(background),
                stroke = SolidColor(color),
                strokeLineWidth = if (bold) 2.1f else 1.9f,
            )
        }
        b.build()
    }
    Image(rememberVectorPainter(vector), contentDescription = null, modifier = Modifier.size(24.dp))
}

/** Barra de avance delgada: línea roja, bolita que crece al arrastrar. Toca o arrastra para adelantar. */
@Composable
fun SeekBar(
    progress: Float,
    active: Color,
    track: Color,
    onSeekStart: () -> Unit = {},
    onSeek: (Float) -> Unit,
    onSeekEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Siempre usa la canción actual, aunque cambie mientras la barra está en pantalla.
    val seek by androidx.compose.runtime.rememberUpdatedState(onSeek)
    val seekStart by androidx.compose.runtime.rememberUpdatedState(onSeekStart)
    val seekEnd by androidx.compose.runtime.rememberUpdatedState(onSeekEnd)
    var dragging by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val knob by androidx.compose.animation.core.animateDpAsState(if (dragging) 11.dp else 7.dp, label = "knob")
    val line by androidx.compose.animation.core.animateDpAsState(if (dragging) 6.dp else 4.dp, label = "line")
    Canvas(
        modifier
            .fillMaxWidth()
            .height(32.dp)
            .semantics { contentDescription = "Avance de la canción" }
            .pointerInput(Unit) {
                // Un solo gesto: tocar o arrastrar mueve la bolita; al soltar se adelanta la canción.
                awaitEachGesture {
                    val down = awaitFirstDown()
                    dragging = true
                    seekStart()
                    seek((down.position.x / size.width).coerceIn(0f, 1f))
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        seek((change.position.x / size.width).coerceIn(0f, 1f))
                        change.consume()
                    }
                    dragging = false
                    seekEnd()
                }
            },
    ) {
        val r = knob.toPx()
        val y = size.height / 2f
        val start = r
        val end = size.width - r
        val x = start + (end - start) * progress.coerceIn(0f, 1f)
        val w = line.toPx()
        drawLine(track, Offset(start, y), Offset(end, y), strokeWidth = w, cap = StrokeCap.Round)
        drawLine(active, Offset(start, y), Offset(x, y), strokeWidth = w, cap = StrokeCap.Round)
        drawCircle(active, r, Offset(x, y))
    }
}

