package app.empurra

import android.net.Uri
import android.os.Bundle
import android.view.SurfaceView
import android.content.ContentValues
import android.provider.MediaStore
import android.media.MediaMetadataRetriever
import java.io.File
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Composition
import androidx.media3.transformer.ExportException
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay

private val Bg = Color(0xFF0B0B0D)
private val Panel = Color(0xFF141416)
private val Panel2 = Color(0xFF202024)
private val Accent = Color(0xFFAA91F5)
private val Muted = Color(0xFF85858F)

private data class ClipTrack(val id: Int, val title: String, val kind: String, val uri: Uri, val color: Color, val inMs: Long = 0L, val outMs: Long? = null, val layerId: Int = id, val speed: Float = 1f, val volume: Float = 1f, val timelineStartMs: Long = 0L, val sourceDurationMs: Long = 0L, val timeRemap: List<RemapKeyframe> = emptyList(), val waveWarp: WaveWarpSettings = WaveWarpSettings(), val invertAmount: Float = 0f, val exposureEv: Float = 0f, val blurRadiusPx: Float = 0f, val timeSliceOffsetPx: Float = 0f, val timeSliceCount: Int = 12)


private data class EffectDemo(val category: String, val name: String, val description: String, val tint: Color)
private data class EmpurraProject(val number: Int, val name: String, val resolution: String, val quality: String, val fps: Int, val background: String = "Чёрный")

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
    EffectDemo("TIME", "Time Slice", "Offsets horizontal image slices over time.", Color(0xFF78D5A8)),
    EffectDemo("COLOR & LIGHT", "Gradient Map", "Maps image luminance to a customizable color gradient.", Color(0xFFB8C0D4)),
    EffectDemo("PREVIEW", "Safe Guides", "Displays framing and alignment guides.", Color(0xFF8CC7F0)),
    EffectDemo("FREQUENT", "Deep Glow", "Quick access to a frequently used effect.", Color(0xFFFFD98A))
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterImmersiveEditorMode()
        setContent { EmpurraEditor() }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersiveEditorMode()
    }

    private fun enterImmersiveEditorMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).let { controller ->
            controller.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}


@Composable
private fun SettingDropdown(label: String, expanded: Boolean, onExpandedChange: (Boolean) -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().background(Color(0xFF29292D), RoundedCornerShape(9.dp))
                .clickable { onExpandedChange(true) }.padding(horizontal = 16.dp, vertical = 17.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text("⌄", color = Color.White, fontSize = 20.sp)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }, content = content)
    }
}

