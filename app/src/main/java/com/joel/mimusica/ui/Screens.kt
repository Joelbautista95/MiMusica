package com.joel.mimusica.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Subject
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.joel.mimusica.MusicViewModel
import com.joel.mimusica.Song
import com.joel.mimusica.formatTime
import com.joel.mimusica.parseLyrics

/** Una pantalla dentro de una pestaña: lista de canciones, de álbumes, etc. */
data class Route(val type: String, val key: String = "", val title: String = "")

private fun List<Song>.matching(q: String): List<Song> {
    val t = q.trim()
    if (t.isEmpty()) return this
    return filter { it.title.contains(t, true) || it.artist.contains(t, true) || it.album.contains(t, true) }
}

/** Canciones que muestra una ruta de lista (vacío si la ruta es de grupos). */
private fun songsFor(vm: MusicViewModel, r: Route): List<Song> = when (r.type) {
    "songs" -> vm.sorted(vm.songs)
    "likes" -> vm.sorted(vm.songs.filter { it.id in vm.likes })
    "recent" -> vm.history.mapNotNull { vm.songById(it) }
    "new" -> vm.songs.sortedByDescending { it.dateAdded }.take(50)
    "album" -> vm.songs.filter { it.albumId.toString() == r.key }
    "artist" -> vm.sorted(vm.songs.filter { it.artist == r.key })
    "folder" -> vm.sorted(vm.songs.filter { it.folder == r.key })
    "playlist" -> vm.playlists.find { it.id == r.key }?.ids?.mapNotNull { vm.songById(it) } ?: emptyList()
    else -> emptyList()
}

private val SORTS = listOf("az" to "Título", "artist" to "Artista", "new" to "Más recientes", "dur" to "Duración", "plays" to "Más escuchadas")
private val SORTABLE = listOf("songs", "likes", "artist", "folder")

