package app.empurra

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.abs
import kotlin.math.pow

internal data class RemapKeyframe(
    val timeMs: Long,
    val speed: Float,
    val inDx: Float = -0.22f,
    val inDy: Float = 0f,
    val outDx: Float = 0.22f,
    val outDy: Float = 0f
)

private val GraphBg = Color(0xFF10141E)
private val GraphGrid = Color(0xFF30394C)
private val GraphAccent = Color(0xFFB58BFF)
private const val SPEED_MIN = 0.25f
private const val SPEED_MAX = 2f

internal fun remapSpeedAt(keyframes: List<RemapKeyframe>, timeMs: Long): Float {
    if (keyframes.isEmpty()) return 1f
    val points = keyframes.sortedBy { it.timeMs }
    if (timeMs <= points.first().timeMs) return points.first().speed
    if (timeMs >= points.last().timeMs) return points.last().speed
    val rightIndex = points.indexOfFirst { it.timeMs >= timeMs }.coerceAtLeast(1)
    val left = points[rightIndex - 1]
    val right = points[rightIndex]
    val span = (right.timeMs - left.timeMs).coerceAtLeast(1L).toFloat()
    val targetX = (timeMs - left.timeMs).toFloat() / span
    val x1 = left.outDx.coerceIn(0f, 1f)
    val x2 = (1f + right.inDx).coerceIn(0f, 1f)
    val y1 = left.speed + left.outDy
    val y2 = right.speed + right.inDy
    fun cubic(a: Float, b: Float, c: Float, d: Float, t: Float): Float {
        val u = 1f - t
        return u * u * u * a + 3f * u * u * t * b + 3f * u * t * t * c + t * t * t * d
    }
    var low = 0f
    var high = 1f
    repeat(18) {
        val mid = (low + high) / 2f
        if (cubic(0f, x1, x2, 1f, mid) < targetX) low = mid else high = mid
    }
    return cubic(left.speed, y1, y2, right.speed, (low + high) / 2f).coerceIn(SPEED_MIN, SPEED_MAX)
}

