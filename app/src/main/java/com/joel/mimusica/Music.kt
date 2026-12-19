package com.joel.mimusica

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import java.io.File
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import org.json.JSONArray
import org.json.JSONObject

/** Una canción guardada en el teléfono. */
data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val duration: Long,
    val uri: Uri,
    /** Portada guardada al importar (para canciones agregadas con el botón +). */
    val artFile: Uri? = null,
    /** true si la agregaste tú con el botón + (y no la encontró Android solo). */
    val imported: Boolean = false,
) {
    val artUri: Uri
        get() = artFile ?: ContentUris.withAppendedId(ALBUM_ART, albumId)

    fun toMediaItem(): MediaItem = MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(artUri)
                .build()
        )
        .build()

    companion object {
        private val ALBUM_ART: Uri = Uri.parse("content://media/external/audio/albumart")
    }
}

data class Playlist(val id: String, val name: String, val ids: List<Long>)

/** Lee la música que Android ya tiene indexada (carpeta Música, Descargas, tarjeta SD...). */
object MusicRepository {
    fun load(context: Context): List<Song> {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 20000"
        val out = ArrayList<Song>()
        context.contentResolver.query(collection, projection, selection, null, null)?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val artist = c.getString(artistCol)
                out += Song(
                    id = id,
                    title = c.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Sin título",
                    artist = if (artist.isNullOrBlank() || artist == "<unknown>") "Artista desconocido" else artist,
                    album = c.getString(albumCol)?.takeIf { it.isNotBlank() } ?: "Sin álbum",
                    albumId = c.getLong(albumIdCol),
                    duration = c.getLong(durCol),
                    uri = ContentUris.withAppendedId(collection, id),
                )
            }
        }
        return out.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    }
}

/** Guarda favoritos y playlists en el teléfono. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("mimusica", Context.MODE_PRIVATE)

    fun likes(): Set<Long> =
        (prefs.getStringSet("likes", null) ?: emptySet()).mapNotNull { it.toLongOrNull() }.toSet()

    /** Canciones que quitaste de la biblioteca (siguen en el teléfono). */
    fun hidden(): Set<Long> =
        (prefs.getStringSet("hidden", null) ?: emptySet()).mapNotNull { it.toLongOrNull() }.toSet()

    fun saveHidden(ids: Set<Long>) {
        prefs.edit().putStringSet("hidden", ids.map { it.toString() }.toSet()).apply()
    }

    fun saveLikes(likes: Set<Long>) {
        prefs.edit().putStringSet("likes", likes.map { it.toString() }.toSet()).apply()
    }

    fun playlists(): List<Playlist> = try {
        val arr = JSONArray(prefs.getString("playlists", "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val ids = o.getJSONArray("ids")
            Playlist(o.getString("id"), o.getString("name"), (0 until ids.length()).map { ids.getLong(it) })
        }
    } catch (e: Exception) {
        emptyList()
    }

    /** Canciones que agregaste con el botón +. */
    fun imported(): List<Song> = try {
        val arr = JSONArray(prefs.getString("imported", "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Song(
                id = o.getLong("id"),
                title = o.getString("title"),
                artist = o.getString("artist"),
                album = o.getString("album"),
                albumId = o.getLong("albumId"),
                duration = o.getLong("duration"),
                uri = Uri.parse(o.getString("uri")),
                artFile = o.optString("art").takeIf { it.isNotEmpty() }?.let { Uri.parse(it) },
                imported = true,
            )
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun saveImported(list: List<Song>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(
                JSONObject()
                    .put("id", s.id).put("title", s.title).put("artist", s.artist).put("album", s.album)
                    .put("albumId", s.albumId).put("duration", s.duration).put("uri", s.uri.toString())
                    .put("art", s.artFile?.toString() ?: "")
            )
        }
        prefs.edit().putString("imported", arr.toString()).apply()
    }

    fun savePlaylists(list: List<Playlist>) {
        val arr = JSONArray()
        list.forEach { p ->
            val ids = JSONArray()
            p.ids.forEach { ids.put(it) }
            arr.put(JSONObject().put("id", p.id).put("name", p.name).put("ids", ids))
        }
        prefs.edit().putString("playlists", arr.toString()).apply()
    }
}

/** Lee los datos (título, artista, portada…) de archivos que eliges con el botón +. */
object Importer {
    private val AUDIO_EXT = Regex("\\.(mp3|m4a|aac|flac|ogg|oga|opus|wav|wma|amr|3gp|mka|webm)$", RegexOption.IGNORE_CASE)

    fun stableId(uri: Uri): Long = -(uri.toString().hashCode().toLong() and 0xFFFFFFFFL) - 1

    private fun displayName(context: Context, uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    } catch (e: Exception) {
        null
    }

    fun readSong(context: Context, uri: Uri): Song? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(context, uri)
            val name = displayName(context, uri)?.substringBeforeLast('.') ?: "Sin título"
            val parts = name.replace(Regex("^\\d{1,3}[\\s._-]+"), "").split(" - ", limit = 2)
            val tagTitle = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
            val tagArtist = (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?: r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST))?.takeIf { it.isNotBlank() }
            val title = tagTitle ?: (if (parts.size == 2) parts[1] else parts[0]).trim()
            val artist = tagArtist ?: (if (parts.size == 2) parts[0].trim() else "Artista desconocido")
            val album = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() } ?: "Sin álbum"
            val duration = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val id = stableId(uri)
            val art = r.embeddedPicture?.let { bytes ->
                try {
                    val dir = File(context.filesDir, "covers").apply { mkdirs() }
                    val f = File(dir, "${-id}.img")
                    f.writeBytes(bytes)
                    Uri.fromFile(f)
                } catch (e: Exception) {
                    null
                }
            }
            Song(
                id = id,
                title = title,
                artist = artist,
                album = album,
                albumId = -((album + "|" + artist).hashCode().toLong() and 0xFFFFFFFFL) - 1,
                duration = duration,
                uri = uri,
                artFile = art,
                imported = true,
            )
        } catch (e: Exception) {
            null
        } finally {
            try { r.release() } catch (_: Exception) { }
        }
    }

    /** Busca todos los archivos de audio dentro de una carpeta (y sus subcarpetas). */
    fun listFolder(context: Context, tree: Uri): List<Uri> {
        val root = DocumentFile.fromTreeUri(context, tree) ?: return emptyList()
        val out = ArrayList<Uri>()
        fun walk(dir: DocumentFile, depth: Int) {
            if (depth > 8) return
            for (f in dir.listFiles()) {
                if (f.isDirectory) walk(f, depth + 1)
                else if (f.type?.startsWith("audio/") == true || AUDIO_EXT.containsMatchIn(f.name ?: "")) out += f.uri
            }
        }
        walk(root, 0)
        return out
    }
}

fun formatTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}
