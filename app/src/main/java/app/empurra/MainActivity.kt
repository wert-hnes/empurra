package app.empurra

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay

private val Bg = Color(0xFF090B12)
private val Panel = Color(0xFF141824)
private val Panel2 = Color(0xFF1C2332)
private val Accent = Color(0xFF9B78FF)
private val Muted = Color(0xFF8992A6)

private data class ClipTrack(val id: Int, val title: String, val kind: String, val uri: Uri, val color: Color, val inMs: Long = 0L, val outMs: Long? = null, val layerId: Int = id, val speed: Float = 1f, val volume: Float = 1f)


private data class EffectDemo(val category: String, val name: String, val description: String, val tint: Color)

private val effectDemos = listOf(
    EffectDemo("BLUR", "Gaussian Blur", "Softens detail and creates depth.", Color(0xFF8A9CCB)),
    EffectDemo("COLOR & LIGHT", "Exposure", "Raises or lowers the image brightness.", Color(0xFFFFC46B)),
    EffectDemo("DISTORTION", "Wave Warp", "Bends the image in a flowing wave.", Color(0xFF65D6D0)),
    EffectDemo("MOVEMENT", "Camera Shake", "Adds controlled motion to the frame.", Color(0xFFB18AFF)),
    EffectDemo("PROCEDURAL", "Fractal Noise", "Creates an evolving organic texture.", Color(0xFF9CA6B8)),
    EffectDemo("GLOW & GRADIENTS", "Deep Glow", "Adds a soft luminous halo to highlights.", Color(0xFFFFD98A)),
    EffectDemo("3D", "3D Parallax", "Separates a scene into depth layers.", Color(0xFF76A9FF)),
    EffectDemo("TIME", "Time Echo", "Shows temporal trails from earlier frames.", Color(0xFFB58BFF)),
    EffectDemo("MUSIC", "Beat Pulse", "Pulses a parameter in rhythm with audio.", Color(0xFFEB82C5)),
    EffectDemo("PLUGINS", "Time Slice", "Offsets horizontal image slices over time.", Color(0xFF78D5A8)),
    EffectDemo("OTHER", "Invert", "Inverts the image's color values.", Color(0xFFB8C0D4)),
    EffectDemo("PREVIEW", "Safe Guides", "Displays framing and alignment guides.", Color(0xFF8CC7F0)),
    EffectDemo("FREQUENT", "Deep Glow", "Quick access to a frequently used effect.", Color(0xFFFFD98A))
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { EmpurraEditor() }
    }
}

