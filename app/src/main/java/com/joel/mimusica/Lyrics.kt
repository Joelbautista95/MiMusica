package com.joel.mimusica

import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

/** Una letra encontrada en internet. */
data class LyricHit(val title: String, val artist: String, val duration: Long, val plain: String?, val synced: String?) {
    val text: String get() = synced ?: plain ?: ""
}

/** Busca letras en LRCLIB, un catálogo libre. Solo se envía el texto de búsqueda. */
object Lyrics {
    /** Lanza un error si no hay internet. */
    fun search(query: String, duration: Long): List<LyricHit> {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val c = URL("https://lrclib.net/api/search?q=$q").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "Disco/1.9 (https://github.com/Joelbautista95/MiMusica)")
        try {
            if (c.responseCode != 200) throw java.io.IOException("HTTP ${c.responseCode}")
            val arr = JSONArray(c.inputStream.use { it.readBytes().decodeToString() })
            val out = ArrayList<LyricHit>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                fun str(k: String) = if (o.isNull(k)) null else o.optString(k).takeIf { it.isNotBlank() }
                val hit = LyricHit(
                    str("trackName") ?: continue, str("artistName") ?: "", (o.optDouble("duration", 0.0) * 1000).toLong(),
                    str("plainLyrics"), str("syncedLyrics"),
                )
                if (hit.text.isNotEmpty()) out += hit
            }
            // Primero las que traen tiempos y duran lo mismo que tu archivo.
            return out.sortedWith(compareBy({ it.synced == null }, { if (duration > 0) abs(it.duration - duration) else 0L })).take(20)
        } finally {
            c.disconnect()
        }
    }

    private fun norm(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("[^\\p{L}\\p{N}]"), "")

    /** La letra con tiempos que coincide de verdad: título, artista y duración. */
    fun sure(song: Song): String? {
        val title = norm(song.title.replace(Regex("""[(\[][^)\]]*[)\]]"""), " ").ifBlank { song.title })
        val artist = norm(song.artist.split(Regex("[,&]| feat| ft", RegexOption.IGNORE_CASE)).first())
        if (title.isEmpty() || artist.isEmpty()) return null
        return search(Covers.queryFor(song), song.duration).firstOrNull { h ->
            val t = norm(h.title)
            val a = norm(h.artist)
            h.synced != null && t.isNotEmpty() && a.isNotEmpty() && (song.duration <= 0 || abs(h.duration - song.duration) <= 4000) &&
                (t in title || title in t) && (a in artist || artist in a)
        }?.synced
    }

    /** 61230 -> "[01:01.23]" */
    fun stamp(ms: Long): String =
        String.format(Locale.US, "[%02d:%02d.%02d]", ms / 60_000, ms / 1000 % 60, ms % 1000 / 10)
}
