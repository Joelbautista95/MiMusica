package com.joel.mimusica.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joel.mimusica.Covers
import com.joel.mimusica.LyricHit
import com.joel.mimusica.Lyrics
import com.joel.mimusica.MusicViewModel
import com.joel.mimusica.Song
import com.joel.mimusica.Stats
import com.joel.mimusica.formatTime
import com.joel.mimusica.parseLyrics

/** Dos o tres opciones en una misma barra. */
@Composable
fun Segmented(options: List<Pair<String, String>>, selected: String, modifier: Modifier = Modifier, onPick: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surfaceVariant).padding(4.dp)) {
        options.forEach { (key, label) ->
            val on = key == selected
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp)).background(if (on) c.primary else Color.Transparent).clickable { onPick(key) },
                contentAlignment = Alignment.Center,
            ) { Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (on) c.onPrimary else c.onBackground, maxLines = 1) }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 20.dp, bottom = 10.dp))
}

/** Modo claro u oscuro y color de la app. */
@Composable
fun AppearancePanel(vm: MusicViewModel) {
    val c = MaterialTheme.colorScheme
    val dark = isDark(vm.theme)
    Column(Modifier.fillMaxWidth()) {
        Label("Modo")
        Segmented(listOf("auto" to "Automático", "light" to "Claro", "dark" to "Oscuro"), vm.theme) { vm.changeTheme(it) }
        Label("Color")
        PALETTES.chunked(3).forEach { line ->
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                line.forEach { p ->
                    val scheme = p.scheme(dark)
                    val on = vm.color == p.key
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { vm.changeColor(p.key) }.padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.size(64.dp).clip(CircleShape).background(scheme.primary).border(if (on) 3.dp else 1.dp, if (on) c.onBackground else c.outlineVariant, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            // Mitad fondo, mitad color.
                            Canvas(Modifier.fillMaxSize()) { drawArc(scheme.background, 135f, 180f, true, size = Size(size.width, size.height)) }
                            if (on) Box(Modifier.size(28.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Check, "Elegido", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(p.name, fontSize = 14.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                    }
                }
            }
        }
        Text("Cuando la canción tiene portada, el reproductor toma los colores de la imagen.", fontSize = 13.sp, color = c.onSurfaceVariant)
    }
}

// ================= Tu resumen =================

@Composable
fun StatsPanel(vm: MusicViewModel, onArtist: (String) -> Unit, onMenu: (Song) -> Unit) {
    val c = MaterialTheme.colorScheme
    val context = LocalContext.current
    var range by remember { mutableStateOf("mes") }
    val heard = remember(range, vm.songs) {
        Stats.total(context, range == "mes").mapNotNull { (id, h) -> vm.songById(id)?.let { it to h } }.filter { it.second.ms >= 1000 }
    }
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(14.dp))
        Segmented(listOf("mes" to "Este mes", "todo" to "Desde siempre"), range) { range = it }
        if (heard.isEmpty()) {
            Text(
                "Pon música y aquí verás tus canciones y artistas más escuchados. Se cuenta a partir de esta versión.",
                fontSize = 15.sp, color = c.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 12.dp),
            )
            return@Column
        }
        val minutes = heard.sumOf { it.second.ms } / 60_000
        val artists = heard.groupBy { it.first.artist }.mapValues { e -> e.value.sumOf { it.second.ms } }.entries.sortedByDescending { it.value }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Figure(if (minutes < 1) "<1" else minutes.toString(), if (minutes < 2) "minuto" else "minutos", Modifier.weight(1f))
            Figure(heard.size.toString(), if (heard.size == 1) "canción" else "canciones", Modifier.weight(1f))
            Figure(artists.size.toString(), if (artists.size == 1) "artista" else "artistas", Modifier.weight(1f))
        }
        Label("Lo que más escuchas")
        val top = heard.sortedWith(compareByDescending<Pair<Song, Stats.Heard>> { it.second.plays }.thenByDescending { it.second.ms }).take(5).map { it.first }
        top.forEachIndexed { i, s -> SongRow(s, s.id == vm.current?.id, onClick = { vm.play(top, i, "Tu resumen") }, onMore = { onMenu(s) }) }
        Label("Tus artistas")
        artists.take(5).forEach { (name, ms) ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onArtist(name) }.padding(vertical = 8.dp)) {
                Row {
                    Text(name, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    Text(if (ms < 60_000) "menos de 1 min" else "${ms / 60_000} min", fontSize = 13.sp, color = c.onSurfaceVariant)
                }
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth((ms.toFloat() / artists[0].value).coerceIn(0.04f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.primary))
            }
        }
    }
}