@Composable
internal fun GraphEditorDialog(
    initialPoints: List<RemapKeyframe>,
    durationMs: Long,
    onDismiss: () -> Unit,
    onApply: (List<RemapKeyframe>) -> Unit
) {
    val totalDuration = durationMs.coerceAtLeast(1000L)
    var points by remember(initialPoints) {
        mutableStateOf(
            initialPoints.sortedBy { it.timeMs }.ifEmpty {
                listOf(RemapKeyframe(0L, 1f), RemapKeyframe(totalDuration, 1f))
            }
        )
    }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var dragTarget by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var preset by remember { mutableStateOf("CUSTOM") }

    fun applyPreset(name: String) {
        val count = 9
        val values = when (name) {
            "LINEAR" -> List(count) { 1f }
            "EASE" -> List(count) { i -> 0.35f + 1.3f * (i.toFloat() / (count - 1)).pow(2f) }
            "SINE LOOP" -> List(count) { i -> 1.1f + 0.72f * kotlin.math.sin(i * 2.0 * Math.PI / (count - 1)).toFloat() }
            "BOUNCE" -> List(count) { i -> (0.55f + 1.25f * abs(kotlin.math.sin(i * 2.0 * Math.PI / 4.0)).toFloat()).coerceIn(SPEED_MIN, SPEED_MAX) }
            "PULSE" -> List(count) { i -> if (i % 2 == 0) 0.55f else 1.85f }
            "PING-PONG" -> List(count) { i -> 0.45f + 1.45f * abs(kotlin.math.sin(i * Math.PI / 2.0)).toFloat() }
            else -> List(count) { 1f }
        }
        points = values.mapIndexed { index, value ->
            RemapKeyframe(
                timeMs = (totalDuration * index / (count - 1)).toLong(),
                speed = value.coerceIn(SPEED_MIN, SPEED_MAX)
            )
        }
        selectedIndex = 0
        preset = name
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp),
            color = Color(0xFF171B27),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("GRAPH EDITOR", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                        Text("SPEED GRAPH  •  TIME REMAP", color = Color(0xFF929CB1), fontSize = 8.sp)
                    }
                    TextButton(onClick = onDismiss) { Text("✕", color = Color.White) }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LINEAR", "EASE", "SINE LOOP", "BOUNCE", "PULSE", "PING-PONG").forEach { item ->
                        FilterChip(
                            selected = preset == item,
                            onClick = { applyPreset(item) },
                            label = { Text(item, fontSize = 8.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GraphAccent.copy(alpha = 0.25f),
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
                Text("Коснись графика, чтобы добавить точку. Перетаскивай точки и ручки Безье.", color = Color(0xFF9AA4B8), fontSize = 9.sp)
                var canvasSize by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }
                val plotLeft = 30f
                val plotTop = 18f
                val plotRight = (canvasSize.width - 14f).coerceAtLeast(31f)
                val plotBottom = (canvasSize.height - 24f).coerceAtLeast(19f)
                fun pointOffset(point: RemapKeyframe): Offset {
                    val x = plotLeft + (point.timeMs.toFloat() / totalDuration).coerceIn(0f, 1f) * (plotRight - plotLeft)
                    val y = plotBottom - ((point.speed - SPEED_MIN) / (SPEED_MAX - SPEED_MIN)).coerceIn(0f, 1f) * (plotBottom - plotTop)
                    return Offset(x, y)
                }
                fun handleOffset(index: Int, outgoing: Boolean): Offset {
                    val p = points[index]
                    val anchor = pointOffset(p)
                    val dx = if (outgoing) p.outDx else p.inDx
                    val dy = if (outgoing) p.outDy else p.inDy
                    return Offset(
                        anchor.x + dx * (plotRight - plotLeft),
                        anchor.y - dy / (SPEED_MAX - SPEED_MIN) * (plotBottom - plotTop)
                    )
                }
                Canvas(
                    Modifier.fillMaxWidth().height(245.dp)
                        .background(GraphBg, RoundedCornerShape(12.dp))
                        .border(1.dp, GraphGrid, RoundedCornerShape(12.dp))
                        .pointerInput(points, canvasSize) {
                            detectTapGestures { tap ->
                                val near = points.indices.minByOrNull { (pointOffset(points[it]) - tap).getDistance() }
                                if (near != null && (pointOffset(points[near]) - tap).getDistance() < 28f) {
                                    selectedIndex = near
                                } else {
                                    val x = ((tap.x - plotLeft) / (plotRight - plotLeft)).coerceIn(0f, 1f)
                                    val y = (SPEED_MAX - ((tap.y - plotTop) / (plotBottom - plotTop)).coerceIn(0f, 1f) * (SPEED_MAX - SPEED_MIN))
                                    val newPoint = RemapKeyframe((x * totalDuration).toLong(), y)
                                    points = (points + newPoint).sortedBy { it.timeMs }.mapIndexed { i, p ->
                                        if (i == points.size) p.copy(timeMs = p.timeMs.coerceAtMost(totalDuration)) else p
                                    }
                                    selectedIndex = points.indexOf(newPoint).coerceAtLeast(0)
                                    preset = "CUSTOM"
                                }
                            }
                        }
                        .pointerInput(points, canvasSize) {
                            detectDragGestures(
                                onDragStart = { touch ->
                                    val candidates = mutableListOf<Triple<Float, Int, String>>()
                                    points.indices.forEach { i ->
                                        candidates.add(Triple((pointOffset(points[i]) - touch).getDistance(), i, "POINT"))
                                        candidates.add(Triple((handleOffset(i, false) - touch).getDistance(), i, "IN"))
                                        candidates.add(Triple((handleOffset(i, true) - touch).getDistance(), i, "OUT"))
                                    }
                                    val nearest = candidates.minByOrNull { it.first }
                                    dragTarget = if (nearest != null && nearest.first < 34f) nearest.second to nearest.third else null
                                    if (dragTarget != null) selectedIndex = dragTarget!!.first
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    val target = dragTarget ?: return@detectDragGestures
                                    val i = target.first
                                    if (i !in points.indices) return@detectDragGestures
                                    val p = points[i]
                                    val dx = amount.x / (plotRight - plotLeft)
                                    val dy = -amount.y / (plotBottom - plotTop) * (SPEED_MAX - SPEED_MIN)
                                    points = points.toMutableList().also { list ->
                                        list[i] = when (target.second) {
                                            "POINT" -> {
                                                val minTime = if (i == 0) 0L else list[i - 1].timeMs + 1L
                                                val maxTime = if (i == list.lastIndex) totalDuration else list[i + 1].timeMs - 1L
                                                p.copy(
                                                    timeMs = (p.timeMs + (dx * totalDuration).toLong()).coerceIn(minTime, maxTime.coerceAtLeast(minTime)),
                                                    speed = (p.speed + dy).coerceIn(SPEED_MIN, SPEED_MAX)
                                                )
                                            }
                                            "IN" -> p.copy(
                                                inDx = (p.inDx + dx).coerceIn(-0.5f, 0f),
                                                inDy = (p.inDy + dy).coerceIn(-1.0f, 1.0f)
                                            )
                                            else -> p.copy(
                                                outDx = (p.outDx + dx).coerceIn(0f, 0.5f),
                                                outDy = (p.outDy + dy).coerceIn(-1.0f, 1.0f)
                                            )
                                        }
                                    }
                                    preset = "CUSTOM"
                                },
                                onDragEnd = { dragTarget = null },
                                onDragCancel = { dragTarget = null }
                            )
                        }
                ) {
                    canvasSize = size
                    val left = plotLeft
                    val top = plotTop
                    val right = (size.width - 14f).coerceAtLeast(left + 1f)
                    val bottom = (size.height - 24f).coerceAtLeast(top + 1f)
                    repeat(5) { i ->
                        val y = top + (bottom - top) * i / 4f
                        drawLine(GraphGrid, Offset(left, y), Offset(right, y), 1f)
                    }
                    repeat(5) { i ->
                        val x = left + (right - left) * i / 4f
                        drawLine(GraphGrid, Offset(x, top), Offset(x, bottom), 1f)
                    }
                    if (points.size >= 2) {
                        val path = Path()
                        path.moveTo(pointOffset(points.first()).x, pointOffset(points.first()).y)
                        points.zipWithNext().forEach { (a, b) ->
                            val ai = points.indexOf(a)
                            val bi = points.indexOf(b)
                            val start = pointOffset(a)
                            val end = pointOffset(b)
                            val c1 = handleOffset(ai, true)
                            val c2 = handleOffset(bi, false)
                            path.cubicTo(c1.x, c1.y, c2.x, c2.y, end.x, end.y)
                        }
                        drawPath(path, GraphAccent, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f))
                    }
                    points.forEachIndexed { i, p ->
                        val anchor = pointOffset(p)
                        val inHandle = handleOffset(i, false)
                        val outHandle = handleOffset(i, true)
                        drawLine(Color(0xFF68738A), anchor, inHandle, 1.5f)
                        drawLine(Color(0xFF68738A), anchor, outHandle, 1.5f)
                        drawCircle(Color(0xFF91A0B9), 4.5f, inHandle)
                        drawCircle(Color(0xFF91A0B9), 4.5f, outHandle)
                        drawCircle(if (i == selectedIndex) Color.White else GraphAccent, if (i == selectedIndex) 7f else 5.5f, anchor)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("ТОЧЕК: ${points.size}", color = Color(0xFF9AA4B8), fontSize = 9.sp)
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            if (selectedIndex in points.indices && points.size > 2) {
                                points = points.filterIndexed { i, _ -> i != selectedIndex }
                                selectedIndex = (selectedIndex - 1).coerceAtLeast(0)
                                preset = "CUSTOM"
                            }
                        },
                        enabled = points.size > 2
                    ) { Text("УДАЛИТЬ ТОЧКУ", color = if (points.size > 2) Color(0xFFFF8B9A) else Color.Gray, fontSize = 8.sp) }
                }
                if (selectedIndex in points.indices) {
                    val selected = points[selectedIndex]
                    Text("KEYFRAME  •  ${selected.timeMs} ms  •  ${"%.2f".format(selected.speed)}×", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("Ручки IN / OUT можно двигать отдельно для изменения формы кривой.", color = Color(0xFF9AA4B8), fontSize = 8.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("ОТМЕНА", fontSize = 9.sp) }
                    Button(
                        onClick = { onApply(points.sortedBy { it.timeMs }); onDismiss() },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = GraphAccent)
                    ) { Text("ПРИМЕНИТЬ", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