@Composable
private fun EmpurraHomeScreen(
    projects: List<EmpurraProject>,
    onCreateProject: (String, String, String, Int, String) -> Unit,
    onOpenProject: (EmpurraProject) -> Unit
) {
    var selectedHomeTab by remember { mutableStateOf("ПРОЕКТЫ") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var projectName by remember { mutableStateOf("Новый проект") }
    var aspect by remember { mutableStateOf("9:16") }
    var resolution by remember { mutableStateOf("1440 × 2560") }
    var backgroundChoice by remember { mutableStateOf("Чёрный") }
    var openResolutionMenu by remember { mutableStateOf(false) }
    var openFpsMenu by remember { mutableStateOf(false) }
    var openBackgroundMenu by remember { mutableStateOf(false) }
    var customRatio by remember { mutableStateOf(false) }
    var quality by remember { mutableStateOf("Высокое") }
    var fps by remember { mutableIntStateOf(60) }
    MaterialTheme(colorScheme = darkColorScheme(background = Bg, surface = Panel, primary = Accent, onBackground = Color.White, onSurface = Color.White)) {
        Column(Modifier.fillMaxSize().background(Bg).padding(horizontal = 18.dp, vertical = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("✦", color = Color(0xFF9B35FF), fontSize = 34.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("EMPURRA", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Text("MOBILE MOTION STUDIO", color = Muted, fontSize = 9.sp, letterSpacing = 2.sp)
                }
            }
            Spacer(Modifier.height(34.dp))
            Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(9.dp)).padding(5.dp)) {
                listOf("ПРОЕКТЫ", "ПРЕСЕТЫ").forEach { tab ->
                    Box(Modifier.weight(1f).background(if (selectedHomeTab == tab) Panel2 else Color.Transparent, RoundedCornerShape(7.dp)).clickable { selectedHomeTab = tab }.padding(vertical = 13.dp), contentAlignment = Alignment.Center) {
                        Text(tab, color = if (selectedHomeTab == tab) Color.White else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            if (selectedHomeTab == "ПРОЕКТЫ") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("ВАШИ ПРОЕКТЫ", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(Modifier.weight(1f))
                    Text("${projects.size} PROJECTS", color = Muted, fontSize = 9.sp)
                }
                Spacer(Modifier.height(12.dp))
                if (projects.isEmpty()) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("✦", color = Accent, fontSize = 42.sp)
                            Spacer(Modifier.height(8.dp))
                            Text("Пока нет проектов", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("Создай первый проект кнопкой ниже", color = Muted, fontSize = 11.sp)
                        }
                    }
                } else {
                    androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        items(projects, key = { it.number }) { project ->
                            Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(8.dp)).clickable { onOpenProject(project) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(48.dp).background(Panel2, RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                                    Text("%03d".format(project.number), color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(project.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text("${project.resolution} • ${project.fps} FPS • ${project.quality}", color = Muted, fontSize = 9.sp)
                                }
                                Text("›", color = Accent, fontSize = 25.sp)
                            }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
                    Button(onClick = { showCreateDialog = true }, modifier = Modifier.size(64.dp), shape = RoundedCornerShape(20.dp), colors = ButtonDefaults.buttonColors(containerColor = Accent), contentPadding = PaddingValues(0.dp)) {
                        Text("+", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light)
                    }
                }
            } else {
                Text("ПРЕСЕТЫ", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(12.dp))
                Text("Библиотека готовых пресетов появится здесь.", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                listOf("Глитчи", "Текст и типографика", "3D и частицы", "Цвет и свет", "Переходы").forEach { category ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).background(Panel, RoundedCornerShape(7.dp)).padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(category, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.weight(1f))
                        Text("СКОРО", color = Accent, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.weight(1f))
            }
        }
        if (showCreateDialog) {
            Dialog(onDismissRequest = { showCreateDialog = false }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).heightIn(max = 720.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xFF1D1D20)
                ) {
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(Modifier.fillMaxWidth().background(Color(0xFF111114), RoundedCornerShape(9.dp)).padding(4.dp)) {
                            Box(Modifier.weight(1f).background(Panel2, RoundedCornerShape(11.dp)).padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                                Text("Проект", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Box(Modifier.weight(1f).clickable { }.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                                Text("Элемент", color = Muted, fontWeight = FontWeight.Bold)
                            }
                        }
                        Row(Modifier.fillMaxWidth().background(Color(0xFF29292D), RoundedCornerShape(13.dp)).padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = projectName, onValueChange = { projectName = it },
                                modifier = Modifier.weight(1f), singleLine = true,
                                placeholder = { Text("Название проекта", color = Muted) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                                    focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                                    cursorColor = Accent
                                )
                            )
                            Text("×", color = Muted, fontSize = 25.sp, modifier = Modifier.clickable { projectName = "" }.padding(horizontal = 5.dp))
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf("16:9", "9:16", "4:5", "1:1", "4:3", "Польз.").forEach { ratio ->
                                val selected = if (ratio == "Польз.") customRatio else aspect == ratio && !customRatio
                                Box(
                                    Modifier.width(if (ratio == "9:16") 52.dp else 62.dp).height(if (ratio == "9:16") 78.dp else 58.dp)
                                        .border(1.dp, if (selected) Color.White else Muted.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                                        .clickable {
                                            customRatio = ratio == "Польз."
                                            if (ratio != "Польз.") {
                                                aspect = ratio
                                                resolution = when (ratio) {
                                                    "16:9" -> "2560 × 1440"
                                                    "9:16" -> "1440 × 2560"
                                                    "4:5" -> "1440 × 1800"
                                                    "1:1" -> "1440 × 1440"
                                                    else -> "1920 × 1440"
                                                }
                                            }
                                        }, contentAlignment = Alignment.Center
                                ) { Text(if (ratio == "Польз.") "✎" else ratio, color = Color.White, fontSize = 11.sp) }
                            }
                        }
                        Text("Разрешение", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("Размер композиции  $resolution", color = Muted, fontSize = 11.sp)
                        Box {
                            SettingDropdown("1440p (QHD)", openResolutionMenu, { openResolutionMenu = it }) {
                                DropdownMenuItem(text = { Text("720p (HD)") }, onClick = { resolution = when(aspect) { "16:9" -> "1280 × 720"; "9:16" -> "720 × 1280"; "4:5" -> "720 × 900"; "1:1" -> "720 × 720"; else -> "960 × 720" }; openResolutionMenu = false })
                                DropdownMenuItem(text = { Text("1080p (FHD)") }, onClick = { resolution = when(aspect) { "16:9" -> "1920 × 1080"; "9:16" -> "1080 × 1920"; "4:5" -> "1080 × 1350"; "1:1" -> "1080 × 1080"; else -> "1440 × 1080" }; openResolutionMenu = false })
                                DropdownMenuItem(text = { Text("1440p (QHD)") }, onClick = { resolution = when(aspect) { "16:9" -> "2560 × 1440"; "9:16" -> "1440 × 2560"; "4:5" -> "1440 × 1800"; "1:1" -> "1440 × 1440"; else -> "1920 × 1440" }; openResolutionMenu = false })
                                DropdownMenuItem(text = { Text("2160p (4K)") }, onClick = { resolution = when(aspect) { "16:9" -> "3840 × 2160"; "9:16" -> "2160 × 3840"; "4:5" -> "2160 × 2700"; "1:1" -> "2160 × 2160"; else -> "2880 × 2160" }; openResolutionMenu = false })
                            }
                        }
                        Text("Частота кадров", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Box {
                            SettingDropdown("$fps fps", openFpsMenu, { openFpsMenu = it }) {
                                listOf(24, 30, 60, 120).forEach { rate -> DropdownMenuItem(text = { Text("$rate fps") }, onClick = { fps = rate; openFpsMenu = false }) }
                            }
                        }
                        Text("Фон", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Box {
                            SettingDropdown("■   $backgroundChoice", openBackgroundMenu, { openBackgroundMenu = it }) {
                                listOf("Чёрный", "Белый", "Прозрачный").forEach { bg -> DropdownMenuItem(text = { Text(bg) }, onClick = { backgroundChoice = bg; openBackgroundMenu = false }) }
                            }
                        }
                        Button(
                            onClick = { onCreateProject(projectName.ifBlank { "Проект" }, resolution, "QHD", fps, backgroundChoice); showCreateDialog = false },
                            modifier = Modifier.fillMaxWidth().height(58.dp),
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD8D9FF))
                        ) { Text("Создать проект", color = Color(0xFF101014), fontWeight = FontWeight.Black, fontSize = 16.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmpurraEditor() {
    var editorOpened by remember { mutableStateOf(false) }
    var projectTitle by remember { mutableStateOf("PROJECT 001") }
    val projects = remember { mutableStateListOf<EmpurraProject>() }
    var nextProjectNumber by remember { mutableIntStateOf(1) }
    if (!editorOpened) {
        EmpurraHomeScreen(
            projects = projects,
            onCreateProject = { name, resolution, quality, fps, background ->
                val project = EmpurraProject(nextProjectNumber++, name, resolution, quality, fps, background)
                projects.add(project)
                projectTitle = "PROJECT %03d".format(project.number)
                editorOpened = true
            },
            onOpenProject = { project ->
                projectTitle = "PROJECT %03d".format(project.number)
                editorOpened = true
            }
        )
    } else {
        EmpurraEditorScreen(projectTitle = projectTitle)
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun EmpurraEditorScreen(projectTitle: String) {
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
    var layerPanelOpen by remember { mutableStateOf(true) }
    var showGraphEditor by remember { mutableStateOf(false) }
    var showWaveWarpDialog by remember { mutableStateOf(false) }
    var layerSettingsTab by remember { mutableStateOf("Обзор") }
    var selectedEffectCategory by remember { mutableStateOf("BLUR") }
    var selectedEffectName by remember { mutableStateOf<String?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var exportStatus by remember { mutableStateOf("Готов к экспорту") }
    var exportRunning by remember { mutableStateOf(false) }
    var previewQualityIndex by remember { mutableIntStateOf(0) }
    var previewHeight by remember { mutableStateOf(230.dp) }
    val previewDensity = androidx.compose.ui.platform.LocalDensity.current
    var sourceVideoWidth by remember { mutableIntStateOf(0) }
    var sourceVideoHeight by remember { mutableIntStateOf(0) }
    var timelineZoom by remember { mutableFloatStateOf(72f) }
    val timelineScrollState = rememberScrollState()

    var previewClips by remember { mutableStateOf<List<ClipTrack>>(emptyList()) }
    val undoHistory = remember { mutableStateListOf<List<ClipTrack>>() }
    val redoHistory = remember { mutableStateListOf<List<ClipTrack>>() }

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    sourceVideoWidth = videoSize.width
                    sourceVideoHeight = videoSize.height
                }
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY && previewClips.size <= 1) durationMs = duration.coerceAtLeast(0L)
                }
            })
        }
    }

    fun loadLayerPreview(layerId: Int, startClipId: Int? = null) {
        val layerClips = tracks.filter { it.layerId == layerId }.sortedBy { it.timelineStartMs }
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

    fun saveHistory() {
        undoHistory.add(tracks.toList())
        if (undoHistory.size > 50) undoHistory.removeAt(0)
        redoHistory.clear()
    }

    fun restoreHistory(snapshot: List<ClipTrack>) {
        tracks.clear()
        tracks.addAll(snapshot)
        val selected = tracks.firstOrNull { it.id == selectedTrackId } ?: tracks.firstOrNull()
        if (selected == null) {
            selectedTrackId = -1
            selectedUri = null
            selectedTitle = "No media imported"
            previewClips = emptyList()
            player.stop()
            player.clearMediaItems()
            durationMs = 0L
            playheadMs = 0L
        } else {
            selectedTrackId = selected.id
            selectedUri = selected.uri
            selectedTitle = selected.title
            selectedKind = selected.kind
            playbackSpeed = selected.speed
            previewVolume = selected.volume
            loadLayerPreview(selected.layerId, selected.id)
        }
    }

    fun undo() {
        if (undoHistory.isNotEmpty()) {
            redoHistory.add(tracks.toList())
            val previous = undoHistory.removeAt(undoHistory.lastIndex)
            restoreHistory(previous)
        }
    }

    fun redo() {
        if (redoHistory.isNotEmpty()) {
            undoHistory.add(tracks.toList())
            val next = redoHistory.removeAt(redoHistory.lastIndex)
            restoreHistory(next)
        }
    }

    DisposableEffect(player) {
        onDispose { player.release() }
    }

    LaunchedEffect(selectedTrackId, tracks.firstOrNull { it.id == selectedTrackId }?.waveWarp, tracks.firstOrNull { it.id == selectedTrackId }?.invertAmount, tracks.firstOrNull { it.id == selectedTrackId }?.exposureEv, tracks.firstOrNull { it.id == selectedTrackId }?.blurRadiusPx, tracks.firstOrNull { it.id == selectedTrackId }?.timeSliceOffsetPx, tracks.firstOrNull { it.id == selectedTrackId }?.timeSliceCount) {
        val active = tracks.firstOrNull { it.id == selectedTrackId }
        val videoEffects = if (active != null && active.kind == "VIDEO") {
            buildList {
                if (active.waveWarp.enabled) add(WaveWarpEffect(active.waveWarp))
                if (active.blurRadiusPx > 0.1f) add(GaussianBlurEffect(active.blurRadiusPx))
                if (active.timeSliceOffsetPx > 0.1f) add(TimeSliceEffect(active.timeSliceOffsetPx, active.timeSliceCount))
                if (active.invertAmount > 0.001f || kotlin.math.abs(active.exposureEv) > 0.001f) add(ColorGradeEffect(ColorGradeSettings(active.invertAmount, active.exposureEv)))
            }
        } else emptyList()
        player.setVideoEffects(videoEffects)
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
            saveHistory()
            val sourceDuration = readMediaDurationMs(context, uri)
            val newTrack = ClipTrack(nextId++, name, kind, uri, tint, layerId = nextLayerId++, sourceDurationMs = sourceDuration)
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
                val activeClip = previewClips.getOrNull(currentIndex)
                if (activeClip != null && activeClip.timeRemap.isNotEmpty()) {
                    val mappedSpeed = remapSpeedAt(activeClip.timeRemap, player.currentPosition.coerceAtLeast(0L))
                    if (kotlin.math.abs(player.playbackParameters.speed - mappedSpeed) > 0.015f) {
                        player.setPlaybackSpeed(mappedSpeed)
                    }
                }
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
        if (showExportDialog) {
            AlertDialog(
                onDismissRequest = { if (!exportRunning) showExportDialog = false },
                containerColor = Panel,
                title = { Text("Тестовый рендер MP4", color = Color.White) },
                text = { Text("$exportStatus\\n\\nЭкспорт текущего выбранного видеофрагмента работает. Многослойное редактирование уже добавлено в таймлайн; сведение нескольких видеослоёв в один MP4 ещё дорабатывается.", color = Muted) },
                confirmButton = {
                    TextButton(
                        enabled = !exportRunning && selectedTrackId != -1 && selectedKind == "VIDEO",
                        onClick = {
                            val track = tracks.firstOrNull { it.id == selectedTrackId }
                            if (track != null) {
                                exportRunning = true
                                exportStatus = "Подготовка видео…"
                                val output = File(context.cacheDir, "empurra_render_${System.currentTimeMillis()}.mp4")
                                val exportEffects = buildList<androidx.media3.effect.GlEffect> {
                                    if (track.waveWarp.enabled) add(WaveWarpEffect(track.waveWarp))
                                    if (track.blurRadiusPx > 0.1f) add(GaussianBlurEffect(track.blurRadiusPx))
                                    if (track.timeSliceOffsetPx > 0.1f) add(TimeSliceEffect(track.timeSliceOffsetPx, track.timeSliceCount))
                                    if (track.invertAmount > 0.001f || kotlin.math.abs(track.exposureEv) > 0.001f) add(ColorGradeEffect(ColorGradeSettings(track.invertAmount, track.exposureEv)))
                                }
                                val edited = EditedMediaItem.Builder(buildMediaItem(track))
                                    .setEffects(androidx.media3.transformer.Effects(emptyList(), exportEffects))
                                    .build()
                                val renderer = Transformer.Builder(context).addListener(object : Transformer.Listener {
                                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                        try {
                                            val values = ContentValues().apply {
                                                put(MediaStore.Video.Media.DISPLAY_NAME, "EMPURRA_${System.currentTimeMillis()}.mp4")
                                                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                                                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/EMPURRA")
                                            }
                                            val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                                            if (uri != null) {
                                                context.contentResolver.openOutputStream(uri)?.use { out -> output.inputStream().use { input -> input.copyTo(out) } }
                                                exportStatus = "Готово! Видео сохранено в Movies/EMPURRA."
                                            } else exportStatus = "Рендер завершён, но не удалось сохранить файл."
                                        } catch (e: Exception) {
                                            exportStatus = "Рендер готов, ошибка сохранения: ${e.message}"
                                        } finally {
                                            output.delete()
                                            exportRunning = false
                                        }
                                    }
                                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                                        exportStatus = "Ошибка рендера: ${exportException.message}"
                                        exportRunning = false
                                        output.delete()
                                    }
                                }).build()
                                exportStatus = "Рендер выполняется…"
                                renderer.start(edited, output.absolutePath)
                            }
                        }
                    ) { Text(if (exportRunning) "Рендер…" else "Начать MP4", color = Accent) }
                    TextButton(onClick = { if (!exportRunning) showExportDialog = false }) { Text("Закрыть", color = Muted) }
                }
            )
        }
        if (showWaveWarpDialog) {
            val waveTrack = tracks.firstOrNull { it.id == selectedTrackId }
            if (waveTrack != null) {
                WaveWarpDialog(
                    initial = waveTrack.waveWarp,
                    onDismiss = { showWaveWarpDialog = false },
                    onApply = { updated ->
                        saveHistory()
                        val index = tracks.indexOfFirst { it.id == selectedTrackId }
                        if (index >= 0) tracks[index] = tracks[index].copy(waveWarp = updated)
                        showWaveWarpDialog = false
                    }
                )
            }
        }
        if (showGraphEditor) {
            val graphTrack = tracks.firstOrNull { it.id == selectedTrackId }
            if (graphTrack != null) {
                val graphDuration = graphTrack.sourceDurationMs.takeIf { it > 0L } ?: 5_000L
                val graphInitial = graphTrack.timeRemap.ifEmpty {
                    listOf(RemapKeyframe(0L, graphTrack.speed), RemapKeyframe(graphDuration, graphTrack.speed))
                }
                GraphEditorDialog(
                    initialPoints = graphInitial,
                    durationMs = graphDuration,
                    onDismiss = { showGraphEditor = false },
                    onApply = { updatedPoints ->
                        saveHistory()
                        val index = tracks.indexOfFirst { it.id == selectedTrackId }
                        if (index >= 0) tracks[index] = tracks[index].copy(timeRemap = updatedPoints)
                    }
                )
            }
        }
        Column(Modifier.fillMaxSize().background(Bg).padding(start = 7.dp, end = 7.dp, top = 3.dp, bottom = 3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text("‹", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Light)
                    Spacer(Modifier.width(9.dp))
                    Text(projectTitle, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                TextButton(onClick = { undo() }, enabled = undoHistory.isNotEmpty(), contentPadding = PaddingValues(horizontal = 5.dp)) { Text("↶", color = if (undoHistory.isNotEmpty()) Color.White else Muted, fontSize = 22.sp) }
                TextButton(onClick = { redo() }, enabled = redoHistory.isNotEmpty(), contentPadding = PaddingValues(horizontal = 5.dp)) { Text("↷", color = if (redoHistory.isNotEmpty()) Color.White else Muted, fontSize = 22.sp) }
                TextButton(onClick = { showExportDialog = true }, contentPadding = PaddingValues(horizontal = 5.dp)) {
                    Text("EXPORT", color = Accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { importLauncher.launch(arrayOf("video/*", "audio/*")) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("＋", color = Accent, fontSize = 19.sp)
                }
            }
            Spacer(Modifier.height(7.dp))
            Box(
                Modifier.fillMaxWidth().height(previewHeight)
                    .background(Color(0xFF050506), RoundedCornerShape(6.dp)),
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
                        update = { view ->
                            view.player = player
                            val divisor = listOf(1, 2, 4, 8)[previewQualityIndex]
                            val width = (sourceVideoWidth / divisor).coerceAtLeast(1)
                            val height = (sourceVideoHeight / divisor).coerceAtLeast(1)
                            (view.videoSurfaceView as? SurfaceView)?.holder?.setFixedSize(width, height)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (selectedKind == "AUDIO" && selectedUri != null) "♫" else "EMPURRA", color = Color(0xFF454B60), fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                        Text(if (selectedUri == null) "IMPORT VIDEO OR AUDIO TO BEGIN" else if (selectedKind == "AUDIO") "AUDIO LOADED" else "PREVIEW MONITOR", color = Color(0xFF707B91), fontSize = 9.sp, letterSpacing = 1.4.sp)
                    }
                }
            }

            Box(
                Modifier.fillMaxWidth().height(18.dp)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val delta = with(previewDensity) { dragAmount.y.toDp() }
                            previewHeight = (previewHeight + delta).coerceIn(120.dp, 390.dp)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier.width(42.dp).height(4.dp)
                        .background(Muted.copy(alpha = 0.55f), RoundedCornerShape(50))
                )
            }
            Spacer(Modifier.height(3.dp))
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
                TextButton(
                    onClick = {
                        val index = tracks.indexOfFirst { it.id == selectedTrackId }
                        if (index >= 0 && durationMs > 0L) {
                            val current = tracks[index]
                            val splitAt = current.inMs + player.currentPosition
                            val clipEnd = current.outMs ?: (current.inMs + durationMs)
                            if (splitAt > current.inMs + 100L && splitAt < clipEnd - 100L) {
                                val firstDuration = (splitAt - current.inMs).coerceAtLeast(0L)

                                val secondDuration = (clipEnd - splitAt).coerceAtLeast(0L)

                                val first = current.copy(outMs = splitAt, sourceDurationMs = firstDuration)

                                val second = current.copy(id = nextId++, title = current.title + " • 2", inMs = splitAt, outMs = clipEnd, timelineStartMs = current.timelineStartMs + firstDuration, sourceDurationMs = secondDuration)
                                saveHistory()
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
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp)
                ) { Text("SPLIT", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Medium) }
                TextButton(
                    onClick = { previewQualityIndex = (previewQualityIndex + 1) % 4 },
                    enabled = selectedUri != null,
                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 5.dp)
                ) {
                    Text(listOf("FULL", "1/2", "1/4", "1/8")[previewQualityIndex], color = Muted, fontSize = 9.sp)
                }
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

            if (selectedTrackId != -1) {
                val currentTrack = tracks.firstOrNull { it.id == selectedTrackId }
                if (currentTrack != null) {
                    Column(
                        Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(8.dp)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(currentTrack.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text("НАСТРОЙКИ СЛОЯ • ${currentTrack.kind}", color = Muted, fontSize = 8.sp)
                            }
                            TextButton(onClick = { layerPanelOpen = !layerPanelOpen }) {
                                Text(if (layerPanelOpen) "СВЕРНУТЬ" else "ОТКРЫТЬ", color = Accent, fontSize = 9.sp)
                            }
                        }
                        if (layerPanelOpen) {
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("Обзор", "Эффекты", "Звук", "Время", "Трансформация").forEach { tab ->
                                    FilterChip(
                                        selected = layerSettingsTab == tab,
                                        onClick = { layerSettingsTab = tab },
                                        label = { Text(tab, fontSize = 9.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Accent.copy(alpha = 0.25f),
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                            when (layerSettingsTab) {
                                "Обзор" -> {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                        listOf("Эффекты" to "Эффекты и плагины", "Звук" to "Громкость и затухание", "Время" to "Скорость и Time Remap").forEach { item ->
                                            Column(
                                                Modifier.weight(1f).background(Panel2, RoundedCornerShape(9.dp))
                                                    .clickable { layerSettingsTab = item.first }.padding(9.dp)
                                            ) {
                                                Text(item.first, color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                Text(item.second, color = Muted, fontSize = 8.sp)
                                            }
                                        }
                                    }
                                }
                                "Эффекты" -> {
                                    Text("БИБЛИОТЕКА ЭФФЕКТОВ", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        effectDemos.map { it.category }.distinct().forEach { category ->
                                            FilterChip(
                                                selected = selectedEffectCategory == category,
                                                onClick = { selectedEffectCategory = category },
                                                label = { Text(category, fontSize = 8.sp) }
                                            )
                                        }
                                    }
                                    effectDemos.filter { it.category == selectedEffectCategory }.forEach { demo ->
                                        Row(
                                            Modifier.fillMaxWidth().background(Panel2, RoundedCornerShape(8.dp))
                                                .clickable {
                                                    selectedEffectName = demo.name
                                                    if (demo.name == "Wave Warp") showWaveWarpDialog = true
                                                    if (demo.name == "Invert") {
                                                        val index = tracks.indexOfFirst { it.id == selectedTrackId }
                                                        if (index >= 0 && tracks[index].invertAmount <= 0.001f) {
                                                            saveHistory()
                                                            tracks[index] = tracks[index].copy(invertAmount = 1f)
                                                        }
                                                    }
                                                }.padding(9.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(demo.name, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                                Text(demo.description, color = Muted, fontSize = 8.sp)
                                            }
                                            Text(if (selectedEffectName == demo.name) "ВЫБРАН" else "＋", color = Accent, fontSize = 10.sp)
                                        }
                                    }
                                    if (selectedEffectName == "Time Slice") {
                                        Text("SLICE OFFSET • ${"%.0f".format(currentTrack.timeSliceOffsetPx)} px", color = Muted, fontSize = 8.sp)
                                        Slider(value = currentTrack.timeSliceOffsetPx, onValueChange = { value ->
                                            val index = tracks.indexOfFirst { it.id == selectedTrackId }
                                            if (index >= 0) tracks[index] = tracks[index].copy(timeSliceOffsetPx = value)
                                        }, valueRange = 0f..240f, colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent))
                                        Text("SLICES • ${currentTrack.timeSliceCount}", color = Muted, fontSize = 8.sp)
                                        Slider(value = currentTrack.timeSliceCount.toFloat(), onValueChange = { value ->
                                            val index = tracks.indexOfFirst { it.id == selectedTrackId }
                                            if (index >= 0) tracks[index] = tracks[index].copy(timeSliceCount = value.toInt().coerceIn(2, 80))
                                        }, valueRange = 2f..80f, steps = 77, colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent))
                                    }
                                    if (selectedEffectName == "Gaussian Blur") {
                                        Text("BLUR RADIUS • ${"%.1f".format(currentTrack.blurRadiusPx)} px", color = Muted, fontSize = 8.sp)
                                        Slider(value = currentTrack.blurRadiusPx, onValueChange = { value ->
                                            val index = tracks.indexOfFirst { it.id == selectedTrackId }
                                            if (index >= 0) tracks[index] = tracks[index].copy(blurRadiusPx = value)
                                        }, valueRange = 0f..80f, colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent))
                                    }
                                    if (selectedEffectName == "Invert") {
                                        Text("INVERT AMOUNT • ${"%.0f".format(currentTrack.invertAmount * 100f)}%", color = Muted, fontSize = 8.sp)
                                        Slider(value = currentTrack.invertAmount, onValueChange = { value ->
                                            val index = tracks.indexOfFirst { it.id == selectedTrackId }
                                            if (index >= 0) tracks[index] = tracks[index].copy(invertAmount = value)
                                        }, valueRange = 0f..1f, colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent))
                                    }
                                    if (selectedEffectName == "Exposure") {
                                        Text("EXPOSURE • ${"%+.2f".format(currentTrack.exposureEv)} EV", color = Muted, fontSize = 8.sp)
                                        Slider(value = currentTrack.exposureEv, onValueChange = { value ->
                                            val index = tracks.indexOfFirst { it.id == selectedTrackId }
                                            if (index >= 0) tracks[index] = tracks[index].copy(exposureEv = value)
                                        }, valueRange = -3f..3f, colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent))
                                    }
                                    Text("Gaussian Blur, Wave Warp, Time Slice, Invert и Exposure применяются к выбранному видео в предпросмотре и экспорте.", color = Muted, fontSize = 8.sp)
                                }
                                "Звук" -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("ГРОМКОСТЬ", color = Muted, fontSize = 9.sp)
                                        Spacer(Modifier.weight(1f))
                                        Text("${(currentTrack.volume * 100).toInt()}%", color = Accent, fontSize = 10.sp)
                                    }
                                    Slider(
                                        value = currentTrack.volume,
                                        onValueChange = { value ->
                                            val index = tracks.indexOfFirst { it.id == selectedTrackId }
                                            if (index >= 0) tracks[index] = tracks[index].copy(volume = value)
                                            previewVolume = value
                                            player.volume = value
                                        },
                                        valueRange = 0f..1f,
                                        colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent)
                                    )
                                    Text("Затухание и аудиоключи добавим отдельным этапом.", color = Muted, fontSize = 8.sp)
                                }
                                "Время" -> {
                                    val remapPoints = currentTrack.timeRemap.sortedBy { it.timeMs }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text("TIME REMAP", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            Text("Постоянная скорость: ${"%.2f".format(currentTrack.speed)}×", color = Accent, fontSize = 10.sp)
                                        }
                                        TextButton(onClick = { showGraphEditor = true }, contentPadding = PaddingValues(horizontal = 5.dp)) {
                                            Text("GRAPH", color = Accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        }
                                        TextButton(onClick = {
                                            saveHistory()
                                            val sourcePosition = player.currentPosition.coerceAtLeast(0L)
                                            val index = tracks.indexOfFirst { it.id == selectedTrackId }
                                            if (index >= 0) {
                                                val existing = tracks[index].timeRemap
                                                val updated = (existing.filterNot { kotlin.math.abs(it.timeMs - sourcePosition) < 80L } + RemapKeyframe(sourcePosition, playbackSpeed)).sortedBy { it.timeMs }
                                                tracks[index] = tracks[index].copy(timeRemap = updated)
                                            }
                                        }) { Text("＋ КЛЮЧ", color = Accent, fontSize = 9.sp) }
                                    }
                                    Slider(
                                        value = currentTrack.speed,
                                        onValueChange = { value ->
                                            val index = tracks.indexOfFirst { it.id == selectedTrackId }
                                            if (index >= 0) tracks[index] = tracks[index].copy(speed = value)
                                            playbackSpeed = value
                                            if (currentTrack.timeRemap.isEmpty()) player.setPlaybackSpeed(value)
                                        },
                                        valueRange = 0.25f..2f,
                                        colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent)
                                    )
                                    if (remapPoints.isEmpty()) {
                                        Text("Перемести курсор воспроизведения и нажми «＋ КЛЮЧ», чтобы задать скорость в этой точке. Между ключами скорость меняется плавно.", color = Muted, fontSize = 8.sp)
                                    } else {
                                        remapPoints.forEach { point ->
                                            Column(Modifier.fillMaxWidth().background(Panel2, RoundedCornerShape(8.dp)).padding(horizontal = 9.dp, vertical = 5.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text("%02d:%02d.%03d".format(point.timeMs / 60_000L, (point.timeMs / 1_000L) % 60L, point.timeMs % 1_000L), color = Color.White, fontSize = 9.sp)
                                                    Spacer(Modifier.weight(1f))
                                                    Text("${"%.2f".format(point.speed)}×", color = Accent, fontSize = 9.sp)
                                                    TextButton(onClick = {
                                                        saveHistory()
                                                        val index = tracks.indexOfFirst { it.id == selectedTrackId }
                                                        if (index >= 0) tracks[index] = tracks[index].copy(timeRemap = tracks[index].timeRemap.filterNot { it.timeMs == point.timeMs })
                                                    }, contentPadding = PaddingValues(horizontal = 5.dp)) { Text("×", color = Muted) }
                                                }
                                                Slider(
                                                    value = point.speed,
                                                    onValueChange = { value ->
                                                        val index = tracks.indexOfFirst { it.id == selectedTrackId }
                                                        if (index >= 0) tracks[index] = tracks[index].copy(timeRemap = tracks[index].timeRemap.map { if (it.timeMs == point.timeMs) it.copy(speed = value) else it })
                                                    },
                                                    valueRange = 0.25f..2f,
                                                    colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent)
                                                )
                                            }
                                        }
                                        Text("Ключевые точки управляют скоростью предпросмотра. Экспорт с Time Remap пока не подключён.", color = Muted, fontSize = 8.sp)
                                    }
                                }
                                "Трансформация" -> {
                                    Text("Положение, масштаб, поворот и якорная точка", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Панель подготовлена по структуре редакторов; сами параметры трансформации ещё нужно подключить к предпросмотру и рендеру.", color = Muted, fontSize = 8.sp)
                                }
                            }
                        }
                    }
                }
            }

            val layers = tracks.groupBy { it.layerId }.values.toList()
            val timelineDurationMs = tracks.maxOfOrNull { clip -> clip.timelineStartMs + (clip.sourceDurationMs.takeIf { it > 0L } ?: 5_000L) } ?: 0L
            val rulerStepMs = when {
                timelineZoom >= 120f -> 500L
                timelineZoom >= 60f -> 1_000L
                timelineZoom >= 30f -> 2_000L
                timelineZoom >= 15f -> 5_000L
                else -> 10_000L
            }
            val tickCount = ((timelineDurationMs / rulerStepMs) + 2L).toInt().coerceIn(2, 500)
            val timelineContentWidth = ((timelineDurationMs / 1_000f * timelineZoom) + 180f).coerceAtLeast(600f).dp
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${tracks.size} MEDIA CLIPS  •  ${layers.size} LAYERS", color = Muted, fontSize = 9.sp)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { timelineZoom = (timelineZoom / 1.25f).coerceAtLeast(12f) }, contentPadding = PaddingValues(horizontal = 3.dp)) { Text("−", color = Accent, fontSize = 16.sp) }
                Text("${timelineZoom.toInt()} px/s", color = Muted, fontSize = 8.sp)
                TextButton(onClick = { timelineZoom = (timelineZoom * 1.25f).coerceAtMost(240f) }, contentPadding = PaddingValues(horizontal = 3.dp)) { Text("+", color = Accent, fontSize = 16.sp) }
            }
            Row(Modifier.fillMaxWidth().weight(1.1f)) {
                Column(Modifier.width(88.dp).fillMaxHeight().background(Panel, RoundedCornerShape(topStart = 9.dp, bottomStart = 9.dp))) {
                    Spacer(Modifier.height(25.dp))
                    LazyColumn(Modifier.weight(1f)) {
                    items(layers, key = { layer -> layer.first().layerId }) { layer ->
                        val active = layer.any { it.id == selectedTrackId }
                        Column(
                            Modifier.fillMaxWidth().height(46.dp)
                                .background(if (active) Panel2 else Panel)
                                .clickable {
                                    val track = layer.first()
                                    selectedTrackId = track.id
                                    layerPanelOpen = true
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
                }
                Column(
                    Modifier.weight(1f).fillMaxHeight()
                        .background(Color(0xFF10141E), RoundedCornerShape(topEnd = 9.dp, bottomEnd = 9.dp))
                        .horizontalScroll(timelineScrollState)
                ) {
                    Box(Modifier.width(timelineContentWidth).height(25.dp)) {
                        repeat(tickCount) { tickIndex ->
                            val tickMs = tickIndex * rulerStepMs
                            val x = (tickMs / 1_000f * timelineZoom).dp
                            Box(Modifier.offset(x = x).width(58.dp).fillMaxHeight()) {
                                Box(Modifier.width(1.dp).height(8.dp).background(Muted.copy(alpha = 0.75f)))
                                Text("%02d:%02d".format(tickMs / 60_000L, (tickMs / 1_000L) % 60L), color = Muted, fontSize = 8.sp, maxLines = 1, modifier = Modifier.offset(x = 3.dp))
                            }
                        }
                    }
                    layers.forEach { layer ->
                        Box(Modifier.width(timelineContentWidth).height(46.dp)) {
                            layer.forEach { track ->
                                val clipDuration = track.sourceDurationMs.takeIf { it > 0L } ?: 5_000L
                                val clipWidth = (clipDuration / 1_000f * timelineZoom).coerceAtLeast(54f).dp
                                Box(
                                    Modifier.offset(x = (track.timelineStartMs / 1_000f * timelineZoom).dp)
                                        .width(clipWidth).fillMaxHeight()
                                        .padding(horizontal = 2.dp, vertical = 7.dp)
                                        .pointerInput(track.id, timelineZoom) {
                                            detectDragGestures(
                                                onDragStart = { saveHistory() },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    val deltaMs = (dragAmount.x / timelineZoom * 1_000f).toLong()
                                                    val index = tracks.indexOfFirst { it.id == track.id }
                                                    if (index >= 0) tracks[index] = tracks[index].copy(timelineStartMs = (tracks[index].timelineStartMs + deltaMs).coerceAtLeast(0L))
                                                }
                                            )
                                        }
                                        .clickable {
                                            selectedTrackId = track.id
                                            layerPanelOpen = true
                                            selectedUri = track.uri
                                            selectedTitle = track.title
                                            selectedKind = track.kind
                                            playbackSpeed = track.speed
                                            previewVolume = track.volume
                                            player.setPlaybackSpeed(track.speed)
                                            player.volume = track.volume
                                            loadLayerPreview(track.layerId, track.id)
                                        }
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
            Spacer(Modifier.height(2.dp))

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

private fun readMediaDurationMs(context: android.content.Context, uri: Uri): Long {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    } catch (_: Exception) {
        0L
    } finally {
        try { retriever.release() } catch (_: Exception) { }
    }
}

private fun formatTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L)
    val minutes = total / 60L
    val seconds = total % 60L
    val centis = (ms.coerceAtLeast(0L) % 1000L) / 10L
    return "%02d:%02d.%02d".format(minutes, seconds, centis)
}