private val TAB_NAMES = listOf("Inicio", "Buscar", "Biblioteca", "Ajustes")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(vm: MusicViewModel) {
    val context = LocalContext.current
    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    val colors = MaterialTheme.colorScheme

    var tab by rememberSaveable { mutableIntStateOf(0) }
    val routes = remember { mutableStateListOf<Route>() }
    var query by rememberSaveable { mutableStateOf("") }
    var nowPlayingOpen by rememberSaveable { mutableStateOf(false) }
    var lyricsOpen by rememberSaveable { mutableStateOf(false) }

    var menuSong by remember { mutableStateOf<Song?>(null) }
    var addSongs by remember { mutableStateOf<List<Song>?>(null) }
    var newPlaylistOpen by remember { mutableStateOf(false) }
    var newPlaylistSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var queueOpen by remember { mutableStateOf(false) }
    var addMusicOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<List<Song>?>(null) }
    var sleepOpen by remember { mutableStateOf(false) }
    var eqOpen by remember { mutableStateOf(false) }
    var themeOpen by remember { mutableStateOf(false) }
    var profileOpen by remember { mutableStateOf(false) }
    var nameOpen by remember { mutableStateOf(false) }
    var findLyricsFor by remember { mutableStateOf<Song?>(null) }
    var tapSyncFor by remember { mutableStateOf<Song?>(null) }
    var lyricsEditFor by remember { mutableStateOf<Song?>(null) }
    var editFor by remember { mutableStateOf<Song?>(null) }
    var coverFor by remember { mutableStateOf<Song?>(null) }

    // Colores del reproductor según la portada, e íconos de la barra de estado que se lean encima.
    val tint = rememberCoverTint(vm.current?.artUri)
    val darkTheme = isDark(vm.theme)
    val playerOnTop = (nowPlayingOpen || lyricsOpen) && vm.current != null && editFor == null && coverFor == null && findLyricsFor == null && tapSyncFor == null
    val darkBars = darkTheme || (playerOnTop && tint != null)
    val view = LocalView.current
    LaunchedEffect(darkBars) {
        (view.context as? Activity)?.window?.let { w ->
            WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = !darkBars
                isAppearanceLightNavigationBars = !darkBars
            }
        }
    }

    var selected by remember { mutableStateOf(setOf<Long>()) }
    val selecting = selected.isNotEmpty()
    val toggleSel: (Long) -> Unit = { id -> selected = if (id in selected) selected - id else selected + id }

    // ---------- Selectores de Android ----------
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { vm.importFiles(it) }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> uri?.let { vm.importFolder(it) } }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { vm.setPhoto(it) } }
    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let { vm.exportBackup(it) } }
    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.importBackup(it) } }
    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        vm.onDeleteResult(r.resultCode == Activity.RESULT_OK)
    }
    LaunchedEffect(vm.pendingDelete) { vm.pendingDelete?.let { deleteLauncher.launch(IntentSenderRequest.Builder(it).build()) } }
    LaunchedEffect(vm.message) { vm.message?.let { toast(it); vm.message = null } }
    LaunchedEffect(tab, routes.size) { selected = emptySet() }

    BackHandler(enabled = lyricsOpen) { lyricsOpen = false }
    BackHandler(enabled = !lyricsOpen && nowPlayingOpen) { nowPlayingOpen = false }
    BackHandler(enabled = !nowPlayingOpen && selecting) { selected = emptySet() }
    BackHandler(enabled = !nowPlayingOpen && !selecting && routes.isNotEmpty()) { routes.removeAt(routes.lastIndex) }
    BackHandler(enabled = !nowPlayingOpen && !selecting && routes.isEmpty() && tab != 0) { tab = 0 }

    val open: (Route) -> Unit = { routes.add(it) }
    val goTab: (Int) -> Unit = { t -> tab = t; routes.clear() }
    val parentName = if (routes.size >= 2) routes[routes.size - 2].title else TAB_NAMES[tab]
    val openPlayer: () -> Unit = {
        if (vm.current != null) nowPlayingOpen = true
        else if (vm.songs.isNotEmpty()) { vm.play(vm.songs, 0, "Toda tu música", shuffled = true); nowPlayingOpen = true }
        else toast("Agrega música para empezar")
    }

    Box(Modifier.fillMaxSize().background(colors.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            if (selecting) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { selected = emptySet() }) { Icon(Icons.Rounded.Close, "Cancelar selección") }
                    Text(
                        if (selected.size == 1) "1 seleccionada" else "${selected.size} seleccionadas",
                        fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        val all = routes.lastOrNull()?.let { songsFor(vm, it) }?.map { it.id }?.toSet() ?: emptySet()
                        selected = if (selected.containsAll(all)) emptySet() else all
                    }) { Text("Todas", color = colors.primary, fontWeight = FontWeight.SemiBold) }
                }
            }
            Box(Modifier.weight(1f)) {
                val r = routes.lastOrNull()
                when {
                    r != null -> RouteScreen(
                        vm, r, parentName,
                        onBack = { routes.removeAt(routes.lastIndex) },
                        onOpen = open,
                        onMenu = { menuSong = it },
                        selected = selected, onToggle = toggleSel,
                        onNewPlaylist = { newPlaylistSongs = emptyList(); newPlaylistOpen = true },
                    )
                    tab == 0 -> HomeScreen(
                        vm, onOpen = open, onAdd = { addMusicOpen = true }, onProfile = { profileOpen = true },
                        onNewPlaylist = { newPlaylistSongs = emptyList(); newPlaylistOpen = true },
                    )
                    tab == 1 -> SearchScreen(vm, query, { query = it }, onOpen = open, onMenu = { menuSong = it })
                    tab == 2 -> LibraryScreen(vm, onOpen = open, onAdd = { addMusicOpen = true }, onSearch = { goTab(1) })
                    else -> SettingsScreen(
                        vm,
                        onSleep = { sleepOpen = true }, onEq = { eqOpen = true }, onTheme = { themeOpen = true },
                        onProfile = { profileOpen = true },
                        onExport = { exportBackup.launch("disco-respaldo.json") },
                        onImport = { importBackup.launch(arrayOf("application/json", "*/*")) },
                        onHidden = { vm.showHidden() },
                    )
                }
            }
            vm.importing?.let { text ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = colors.primary, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(text, fontSize = 14.sp, color = colors.onSurfaceVariant)
                }
            }
            if (selecting) {
                val picked = vm.songs.filter { it.id in selected }
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SelAction(Icons.AutoMirrored.Rounded.PlaylistAdd, "Playlist", Modifier.weight(1f)) { addSongs = picked }
                    SelAction(Icons.Rounded.VisibilityOff, "Quitar", Modifier.weight(1f)) { vm.hideSongs(picked); selected = emptySet() }
                    SelAction(Icons.Rounded.Delete, "Borrar", Modifier.weight(1f), red = true) { confirmDelete = picked }
                }
            } else {
                // Lo que está sonando, siempre visible arriba del menú.
                vm.current?.let { NowStrip(vm, it, openPlayer) }
                BottomBar(vm, tab = tab, onTab = goTab, onDisc = openPlayer)
            }
        }

        AnimatedVisibility(
            visible = nowPlayingOpen && vm.current != null,
            enter = slideInVertically { it }, exit = slideOutVertically { it },
        ) {
            PlayerTheme(tint) { backdrop -> NowPlaying(
                vm, backdrop, hasCover = tint != null,
                onFindCover = { coverFor = vm.current },
                onClose = { nowPlayingOpen = false },
                onMore = { menuSong = vm.current },
                onLyrics = { lyricsOpen = true },
                onAdd = { addSongs = listOfNotNull(vm.current) },
                onSleep = { sleepOpen = true },
                onQueue = { queueOpen = true },
            ) }
        }
        AnimatedVisibility(
            visible = lyricsOpen && vm.current != null,
            enter = slideInVertically { it }, exit = slideOutVertically { it },
        ) {
            PlayerTheme(tint) { backdrop -> LyricsScreen(vm, backdrop, onClose = { lyricsOpen = false }, onEdit = { lyricsEditFor = vm.current }, onFind = { findLyricsFor = vm.current }, onSync = { tapSyncFor = vm.current }) }
        }
        findLyricsFor?.let { s -> FindLyricsScreen(vm, s, onManual = { findLyricsFor = null; lyricsEditFor = s }, onClose = { findLyricsFor = null }) }
        tapSyncFor?.let { s -> TapSyncScreen(vm, s, onClose = { tapSyncFor = null }) }
        editFor?.let { s -> EditSongScreen(vm, s, onSearch = { coverFor = s }, onClose = { editFor = null }) }
        coverFor?.let { s ->
            SearchCoverScreen(
                vm, s,
                onManual = { coverFor = null; editFor = s },
                onDone = { coverFor = null; editFor = null },
                onClose = { coverFor = null },
            )
        }
    }

    // ---------- Menú de una canción ----------
    menuSong?.let { s ->
        ModalBottomSheet(onDismissRequest = { menuSong = null }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState())) {
                Text(s.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(s.artist, fontSize = 14.sp, color = colors.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                SheetItem("Reproducir después") { vm.playNext(s); menuSong = null; toast("Sonará después") }
                val liked = s.id in vm.likes
                SheetItem(if (liked) "Quitar de favoritos" else "Agregar a favoritos") {
                    vm.toggleLike(s.id); menuSong = null
                    toast(if (liked) "Quitada de favoritos" else "Agregada a favoritos")
                }
                SheetItem("Agregar a playlist") { menuSong = null; addSongs = listOf(s) }
                SheetItem("Editar datos y portada") { menuSong = null; editFor = vm.songById(s.id) ?: s }
                SheetItem("Buscar letra") { menuSong = null; findLyricsFor = s }
                SheetItem("Escribir o pegar letra") { menuSong = null; lyricsEditFor = s }
                if (!vm.lyricsFor(s.id).isNullOrBlank()) SheetItem("Sincronizar letra tocando") { menuSong = null; tapSyncFor = s }
                val r = routes.lastOrNull()
                if (r != null && r.type == "playlist" && !nowPlayingOpen) {
                    SheetItem("Quitar de esta playlist") { vm.removeFromPlaylist(r.key, s.id); menuSong = null }
                }
                SheetItem("Ver artista") { routes.add(Route("artist", s.artist, s.artist)); nowPlayingOpen = false; lyricsOpen = false; menuSong = null }
                SheetItem("Ver álbum") { routes.add(Route("album", s.albumId.toString(), s.album)); nowPlayingOpen = false; lyricsOpen = false; menuSong = null }
                SheetItem("Seleccionar varias") { selected = setOf(s.id); menuSong = null; nowPlayingOpen = false }
                SheetItem("Quitar de la biblioteca") { vm.hideSong(s); menuSong = null }
                SheetItem("Borrar del teléfono", red = true) { confirmDelete = listOf(s); menuSong = null }
            }
        }
    }

    // ---------- Agregar música ----------
    if (addMusicOpen) {
        ModalBottomSheet(onDismissRequest = { addMusicOpen = false }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                Text("Agregar música", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("MP3, M4A, FLAC, OGG, WAV, AAC y OPUS", fontSize = 13.sp, color = colors.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                AddOption(Icons.Rounded.AudioFile, "Elegir archivos", "Selecciona una o varias canciones") {
                    addMusicOpen = false; pickFiles.launch(arrayOf("audio/*"))
                }
                AddOption(Icons.Rounded.Folder, "Elegir una carpeta", "Agrega todas las canciones de una carpeta") {
                    addMusicOpen = false; pickFolder.launch(null)
                }
                AddOption(Icons.Rounded.Refresh, "Buscar en el teléfono", "Vuelve a revisar la carpeta Música y Descargas") {
                    addMusicOpen = false; vm.load()
                }
            }
        }
    }

    // ---------- Borrar ----------
    confirmDelete?.let { s ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(if (s.size == 1) "¿Borrar \"${s[0].title}\" del teléfono?" else "¿Borrar ${s.size} canciones del teléfono?") },
            text = { Text("Los archivos se eliminan de tu teléfono y no se pueden recuperar. Si solo quieres dejar de verlos, usa \"Quitar de la biblioteca\".") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = null; vm.deleteFromPhone(s); selected = emptySet() }) {
                    Text("Borrar", color = colors.primary)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancelar") } },
        )
    }

    // ---------- Agregar a playlist ----------
    addSongs?.let { list ->
        val n = list.size
        ModalBottomSheet(onDismissRequest = { addSongs = null }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                Text(if (n == 1) "Agregar a playlist" else "Agregar $n canciones a playlist", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                SheetItem("+ Nueva playlist", red = true) { newPlaylistSongs = list; newPlaylistOpen = true; addSongs = null }
                vm.playlists.forEach { p ->
                    SheetItem("${p.name}  ·  ${p.ids.size}") {
                        vm.addToPlaylist(p.id, list.map { it.id }); addSongs = null; selected = emptySet()
                        toast(if (n == 1) "Agregada a ${p.name}" else "$n canciones agregadas a ${p.name}")
                    }
                }
            }
        }
    }

    if (newPlaylistOpen) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newPlaylistOpen = false },
            title = { Text("Nueva playlist") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, singleLine = true, label = { Text("Nombre") }) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    vm.createPlaylist(name, newPlaylistSongs.map { it.id })
                    newPlaylistOpen = false; selected = emptySet()
                    toast(if (newPlaylistSongs.isNotEmpty()) "Agregadas a ${name.trim()}" else "Playlist creada")
                }) { Text("Crear") }
            },
            dismissButton = { TextButton(onClick = { newPlaylistOpen = false }) { Text("Cancelar") } },
        )
    }

    // ---------- Cola ----------
    if (queueOpen) {
        ModalBottomSheet(onDismissRequest = { queueOpen = false }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                Text("Cola", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                val upcoming = remember(vm.current) { vm.upcoming() }
                LazyColumn(Modifier.heightIn(max = 520.dp)) {
                    itemsIndexed(upcoming) { i, (index, s) ->
                        SongRow(s, isCurrent = i == 0, onClick = { vm.jumpTo(index); queueOpen = false }, onMore = { menuSong = s })
                    }
                }
            }
        }
    }

    // ---------- Temporizador ----------
    if (sleepOpen) {
        ModalBottomSheet(onDismissRequest = { sleepOpen = false }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                Text("Temporizador para dormir", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("La música baja poco a poco y se pausa sola.", fontSize = 13.sp, color = colors.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                listOf(15, 30, 45, 60).forEach { m ->
                    SheetItem(if (m == 60) "1 hora" else "$m minutos") { vm.startSleep(m); sleepOpen = false }
                }
                SheetItem("Al terminar esta canción") { vm.sleepAtEndOfSong(); sleepOpen = false }
                if (vm.sleepLeft > 0 || vm.sleepAtEnd) {
                    SheetItem("Apagar temporizador", red = true) { vm.cancelSleep(); sleepOpen = false; toast("Temporizador apagado") }
                }
            }
        }
    }

    // ---------- Ecualizador ----------
    if (eqOpen) {
        ModalBottomSheet(onDismissRequest = { eqOpen = false }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState())) {
                Text("Ecualizador", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                CheckItem("Apagado", vm.eqPreset < 0) { vm.setEq(-1) }
                vm.eqNames().forEachIndexed { i, n -> CheckItem(n, vm.eqPreset == i) { vm.setEq(i) } }
            }
        }
    }

    // ---------- Tema ----------
    if (themeOpen) {
        ModalBottomSheet(onDismissRequest = { themeOpen = false }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState())) {
                Text("Apariencia", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                AppearancePanel(vm)
            }
        }
    }

    // ---------- Perfil ----------
    if (profileOpen) {
        ModalBottomSheet(onDismissRequest = { profileOpen = false }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(vm, 88)
                Spacer(Modifier.height(10.dp))
                Text(vm.profileName, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                SheetItem("Cambiar foto") {
                    profileOpen = false
                    pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                if (vm.profilePhoto != null) SheetItem("Quitar foto") { vm.removePhoto(); profileOpen = false }
                SheetItem("Cambiar nombre") { profileOpen = false; nameOpen = true }
            }
        }
    }
    if (nameOpen) {
        var name by remember { mutableStateOf(vm.profileName) }
        AlertDialog(
            onDismissRequest = { nameOpen = false },
            title = { Text("Tu nombre") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it.take(30) }, singleLine = true, label = { Text("Nombre") }) },
            confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { vm.setName(name); nameOpen = false }) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { nameOpen = false }) { Text("Cancelar") } },
        )
    }

    // ---------- Escribir o pegar letra ----------
    lyricsEditFor?.let { s ->
        var text by remember(s.id) { mutableStateOf(vm.lyricsFor(s.id) ?: "") }
        AlertDialog(
            onDismissRequest = { lyricsEditFor = null },
            title = { Text("Letra de ${s.title}") },
            text = {
                Column {
                    Text(
                        "Pega o escribe la letra. Si trae tiempos como [01:23.45], se sincroniza sola con la música.",
                        fontSize = 13.sp, color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 320.dp))
                }
            },
            confirmButton = { TextButton(onClick = { vm.saveLyrics(s.id, text); lyricsEditFor = null }) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { lyricsEditFor = null }) { Text("Cancelar") } },
        )
    }
}

