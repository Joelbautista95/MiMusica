package com.joel.mimusica.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.joel.mimusica.MusicViewModel
import com.joel.mimusica.Song
import com.joel.mimusica.formatTime

/** Qué se está viendo: un álbum, un artista o una playlist. */
data class Detail(val type: String, val key: String)

private val TABS = listOf("Canciones", "Álbumes", "Artistas", "Playlists", "Favoritos")

private fun List<Song>.matching(q: String): List<Song> {
    val t = q.trim()
    if (t.isEmpty()) return this
    return filter { it.title.contains(t, true) || it.artist.contains(t, true) || it.album.contains(t, true) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(vm: MusicViewModel) {
    val context = LocalContext.current
    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var detail by remember { mutableStateOf<Detail?>(null) }
    var nowPlayingOpen by rememberSaveable { mutableStateOf(false) }
    var menuSong by remember { mutableStateOf<Song?>(null) }
    var addSongs by remember { mutableStateOf<List<Song>?>(null) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    val selecting = selected.isNotEmpty()
    val toggleSel: (Long) -> Unit = { id -> selected = if (id in selected) selected - id else selected + id }
    var newPlaylistOpen by remember { mutableStateOf(false) }
    var newPlaylistSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var queueOpen by remember { mutableStateOf(false) }
    var addMusicOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<List<Song>?>(null) }

    // Ventana de Android para confirmar que se borra el archivo.
    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        vm.onDeleteResult(r.resultCode == Activity.RESULT_OK)
    }
    LaunchedEffect(vm.pendingDelete) {
        vm.pendingDelete?.let { deleteLauncher.launch(IntentSenderRequest.Builder(it).build()) }
    }

    // Selector de archivos de Android: MP3, M4A, FLAC, OGG, WAV, AAC, OPUS…
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        vm.importFiles(uris)
    }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { vm.importFolder(it) }
    }
    LaunchedEffect(vm.message) {
        vm.message?.let { toast(it); vm.message = null }
    }

    BackHandler(enabled = nowPlayingOpen) { nowPlayingOpen = false }
    BackHandler(enabled = !nowPlayingOpen && detail != null && !selecting) { detail = null }
    BackHandler(enabled = !nowPlayingOpen && selecting) { selected = emptySet() }
    // Si cambias de pestaña o de álbum, se limpia la selección.
    LaunchedEffect(tab, detail) { selected = emptySet() }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            if (selecting) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { selected = emptySet() }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancelar selección", tint = MaterialTheme.colorScheme.onBackground)
                    }
                    Text(
                        if (selected.size == 1) "1 seleccionada" else "${selected.size} seleccionadas",
                        fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        val all = songsInView(vm, tab, query, detail).map { it.id }.toSet()
                        selected = if (selected.containsAll(all)) emptySet() else all
                    }) { Text("Todas", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold) }
                }
            }
            Box(Modifier.weight(1f)) {
                val d = detail
                if (d == null) {
                    Library(
                        vm = vm,
                        tab = tab,
                        onTab = { tab = it },
                        query = query,
                        onQuery = { query = it },
                        onMenu = { menuSong = it },
                        onOpen = { detail = it },
                        onNewPlaylist = { newPlaylistSongs = emptyList(); newPlaylistOpen = true },
                        selected = selected,
                        onToggle = toggleSel,
                        onAdd = { addMusicOpen = true },
                    )
                } else {
                    DetailScreen(vm, d, onBack = { detail = null }, onMenu = { menuSong = it }, selected = selected, onToggle = toggleSel)
                }
            }
            vm.importing?.let { text ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = MaterialTheme.colorScheme.primary, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(text, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (selecting) {
                val picked = vm.songs.filter { it.id in selected }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SelAction(Icons.AutoMirrored.Rounded.PlaylistAdd, "Playlist", Modifier.weight(1f)) { addSongs = picked }
                    SelAction(Icons.Rounded.VisibilityOff, "Quitar", Modifier.weight(1f)) { vm.hideSongs(picked); selected = emptySet() }
                    SelAction(Icons.Rounded.Delete, "Borrar", Modifier.weight(1f), red = true) { confirmDelete = picked }
                }
            } else {
                vm.current?.let { MiniPlayer(vm, it, onOpen = { nowPlayingOpen = true }) }
            }
            Spacer(Modifier.navigationBarsPadding())
        }

        AnimatedVisibility(
            visible = nowPlayingOpen && vm.current != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            NowPlaying(
                vm = vm,
                onClose = { nowPlayingOpen = false },
                onMore = { menuSong = vm.current },
                onAdd = { addSongs = listOfNotNull(vm.current) },
                onQueue = { queueOpen = true },
            )
        }
    }

    // ---------- Menú de una canción ----------
    menuSong?.let { s ->
        ModalBottomSheet(onDismissRequest = { menuSong = null }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                Text(s.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(s.artist, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                SheetItem("Reproducir después") { vm.playNext(s); menuSong = null; toast("Sonará después") }
                val liked = s.id in vm.likes
                SheetItem(if (liked) "Quitar de favoritos" else "Agregar a favoritos") {
                    vm.toggleLike(s.id); menuSong = null
                    toast(if (liked) "Quitada de favoritos" else "Agregada a favoritos")
                }
                SheetItem("Agregar a playlist") { menuSong = null; addSongs = listOf(s) }
                val d = detail
                if (d != null && d.type == "playlist" && !nowPlayingOpen) {
                    SheetItem("Quitar de esta playlist") { vm.removeFromPlaylist(d.key, s.id); menuSong = null }
                }
                SheetItem("Ver artista") { detail = Detail("artist", s.artist); nowPlayingOpen = false; menuSong = null }
                SheetItem("Ver álbum") { detail = Detail("album", s.albumId.toString()); nowPlayingOpen = false; menuSong = null }
                SheetItem("Quitar de la biblioteca") { vm.hideSong(s); menuSong = null }
                SheetItem("Seleccionar varias") { selected = setOf(s.id); menuSong = null; nowPlayingOpen = false }
                SheetItem("Borrar del teléfono", red = true) { confirmDelete = listOf(s); menuSong = null }
            }
        }
    }

    // ---------- Agregar música ----------
    if (addMusicOpen) {
        ModalBottomSheet(onDismissRequest = { addMusicOpen = false }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                Text("Agregar música", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("MP3, M4A, FLAC, OGG, WAV, AAC y OPUS", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                AddOption(Icons.Rounded.AudioFile, "Elegir archivos", "Selecciona una o varias canciones") {
                    addMusicOpen = false
                    pickFiles.launch(arrayOf("audio/*"))
                }
                AddOption(Icons.Rounded.Folder, "Elegir una carpeta", "Agrega todas las canciones de una carpeta") {
                    addMusicOpen = false
                    pickFolder.launch(null)
                }
                AddOption(Icons.Rounded.Refresh, "Buscar en el teléfono", "Vuelve a revisar la carpeta Música y Descargas") {
                    addMusicOpen = false
                    vm.load()
                }
                if (vm.hiddenCount > 0) {
                    AddOption(Icons.Rounded.Visibility, "Mostrar canciones quitadas", "${vm.hiddenCount} canciones que quitaste de la biblioteca") {
                        addMusicOpen = false
                        vm.showHidden()
                    }
                }
            }
        }
    }

    // ---------- Confirmar borrado ----------
    confirmDelete?.let { s ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(if (s.size == 1) "¿Borrar \"${s[0].title}\" del teléfono?" else "¿Borrar ${s.size} canciones del teléfono?") },
            text = { Text("Los archivos se eliminan de tu teléfono y no se pueden recuperar. Si solo quieres dejar de verlos, usa \"Quitar\".") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = null; vm.deleteFromPhone(s); selected = emptySet() }) {
                    Text("Borrar", color = MaterialTheme.colorScheme.primary)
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

    // ---------- Crear playlist ----------
    if (newPlaylistOpen) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newPlaylistOpen = false },
            title = { Text("Nueva playlist") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, singleLine = true, label = { Text("Nombre") })
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    vm.createPlaylist(name, newPlaylistSongs.map { it.id })
                    selected = emptySet()
                    newPlaylistOpen = false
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
}