@Composable
private fun EmpurraEditor() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val tracks = remember { mutableStateListOf<ClipTrack>() }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedTitle by remember { mutableStateOf("No media imported") }
    var selectedKind by remember { mutableStateOf("VIDEO") }
    var playing by remember { mutableStateOf(false) }
    var playheadMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var nextId by remember { mutableIntStateOf(1) }
    var nextLayerId by remember { mutableIntStateOf(1) }
    var selectedTrackId by remember { mutableIntStateOf(-1) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var previewVolume by remember { mutableFloatStateOf(1f) }
    var showEffects by remember { mutableStateOf(false) }
    var selectedEffectCategory by remember { mutableStateOf("BLUR") }
    var selectedEffectName by remember { mutableStateOf<String?>(null) }

    var previewClips by remember { mutableStateOf<List<ClipTrack>>(emptyList()) }

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY && previewClips.size <= 1) durationMs = duration.coerceAtLeast(0L)
                }
            })
        }
    }

    fun loadLayerPreview(layerId: Int, startClipId: Int? = null) {
        val layerClips = tracks.filter { it.layerId == layerId }.sortedBy { it.inMs }
        if (layerClips.isEmpty()) return
        val startIndex = startClipId?.let { id -> layerClips.indexOfFirst { it.id == id }.coerceAtLeast(0) } ?: 0
        previewClips = layerClips
        val knownDurations = layerClips.map { clip -> clip.outMs?.let { (it - clip.inMs).coerceAtLeast(0L) } }
        durationMs = if (knownDurations.all { it != null }) knownDurations.sumOf { it ?: 0L } else 0L
        playheadMs = knownDurations.take(startIndex).sumOf { it ?: 0L }
        player.setMediaItems(layerClips.map { buildMediaItem(it) }, startIndex, 0L)
        player.setPlaybackSpeed(layerClips[startIndex].speed)
        player.volume = layerClips[startIndex].volume
        player.prepare()
        player.playWhenReady = false
        playing = false
    }

    DisposableEffect(player) {
        onDispose { player.release() }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            val mime = context.contentResolver.getType(uri) ?: ""
            val kind = if (mime.startsWith("audio/")) "AUDIO" else "VIDEO"
            val name = uri.lastPathSegment?.substringAfterLast('/')?.take(28) ?: "Imported media"
            val tint = if (kind == "AUDIO") Color(0xFF9B78FF) else Color(0xFF65A7E8)
            val newTrack = ClipTrack(nextId++, name, kind, uri, tint, layerId = nextLayerId++)
            tracks.add(newTrack)
            selectedTrackId = newTrack.id
            selectedUri = uri
            selectedTitle = name
            selectedKind = kind
            previewClips = listOf(newTrack)
            player.setMediaItem(buildMediaItem(newTrack))
            player.setPlaybackSpeed(newTrack.speed)
            player.volume = newTrack.volume
            playbackSpeed = newTrack.speed
            previewVolume = newTrack.volume
            player.prepare()
            player.playWhenReady = false
            playing = false
            playheadMs = 0L
        }
    }

    LaunchedEffect(player) {
        while (true) {
            if (player.isPlaying) {
                val currentIndex = player.currentMediaItemIndex.coerceIn(0, (previewClips.size - 1).coerceAtLeast(0))
                val elapsedBeforeCurrent = previewClips.take(currentIndex).sumOf { clip ->
                    clip.outMs?.let { (it - clip.inMs).coerceAtLeast(0L) } ?: 0L
                }
                playheadMs = elapsedBeforeCurrent + player.currentPosition.coerceAtLeast(0L)
            }
            if (player.duration > 0L && previewClips.size <= 1) durationMs = player.duration
            delay(100L)
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(background = Bg, surface = Panel, primary = Accent, onBackground = Color.White, onSurface = Color.White)) {
        Column(Modifier.fillMaxSize().background(Bg).padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text("✦", color = Color(0xFF9B35FF), fontSize = 27.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.width(5.dp))
                    Text("empurra", color = Color.White, fontWeight = FontWeight.Black, fontSize = 21.sp, letterSpacing = (-0.5).sp)
                }
                TextButton(onClick = { /* Undo history will be connected next */ }, contentPadding = PaddingValues(horizontal = 5.dp)) { Text("↶", color = Muted, fontSize = 22.sp) }
                TextButton(onClick = { /* Redo history will be connected next */ }, contentPadding = PaddingValues(horizontal = 5.dp)) { Text("↷", color = Muted, fontSize = 22.sp) }
                TextButton(onClick = { importLauncher.launch(arrayOf("video/*", "audio/*")) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("⇧", color = Accent, fontSize = 19.sp)
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("Проект", "Слои", "Эффекты", "Анимация", "Текст", "Элементы").forEach { tab ->
                    val active = (tab == "Эффекты" && showEffects) || (tab == "Проект" && !showEffects)
                    TextButton(
                        onClick = { if (tab == "Эффекты") showEffects = true else if (tab == "Проект") showEffects = false },
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 2.dp)
                    ) {
                        Text(tab, color = if (active) Accent else Muted, fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            Spacer(Modifier.height(5.dp))
            Box(
                Modifier.fillMaxWidth().height(205.dp)
                    .background(Color(0xFF030408), RoundedCornerShape(12.dp))
                    .border(1.dp, Panel2, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (selectedUri != null && selectedKind == "VIDEO") {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                this.player = player
                                useController = false
                                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                            }
                        },
                        update = { it.player = player },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (selectedKind == "AUDIO" && selectedUri != null) "♫" else "EMPURRA", color = Color(0xFF454B60), fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                        Text(if (selectedUri == null) "IMPORT VIDEO OR AUDIO TO BEGIN" else if (selectedKind == "AUDIO") "AUDIO LOADED" else "PREVIEW MONITOR", color = Color(0xFF707B91), fontSize = 9.sp, letterSpacing = 1.4.sp)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(selectedTitle, color = Color.White, fontSize = 11.sp, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(formatTime(playheadMs), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text(formatTime(durationMs), color = Muted, fontSize = 11.sp)
            }
            Slider(
                value = if (durationMs > 0L) (playheadMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f,
                onValueChange = { fraction ->
                    if (durationMs > 0L) {
                        playheadMs = (durationMs * fraction).toLong()
                        player.seekTo(playheadMs)
                    }
                },
                enabled = durationMs > 0L,
                colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { player.seekTo((player.currentPosition - 5000L).coerceAtLeast(0L)) }, enabled = selectedUri != null) { Text("−5s", color = Muted) }
                Button(
                    onClick = {
                        val index = tracks.indexOfFirst { it.id == selectedTrackId }
                        if (index >= 0 && durationMs > 0L) {
                            val current = tracks[index]
                            val splitAt = current.inMs + player.currentPosition
                            val clipEnd = current.outMs ?: (current.inMs + durationMs)
                            if (splitAt > current.inMs + 100L && splitAt < clipEnd - 100L) {
                                val first = current.copy(outMs = splitAt)
                                val second = current.copy(id = nextId++, title = current.title + " • 2", inMs = splitAt, outMs = clipEnd)
                                tracks[index] = first
                                tracks.add(index + 1, second)
                                selectedTrackId = first.id
                                selectedUri = first.uri
                                selectedTitle = first.title
                                selectedKind = first.kind
                                playbackSpeed = first.speed
                                previewVolume = first.volume
                                loadLayerPreview(first.layerId, first.id)
                            }
                        }
                    },
                    enabled = selectedUri != null && durationMs > 200L,
                    colors = ButtonDefaults.buttonColors(containerColor = Panel2),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                ) { Text("SPLIT", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                Button(
                    onClick = {
                        if (player.isPlaying) player.pause() else if (selectedUri != null) player.play()
                    },
                    enabled = selectedUri != null,
                    colors = ButtonDefaults.buttonColors(containerColor = Accent),
                    contentPadding = PaddingValues(horizontal = 26.dp, vertical = 5.dp)
                ) { Text(if (playing) "Ⅱ" else "▶", color = Color.White) }
                TextButton(onClick = { player.seekTo((player.currentPosition + 5000L).coerceAtMost(durationMs)) }, enabled = selectedUri != null) { Text("+5s", color = Muted) }
            }

            Row(
                Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(9.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("SPEED", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("%.2fx".format(playbackSpeed), color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = playbackSpeed,
                        onValueChange = {
                            playbackSpeed = it
                            val index = tracks.indexOfFirst { clip -> clip.id == selectedTrackId }
                            if (index >= 0) tracks[index] = tracks[index].copy(speed = it)
                            player.setPlaybackSpeed(it)
                        },
                        valueRange = 0.25f..2f,
                        enabled = selectedUri != null,
                        colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent),
                        modifier = Modifier.height(26.dp)
                    )
                }
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("VOLUME", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text((previewVolume * 100).toInt().toString() + "%", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = previewVolume,
                        onValueChange = {
                            previewVolume = it
                            val index = tracks.indexOfFirst { clip -> clip.id == selectedTrackId }
                            if (index >= 0) tracks[index] = tracks[index].copy(volume = it)
                            player.volume = it
                        },
                        valueRange = 0f..1f,
                        enabled = selectedUri != null,
                        colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent),
                        modifier = Modifier.height(26.dp)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("TIMELINE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.4.sp)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { showEffects = !showEffects }) {
                    Text(if (showEffects) "CLOSE EFFECTS" else "✦ EFFECTS", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (showEffects) {
                Column(
                    Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(10.dp)).padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text("EFFECT LIBRARY  •  PREVIEW CATALOG", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        effectDemos.map { it.category }.distinct().forEach { category ->
                            FilterChip(
                                selected = selectedEffectCategory == category,
                                onClick = { selectedEffectCategory = category },
                                label = { Text(category, fontSize = 8.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Accent.copy(alpha = 0.22f),
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                    val demos = effectDemos.filter { it.category == selectedEffectCategory }
                    demos.forEach { demo ->
                        Row(
                            Modifier.fillMaxWidth()
                                .background(Panel2, RoundedCornerShape(8.dp))
                                .clickable { selectedEffectName = demo.name }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Box(
                                Modifier.size(54.dp, 38.dp)
                                    .background(
                                        androidx.compose.ui.graphics.Brush.linearGradient(
                                            listOf(demo.tint.copy(alpha = 0.95f), Color(0xFF252A3B), demo.tint.copy(alpha = 0.35f))
                                        ),
                                        RoundedCornerShape(6.dp)
                                    )
                                    .border(1.dp, demo.tint.copy(alpha = 0.8f), RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("✦", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Black)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(demo.name, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(demo.description, color = Muted, fontSize = 8.sp, maxLines = 2)
                            }
                            Text(if (selectedEffectName == demo.name) "SELECTED" else "DEMO", color = if (selectedEffectName == demo.name) Color(0xFF55C6A0) else Accent, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        if (selectedEffectName == null) "Choose an effect to inspect its style." else "$selectedEffectName selected • visual catalog only; render processing is not connected yet.",
                        color = Muted, fontSize = 8.sp
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${tracks.size} MEDIA CLIPS", color = Muted, fontSize = 9.sp)
            }
            val layers = tracks.groupBy { it.layerId }.values.toList()
            Row(Modifier.fillMaxWidth().weight(1.1f)) {
                LazyColumn(Modifier.width(88.dp).background(Panel, RoundedCornerShape(topStart = 9.dp, bottomStart = 9.dp))) {
                    items(layers, key = { layer -> layer.first().layerId }) { layer ->
                        val active = layer.any { it.id == selectedTrackId }
                        Column(
                            Modifier.fillMaxWidth().height(58.dp)
                                .background(if (active) Panel2 else Panel)
                                .clickable {
                                    val track = layer.first()
                                    selectedTrackId = track.id
                                    selectedUri = track.uri
                                    selectedTitle = track.title
                                    selectedKind = track.kind
                                    playbackSpeed = track.speed
                                    previewVolume = track.volume
                                    player.setPlaybackSpeed(track.speed)
                                    player.volume = track.volume
                                    loadLayerPreview(track.layerId, track.id)
                                }
                                .padding(horizontal = 7.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("LAYER ${layer.first().layerId}", color = layer.first().color, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            Text(layer.first().kind, color = Muted, fontSize = 9.sp, maxLines = 1)
                        }
                    }
                    if (layers.isEmpty()) item {
                        Text("Import media", color = Muted, fontSize = 9.sp, modifier = Modifier.padding(8.dp))
                    }
                }
                Column(
                    Modifier.weight(1f).fillMaxHeight()
                        .background(Color(0xFF10141E), RoundedCornerShape(topEnd = 9.dp, bottomEnd = 9.dp))
                        .horizontalScroll(rememberScrollState())
                ) {
                    layers.forEach { layer ->
                        Row(Modifier.height(58.dp), verticalAlignment = Alignment.CenterVertically) {
                            layer.forEach { track ->
                                Box(
                                    Modifier.width(220.dp).fillMaxHeight()
                                        .clickable {
                                            selectedTrackId = track.id
                                            selectedUri = track.uri
                                            selectedTitle = track.title
                                            selectedKind = track.kind
                                            playbackSpeed = track.speed
                                            previewVolume = track.volume
                                            player.setPlaybackSpeed(track.speed)
                                            player.volume = track.volume
                                            loadLayerPreview(track.layerId, track.id)
                                        }
                                        .padding(horizontal = 3.dp, vertical = 7.dp)
                                ) {
                                    Box(
                                        Modifier.fillMaxSize()
                                            .background(track.color.copy(alpha = if (track.id == selectedTrackId) 0.42f else 0.24f), RoundedCornerShape(5.dp))
                                            .border(if (track.id == selectedTrackId) 2.dp else 1.dp, track.color.copy(alpha = 0.95f), RoundedCornerShape(5.dp))
                                            .padding(horizontal = 8.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) { Text(track.title, color = Color.White, fontSize = 9.sp, maxLines = 1) }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                listOf("＋\\nСлой", "☷\\nЭффекты", "⌁\\nКривая", "◴\\nСкорость", "][\\nРазделить", "▤\\nУдалить", "•••\\nЕщё").forEachIndexed { index, action ->
                    Column(
                        Modifier.width(72.dp).height(57.dp)
                            .background(Panel, RoundedCornerShape(9.dp))
                            .clickable {
                                when (index) {
                                    0 -> importLauncher.launch(arrayOf("video/*", "audio/*"))
                                    1 -> showEffects = true
                                    4 -> {
                                        val current = tracks.firstOrNull { it.id == selectedTrackId }
                                        if (current != null && durationMs > 200L) {
                                            val idx = tracks.indexOfFirst { it.id == selectedTrackId }
                                            val splitAt = current.inMs + player.currentPosition
                                            val endAt = current.outMs ?: (current.inMs + durationMs)
                                            if (splitAt > current.inMs + 100L && splitAt < endAt - 100L) {
                                                val first = current.copy(outMs = splitAt)
                                                val second = current.copy(id = nextId++, title = current.title + " • 2", inMs = splitAt, outMs = endAt)
                                                tracks[idx] = first
                                                tracks.add(idx + 1, second)
                                                selectedTrackId = first.id
                                                selectedUri = first.uri
                                                selectedTitle = first.title
                                                selectedKind = first.kind
                                                playbackSpeed = first.speed
                                                previewVolume = first.volume
                                                loadLayerPreview(first.layerId, first.id)
                                            }
                                        }
                                    }
                                    5 -> if (selectedTrackId != -1) {
                                        val removedLayerId = tracks.firstOrNull { it.id == selectedTrackId }?.layerId
                                        tracks.removeAll { it.id == selectedTrackId }
                                        if (removedLayerId != null && tracks.any { it.layerId == removedLayerId }) {
                                            val remaining = tracks.first { it.layerId == removedLayerId }
                                            selectedTrackId = remaining.id
                                            selectedUri = remaining.uri
                                            selectedTitle = remaining.title
                                            selectedKind = remaining.kind
                                            loadLayerPreview(remaining.layerId, remaining.id)
                                        } else {
                                            previewClips = emptyList()
                                            player.stop()
                                        player.clearMediaItems()
                                        selectedTrackId = -1
                                        selectedUri = null
                                        selectedTitle = "No media imported"
                                        durationMs = 0L
                                        playheadMs = 0L
                                        }
                                    }
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(action.substringBefore("\\n"), color = Accent, fontSize = 17.sp)
                        Text(action.substringAfter("\\n"), color = Color.White, fontSize = 9.sp, lineHeight = 10.sp)
                    }
                }
            }
            Spacer(Modifier.height(3.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("PROJECT • Untitled", color = Muted, fontSize = 8.sp)
                Text("MOBILE EDITOR", color = Color(0xFF55C6A0), fontSize = 8.sp)
            }
        }
    }
}

private fun buildMediaItem(track: ClipTrack): MediaItem {
    if (track.inMs == 0L && track.outMs == null) return MediaItem.fromUri(track.uri)
    val clipping = MediaItem.ClippingConfiguration.Builder()
        .setStartPositionMs(track.inMs)
        .apply { track.outMs?.let { setEndPositionMs(it) } }
        .build()
    return MediaItem.Builder()
        .setUri(track.uri)
        .setClippingConfiguration(clipping)
        .build()
}

private fun formatTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L)
    val minutes = total / 60L
    val seconds = total % 60L
    val centis = (ms.coerceAtLeast(0L) % 1000L) / 10L
    return "%02d:%02d.%02d".format(minutes, seconds, centis)
}