// ================= Piezas pequeñas =================

@Composable
private fun SheetItem(text: String, red: Boolean = false, onClick: () -> Unit) {
    Text(
        text,
        fontSize = 16.sp,
        color = if (red) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
        fontWeight = if (red) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 14.dp),
    )
}

@Composable
private fun CheckItem(text: String, checked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, fontSize = 16.sp, modifier = Modifier.weight(1f), fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal)
        if (checked) Text("✓", color = MaterialTheme.colorScheme.primary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AddOption(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SelAction(icon: ImageVector, label: String, modifier: Modifier, red: Boolean = false, onClick: () -> Unit) {
    val color = if (red) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = color)
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = color)
    }
}

/** Renglón grande con ícono, texto, valor opcional y flecha. */
@Composable
private fun MenuRow(icon: ImageVector, label: String, value: String? = null, divider: Boolean = true, onClick: () -> Unit) {
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 58.dp).clickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(16.dp))
            Text(label, fontSize = 17.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            if (value != null) {
                Text(value, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
    }
}

@Composable
private fun AddButton(onClick: () -> Unit) {
    Row(
        Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.primary).clickable(onClick = onClick).padding(start = 14.dp, end = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text("Agregar", color = MaterialTheme.colorScheme.onPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
}

@Composable
private fun EmptyMessage(text: String) {
    Text(
        text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 12.dp),
    )
}

@Composable
private fun Avatar(vm: MusicViewModel, sizeDp: Int) {
    Box(
        Modifier.size(sizeDp.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(2.dp)
            .clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Text(vm.profileName.take(1).uppercase(), fontSize = (sizeDp * 0.38f).sp, fontWeight = FontWeight.Bold)
        vm.profilePhoto?.let {
            AsyncImage(model = it, contentDescription = "Tu foto de perfil", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

// ================= Lo que suena + barra de abajo con el disco al centro =================

/** Franja con la canción que suena: se ve en todas las pantallas. Tocarla abre el reproductor. */
@Composable
private fun NowStrip(vm: MusicViewModel, song: Song, onOpen: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val dur = vm.duration.coerceAtLeast(1L)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 4.dp)
            .clip(RoundedCornerShape(16.dp)).background(c.surfaceVariant).clickable(onClick = onOpen),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(song.artUri, 42.dp, 8.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(song.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, fontSize = 13.sp, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = vm::toggle) {
                Icon(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (vm.isPlaying) "Pausa" else "Reproducir",
                    tint = c.onBackground, modifier = Modifier.size(30.dp))
            }
            IconButton(onClick = vm::next) { Icon(Icons.Rounded.SkipNext, "Siguiente", tint = c.onBackground) }
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(c.outlineVariant)) {
            Box(Modifier.fillMaxWidth((vm.position.toFloat() / dur).coerceIn(0f, 1f)).height(3.dp).background(c.primary))
        }
    }
}

@Composable
private fun BottomBar(vm: MusicViewModel, tab: Int, onTab: (Int) -> Unit, onDisc: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        // Espacio para que el disco del centro no tape la franja de arriba.
        Spacer(Modifier.height(26.dp))
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.outlineVariant))
                Row(
                    Modifier.fillMaxWidth().background(c.surfaceContainer).navigationBarsPadding().height(72.dp).padding(top = 8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    NavItem(NavIcon.Inicio, "Inicio", tab == 0, Modifier.weight(1f)) { onTab(0) }
                    NavItem(NavIcon.Buscar, "Buscar", tab == 1, Modifier.weight(1f)) { onTab(1) }
                    Spacer(Modifier.weight(1f))
                    NavItem(NavIcon.Biblioteca, "Biblioteca", tab == 2, Modifier.weight(1f)) { onTab(2) }
                    NavItem(NavIcon.Ajustes, "Ajustes", tab == 3, Modifier.weight(1f)) { onTab(3) }
                }
            }
            Box(Modifier.align(Alignment.TopCenter).offset(y = (-26).dp)) {
                CenterDisc(
                    spinning = vm.isPlaying, ring = c.background, red = c.primary,
                    description = vm.current?.let { "Abrir reproductor: ${it.title}" } ?: "Reproducir música",
                    onClick = onDisc,
                )
            }
        }
    }
}

@Composable
private fun NavItem(icon: NavIcon, label: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val muted = c.onSurfaceVariant
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        NavGlyph(icon, if (active) c.primary else muted, c.surfaceContainer, active)
        Spacer(Modifier.height(5.dp))
        Text(label, fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, color = if (active) c.onBackground else muted)
    }
}