@Composable
private fun SheetItem(text: String, red: Boolean = false, onClick: () -> Unit) {
    Text(
        text,
        fontSize = 16.sp,
        color = if (red) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
        fontWeight = if (red) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
    )
}

@Composable
private fun AddOption(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------- Biblioteca ----------

@Composable
private fun Library(
    vm: MusicViewModel,
    tab: Int,
    onTab: (Int) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    onMenu: (Song) -> Unit,
    onOpen: (Detail) -> Unit,
    onNewPlaylist: () -> Unit,
    onAdd: () -> Unit,
    selected: Set<Long>,
    onToggle: (Long) -> Unit,
) {
    val selecting = selected.isNotEmpty()
    val currentId = vm.current?.id
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Biblioteca", fontSize = 32.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.primary).clickable(onClick = onAdd),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Agregar música", tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
            Spacer(Modifier.height(14.dp))
            SearchField(query, onQuery)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TABS.forEachIndexed { i, label -> Chip(label, selected = i == tab) { onTab(i) } }
            }
        }

        if (!vm.loaded) {
            item {
                Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            return@LazyColumn
        }
        if (vm.songs.isEmpty()) {
            item {
                EmptyMessage("Todavía no hay canciones. Toca el botón rojo + para elegir tus archivos MP3, M4A, FLAC u otra carpeta con música.")
                Pill("Agregar música", Icons.Rounded.Add, primary = true, modifier = Modifier.fillMaxWidth(), onClick = onAdd)
            }
            return@LazyColumn
        }

        when (tab) {
            0, 4 -> {
                val base = if (tab == 4) vm.songs.filter { it.id in vm.likes } else vm.songs
                val list = base.matching(query)
                val from = TABS[tab]
                item { SectionBar("${list.size} canciones", "Aleatorio", Icons.Rounded.Shuffle) { vm.play(list, 0, from, shuffled = true) } }
                if (list.isEmpty()) {
                    item { EmptyMessage(if (tab == 4) "Toca el corazón en una canción para guardarla aquí." else "Nada coincide con tu búsqueda.") }
                }
                itemsIndexed(list, key = { _, s -> s.id }) { i, s ->
                    SongRow(
                        s, s.id == currentId,
                        onClick = { if (selecting) onToggle(s.id) else vm.play(list, i, from) },
                        onMore = { onMenu(s) },
                        selecting = selecting, selected = s.id in selected, onLongClick = { onToggle(s.id) },
                    )
                }
            }
            1 -> {
                val albums = vm.songs.groupBy { it.albumId }.values
                    .filter { g -> query.isBlank() || g.any { it.album.contains(query.trim(), true) || it.artist.contains(query.trim(), true) } }
                    .sortedBy { it.first().album.lowercase() }
                item { SectionBar("${albums.size} álbumes") }
                items(albums, key = { it.first().albumId }) { g ->
                    val first = g.first()
                    GroupRow(first.album, "${first.artist} · ${g.size} canciones", first.artUri, Icons.Rounded.Album) {
                        onOpen(Detail("album", first.albumId.toString()))
                    }
                }
            }
            2 -> {
                val artists = vm.songs.groupBy { it.artist }.entries
                    .filter { query.isBlank() || it.key.contains(query.trim(), true) }
                    .sortedBy { it.key.lowercase() }
                item { SectionBar("${artists.size} artistas") }
                items(artists, key = { it.key }) { e ->
                    GroupRow(e.key, "${e.value.size} canciones", null, Icons.Rounded.Person) { onOpen(Detail("artist", e.key)) }
                }
            }
            3 -> {
                val lists = vm.playlists.filter { query.isBlank() || it.name.contains(query.trim(), true) }
                item { SectionBar("${lists.size} playlists", "Nueva playlist", Icons.AutoMirrored.Rounded.PlaylistAdd, onNewPlaylist) }
                if (lists.isEmpty()) item { EmptyMessage("Crea tu primera playlist con el botón de arriba.") }
                items(lists, key = { it.id }) { p ->
                    GroupRow(p.name, "${p.ids.size} canciones", null, Icons.AutoMirrored.Rounded.QueueMusic) { onOpen(Detail("playlist", p.id)) }
                }
            }
        }
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text("Buscar canciones, artistas, álbumes", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp, maxLines = 1)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onBackground, fontSize = 16.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .height(36.dp)
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun EmptyMessage(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 14.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 12.dp),
    )
}

