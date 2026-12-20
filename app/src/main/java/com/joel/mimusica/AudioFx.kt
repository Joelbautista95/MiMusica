package com.joel.mimusica

import android.media.audiofx.Equalizer

/** Ecualizador del sistema, conectado al reproductor (mismo proceso que la app). */
object AudioFx {
    private var eq: Equalizer? = null
    private var preset: Int = -1

    /** Nombres de los modos del ecualizador, en español cuando los conocemos. */
    var presetNames: List<String> = emptyList()
        private set

    private val es = mapOf(
        "Normal" to "Normal", "Classical" to "Clásica", "Dance" to "Baile", "Flat" to "Plano",
        "Folk" to "Folk", "Heavy Metal" to "Metal", "Hip Hop" to "Hip hop", "Jazz" to "Jazz",
        "Pop" to "Pop", "Rock" to "Rock",
    )

    fun attach(sessionId: Int, savedPreset: Int) {
        preset = savedPreset
        try {
            eq?.release()
            eq = Equalizer(0, sessionId).also { e ->
                presetNames = (0 until e.numberOfPresets).map { i ->
                    val n = e.getPresetName(i.toShort())
                    es[n] ?: n
                }
                apply(e)
            }
        } catch (_: Exception) {
            eq = null
        }
    }

    fun setPreset(index: Int) {
        preset = index
        eq?.let { apply(it) }
    }

    private fun apply(e: Equalizer) {
        try {
            if (preset < 0 || preset >= e.numberOfPresets) {
                e.enabled = false
            } else {
                e.usePreset(preset.toShort())
                e.enabled = true
            }
        } catch (_: Exception) {
        }
    }

    fun release() {
        try { eq?.release() } catch (_: Exception) { }
        eq = null
    }
}
