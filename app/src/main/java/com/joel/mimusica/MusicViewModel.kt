package com.joel.mimusica

import android.app.Application
import android.content.ComponentName
import android.app.RecoverableSecurityException
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MusicViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)

    var songs by mutableStateOf<List<Song>>(emptyList())
        private set
    var loaded by mutableStateOf(false)
        private set
    var likes by mutableStateOf(store.likes())
        private set
    var playlists by mutableStateOf(store.playlists())
        private set

    var current by mutableStateOf<Song?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var position by mutableLongStateOf(0L)
        private set
    var duration by mutableLongStateOf(0L)
        private set
    var shuffle by mutableStateOf(false)
        private set
    var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF)
        private set
    var playingFrom by mutableStateOf("Biblioteca")
        private set

    /** Texto de progreso mientras se agregan canciones (null = no está agregando). */
    var importing by mutableStateOf<String?>(null)
        private set

    /** Cuántas canciones están ocultas. */
    var hiddenCount by mutableIntStateOf(store.hidden().size)
        private set

    /** Pedido de Android para confirmar el borrado de un archivo. */
    var pendingDelete by mutableStateOf<IntentSender?>(null)
        private set

    /** Aviso corto para mostrar en pantalla. */
    var message by mutableStateOf<String?>(null)

    private var byId: Map<Long, Song> = emptyMap()
    private var controller: MediaController? = null
    private val controllerFuture: ListenableFuture<MediaController>

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync()
    }

    init {
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(app, token).buildAsync()
        controllerFuture.addListener({
            try {
                controller = controllerFuture.get().also { it.addListener(listener) }
                sync()
            } catch (_: Exception) {
            }
        }, ContextCompat.getMainExecutor(app))

        // Actualiza la barra de progreso mientras suena.
        viewModelScope.launch {
            while (true) {
                controller?.let { if (it.isPlaying) position = it.currentPosition }
                delay(500)
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) {
                val phone = try { MusicRepository.load(getApplication()) } catch (_: Exception) { emptyList() }
                // Une lo que encontró Android con lo que agregaste tú, sin repetir canciones.
                val known = phone.map { "${it.title.lowercase()}|${it.artist.lowercase()}|${it.duration / 2000}" }.toHashSet()
                val extra = store.imported().filter { "${it.title.lowercase()}|${it.artist.lowercase()}|${it.duration / 2000}" !in known }
                val hidden = store.hidden()
                (phone + extra).filter { it.id !in hidden }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
            }
            songs = list
            byId = list.associateBy { it.id }
            loaded = true
            sync()
        }
    }

    fun songById(id: Long): Song? = byId[id]

    private fun sync() {
        val c = controller ?: return
        current = c.currentMediaItem?.mediaId?.toLongOrNull()?.let { byId[it] }
        isPlaying = c.isPlaying
        position = c.currentPosition
        duration = c.duration.takeIf { it > 0 } ?: (current?.duration ?: 0L)
        shuffle = c.shuffleModeEnabled
        repeatMode = c.repeatMode
    }

    // ---------- Reproducción ----------

    /** Reproduce [list] empezando en [index]. Si [shuffled], mezcla todo. */
    fun play(list: List<Song>, index: Int, from: String, shuffled: Boolean = false) {
        val c = controller ?: return
        if (list.isEmpty()) return
        playingFrom = from
        val start = if (shuffled) list.indices.random() else index.coerceIn(0, list.lastIndex)
        c.setMediaItems(list.map { it.toMediaItem() }, start, 0L)
        if (shuffled) c.shuffleModeEnabled = true
        c.prepare()
        c.play()
    }

    fun playInOrder(list: List<Song>, from: String) {
        controller?.shuffleModeEnabled = false
        play(list, 0, from)
    }

    fun toggle() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            c.play()
        }
    }

    fun next() { controller?.seekToNext() }
    fun previous() { controller?.seekToPrevious() }

    fun seekTo(ms: Long) {
        controller?.seekTo(ms)
        position = ms
    }

    fun toggleShuffle() {
        controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun playNext(song: Song) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            play(listOf(song), 0, "Biblioteca")
        } else {
            c.addMediaItem(c.currentMediaItemIndex + 1, song.toMediaItem())
        }
    }

    /** Canciones que siguen en la cola (índice en la cola, canción). */
    fun upcoming(): List<Pair<Int, Song>> {
        val c = controller ?: return emptyList()
        val timeline = c.currentTimeline
        if (timeline.isEmpty) return emptyList()
        val out = ArrayList<Pair<Int, Song>>()
        var i = c.currentMediaItemIndex
        while (i != C.INDEX_UNSET && out.size < 60) {
            c.getMediaItemAt(i).mediaId.toLongOrNull()?.let { byId[it] }?.let { out += i to it }
            i = timeline.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, c.shuffleModeEnabled)
        }
        return out
    }

    fun jumpTo(queueIndex: Int) {
        controller?.let {
            it.seekTo(queueIndex, 0L)
            it.play()
        }
    }

    // ---------- Agregar música con el botón + ----------

    fun importFiles(uris: List<Uri>) {
        if (uris.isEmpty() || importing != null) return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            importing = "Agregando canciones…"
            val saved = store.imported().associateBy { it.uri.toString() }.toMutableMap()
            var added = 0
            withContext(Dispatchers.IO) {
                uris.forEachIndexed { i, u ->
                    try {
                        ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } catch (_: Exception) {
                        // Archivos dentro de una carpeta ya tienen permiso por la carpeta.
                    }
                    if (u.toString() !in saved) {
                        Importer.readSong(ctx, u)?.let { saved[u.toString()] = it; added++ }
                    }
                    withContext(Dispatchers.Main) { importing = "Agregando ${i + 1} de ${uris.size}…" }
                }
                store.saveImported(saved.values.toList())
            }
            importing = null
            message = when (added) {
                0 -> "Esas canciones ya estaban en tu biblioteca"
                1 -> "1 canción agregada"
                else -> "$added canciones agregadas"
            }
            load()
        }
    }

    fun importFolder(tree: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            try {
                ctx.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            importing = "Buscando canciones en la carpeta…"
            val uris = withContext(Dispatchers.IO) {
                try { Importer.listFolder(ctx, tree) } catch (_: Exception) { emptyList() }
            }
            importing = null
            if (uris.isEmpty()) message = "No encontré canciones en esa carpeta" else importFiles(uris)
        }
    }

    /** Quita canciones de la app; los archivos se quedan en el teléfono. */
    fun hideSongs(songs: List<Song>) {
        if (songs.isEmpty()) return
        songs.forEach { dropFromQueue(it.id) }
        val importedIds = songs.filter { it.imported }.map { it.id }.toSet()
        if (importedIds.isNotEmpty()) store.saveImported(store.imported().filterNot { it.id in importedIds })
        val h = store.hidden() + songs.filterNot { it.imported }.map { it.id }
        store.saveHidden(h)
        hiddenCount = h.size
        message = if (songs.size == 1) "Quitada de la biblioteca (el archivo sigue en tu teléfono)"
        else "${songs.size} canciones quitadas de la biblioteca"
        load()
    }

    fun hideSong(song: Song) = hideSongs(listOf(song))

    fun showHidden() {
        store.saveHidden(emptySet())
        hiddenCount = 0
        message = "Canciones ocultas de nuevo visibles"
        load()
    }

    private var pendingDeleteSongs: List<Song> = emptyList()

    /** Borra los archivos del teléfono. Android pide confirmación una sola vez. */
    fun deleteFromPhone(songs: List<Song>) {
        if (songs.isEmpty()) return
        val cr = getApplication<Application>().contentResolver
        val deleted = ArrayList<Song>()
        var failed = 0
        // Las que agregaste con el botón + se borran directo.
        songs.filter { it.imported }.forEach { s ->
            val ok = try { DocumentsContract.deleteDocument(cr, s.uri) } catch (_: Exception) { false }
            if (ok) deleted += s else failed++
        }
        val phone = songs.filterNot { it.imported }
        if (phone.isNotEmpty()) {
            if (Build.VERSION.SDK_INT >= 30) {
                try {
                    pendingDeleteSongs = phone
                    pendingDelete = MediaStore.createDeleteRequest(cr, phone.map { it.uri }).intentSender
                } catch (_: Exception) {
                    pendingDeleteSongs = emptyList()
                    failed += phone.size
                }
            } else {
                for (s in phone) {
                    try {
                        cr.delete(s.uri, null, null); deleted += s
                    } catch (e: SecurityException) {
                        if (Build.VERSION.SDK_INT >= 29 && e is RecoverableSecurityException && pendingDelete == null) {
                            pendingDeleteSongs = listOf(s)
                            pendingDelete = e.userAction.actionIntent.intentSender
                        } else failed++
                    } catch (_: Exception) {
                        failed++
                    }
                }
            }
        }
        if (deleted.isNotEmpty()) finishDelete(deleted)
        if (failed > 0) message = "No se pudieron borrar $failed canciones"
    }

    fun deleteFromPhone(song: Song) = deleteFromPhone(listOf(song))

    /** Respuesta de la ventana de confirmación de Android. */
    fun onDeleteResult(confirmed: Boolean) {
        val songs = pendingDeleteSongs
        pendingDelete = null
        pendingDeleteSongs = emptyList()
        if (confirmed && songs.isNotEmpty()) {
            // En Android 10 hay que repetir el borrado después de dar permiso.
            if (Build.VERSION.SDK_INT == 29) {
                songs.forEach { try { getApplication<Application>().contentResolver.delete(it.uri, null, null) } catch (_: Exception) { } }
            }
            finishDelete(songs)
        }
    }

    private fun finishDelete(songs: List<Song>) {
        val ids = songs.map { it.id }.toSet()
        ids.forEach { dropFromQueue(it) }
        if (songs.any { it.imported }) store.saveImported(store.imported().filterNot { it.id in ids })
        songs.forEach { s -> s.artFile?.path?.let { try { java.io.File(it).delete() } catch (_: Exception) { } } }
        likes = likes - ids
        store.saveLikes(likes)
        playlists = playlists.map { p -> p.copy(ids = p.ids.filterNot { it in ids }) }
        store.savePlaylists(playlists)
        message = if (songs.size == 1) "Canción borrada del teléfono" else "${songs.size} canciones borradas del teléfono"
        load()
    }

    /** Saca la canción de la cola de reproducción si estaba ahí. */
    private fun dropFromQueue(id: Long) {
        val c = controller ?: return
        for (i in c.mediaItemCount - 1 downTo 0) {
            if (c.getMediaItemAt(i).mediaId == id.toString()) c.removeMediaItem(i)
        }
    }

    // ---------- Favoritos y playlists ----------

    fun toggleLike(id: Long) {
        likes = if (id in likes) likes - id else likes + id
        store.saveLikes(likes)
    }

    fun createPlaylist(name: String, songIds: List<Long>) {
        val p = Playlist(System.currentTimeMillis().toString(36), name.trim(), songIds.distinct())
        playlists = playlists + p
        store.savePlaylists(playlists)
    }

    fun addToPlaylist(playlistId: String, songIds: List<Long>) {
        playlists = playlists.map { p -> if (p.id == playlistId) p.copy(ids = p.ids + songIds.filterNot { it in p.ids }) else p }
        store.savePlaylists(playlists)
    }

    fun removeFromPlaylist(playlistId: String, songId: Long) {
        playlists = playlists.map { if (it.id == playlistId) it.copy(ids = it.ids - songId) else it }
        store.savePlaylists(playlists)
    }

    fun deletePlaylist(playlistId: String) {
        playlists = playlists.filterNot { it.id == playlistId }
        store.savePlaylists(playlists)
    }

    override fun onCleared() {
        controller?.removeListener(listener)
        MediaController.releaseFuture(controllerFuture)
        super.onCleared()
    }
}
