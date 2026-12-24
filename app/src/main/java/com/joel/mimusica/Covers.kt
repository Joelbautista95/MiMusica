package com.joel.mimusica

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/** Datos corregidos por ti para una canción (el archivo original no se toca). */
data class SongEdit(val title: String, val artist: String, val album: String, val art: String?)

fun Song.withEdit(e: SongEdit): Song = copy(
    title = e.title,
    artist = e.artist,
    album = e.album,
    albumId = if (e.album == album) albumId else -((e.album + "|" + e.artist).hashCode().toLong() and 0xFFFFFFFFL) - 1,
    artFile = e.art?.let { Uri.parse(it) } ?: artFile,
    edited = true,
)

/** Un resultado de la búsqueda en internet. */
data class CoverResult(
    val title: String,
    val artist: String,
    val album: String,
    val kind: String,
    val duration: Long,
    val thumb: String,
    val image: String,
)

object Covers {
    // ---------- Portada que viene dentro del archivo ----------

    private fun cacheDir(context: Context) = File(context.cacheDir, "portadas").apply { mkdirs() }
    private fun key(s: Song) = "m${s.id}_${s.dateAdded / 1000}"

    /** Pone la portada ya leída a cada canción. */
    fun attachCached(context: Context, songs: List<Song>): List<Song> {
        val dir = cacheDir(context)
        val names = dir.list()?.toHashSet() ?: hashSetOf()
        return songs.map { s ->
            val name = key(s) + ".jpg"
            if (s.artFile == null && name in names) s.copy(artFile = Uri.fromFile(File(dir, name))) else s
        }
    }

    /** Canciones a las que todavía no se les ha buscado portada dentro del archivo. */
    fun pending(context: Context, songs: List<Song>): List<Song> {
        val names = cacheDir(context).list()?.toHashSet() ?: hashSetOf()
        return songs.filter { !it.imported && key(it) + ".jpg" !in names && key(it) + ".none" !in names }
    }

    /** Lee la portada de un archivo y la guarda en chico. Devuelve true si había. */
    fun extract(context: Context, s: Song): Boolean {
        val dir = cacheDir(context)
        val r = MediaMetadataRetriever()
        val bytes = try {
            r.setDataSource(context, s.uri)
            r.embeddedPicture
        } catch (_: Exception) {
            null
        } finally {
            try { r.release() } catch (_: Exception) { }
        }
        val ok = bytes != null && try {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
            var sample = 1
            while (minOf(o.outWidth, o.outHeight) / (sample * 2) >= 600) sample *= 2
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            bmp != null && write(bmp, File(dir, key(s) + ".jpg"))
        } catch (_: Throwable) {
            false
        }
        if (!ok) try { File(dir, key(s) + ".none").createNewFile() } catch (_: Exception) { }
        return ok
    }

    private fun write(bmp: Bitmap, f: File): Boolean {
        val tmp = File(f.parentFile, f.name + ".tmp")
        val done = tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        return done && tmp.renameTo(f)
    }

    // ---------- Portada elegida por ti (galería o internet) ----------

    private fun editDir(context: Context) = File(context.filesDir, "covers").apply { mkdirs() }

    fun newEditFile(context: Context, songId: Long) = File(editDir(context), "edit_${songId}_${System.currentTimeMillis()}.jpg")

    /** Guarda una imagen (de la galería o de internet) para una canción. */
    suspend fun saveImage(context: Context, data: Any, songId: Long): String? {
        val bmp = load(context, data, 800) ?: return null
        return try {
            val f = newEditFile(context, songId)
            if (write(bmp, f)) Uri.fromFile(f).toString() else null
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun load(context: Context, data: Any, size: Int): Bitmap? = try {
        val req = ImageRequest.Builder(context).data(data).size(size).allowHardware(false).build()
        context.imageLoader.execute(req).drawable?.toBitmap()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    // ---------- Colores ----------

    private val tints = ConcurrentHashMap<String, CoverTint>()

    /** Colores de la portada, o null si la canción no tiene. */
    suspend fun tint(context: Context, uri: Uri): CoverTint? {
        tints[uri.toString()]?.let { return it }
        val bmp = load(context, uri, 64) ?: return null
        val small = Bitmap.createScaledBitmap(bmp, 48, 48, true)
        val px = IntArray(48 * 48)
        small.getPixels(px, 0, 48, 0, 0, 48, 48)
        return tintFromPixels(px).also { tints[uri.toString()] = it }
    }

    // ---------- Búsqueda en internet (catálogo de iTunes) ----------

    /** "A pesar de ti (Remastered)" + "Artista" -> texto para buscar. */
    fun queryFor(s: Song): String {
        val clean = s.title.replace(Regex("""[(\[][^)\]]*[)\]]"""), " ").replace(Regex("\\s+"), " ").trim().ifEmpty { s.title }
        return if (s.artist == "Artista desconocido") clean else "$clean ${s.artist}"
    }

    /** Solo se envía el texto de búsqueda. Lanza un error si no hay internet. */
    fun search(query: String, duration: Long): List<CoverResult> {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val c = URL("https://itunes.apple.com/search?term=$q&media=music&entity=song&limit=15&country=MX").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        try {
            if (c.responseCode != 200) throw java.io.IOException("HTTP ${c.responseCode}")
            val arr = JSONObject(c.inputStream.use { it.readBytes().decodeToString() }).getJSONArray("results")
            val out = ArrayList<CoverResult>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val thumb = o.optString("artworkUrl100").replace("http://", "https://")
                val title = o.optString("trackName")
                if (thumb.isEmpty() || title.isEmpty()) continue
                val coll = o.optString("collectionName")
                val single = coll.endsWith(" - Single")
                val ep = coll.endsWith(" - EP")
                val album = coll.removeSuffix(" - Single").removeSuffix(" - EP").ifBlank { title }
                out += CoverResult(
                    title = title,
                    artist = o.optString("artistName"),
                    album = album,
                    kind = if (single) "Sencillo" else if (ep) "EP · $album" else album,
                    duration = o.optLong("trackTimeMillis"),
                    thumb = thumb.replace("100x100", "200x200"),
                    image = thumb.replace("100x100", "800x800"),
                )
            }
            // Primero las que duran lo mismo que tu archivo.
            return out.distinctBy { it.image + it.title }
                .sortedBy { if (duration > 0 && abs(it.duration - duration) < 4000) 0 else 1 }
                .take(8)
        } finally {
            c.disconnect()
        }
    }
}
