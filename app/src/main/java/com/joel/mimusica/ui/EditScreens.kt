package com.joel.mimusica.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joel.mimusica.CoverResult
import com.joel.mimusica.Covers
import com.joel.mimusica.MusicViewModel
import com.joel.mimusica.Song
import com.joel.mimusica.formatTime

@Composable
private fun BackRow(onClose: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(22.dp)).clickable(onClick = onClose).heightIn(min = 48.dp).padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Text("Volver", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BigButton(text: String, enabled: Boolean, busy: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(27.dp))
            .background(if (enabled) c.primary else c.surfaceVariant).clickable(enabled = enabled && !busy, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(24.dp), color = c.onPrimary, strokeWidth = 2.5.dp)
        else Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (enabled) c.onPrimary else c.onSurfaceVariant)
    }
}

/** Corregir título, artista, álbum y portada. */
@Composable
fun EditSongScreen(vm: MusicViewModel, song: Song, onSearch: () -> Unit, onClose: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var title by remember(song.id) { mutableStateOf(song.title) }
    var artist by remember(song.id) { mutableStateOf(song.artist.takeIf { it != "Artista desconocido" } ?: "") }
    var album by remember(song.id) { mutableStateOf(song.album.takeIf { it != "Sin álbum" } ?: "") }
    var photo by remember(song.id) { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { if (it != null) photo = it }
    BackHandler(onBack = onClose)

    Column(
        Modifier.fillMaxSize().background(c.background).pointerInput(Unit) {}.statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        BackRow(onClose)
        Text("Editar datos", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Cover(photo ?: song.artUri, 132.dp, 16.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SourceButton(Icons.Rounded.Image, "Mi galería") { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                SourceButton(Icons.Rounded.Search, "En internet", onSearch)
            }
        }
        Spacer(Modifier.height(20.dp))
        Field("Título", title) { title = it }
        Field("Artista", artist) { artist = it }
        Field("Álbum o sencillo", album) { album = it }
        Spacer(Modifier.height(16.dp))
        BigButton("Guardar", enabled = title.isNotBlank(), busy = busy) {
            busy = true
            vm.saveEdit(song, title, artist, album, photo) { ok -> busy = false; if (ok) onClose() }
        }
        if (song.edited) {
            TextButton(onClick = { vm.undoEdit(song, onClose) }, modifier = Modifier.fillMaxWidth()) {
                Text("Volver a los datos del archivo", color = c.onBackground, fontSize = 15.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Los cambios solo se ven en Disco; tu archivo de música no se modifica.",
            fontSize = 13.sp, color = c.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SourceButton(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = { onChange(it.take(120)) }, label = { Text(label) }, singleLine = true,
        shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
    )
}

/** Busca la portada en internet y deja escoger la correcta. */
@Composable
fun SearchCoverScreen(vm: MusicViewModel, song: Song, onManual: () -> Unit, onDone: () -> Unit, onClose: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    var text by remember(song.id) { mutableStateOf(Covers.queryFor(song)) }
    var query by remember(song.id) { mutableStateOf(text) }
    var attempt by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var offline by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<CoverResult>>(emptyList()) }
    var chosen by remember { mutableStateOf<CoverResult?>(null) }
    var busy by remember { mutableStateOf(false) }
    BackHandler(onBack = onClose)
    LaunchedEffect(query, attempt) {
        loading = true
        val found = vm.searchCovers(query, song)
        offline = found == null
        results = found ?: emptyList()
        chosen = results.firstOrNull()
        loading = false
    }
    val search = { if (text.isNotBlank()) { focus.clearFocus(); query = text; attempt++ } }

    Column(
        Modifier.fillMaxSize().background(c.background).pointerInput(Unit) {}.statusBarsPadding().navigationBarsPadding().imePadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        BackRow(onClose)
        Text("¿Cuál es tu canción?", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = text, onValueChange = { text = it.take(120) }, singleLine = true, shape = RoundedCornerShape(14.dp),
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { search() }),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = c.primary)
                offline || results.isEmpty() -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (offline) "No se pudo buscar. Revisa tu conexión a internet."
                        else "No encontré esa canción. Prueba con otro nombre o pon los datos tú.",
                        fontSize = 15.sp, color = c.onSurfaceVariant, textAlign = TextAlign.Center,
                    )
                    if (offline) TextButton(onClick = { search() }) { Text("Intentar de nuevo", color = c.primary) }
                }
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                    items(results) { r -> ResultCard(r, r == chosen) { chosen = r } }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        BigButton("Usar estos datos", enabled = !loading && chosen != null, busy = busy) {
            chosen?.let { r ->
                busy = true
                vm.saveEdit(song, r.title, r.artist, r.album, r.image) { ok -> busy = false; if (ok) onDone() }
            }
        }
        TextButton(onClick = onManual, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Icon(Icons.Rounded.Edit, null, tint = c.onBackground, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Ninguna, escribir los datos yo", color = c.onBackground, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ResultCard(r: CoverResult, on: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surfaceVariant)
            .border(2.dp, if (on) c.primary else Color.Transparent, RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(Uri.parse(r.thumb), 72.dp, 10.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(r.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(r.artist, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${r.kind} · ${formatTime(r.duration)}", fontSize = 13.sp, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.size(26.dp).clip(CircleShape).background(if (on) c.primary else Color.Transparent)
                .border(2.dp, if (on) c.primary else c.onSurfaceVariant, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (on) Icon(Icons.Rounded.Check, "Elegida", tint = c.onPrimary, modifier = Modifier.size(18.dp)) }
    }
}
