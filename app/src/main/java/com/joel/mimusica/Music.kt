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
    /** Cuándo llegó al teléfono (milisegundos). */
    val dateAdded: Long = 0L,
    /** Carpeta donde está guardada, por ejemplo "Music/Rock". */
    val folder: String = "Agregadas con +",
    /** Datos que trae el archivo, aunque los hayas corregido (sirven para el respaldo). */
    val fileTitle: String = title,
    val fileArtist: String = artist,
    val mediaAlbumId: Long = albumId,
    val edited: Boolean = false,
) {
    val artUri: Uri
        get() = artFile ?: ContentUris.withAppendedId(ALBUM_ART, mediaAlbumId)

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
            MediaStore.Audio.Media.DATE_ADDED,
            if (android.os.Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.RELATIVE_PATH else MediaStore.Audio.Media.DATA,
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
            val dateCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val pathCol = c.getColumnIndexOrThrow(
                if (android.os.Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.RELATIVE_PATH else MediaStore.Audio.Media.DATA
            )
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
                    dateAdded = c.getLong(dateCol) * 1000L,
                    folder = folderName(c.getString(pathCol)),
                )
            }
        }
        return out.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    }
}

/** Convierte una ruta como "Music/Rock/" o "/storage/emulated/0/Music/Rock/x.mp3" en "Music/Rock". */
private fun folderName(path: String?): String {
    if (path.isNullOrBlank()) return "Otra carpeta"
    var p = path.trim().trimEnd('/')
    if (p.startsWith("/")) {
        p = p.substringBeforeLast('/', p) // quita el nombre del archivo
        p = p.replace(Regex("^/storage/(emulated/\\d+|[^/]+)/"), "")
    }
    return p.ifBlank { "Otra carpeta" }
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

    // ---------- Historial ----------
    fun history(): List<Long> =
        (prefs.getString("history", "") ?: "").split(',').mapNotNull { it.toLongOrNull() }

    fun saveHistory(ids: List<Long>) {
        prefs.edit().putString("history", ids.take(60).joinToString(",")).apply()
    }

    // ---------- Letras ----------
    fun lyrics(songId: Long): String? = prefs.getString("lyr_$songId", null)

    fun saveLyrics(songId: Long, text: String?) {
        prefs.edit().apply { if (text.isNullOrBlank()) remove("lyr_$songId") else putString("lyr_$songId", text) }.apply()
    }

    // ---------- Datos corregidos ----------
    fun edits(): Map<Long, SongEdit> = try {
        val root = JSONObject(prefs.getString("edits", "{}") ?: "{}")
        root.keys().asSequence().associate { k ->
            val o = root.getJSONObject(k)
            k.toLong() to SongEdit(o.getString("t"), o.getString("a"), o.getString("al"), o.optString("art").ifEmpty { null })
        }
    } catch (e: Exception) {
        emptyMap()
    }

    fun saveEdits(map: Map<Long, SongEdit>) {
        val root = JSONObject()
        map.forEach { (id, e) ->
            root.put(id.toString(), JSONObject().put("t", e.title).put("a", e.artist).put("al", e.album).put("art", e.art ?: ""))
        }
        prefs.edit().putString("edits", root.toString()).apply()
    }

    // ---------- Perfil y apariencia ----------
    var profileName: String
        get() = prefs.getString("profile_name", "Joel") ?: "Joel"
        set(v) { prefs.edit().putString("profile_name", v).apply() }

    var profilePhoto: String?
        get() = prefs.getString("profile_photo", null)
        set(v) { prefs.edit().putString("profile_photo", v).apply() }

    /** "auto", "light" o "dark". */
    var theme: String
        get() = prefs.getString("theme", "auto") ?: "auto"
        set(v) { prefs.edit().putString("theme", v).apply() }

    /** Color de la app: "rojo", "noche", "menta", "uva", "tarde" o "vino". */
    var color: String
        get() = prefs.getString("color", "rojo") ?: "rojo"
        set(v) { prefs.edit().putString("color", v).apply() }

    /** Orden de las listas: "az", "artist", "new", "dur" o "plays". */
    var sort: String
        get() = prefs.getString("sort", "az") ?: "az"
        set(v) { prefs.edit().putString("sort", v).apply() }

    var eqPreset: Int
        get() = prefs.getInt("eq_preset", -1)
        set(v) { prefs.edit().putInt("eq_preset", v).apply() }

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
                dateAdded = o.optLong("added", 0L),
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
                    .put("added", s.dateAdded)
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
                dateAdded = System.currentTimeMillis(),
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

/** Una línea de letra; timeMs = -1 si la letra no trae tiempos. */
data class LyricLine(val timeMs: Long, val text: String)

/** Lee letra normal o en formato LRC ("[01:23.45] texto"). */
fun parseLyrics(raw: String): List<LyricLine> {
    val tag = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
    val out = ArrayList<LyricLine>()
    var synced = false
    raw.lines().forEach { line ->
        val tags = tag.findAll(line).toList()
        val text = line.replace(tag, "").trim()
        if (tags.isNotEmpty()) {
            synced = true
            tags.forEach { m ->
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3]
                val ms = if (frac.isEmpty()) 0L else frac.padEnd(3, '0').take(3).toLong()
                out += LyricLine(min * 60_000 + sec * 1000 + ms, text)
            }
        } else if (line.isNotBlank() && !line.trim().matches(Regex("""\[[a-zA-Z]+:.*]"""))) {
            out += LyricLine(-1, line.trim())
        }
    }
    return if (synced) out.filter { it.timeMs >= 0 }.sortedBy { it.timeMs } else out
}

fun formatTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}