// ================= Inicio =================

private fun greeting(): String = when (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Buenos días"
    in 12..18 -> "Buenas tardes"
    else -> "Buenas noches"
}

@Composable
private fun HomeScreen(vm: MusicViewModel, onOpen: (Route) -> Unit, onAdd: () -> Unit, onProfile: () -> Unit, onNewPlaylist: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 16.dp, bottom = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DiscLogo(38.dp, spinning = vm.isPlaying)
            Spacer(Modifier.width(10.dp))
            Text("Disco", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Box(Modifier.clip(CircleShape).clickable(onClick = onProfile)) { Avatar(vm, 46) }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(greeting(), fontSize = 16.sp, color = c.onSurfaceVariant)
                Text(vm.profileName, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            AddButton(onAdd)
        }
        Spacer(Modifier.height(22.dp))
        if (!vm.loaded) {
            Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.primary) }
            return@Column
        }
        if (vm.songs.isEmpty()) {
            EmptyMessage("Todavía no hay canciones. Toca \"Agregar\" para elegir tus archivos MP3, M4A, FLAC o una carpeta con música.")
            return@Column
        }
        Row(
            Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(28.dp)).background(c.inverseSurface)
                .clickable { vm.play(vm.songs, 0, "Toda tu música", shuffled = true) },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Rounded.Shuffle, null, tint = c.inverseOnSurface)
            Spacer(Modifier.width(10.dp))
            Text("Reproducir todo en aleatorio", color = c.inverseOnSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(20.dp))
        SectionTitle("Tu música")
        MenuRow(Icons.Rounded.Favorite, "Favoritos", vm.likes.size.toString()) { onOpen(Route("likes", title = "Favoritos")) }
        MenuRow(Icons.Rounded.History, "Escuchadas hace poco") { onOpen(Route("recent", title = "Escuchadas hace poco")) }
        MenuRow(Icons.Rounded.Download, "Agregadas hace poco") { onOpen(Route("new", title = "Agregadas hace poco")) }
        MenuRow(Icons.Rounded.BarChart, "Tu resumen", divider = false) { onOpen(Route("stats", title = "Tu resumen")) }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tus playlists", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text("Ver todas", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.primary,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onOpen(Route("playlists", title = "Playlists")) }.padding(8.dp))
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val shown = vm.playlists.take(3)
            shown.forEach { p ->
                PlaylistTile(p.name, Modifier.weight(1f)) { onOpen(Route("playlist", p.id, p.name)) }
            }
            if (shown.size < 3) {
                PlaylistTile("Nueva playlist", Modifier.weight(1f), add = true, onClick = onNewPlaylist)
                repeat(2 - shown.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun PlaylistTile(name: String, modifier: Modifier, add: Boolean = false, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(c.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(if (add) Icons.Rounded.Add else Icons.Rounded.MusicNote, null, tint = c.primary, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(name, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ================= Buscar =================

@Composable
private fun SearchScreen(vm: MusicViewModel, query: String, onQuery: (String) -> Unit, onOpen: (Route) -> Unit, onMenu: (Song) -> Unit) {
    val c = MaterialTheme.colorScheme
    val q = query.trim()
    val songs = if (q.isEmpty()) emptyList() else vm.songs.matching(q)
    val artists = if (q.isEmpty()) emptyList() else vm.songs.map { it.artist }.distinct().filter { it.contains(q, true) }.take(5)
    val albums = if (q.isEmpty()) emptyList() else vm.songs.groupBy { it.albumId }.values.filter { g -> g.first().album.contains(q, true) }.take(5)
    val currentId = vm.current?.id
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp)) {
        item {
            Text("Buscar", fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(14.dp)).background(c.surfaceVariant)
                    .border(2.dp, if (q.isEmpty()) Color.Transparent else c.primary, RoundedCornerShape(14.dp)).padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = c.onSurfaceVariant)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Canción, artista o álbum", color = c.onSurfaceVariant, fontSize = 17.sp)
                    BasicTextField(
                        value = query, onValueChange = onQuery, singleLine = true,
                        textStyle = TextStyle(color = c.onBackground, fontSize = 17.sp), cursorBrush = SolidColor(c.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQuery("") }) { Icon(Icons.Rounded.Close, "Borrar búsqueda") }
                }
            }
        }
        if (q.isEmpty()) {
            item { EmptyMessage("Escribe el nombre de una canción, un artista o un álbum.") }
        } else if (songs.isEmpty() && artists.isEmpty() && albums.isEmpty()) {
            item { EmptyMessage("No encontré nada con \"$q\".") }
        }
        if (artists.isNotEmpty()) {
            item { SectionTitle("Artistas") }
            items(artists) { a ->
                ResultRow(highlight(a, q, c.primary), "Artista", isPerson = true) { onOpen(Route("artist", a, a)) }
            }
        }
        if (songs.isNotEmpty()) {
            item { SectionTitle("Canciones") }
            itemsIndexed(songs.take(40), key = { _, s -> s.id }) { i, s ->
                SongRow(s, s.id == currentId, onClick = { vm.play(songs, i, "Buscar") }, onMore = { onMenu(s) })
            }
        }
        if (albums.isNotEmpty()) {
            item { SectionTitle("Álbumes") }
            items(albums) { g ->
                val f = g.first()
                ResultRow(highlight(f.album, q, c.primary), "Álbum · ${g.size} canciones", art = f.artUri) { onOpen(Route("album", f.albumId.toString(), f.album)) }
            }
        }
    }
}

private fun highlight(text: String, q: String, color: Color): AnnotatedString = buildAnnotatedString {
    val i = text.indexOf(q, ignoreCase = true)
    if (i < 0 || q.isEmpty()) { append(text); return@buildAnnotatedString }
    append(text.substring(0, i))
    withStyle(SpanStyle(color = color)) { append(text.substring(i, i + q.length)) }
    append(text.substring(i + q.length))
}

@Composable
private fun ResultRow(title: AnnotatedString, subtitle: String, isPerson: Boolean = false, art: android.net.Uri? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        if (isPerson) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.primary)
            }
        } else Cover(art, 48.dp, 8.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ================= Biblioteca =================

@Composable
private fun LibraryScreen(vm: MusicViewModel, onOpen: (Route) -> Unit, onAdd: () -> Unit, onSearch: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 16.dp, bottom = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Biblioteca", fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            AddButton(onAdd)
        }
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(c.surfaceVariant).clickable(onClick = onSearch).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = c.onSurfaceVariant)
            Spacer(Modifier.width(10.dp))
            Text("Buscar una canción o artista", color = c.onSurfaceVariant, fontSize = 16.sp)
        }
        Spacer(Modifier.height(8.dp))
        val albums = vm.songs.map { it.albumId }.distinct().size
        val artists = vm.songs.map { it.artist }.distinct().size
        val folders = vm.songs.map { it.folder }.distinct().size
        MenuRow(Icons.Rounded.MusicNote, "Canciones", vm.songs.size.toString()) { onOpen(Route("songs", title = "Canciones")) }
        MenuRow(Icons.Rounded.Album, "Álbumes", albums.toString()) { onOpen(Route("albums", title = "Álbumes")) }
        MenuRow(Icons.Rounded.Person, "Artistas", artists.toString()) { onOpen(Route("artists", title = "Artistas")) }
        MenuRow(Icons.AutoMirrored.Rounded.QueueMusic, "Playlists", vm.playlists.size.toString()) { onOpen(Route("playlists", title = "Playlists")) }
        MenuRow(Icons.Rounded.Favorite, "Favoritos", vm.likes.size.toString()) { onOpen(Route("likes", title = "Favoritos")) }
        MenuRow(Icons.Rounded.Folder, "Carpetas", folders.toString(), divider = false) { onOpen(Route("folders", title = "Carpetas")) }
    }
}

