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

    // ---------- Perfil, tema, historial ----------
    var profileName by mutableStateOf(store.profileName)
        private set
    var profilePhoto by mutableStateOf(store.profilePhoto)
        private set
    var theme by mutableStateOf(store.theme)
        private set
    var color by mutableStateOf(store.color)
        private set
    var sort by mutableStateOf(store.sort)
        private set
    var history by mutableStateOf(store.history())
        private set
    var eqPreset by mutableIntStateOf(store.eqPreset)
        private set

    // ---------- Temporizador para dormir ----------
    /** Milisegundos que faltan; 0 = apagado. */
    var sleepLeft by mutableLongStateOf(0L)
        private set
    var sleepAtEnd by mutableStateOf(false)
        private set
    private var sleepJob: kotlinx.coroutines.Job? = null

    /** Aviso corto para mostrar en pantalla. */
    var message by mutableStateOf<String?>(null)

    private var byId: Map<Long, Song> = emptyMap()
    private var controller: MediaController? = null
    private val controllerFuture: ListenableFuture<MediaController>

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync()

        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
            val id = mediaItem?.mediaId?.toLongOrNull() ?: return
            history = (listOf(id) + history.filter { it != id }).take(60)
            store.saveHistory(history)
            if (sleepAtEnd && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                controller?.pause()
                sleepAtEnd = false
                message = "Temporizador: la música se detuvo"
            }
        }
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

    private var coverJob: kotlinx.coroutines.Job? = null

    fun load() {
        viewModelScope.launch {
            reload()
            readCovers()
        }
    }

    /** Lee en segundo plano las portadas que vienen dentro de los archivos. */
    private fun readCovers() {
        if (coverJob?.isActive == true) return
        val ctx = getApplication<Application>()
        coverJob = viewModelScope.launch {
            val todo = withContext(Dispatchers.IO) { Covers.pending(ctx, songs) }
            if (todo.isEmpty()) return@launch
            // La que está sonando va primero.
            val ordered = todo.sortedBy { if (it.id == current?.id) 0 else 1 }
            var found = false
            ordered.forEachIndexed { i, s ->
                if (withContext(Dispatchers.IO) { Covers.extract(ctx, s) }) found = true
                if (found && (i == 0 || i % 40 == 39 || i == ordered.lastIndex)) {
                    reload()
                    found = false
                }
            }
        }
    }

    private suspend fun reload() {
            val list = withContext(Dispatchers.IO) {
                val phone = try { MusicRepository.load(getApplication()) } catch (_: Exception) { emptyList() }
                // Une lo que encontró Android con lo que agregaste tú, sin repetir canciones.
                val known = phone.map { "${it.title.lowercase()}|${it.artist.lowercase()}|${it.duration / 2000}" }.toHashSet()
                val extra = store.imported().filter { "${it.title.lowercase()}|${it.artist.lowercase()}|${it.duration / 2000}" !in known }
                val hidden = store.hidden()
                val edits = store.edits()
                Covers.attachCached(getApplication(), (phone + extra).filter { it.id !in hidden })
                    .map { s -> edits[s.id]?.let { s.withEdit(it) } ?: s }
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
            }
            songs = list
            byId = list.associateBy { it.id }
            loaded = true
            sync()
    }

    // ---------- Editar datos y portada ----------

    /** Guarda los datos corregidos. [cover] es una foto de la galería o una dirección de internet. */
    fun saveEdit(song: Song, title: String, artist: String, album: String, cover: Any?, onDone: (Boolean) -> Unit) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val edits = store.edits().toMutableMap()
            val old = edits[song.id]?.art
            val art = if (cover == null) old else withContext(Dispatchers.IO) { Covers.saveImage(ctx, cover, song.id) }
            if (cover != null && art == null) {
                message = "No se pudo guardar la portada"
                onDone(false)
                return@launch
            }
            edits[song.id] = SongEdit(
                title.trim().ifEmpty { song.title },
                artist.trim().ifEmpty { "Artista desconocido" },
                album.trim().ifEmpty { "Sin álbum" },
                art,
            )
            store.saveEdits(edits)
            if (old != null && old != art) deleteCover(old)
            reload()
            refreshInQueue(song.id)
            message = "Datos guardados"
            onDone(true)
        }
    }

    /** Vuelve a los datos que trae el archivo. */
    fun undoEdit(song: Song, onDone: () -> Unit) {
        viewModelScope.launch {
            val edits = store.edits().toMutableMap()
            edits.remove(song.id)?.art?.let { deleteCover(it) }
            store.saveEdits(edits)
            reload()
            refreshInQueue(song.id)
            message = "Datos originales recuperados"
            onDone()
        }
    }

    private fun deleteCover(uri: String) {
        Uri.parse(uri).path?.let { try { java.io.File(it).delete() } catch (_: Exception) { } }
    }

    /** Actualiza la notificación sin cortar la música. */
    private fun refreshInQueue(id: Long) {
        val c = controller ?: return
        val item = byId[id]?.toMediaItem() ?: return
        for (i in 0 until c.mediaItemCount) {
            if (c.getMediaItemAt(i).mediaId == id.toString()) c.replaceMediaItem(i, item)
        }
    }

    /** Busca portada y datos en internet; null = no hubo conexión. */
    suspend fun searchCovers(query: String, song: Song): List<CoverResult>? = withContext(Dispatchers.IO) {
        try {
            Covers.search(query, song.duration).ifEmpty {
                // Sin resultados con el artista: prueba solo con el título.
                if (query == Covers.queryFor(song)) Covers.search(Covers.queryFor(song.copy(artist = "Artista desconocido")), song.duration)
                else emptyList()
            }
        } catch (_: Exception) {
            null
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

    fun pause() { controller?.pause() }

    /** Posición exacta en este momento. */
    fun now(): Long = controller?.currentPosition ?: position

    /** Empieza la canción desde cero (para sincronizar su letra). */
    fun playFromStart(song: Song) {
        val c = controller ?: return
        if (c.currentMediaItem?.mediaId == song.id.toString()) {
            seekTo(0)
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            c.play()
        } else play(listOf(song), 0, "Biblioteca")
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
        store.saveEdits(store.edits() - ids)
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

    // ---------- Temporizador ----------

    fun startSleep(minutes: Int) {
        cancelSleep()
        sleepLeft = minutes * 60_000L
        sleepJob = viewModelScope.launch {
            while (sleepLeft > 0) {
                delay(1000)
                sleepLeft = (sleepLeft - 1000).coerceAtLeast(0)
            }
            // Baja el volumen poco a poco y pausa.
            controller?.let { c ->
                for (i in 10 downTo 0) {
                    c.volume = i / 10f
                    delay(400)
                }
                c.pause()
                c.volume = 1f
            }
            message = "Temporizador: la música se detuvo"
        }
        message = "La música se detendrá en $minutes minutos"
    }

    fun sleepAtEndOfSong() {
        cancelSleep()
        sleepAtEnd = true
        message = "La música se detendrá al terminar esta canción"
    }

    fun cancelSleep() {
        sleepJob?.cancel()
        sleepJob = null
        sleepLeft = 0L
        sleepAtEnd = false
        controller?.volume = 1f
    }

    // ---------- Ecualizador ----------

    fun eqNames(): List<String> = AudioFx.presetNames.ifEmpty {
        listOf("Normal", "Clásica", "Baile", "Plano", "Folk", "Metal", "Hip hop", "Jazz", "Pop", "Rock")
    }

    fun setEq(index: Int) {
        eqPreset = index
        store.eqPreset = index
        AudioFx.setPreset(index)
    }

    // ---------- Perfil y tema ----------

    fun setName(name: String) {
        val n = name.trim().take(30)
        if (n.isEmpty()) return
        profileName = n
        store.profileName = n
    }

    fun setPhoto(uri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) {
                try {
                    ctx.filesDir.listFiles()?.filter { it.name.startsWith("perfil_") }?.forEach { it.delete() }
                    val f = java.io.File(ctx.filesDir, "perfil_${System.currentTimeMillis()}.jpg")
                    ctx.contentResolver.openInputStream(uri)?.use { input -> f.outputStream().use { input.copyTo(it) } }
                    Uri.fromFile(f).toString()
                } catch (_: Exception) {
                    null
                }
            }
            if (path != null) {
                profilePhoto = path
                store.profilePhoto = path
            } else message = "No se pudo usar esa foto"
        }
    }

    fun removePhoto() {
        profilePhoto = null
        store.profilePhoto = null
    }

    fun changeTheme(t: String) {
        theme = t
        store.theme = t
    }

    fun changeColor(key: String) {
        color = key
        store.color = key
    }

    // ---------- Orden de las listas ----------

    fun changeSort(key: String) {
        sort = key
        store.sort = key
    }

    fun sorted(list: List<Song>): List<Song> {
        // Orden en español: "Ángel" va con la A, no al final.
        val collator = java.text.Collator.getInstance(java.util.Locale("es", "MX")).apply { strength = java.text.Collator.PRIMARY }
        val byTitle = list.map { it to collator.getCollationKey(it.title) }.sortedWith { a, b -> a.second.compareTo(b.second) }.map { it.first }
        return when (sort) {
            "artist" -> byTitle.map { it to collator.getCollationKey(it.artist) }.sortedWith { a, b -> a.second.compareTo(b.second) }.map { it.first }
            "new" -> byTitle.sortedByDescending { it.dateAdded }
            "dur" -> byTitle.sortedBy { it.duration }
            "plays" -> Stats.total(getApplication(), false).let { t -> byTitle.sortedByDescending { t[it.id]?.plays ?: 0 } }
            else -> byTitle
        }
    }

    // ---------- Letras ----------

    /** Cambia cada vez que se guarda una letra, para que la pantalla se entere. */
    private var lyricsRev by mutableIntStateOf(0)

    fun lyricsFor(id: Long): String? {
        lyricsRev
        return store.lyrics(id)
    }

    /** Busca letras en internet; null = no hubo conexión. */
    suspend fun searchLyrics(query: String, song: Song): List<LyricHit>? = withContext(Dispatchers.IO) {
        try { Lyrics.search(query, song.duration) } catch (_: Exception) { null }
    }

    private val lyricsAsked = HashSet<Long>()
    var lyricsLoading by mutableStateOf<Long?>(null)
        private set

    /** Al abrir la letra de una canción sin letra, la busca sola una vez. */
    fun autoLyrics(song: Song) {
        if (store.lyrics(song.id) != null || song.artist == "Artista desconocido" || !lyricsAsked.add(song.id)) return
        viewModelScope.launch {
            lyricsLoading = song.id
            val text = withContext(Dispatchers.IO) {
                try { Lyrics.sure(song) } catch (_: Exception) { lyricsAsked.remove(song.id); null }
            }
            if (text != null && store.lyrics(song.id) == null) { store.saveLyrics(song.id, text); lyricsRev++ }
            if (lyricsLoading == song.id) lyricsLoading = null
        }
    }

    private var allJob: kotlinx.coroutines.Job? = null

    /** Busca la letra de todas las canciones que no tienen. */
    fun allLyrics() {
        if (allJob?.isActive == true || importing != null) return
        val todo = songs.filter { store.lyrics(it.id) == null && it.artist != "Artista desconocido" }
        if (todo.isEmpty()) { message = "Tus canciones ya tienen letra o les falta el artista"; return }
        allJob = viewModelScope.launch {
            var found = 0
            var bad = 0
            for ((i, s) in todo.withIndex()) {
                importing = "Buscando letras: ${i + 1} de ${todo.size}"
                try {
                    val text = withContext(Dispatchers.IO) { Lyrics.sure(s) }
                    bad = 0
                    if (text != null && store.lyrics(s.id) == null) { store.saveLyrics(s.id, text); lyricsRev++; found++ }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (++bad > 3) break
                }
                delay(350)
            }
            importing = null
            message = (if (bad > 3) "Se cortó la conexión. " else "") + "Letras encontradas: $found de ${todo.size}"
        }
    }

    fun saveLyrics(id: Long, text: String) {
        store.saveLyrics(id, text)
        lyricsRev++
        message = if (text.isBlank()) "Letra borrada" else "Letra guardada"
    }

    // ---------- Respaldo ----------

    private fun songKey(s: Song) = "${s.fileTitle.lowercase()}|${s.fileArtist.lowercase()}"

    fun exportBackup(uri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val ref = { s: Song -> org.json.JSONObject().put("t", s.fileTitle).put("a", s.fileArtist) }
                    val root = org.json.JSONObject()
                    root.put("app", "Disco").put("v", 1)
                    root.put("likes", org.json.JSONArray(likes.mapNotNull { byId[it] }.map(ref)))
                    root.put("playlists", org.json.JSONArray(playlists.map { p ->
                        org.json.JSONObject().put("name", p.name)
                            .put("songs", org.json.JSONArray(p.ids.mapNotNull { byId[it] }.map(ref)))
                    }))
                    root.put("lyrics", org.json.JSONArray(songs.mapNotNull { s ->
                        store.lyrics(s.id)?.let { ref(s).put("text", it) }
                    }))
                    root.put("stats", org.json.JSONArray(Stats.byMonth(ctx).flatMap { (m, map) ->
                        map.mapNotNull { (id, h) -> byId[id]?.let { ref(it).put("m", m).put("n", h.plays).put("ms", h.ms) } }
                    }))
                    root.put("edits", org.json.JSONArray(store.edits().mapNotNull { (id, e) ->
                        byId[id]?.let { s ->
                            ref(s).put("title", e.title).put("artist", e.artist).put("album", e.album).apply {
                                val f = e.art?.let { Uri.parse(it).path }?.let { java.io.File(it) }
                                if (f != null && f.exists()) put("cover", android.util.Base64.encodeToString(f.readBytes(), android.util.Base64.NO_WRAP))
                            }
                        }
                    }))
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(root.toString(2).toByteArray()) }
                    true
                } catch (_: Exception) {
                    false
                }
            }
            message = if (ok) "Respaldo guardado" else "No se pudo guardar el respaldo"
        }
    }

    fun importBackup(uri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val text = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: return@withContext null
                    val root = org.json.JSONObject(text)
                    val index = songs.associateBy { songKey(it) }
                    fun find(o: org.json.JSONObject) = index["${o.optString("t").lowercase()}|${o.optString("a").lowercase()}"]
                    val newLikes = HashSet(likes)
                    root.optJSONArray("likes")?.let { a -> for (i in 0 until a.length()) find(a.getJSONObject(i))?.let { newLikes += it.id } }
                    val newLists = playlists.toMutableList()
                    root.optJSONArray("playlists")?.let { a ->
                        for (i in 0 until a.length()) {
                            val o = a.getJSONObject(i)
                            val arr = o.optJSONArray("songs") ?: org.json.JSONArray()
                            val ids = (0 until arr.length()).mapNotNull { find(arr.getJSONObject(it))?.id }
                            val name = o.optString("name", "Playlist")
                            val existing = newLists.indexOfFirst { it.name == name }
                            if (existing >= 0) newLists[existing] = newLists[existing].copy(ids = (newLists[existing].ids + ids).distinct())
                            else newLists += Playlist(System.currentTimeMillis().toString(36) + i, name, ids)
                        }
                    }
                    root.optJSONArray("lyrics")?.let { a ->
                        for (i in 0 until a.length()) {
                            val o = a.getJSONObject(i)
                            find(o)?.let { store.saveLyrics(it.id, o.optString("text")) }
                        }
                    }
                    root.optJSONArray("edits")?.let { a ->
                        val edits = store.edits().toMutableMap()
                        for (i in 0 until a.length()) {
                            val o = a.getJSONObject(i)
                            val s = find(o) ?: continue
                            val art = o.optString("cover").takeIf { it.isNotEmpty() }?.let { b64 ->
                                val f = Covers.newEditFile(ctx, s.id)
                                f.writeBytes(android.util.Base64.decode(b64, android.util.Base64.DEFAULT))
                                Uri.fromFile(f).toString()
                            }
                            edits[s.id] = SongEdit(o.optString("title"), o.optString("artist"), o.optString("album"), art)
                        }
                        store.saveEdits(edits)
                    }
                    root.optJSONArray("stats")?.let { a ->
                        for (i in 0 until a.length()) {
                            val o = a.getJSONObject(i)
                            find(o)?.let { Stats.restore(ctx, it.id, o.getString("m"), Stats.Heard(o.optInt("n"), o.optLong("ms"))) }
                        }
                        Stats.save(ctx)
                    }
                    newLikes to newLists
                } catch (_: Exception) {
                    null
                }
            }
            if (result == null) {
                message = "Ese archivo no es un respaldo de Disco"
            } else {
                likes = result.first
                lyricsRev++
                store.saveLikes(likes)
                playlists = result.second
                store.savePlaylists(playlists)
                reload()
                message = "Respaldo recuperado"
            }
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
