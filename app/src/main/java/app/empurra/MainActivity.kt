package app.empurra

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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

private val Bg = Color(0xFF090B12)
private val Panel = Color(0xFF141824)
private val Panel2 = Color(0xFF1C2332)
private val Accent = Color(0xFF9B78FF)
private val Muted = Color(0xFF8992A6)
private data class Track(val id: Int, val name: String, val kind: String, val tint: Color)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { EmpurraEditor() }
    }
}

@Composable
private fun EmpurraEditor() {
    val tracks = remember { mutableStateListOf(
        Track(1, "Video 1", "VIDEO", Color(0xFF6D82D8)),
        Track(2, "Text 1", "TEXT", Color(0xFFB36DE0)),
        Track(3, "Audio 1", "AUDIO", Color(0xFF45B99A))
    ) }
    var playing by remember { mutableStateOf(false) }
    var nextId by remember { mutableIntStateOf(4) }

    MaterialTheme(colorScheme = darkColorScheme(background = Bg, surface = Panel, primary = Accent, onBackground = Color.White, onSurface = Color.White)) {
        Column(Modifier.fillMaxSize().background(Bg).padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("EMPURRA", color = Color.White, fontWeight = FontWeight.Black, fontSize = 21.sp, letterSpacing = 2.sp)
                    Text("MOTION STUDIO  •  0.1.0", color = Muted, fontSize = 9.sp, letterSpacing = 1.4.sp)
                }
                TextButton(onClick = {}) { Text("EXPORT", color = Accent, fontWeight = FontWeight.Bold) }
                TextButton(onClick = {}) { Text("⋮", color = Color.White, fontSize = 20.sp) }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().weight(0.9f).background(Color(0xFF030408), RoundedCornerShape(14.dp)).border(1.dp, Panel2, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("EMPURRA", color = Color(0xFF34394B), fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 5.sp)
                    Text("PREVIEW MONITOR", color = Color(0xFF535D73), fontSize = 9.sp, letterSpacing = 2.sp)
                }
                Text("FIT", color = Muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp))
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("00:00:00:00", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("30 FPS  •  1080P", color = Muted, fontSize = 10.sp)
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = {}) { Text("↶", color = Muted, fontSize = 22.sp) }
                Button(onClick = { playing = !playing }, colors = ButtonDefaults.buttonColors(containerColor = Accent), contentPadding = PaddingValues(horizontal = 24.dp, vertical = 6.dp)) {
                    Text(if (playing) "Ⅱ" else "▶", color = Color.White)
                }
                TextButton(onClick = {}) { Text("↷", color = Muted, fontSize = 22.sp) }
                TextButton(onClick = {}) { Text("◇+", color = Accent) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("TIMELINE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.5.sp)
                Spacer(Modifier.weight(1f))
                Text("＋ LAYER", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("VIDEO", "TEXT", "AUDIO", "FX").forEach { kind ->
                    OutlinedButton(onClick = {
                        val label = when (kind) { "VIDEO" -> "Video"; "TEXT" -> "Text"; "AUDIO" -> "Audio"; else -> "Effect" }
                        val tint = when (kind) { "VIDEO" -> Color(0xFF6D82D8); "TEXT" -> Color(0xFFB36DE0); "AUDIO" -> Color(0xFF45B99A); else -> Color(0xFFE0A44D) }
                        val count = tracks.count { it.kind == kind } + 1
                        tracks.add(Track(nextId++, "$" + label + " " + count, kind, tint))
                    }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(vertical = 4.dp)) {
                        Text(kind, fontSize = 9.sp, color = Color.White)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().weight(1.1f)) {
                LazyColumn(Modifier.width(104.dp).background(Panel, RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp))) {
                    items(tracks, key = { it.id }) { track ->
                        Column(Modifier.fillMaxWidth().height(54.dp).background(Panel).padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center) {
                            Text(track.kind, color = track.tint, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            Text(track.name, color = Color.White, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
                Column(Modifier.weight(1f).fillMaxHeight().background(Color(0xFF10141E), RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp)).horizontalScroll(rememberScrollState())) {
                    tracks.forEach { track ->
                        Box(Modifier.width(460.dp).height(54.dp).padding(horizontal = 5.dp, vertical = 7.dp)) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(0.68f).background(track.tint.copy(alpha = 0.28f), RoundedCornerShape(5.dp)).border(1.dp, track.tint.copy(alpha = 0.75f), RoundedCornerShape(5.dp)).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
                                Text(track.name, color = Color.White, fontSize = 9.sp)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("PROJECT  •  Untitled", color = Muted, fontSize = 9.sp)
                Text("Editor foundation", color = Color(0xFF45B99A), fontSize = 9.sp)
            }
        }
    }
}