// ================= Listas (canciones, álbumes, artistas, playlists, carpetas) =================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RouteScreen(
    vm: MusicViewModel, r: Route, parent: String,
    onBack: () -> Unit, onOpen: (Route) -> Unit, onMenu: (Song) -> Unit,
    selected: Set<Long>, onToggle: (Long) -> Unit, onNewPlaylist: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val selecting = selected.isNotEmpty()
    val currentId = vm.current?.id
    val isGroup = r.type in listOf("albums", "artists", "playlists", "folders")
    val songs = remember(r, vm.songs, vm.likes, vm.playlists, vm.history, vm.sort) { if (isGroup) emptyList() else songsFor(vm, r) }
    var sortOpen by remember { mutableStateOf(false) }
    val playlist = if (r.type == "playlist") vm.playlists.find { it.id == r.key } else null
    var confirmDeletePl by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp)) {
        item {
            Row(
                Modifier.clip(RoundedCornerShape(22.dp)).clickable(onClick = onBack).heightIn(min = 44.dp).padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = c.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text(parent, color = c.onSurfaceVariant, fontSize = 16.sp)
            }
            Spacer(Modifier.height(6.dp))
            Text(r.title, fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp)
        }
        if (r.type == "stats") {
            item { StatsPanel(vm, onArtist = { onOpen(Route("artist", it, it)) }, onMenu = onMenu) }
        } else if (isGroup) {
            val rows: List<Triple<String, String, Route>> = when (r.type) {
                "albums" -> vm.songs.groupBy { it.albumId }.values.sortedBy { it.first().album.lowercase() }
                    .map { g -> Triple(g.first().album, "${g.first().artist} · ${g.size} canciones", Route("album", g.first().albumId.toString(), g.first().album)) }
                "artists" -> vm.songs.groupBy { it.artist }.entries.sortedBy { it.key.lowercase() }
                    .map { e -> Triple(e.key, "${e.value.size} canciones", Route("artist", e.key, e.key)) }
                "folders" -> vm.songs.groupBy { it.folder }.entries.sortedBy { it.key.lowercase() }
                    .map { e -> Triple(e.key, "${e.value.size} canciones", Route("folder", e.key, e.key.substringAfterLast('/'))) }
                else -> vm.playlists.map { p -> Triple(p.name, "${p.ids.size} canciones", Route("playlist", p.id, p.name)) }
            }
            item {
                Text("${rows.size} ${r.title.lowercase()}", fontSize = 15.sp, color = c.onSurfaceVariant)
                if (r.type == "playlists") {
                    Spacer(Modifier.height(12.dp))
                    Pill("Nueva playlist", Icons.AutoMirrored.Rounded.PlaylistAdd, primary = true, modifier = Modifier.fillMaxWidth(), onClick = onNewPlaylist)
                }
                Spacer(Modifier.height(8.dp))
                if (rows.isEmpty()) EmptyMessage(if (r.type == "playlists") "Todavía no tienes playlists." else "Nada por aquí todavía.")
            }
            items(rows, key = { it.third.type + it.third.key }) { (title, sub, route) ->
                val icon = when (r.type) {
                    "albums" -> Icons.Rounded.Album
                    "artists" -> Icons.Rounded.Person
                    "folders" -> Icons.Rounded.Folder
                    else -> Icons.AutoMirrored.Rounded.QueueMusic
                }
                val art = if (r.type == "albums") vm.songs.firstOrNull { it.albumId.toString() == route.key }?.artUri else null
                GroupRow(title, sub, art, icon) { onOpen(route) }
            }
        } else {
            item {
                Text("${songs.size} canciones", fontSize = 15.sp, color = c.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                if (songs.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(26.dp)).background(c.primary).clickable { vm.playInOrder(songs, r.title) },
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = c.onPrimary)
                            Spacer(Modifier.width(6.dp))
                            Text("Reproducir", color = c.onPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(26.dp)).background(c.inverseSurface).clickable { vm.play(songs, 0, r.title, shuffled = true) },
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Rounded.Shuffle, null, tint = c.inverseOnSurface)
                            Spacer(Modifier.width(6.dp))
                            Text("Aleatorio", color = c.inverseOnSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (playlist != null) {
                    TextButton(onClick = { confirmDeletePl = true }) { Text("Borrar playlist", color = c.primary) }
                } else Spacer(Modifier.height(8.dp))
                if (r.type in SORTABLE && songs.size > 1) {
                    Row(
                        Modifier.clip(RoundedCornerShape(22.dp)).clickable { sortOpen = true }.heightIn(min = 44.dp).padding(end = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.SwapVert, null, tint = c.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ordenar: ${SORTS.first { it.first == vm.sort }.second}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (songs.isEmpty()) {
                    EmptyMessage(
                        when (r.type) {
                            "likes" -> "Toca el corazón en una canción para guardarla aquí."
                            "recent" -> "Aquí aparecerán las canciones que escuches."
                            "playlist" -> "Usa los tres puntos de una canción para agregarla a esta playlist."
                            else -> "Nada por aquí todavía."
                        }
                    )
                }
            }
            itemsIndexed(songs, key = { _, s -> s.id }) { i, s ->
                SongRow(
                    s, s.id == currentId,
                    onClick = { if (selecting) onToggle(s.id) else vm.play(songs, i, r.title) },
                    onMore = { onMenu(s) },
                    selecting = selecting, selected = s.id in selected, onLongClick = { onToggle(s.id) },
                )
            }
        }
    }

    if (sortOpen) {
        ModalBottomSheet(onDismissRequest = { sortOpen = false }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                Text("Ordenar por", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                SORTS.forEach { (k, n) -> CheckItem(n, vm.sort == k) { vm.changeSort(k); sortOpen = false } }
            }
        }
    }

    if (confirmDeletePl && playlist != null) {
        AlertDialog(
            onDismissRequest = { confirmDeletePl = false },
            title = { Text("¿Borrar \"${playlist.name}\"?") },
            text = { Text("Las canciones siguen en tu teléfono; solo se borra la lista.") },
            confirmButton = { TextButton(onClick = { confirmDeletePl = false; vm.deletePlaylist(playlist.id); onBack() }) { Text("Borrar", color = c.primary) } },
            dismissButton = { TextButton(onClick = { confirmDeletePl = false }) { Text("Cancelar") } },
        )
    }
}

// ================= Ajustes =================

@Composable
private fun SettingsScreen(
    vm: MusicViewModel, onSleep: () -> Unit, onEq: () -> Unit, onTheme: () -> Unit, onProfile: () -> Unit,
    onExport: () -> Unit, onImport: () -> Unit, onHidden: () -> Unit,
) {
    val context = LocalContext.current
    val version = remember {
        try { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "" } catch (_: Exception) { "" }
    }
    val sleepText = when {
        vm.sleepAtEnd -> "Al terminar"
        vm.sleepLeft > 0 -> formatTime(vm.sleepLeft)
        else -> "Apagado"
    }
    val eqText = if (vm.eqPreset < 0) "Apagado" else vm.eqNames().getOrNull(vm.eqPreset) ?: "Normal"
    val themeText = when (vm.theme) { "light" -> "Claro"; "dark" -> "Oscuro"; else -> "Auto" }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 16.dp, bottom = 24.dp)) {
        Text("Ajustes", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        SettingsGroup("Reproducción") {
            SettingRow(Icons.Rounded.Bedtime, "Temporizador", sleepText, onClick = onSleep)
            SettingRow(Icons.Rounded.Equalizer, "Ecualizador", eqText, last = true, onClick = onEq)
        }
        SettingsGroup("Tu música") {
            SettingRow(Icons.Rounded.Refresh, "Buscar música nueva") { vm.load() }
            SettingRow(Icons.AutoMirrored.Rounded.Subject, "Buscar letras que faltan") { vm.allLyrics() }
            SettingRow(Icons.Rounded.Visibility, "Mostrar canciones quitadas", vm.hiddenCount.toString(), onClick = onHidden)
            SettingRow(Icons.Rounded.Upload, "Respaldar playlists y favoritos", onClick = onExport)
            SettingRow(Icons.Rounded.Restore, "Recuperar un respaldo", last = true, onClick = onImport)
        }
        SettingsGroup("General") {
            SettingRow(Icons.Rounded.Person, "Perfil", vm.profileName, onClick = onProfile)
            SettingRow(Icons.Rounded.Contrast, "Apariencia", "${paletteOf(vm.color).name} · $themeText", onClick = onTheme)
            SettingRow(Icons.Rounded.Info, "Acerca de Disco", "v$version", last = true) { }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 6.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) { content() }
}

@Composable
private fun SettingRow(icon: ImageVector, label: String, value: String? = null, last: Boolean = false, onClick: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onClick).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Text(label, fontSize = 16.sp, modifier = Modifier.weight(1f))
            if (value != null) { Text(value, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.width(4.dp)) }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!last) Box(Modifier.fillMaxWidth().padding(start = 52.dp).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
    }
}