// ---------- Álbum / artista / playlist ----------

@Composable
private fun DetailScreen(
    vm: MusicViewModel,
    detail: Detail,
    onBack: () -> Unit,
    onMenu: (Song) -> Unit,
    selected: Set<Long>,
    onToggle: (Long) -> Unit,
) {
    val selecting = selected.isNotEmpty()
    val playlist = if (detail.type == "playlist") vm.playlists.find { it.id == detail.key } else null
    if (detail.type == "playlist" && playlist == null) {
        LaunchedEffect(detail) { onBack() }
        return
    }
    val songs: List<Song> = when (detail.type) {
        "album" -> vm.songs.filter { it.albumId.toString() == detail.key }
        "artist" -> vm.songs.filter { it.artist == detail.key }
        else -> playlist!!.ids.mapNotNull { vm.songById(it) }
    }
    val title = when (detail.type) {
        "album" -> songs.firstOrNull()?.album ?: "Álbum"
        "artist" -> detail.key
        else -> playlist!!.name
    }
    val label = when (detail.type) {
        "album" -> "Álbum · ${songs.firstOrNull()?.artist ?: ""}"
        "artist" -> "Artista"
        else -> "Playlist"
    }
    var confirmDelete by remember { mutableStateOf(false) }
    val currentId = vm.current?.id

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp)) {
        item {
            Row(
                Modifier.clip(RoundedCornerShape(22.dp)).clickable(onClick = onBack).heightIn(min = 44.dp).padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text("Regresar", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                if (detail.type == "album") {
                    Cover(songs.firstOrNull()?.artUri, 130.dp, 14.dp)
                } else {
                    Box(
                        Modifier.size(130.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (detail.type == "artist") Icons.Rounded.Person else Icons.Rounded.LibraryMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(52.dp),
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f).padding(bottom = 4.dp)) {
                    Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(title, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, lineHeight = 29.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text("${songs.size} canciones", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pill("Reproducir", Icons.Rounded.PlayArrow, primary = true, modifier = Modifier.weight(1f)) { vm.playInOrder(songs, title) }
                Pill("Aleatorio", Icons.Rounded.Shuffle, primary = false, modifier = Modifier.weight(1f)) { vm.play(songs, 0, title, shuffled = true) }
            }
            if (playlist != null) {
                TextButton(onClick = { confirmDelete = true }) { Text("Borrar playlist", color = MaterialTheme.colorScheme.primary) }
            } else {
                Spacer(Modifier.height(8.dp))
            }
            if (songs.isEmpty()) EmptyMessage("Todavía no hay canciones aquí. Usa los tres puntos de una canción para agregarla.")
        }
        itemsIndexed(songs, key = { _, s -> s.id }) { i, s ->
            SongRow(
                s, s.id == currentId,
                onClick = { if (selecting) onToggle(s.id) else vm.play(songs, i, title) },
                onMore = { onMenu(s) },
                selecting = selecting, selected = s.id in selected, onLongClick = { onToggle(s.id) },
            )
        }
    }

    if (confirmDelete && playlist != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Borrar \"${playlist.name}\"?") },
            text = { Text("Las canciones siguen en tu teléfono; solo se borra la lista.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; vm.deletePlaylist(playlist.id); onBack() }) {
                    Text("Borrar", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

// ---------- Reproduciendo ----------

@Composable
private fun NowPlaying(vm: MusicViewModel, onClose: () -> Unit, onMore: () -> Unit, onAdd: () -> Unit, onQueue: () -> Unit) {
    val song = vm.current ?: return
    val ink = MaterialTheme.colorScheme.onBackground
    val red = MaterialTheme.colorScheme.primary
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Cerrar", tint = ink, modifier = Modifier.size(30.dp)) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Reproduciendo desde", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(vm.playingFrom, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onMore) { Icon(Icons.Rounded.MoreVert, contentDescription = "Más opciones", tint = ink) }
        }

        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            DiscArt(Modifier.fillMaxSize(0.64f))
            AsyncImage(model = song.artUri, contentDescription = "Portada de ${song.album}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(song.title, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp)
                Text("${song.artist} · ${song.album}", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val liked = song.id in vm.likes
            IconButton(onClick = { vm.toggleLike(song.id) }) {
                Icon(
                    if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (liked) "Quitar de favoritos" else "Me gusta",
                    tint = if (liked) red else ink,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        Column {
            var dragging by remember { mutableStateOf<Float?>(null) }
            val dur = vm.duration.coerceAtLeast(1L)
            Slider(
                value = dragging ?: (vm.position.toFloat() / dur).coerceIn(0f, 1f),
                onValueChange = { dragging = it },
                onValueChangeFinished = {
                    dragging?.let { vm.seekTo((it * dur).toLong()) }
                    dragging = null
                },
                colors = SliderDefaults.colors(
                    thumbColor = red,
                    activeTrackColor = red,
                    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
                ),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val shown = dragging?.let { (it * dur).toLong() } ?: vm.position
                Text(formatTime(shown), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatTime(vm.duration), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::toggleShuffle) {
                Icon(Icons.Rounded.Shuffle, contentDescription = if (vm.shuffle) "Aleatorio activado" else "Aleatorio", tint = if (vm.shuffle) red else ink)
            }
            IconButton(onClick = vm::previous, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Anterior", tint = ink, modifier = Modifier.size(36.dp))
            }
            RoundPlayButton(vm.isPlaying, vm::toggle)
            IconButton(onClick = vm::next, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Siguiente", tint = ink, modifier = Modifier.size(36.dp))
            }
            IconButton(onClick = vm::cycleRepeat) {
                Icon(
                    if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = when (vm.repeatMode) {
                        Player.REPEAT_MODE_ONE -> "Repetir una canción"
                        Player.REPEAT_MODE_ALL -> "Repetir todo"
                        else -> "Repetir desactivado"
                    },
                    tint = if (vm.repeatMode != Player.REPEAT_MODE_OFF) red else ink,
                )
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onAdd, modifier = Modifier.weight(1f).heightIn(min = 46.dp)) {
                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Agregar a playlist", color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(onClick = onQueue, modifier = Modifier.heightIn(min = 46.dp)) {
                Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Cola", color = ink)
            }
        }
    }
}

// ---------- Permiso ----------

@Composable
fun PermissionScreen(onAsk: () -> Unit, onSettings: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DiscArt(Modifier.size(120.dp))
        Spacer(Modifier.height(24.dp))
        Text("Disco", fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Para mostrar tus canciones, la app necesita permiso para leer la música de tu teléfono. No sube nada a internet.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 15.sp,
        )
        Spacer(Modifier.height(24.dp))
        Pill("Dar permiso", Icons.Rounded.LibraryMusic, primary = true, modifier = Modifier.fillMaxWidth(), onClick = onAsk)
        TextButton(onClick = onSettings) { Text("Abrir ajustes de la app", color = MaterialTheme.colorScheme.primary) }
    }
}

/** Canciones que se ven ahora en pantalla (para "Seleccionar todas"). */
private fun songsInView(vm: MusicViewModel, tab: Int, query: String, detail: Detail?): List<Song> {
    if (detail != null) {
        return when (detail.type) {
            "album" -> vm.songs.filter { it.albumId.toString() == detail.key }
            "artist" -> vm.songs.filter { it.artist == detail.key }
            else -> vm.playlists.find { it.id == detail.key }?.ids?.mapNotNull { vm.songById(it) } ?: emptyList()
        }
    }
    return when (tab) {
        0 -> vm.songs.matching(query)
        4 -> vm.songs.filter { it.id in vm.likes }.matching(query)
        else -> emptyList()
    }
}

@Composable
private fun SelAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier, red: Boolean = false, onClick: () -> Unit) {
    val color = if (red) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = color)
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = color)
    }
}