@Composable
private fun Figure(number: String, label: String, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(c.surfaceVariant).padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(number, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(label, fontSize = 13.sp, color = c.onSurfaceVariant)
    }
}

// ================= Buscar letra en internet =================

@Composable
fun FindLyricsScreen(vm: MusicViewModel, song: Song, onManual: () -> Unit, onClose: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    var text by remember(song.id) { mutableStateOf(Covers.queryFor(song)) }
    var query by remember(song.id) { mutableStateOf(text) }
    var attempt by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var results by remember { mutableStateOf<List<LyricHit>?>(emptyList()) }
    var preview by remember { mutableStateOf<LyricHit?>(null) }
    BackHandler(onBack = onClose)
    LaunchedEffect(query, attempt) {
        loading = true
        results = vm.searchLyrics(query, song)
        loading = false
    }
    val search = { if (text.isNotBlank()) { focus.clearFocus(); query = text; attempt++ } }

    Column(
        Modifier.fillMaxSize().background(c.background).pointerInput(Unit) {}.statusBarsPadding().navigationBarsPadding().imePadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        BackRow(onClose)
        Text("Buscar letra", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Tu archivo dura ${formatTime(song.duration)}. Elige una que dure lo mismo.", fontSize = 14.sp, color = c.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = text, onValueChange = { text = it.take(120) }, singleLine = true, shape = RoundedCornerShape(14.dp),
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { search() }),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val list = results
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = c.primary)
                list.isNullOrEmpty() -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (list == null) "No se pudo buscar. Revisa tu conexión a internet."
                        else "No encontré la letra. Prueba con otro nombre. Si la canción es tuya, pégala tú.",
                        fontSize = 15.sp, color = c.onSurfaceVariant, textAlign = TextAlign.Center,
                    )
                    if (list == null) TextButton(onClick = { search() }) { Text("Intentar de nuevo", color = c.primary) }
                }
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                    items(list) { r ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surfaceVariant).clickable { preview = r }.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(r.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${r.artist} · ${formatTime(r.duration)}", fontSize = 13.sp, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (r.synced != null) {
                                Spacer(Modifier.width(8.dp))
                                Text("Con tiempos", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.primary,
                                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(c.primaryContainer).padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                    }
                }
            }
        }
        TextButton(onClick = onManual, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Icon(Icons.Rounded.Edit, null, tint = c.onBackground, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Escribirla o pegarla yo", color = c.onBackground, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
    preview?.let { r ->
        val replacing = vm.lyricsFor(song.id) != null
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text(r.title) },
            text = {
                Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                    Text(parseLyrics(r.text).joinToString("\n") { it.text }, fontSize = 15.sp, lineHeight = 22.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.saveLyrics(song.id, r.text); preview = null; onClose() }) {
                    Text(if (replacing) "Cambiar mi letra por esta" else "Usar esta letra", color = c.primary, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = { TextButton(onClick = { preview = null }) { Text("Volver") } },
        )
    }
}

// ================= Sincronizar tocando =================

@Composable
fun TapSyncScreen(vm: MusicViewModel, song: Song, onClose: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val view = LocalView.current
    val lines = remember(song.id) { parseLyrics(vm.lyricsFor(song.id) ?: "").map { it.text }.filter { it.isNotBlank() } }
    val times = remember(song.id) { mutableStateListOf<Long>() }
    var started by remember { mutableStateOf(false) }
    var ended by remember { mutableStateOf(false) }
    var askExit by remember { mutableStateOf(false) }
    val done = times.size >= lines.size
    val exit = { if (times.isEmpty()) onClose() else askExit = true }
    BackHandler { exit() }
    // La pantalla no se apaga mientras sincronizas.
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
    // Si la canción termina y empieza otra, se detiene.
    LaunchedEffect(vm.current?.id, started) {
        if (started && !done && vm.current?.id != song.id && vm.now() < 3000) { vm.pause(); ended = true }
    }
    val restart = { times.clear(); ended = false; started = true; vm.playFromStart(song) }

    Column(
        Modifier.fillMaxSize().background(c.background).pointerInput(Unit) {}.statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        BackRow { exit() }
        Text("Sincronizar tocando", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Toca el botón justo cuando empiece la frase grande.", fontSize = 14.sp, color = c.onSurfaceVariant)
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            val i = times.size
            when {
                done -> Text("¡Listo! Ya marcaste todas las frases.", fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 32.sp)
                ended -> Text("La canción terminó antes de marcar todas las frases.", fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 28.sp)
                else -> {
                    if (i > 0) Text(lines[i - 1], fontSize = 17.sp, color = c.onSurfaceVariant.copy(alpha = 0.6f), textAlign = TextAlign.Center, maxLines = 2)
                    Text(lines[i], fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 34.sp, modifier = Modifier.padding(vertical = 18.dp))
                    lines.drop(i + 1).take(2).forEach { Text(it, fontSize = 17.sp, color = c.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(bottom = 8.dp)) }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("${times.size} de ${lines.size} · ${formatTime(vm.position)}", fontSize = 13.sp, color = c.onSurfaceVariant)
        }
        val label = when {
            done -> "Guardar"
            ended -> "Empezar de nuevo"
            !started -> "Reproducir desde el inicio"
            !vm.isPlaying -> "Continuar"
            else -> "Empieza ahora"
        }
        Box(
            Modifier.fillMaxWidth().height(if (started && !done && !ended) 120.dp else 58.dp).clip(RoundedCornerShape(29.dp)).background(c.primary).clickable {
                when {
                    done -> { vm.saveLyrics(song.id, lines.indices.joinToString("\n") { Lyrics.stamp(times[it]) + lines[it] }); onClose() }
                    ended || !started -> restart()
                    !vm.isPlaying -> vm.toggle()
                    // Un poquito antes, porque el dedo siempre llega tarde.
                    else -> times.add((vm.now() - 150).coerceAtLeast(times.lastOrNull() ?: 0L))
                }
            },
            contentAlignment = Alignment.Center,
        ) { Text(label, color = c.onPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(enabled = times.isNotEmpty() && !ended, onClick = {
                val t = times.removeAt(times.lastIndex)
                vm.seekTo((t - 3000).coerceAtLeast(times.lastOrNull() ?: 0L))
                if (!vm.isPlaying) vm.toggle()
            }) { Text("Corregir la última", fontSize = 15.sp) }
            TextButton(onClick = { exit() }) { Text("Salir", fontSize = 15.sp, color = c.onSurfaceVariant) }
        }
    }
    if (askExit) AlertDialog(
        onDismissRequest = { askExit = false },
        title = { Text("¿Salir sin guardar?") },
        text = { Text("Se pierden los tiempos que marcaste. Tu letra se queda igual.") },
        confirmButton = { TextButton(onClick = { askExit = false; onClose() }) { Text("Salir", color = c.primary) } },
        dismissButton = { TextButton(onClick = { askExit = false }) { Text("Seguir aquí") } },
    )
}