// ================= Reproduciendo =================

@Composable
private fun NowPlaying(
    vm: MusicViewModel, backdrop: Brush, hasCover: Boolean, onFindCover: () -> Unit, onClose: () -> Unit, onMore: () -> Unit, onLyrics: () -> Unit,
    onAdd: () -> Unit, onSleep: () -> Unit, onQueue: () -> Unit,
) {
    val song = vm.current ?: return
    val c = MaterialTheme.colorScheme
    val ink = c.onBackground
    Column(
        Modifier.fillMaxSize().background(backdrop).pointerInput(Unit) {}.statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Cerrar", tint = ink, modifier = Modifier.size(30.dp)) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Reproduciendo desde", fontSize = 12.sp, color = c.onSurfaceVariant)
                Text(vm.playingFrom, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onMore) { Icon(Icons.Rounded.MoreHoriz, "Más opciones", tint = ink) }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
            CoverVinyl(Modifier.fillMaxSize(), song.artUri, vm.isPlaying, c.primary)
            if (!hasCover) {
                Row(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp).height(44.dp).clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFFF3F3F3)).clickable(onClick = onFindCover).padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Search, null, tint = Color(0xFF111111), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Buscar portada", color = Color(0xFF111111), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 50.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(song.title, fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(song.artist, fontSize = 16.sp, color = c.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val liked = song.id in vm.likes
            IconButton(onClick = { vm.toggleLike(song.id) }, modifier = Modifier.align(Alignment.CenterEnd)) {
                Icon(if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (liked) "Quitar de favoritos" else "Me gusta",
                    tint = if (liked) c.primary else ink, modifier = Modifier.size(28.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        var dragging by remember { mutableStateOf<Float?>(null) }
        val dur = vm.duration.coerceAtLeast(1L)
        SeekBar(
            progress = dragging ?: (vm.position.toFloat() / dur).coerceIn(0f, 1f),
            active = c.primary, track = c.onSurfaceVariant.copy(alpha = 0.25f),
            onSeek = { dragging = it },
            onSeekEnd = { dragging?.let { vm.seekTo((it * dur).toLong()) }; dragging = null },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(dragging?.let { (it * dur).toLong() } ?: vm.position), fontSize = 13.sp, color = c.onSurfaceVariant)
            Text(formatTime(vm.duration), fontSize = 13.sp, color = c.onSurfaceVariant)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::toggleShuffle) {
                Icon(Icons.Rounded.Shuffle, if (vm.shuffle) "Aleatorio activado" else "Aleatorio", tint = if (vm.shuffle) c.primary else ink)
            }
            IconButton(onClick = vm::previous, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.SkipPrevious, "Anterior", tint = ink, modifier = Modifier.size(38.dp)) }
            Box(
                Modifier.size(80.dp).clip(CircleShape).background(c.primary).clickable(onClick = vm::toggle),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (vm.isPlaying) "Pausa" else "Reproducir",
                    tint = c.onPrimary, modifier = Modifier.size(40.dp))
            }
            IconButton(onClick = vm::next, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.SkipNext, "Siguiente", tint = ink, modifier = Modifier.size(38.dp)) }
            IconButton(onClick = vm::cycleRepeat) {
                Icon(
                    if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    when (vm.repeatMode) { Player.REPEAT_MODE_ONE -> "Repetir una canción"; Player.REPEAT_MODE_ALL -> "Repetir todo"; else -> "Repetir desactivado" },
                    tint = if (vm.repeatMode != Player.REPEAT_MODE_OFF) c.primary else ink,
                )
            }
        }
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val sleepLabel = when { vm.sleepAtEnd -> "Al final"; vm.sleepLeft > 0 -> formatTime(vm.sleepLeft); else -> "Dormir" }
            BoxButton(Icons.AutoMirrored.Rounded.Subject, "Letra", Modifier.weight(1f), onLyrics)
            BoxButton(Icons.AutoMirrored.Rounded.PlaylistAdd, "Playlist", Modifier.weight(1f), onAdd)
            BoxButton(Icons.Rounded.Bedtime, sleepLabel, Modifier.weight(1f), onSleep, active = vm.sleepLeft > 0 || vm.sleepAtEnd)
            BoxButton(Icons.AutoMirrored.Rounded.QueueMusic, "Cola", Modifier.weight(1f), onQueue)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun BoxButton(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit, active: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(c.surfaceVariant).clickable(onClick = onClick).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = if (active) c.primary else c.onBackground, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 12.sp, color = if (active) c.primary else c.onBackground, maxLines = 1)
    }
}

