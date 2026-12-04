package app.empurra

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

@Composable
fun WaveWarpDialog(
    initial: WaveWarpSettings,
    onDismiss: () -> Unit,
    onApply: (WaveWarpSettings) -> Unit
) {
    var settings by remember(initial) { mutableStateOf(initial) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = Color(0xFF171719), shape = MaterialTheme.shapes.large) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 680.dp).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("WAVE WARP", color = Color.White, fontSize = 16.sp)
                    Switch(checked = settings.enabled, onCheckedChange = { settings = settings.copy(enabled = it) })
                }
                Text("ТИП ВОЛНЫ", color = Color(0xFF9999A3), fontSize = 9.sp)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    WaveShape.values().forEach { shape ->
                        FilterChip(selected = settings.shape == shape, onClick = { settings = settings.copy(shape = shape) }, label = { Text(shape.label, fontSize = 9.sp) })
                    }
                }
                WaveSlider("ВЫСОТА", settings.heightPx, 0f..200f, "px") { settings = settings.copy(heightPx = it) }
                WaveSlider("ШИРИНА / ДЛИНА ВОЛНЫ", settings.widthPx, 10f..1000f, "px") { settings = settings.copy(widthPx = it) }
                WaveSlider("НАПРАВЛЕНИЕ", settings.directionDegrees, -180f..180f, "°") { settings = settings.copy(directionDegrees = it) }
                WaveSlider("СКОРОСТЬ", settings.speedHz, -5f..5f, "Hz") { settings = settings.copy(speedHz = it) }
                WaveSlider("ФАЗА", settings.phaseDegrees, 0f..360f, "°") { settings = settings.copy(phaseDegrees = it) }
                Text("ЗАКРЕПЛЕНИЕ КРАЁВ", color = Color(0xFF9999A3), fontSize = 9.sp)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    WavePinning.values().forEach { pin ->
                        FilterChip(selected = settings.pinning == pin, onClick = { settings = settings.copy(pinning = pin) }, label = { Text(pin.label, fontSize = 9.sp) })
                    }
                }
                Text("Эффект применяется к выбранному видеоклипу при экспорте. Живой GPU-предпросмотр будет подключён отдельным этапом.", color = Color(0xFF9999A3), fontSize = 9.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("ОТМЕНА") }
                    TextButton(onClick = { onApply(settings) }) { Text("ПРИМЕНИТЬ", color = Color(0xFFAA91F5)) }
                }
            }
        }
    }
}

@Composable
private fun WaveSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, suffix: String, onChange: (Float) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color(0xFF9999A3), fontSize = 9.sp)
            Text("${"%.1f".format(value)} $suffix", color = Color.White, fontSize = 10.sp)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
