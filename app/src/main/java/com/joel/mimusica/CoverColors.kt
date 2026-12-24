package com.joel.mimusica

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Colores del reproductor sacados de una portada (formato ARGB). */
data class CoverTint(val top: Int, val mid: Int, val bottom: Int, val accent: Int, val onAccent: Int, val muted: Int)

/** Elige el color que manda en la portada para el fondo y otro vivo para los botones. */
fun tintFromPixels(pixels: IntArray): CoverTint {
    val area = DoubleArray(24)   // cuánto espacio ocupa cada tono
    val vivid = DoubleArray(24)  // qué tan vivo es cada tono
    val satSum = DoubleArray(24)
    var colored = 0.0
    val hsv = FloatArray(3)
    for (p in pixels) {
        rgbToHsv(p, hsv)
        val s = hsv[1]
        val v = hsv[2]
        val weight = s.toDouble() * min(1f, v * 1.6f)
        if (s < 0.12f || v < 0.08f) continue
        val bin = (hsv[0] / 15f).toInt() % 24
        area[bin] += weight
        vivid[bin] += weight * s * v
        satSum[bin] += weight * s
        colored += weight
    }
    // Portada en blanco y negro: fondo gris oscuro y botones claros.
    if (colored < pixels.size * 0.04) {
        return CoverTint(
            hsvToRgb(0f, 0f, 0.24f), hsvToRgb(0f, 0f, 0.15f), hsvToRgb(0f, 0f, 0.05f),
            hsvToRgb(0f, 0f, 0.95f), hsvToRgb(0f, 0f, 0.08f), hsvToRgb(0f, 0f, 0.72f),
        )
    }
    fun around(a: DoubleArray, i: Int) = a[i] + 0.5 * (a[(i + 1) % 24] + a[(i + 23) % 24])
    val bg = (0 until 24).maxByOrNull { around(area, it) } ?: 0
    val acc = (0 until 24).filter { around(area, it) >= colored * 0.12 }.maxByOrNull { around(vivid, it) } ?: bg
    val bgHue = bg * 15f + 7.5f
    val accHue = acc * 15f + 7.5f
    val bgSat = (satSum[bg] / max(area[bg], 1e-6)).toFloat().coerceIn(0.35f, 0.72f)
    val accSat = (satSum[acc] / max(area[acc], 1e-6)).toFloat().coerceIn(0.42f, 0.68f)
    return CoverTint(
        top = hsvToRgb(bgHue, bgSat, 0.34f),
        mid = hsvToRgb(bgHue, bgSat, 0.21f),
        bottom = hsvToRgb(bgHue, bgSat * 0.8f, 0.07f),
        accent = hsvToRgb(accHue, accSat, 0.93f),
        onAccent = hsvToRgb(accHue, 0.7f, 0.13f),
        muted = hsvToRgb(bgHue, 0.12f, 0.80f),
    )
}

private fun rgbToHsv(c: Int, out: FloatArray) {
    val r = ((c shr 16) and 255) / 255f
    val g = ((c shr 8) and 255) / 255f
    val b = (c and 255) / 255f
    val mx = max(r, max(g, b))
    val mn = min(r, min(g, b))
    val d = mx - mn
    out[0] = when {
        d == 0f -> 0f
        mx == r -> (60f * ((g - b) / d) + 360f) % 360f
        mx == g -> 60f * ((b - r) / d) + 120f
        else -> 60f * ((r - g) / d) + 240f
    }
    out[1] = if (mx == 0f) 0f else d / mx
    out[2] = mx
}

private fun hsvToRgb(h: Float, s: Float, v: Float): Int {
    val c = v * s
    val x = c * (1 - abs((h / 60f) % 2f - 1))
    val m = v - c
    val (r, g, b) = when ((h / 60f).toInt() % 6) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    fun ch(f: Float) = ((f + m) * 255f + 0.5f).toInt().coerceIn(0, 255)
    return (255 shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
}