// ================= Letra =================

@Composable
private fun LyricsScreen(vm: MusicViewModel, backdrop: Brush, onClose: () -> Unit, onEdit: () -> Unit, onFind: () -> Unit, onSync: () -> Unit) {
    val song = vm.current ?: return
    val c = MaterialTheme.colorScheme
    val raw = vm.lyricsFor(song.id)
    LaunchedEffect(song.id) { vm.autoLyrics(song) }
    val lines = remember(raw) { raw?.let { parseLyrics(it) } ?: emptyList() }
    val synced = lines.isNotEmpty() && lines.first().timeMs >= 0
    val currentIndex = if (synced) lines.indexOfLast { it.timeMs <= vm.position + 300 } else -1
    val listState = rememberLazyListState()
    LaunchedEffect(currentIndex) { if (currentIndex > 1) listState.animateScrollToItem(currentIndex - 1) }

    Column(Modifier.fillMaxSize().background(backdrop).pointerInput(Unit) {}.statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Cerrar letra", modifier = Modifier.size(30.dp)) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(song.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, fontSize = 13.sp, color = c.onSurfaceVariant, maxLines = 1)
            }
            IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, "Editar letra") }
        }
        if (lines.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (vm.lyricsLoading == song.id) "Buscando la letra…" else "Sin letra todavía", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Búscala en internet o pégala tú.",
                    textAlign = TextAlign.Center, color = c.onSurfaceVariant, fontSize = 15.sp)
                Spacer(Modifier.height(18.dp))
                Pill("Buscar letra", Icons.Rounded.Search, primary = true, onClick = onFind)
                Spacer(Modifier.height(10.dp))
                Pill("Pegar letra", Icons.Rounded.Edit, primary = false, onClick = onEdit)
            }
        } else {
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LyricChip(Icons.Rounded.Sync, if (synced) "Volver a sincronizar" else "Sincronizar tocando", main = !synced, onClick = onSync)
                LyricChip(Icons.Rounded.Search, "Buscar otra", main = false, onClick = onFind)
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                itemsIndexed(lines) { i, line ->
                    val color = when {
                        !synced -> c.onBackground
                        i == currentIndex -> c.onBackground
                        i < currentIndex -> c.onSurfaceVariant.copy(alpha = 0.5f)
                        else -> c.onSurfaceVariant
                    }
                    Text(
                        line.text.ifBlank { "♪" }, fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp, color = color,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = synced) { vm.seekTo(line.timeMs) },
                    )
                }
            }
        }
        val dur = vm.duration.coerceAtLeast(1L)
        Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(c.outlineVariant)) {
            Box(Modifier.fillMaxWidth((vm.position.toFloat() / dur).coerceIn(0f, 1f)).height(5.dp).background(c.primary))
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(vm.position), fontSize = 13.sp, color = c.onSurfaceVariant)
            Text(formatTime(vm.duration), fontSize = 13.sp, color = c.onSurfaceVariant)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::previous, modifier = Modifier.size(52.dp)) { Icon(Icons.Rounded.SkipPrevious, "Anterior", modifier = Modifier.size(32.dp)) }
            Spacer(Modifier.width(28.dp))
            Box(Modifier.size(68.dp).clip(CircleShape).background(c.primary).clickable(onClick = vm::toggle), contentAlignment = Alignment.Center) {
                Icon(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (vm.isPlaying) "Pausa" else "Reproducir",
                    tint = c.onPrimary, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.width(28.dp))
            IconButton(onClick = vm::next, modifier = Modifier.size(52.dp)) { Icon(Icons.Rounded.SkipNext, "Siguiente", modifier = Modifier.size(32.dp)) }
        }
    }
}

@Composable
private fun LyricChip(icon: ImageVector, label: String, main: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(if (main) c.primary else c.surfaceVariant).clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = if (main) c.onPrimary else c.onBackground
        Icon(icon, null, tint = ink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1)
    }
}

// ================= Permiso =================

@Composable
fun PermissionScreen(onAsk: () -> Unit, onSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().padding(28.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DiscLogo(110.dp)
        Spacer(Modifier.height(24.dp))
        Text("Disco", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Para mostrar tus canciones, la app necesita permiso para leer la música de tu teléfono. Tus canciones nunca se suben a internet.",
            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp,
        )
        Spacer(Modifier.height(24.dp))
        Pill("Dar permiso", Icons.Rounded.LibraryMusic, primary = true, modifier = Modifier.fillMaxWidth(), onClick = onAsk)
        TextButton(onClick = onSettings) { Text("Abrir ajustes de la app", color = MaterialTheme.colorScheme.primary) }
    }
}
