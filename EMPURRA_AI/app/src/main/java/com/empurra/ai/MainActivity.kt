package com.empurra.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val Bg = Color(0xFF0D0B13)
private val Panel = Color(0xFF191522)
private val Accent = Color(0xFF9B6DFF)
private val Muted = Color(0xFFAAA2B8)

data class ChatMessage(val role: String, val content: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { EmpurraApp() }
    }
}

@Composable
private fun EmpurraApp() {
    var endpoint by remember { mutableStateOf("https://api.openai.com/v1/chat/completions") }
    var model by remember { mutableStateOf("gpt-4o-mini") }
    var apiKey by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val messages = remember { mutableStateListOf<ChatMessage>() }
    val scope = rememberCoroutineScope()

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            background = Bg,
            surface = Panel,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize().background(Bg).padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("EMPURRA", color = Color.White, fontSize = 25.sp)
                    Text("AI  •  0.1-alpha", color = Accent, fontSize = 12.sp)
                }
                TextButton(onClick = { showSettings = !showSettings }) {
                    Text(if (showSettings) "ГОТОВО" else "НАСТРОЙКИ")
                }
            }

            if (showSettings) {
                Spacer(Modifier.height(12.dp))
                Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Подключение к AI", color = Accent)
                        OutlinedTextField(
                            value = endpoint, onValueChange = { endpoint = it },
                            label = { Text("HTTPS endpoint") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = model, onValueChange = { model = it },
                            label = { Text("Модель") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = apiKey, onValueChange = { apiKey = it },
                            label = { Text("API-ключ (только в памяти)") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Нужен собственный ключ провайдера, совместимого с OpenAI API.",
                            color = Muted, fontSize = 11.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            if (messages.isEmpty()) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("EMPURRA AI", color = Color.White, fontSize = 26.sp)
                    Text("Твой диалог начинается здесь.", color = Muted)
                    Spacer(Modifier.height(8.dp))
                    Text("Настрой подключение и отправь сообщение.", color = Muted, fontSize = 12.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages) { message ->
                        val mine = message.role == "user"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                color = if (mine) Color(0xFF35244F) else Panel,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.widthIn(max = 320.dp)
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(
                                        if (mine) "ТЫ" else "EMPURRA",
                                        color = Accent, fontSize = 10.sp
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(message.content, color = Color.White)
                                }
                            }
                        }
                    }
                    if (busy) item { Text("EMPURRA думает…", color = Muted, fontSize = 12.sp) }
                }
            }

            error?.let {
                Text(it, color = Color(0xFFFF8B8B), fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = prompt, onValueChange = { prompt = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Напиши сообщение…") },
                    maxLines = 4
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    enabled = !busy && prompt.isNotBlank(),
                    onClick = {
                        val text = prompt.trim()
                        prompt = ""
                        messages.add(ChatMessage("user", text))
                        error = null
                        busy = true
                        scope.launch {
                            try {
                                val answer = withContext(Dispatchers.IO) {
                                    requestAnswer(endpoint, model, apiKey, messages.toList())
                                }
                                messages.add(ChatMessage("assistant", answer))
                            } catch (e: Exception) {
                                error = e.message ?: "Не удалось выполнить запрос."
                            } finally {
                                busy = false
                            }
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 16.dp)
                ) { Text("➤") }
            }
            Spacer(Modifier.height(4.dp))
            Text("Запросы отправляются только после нажатия кнопки.", color = Muted, fontSize = 10.sp)
        }
    }
}

private fun requestAnswer(
    endpoint: String,
    model: String,
    apiKey: String,
    history: List<ChatMessage>
): String {
    require(endpoint.startsWith("https://")) { "Укажи HTTPS endpoint." }
    require(model.isNotBlank()) { "Укажи название модели в настройках." }
    require(apiKey.isNotBlank()) { "Добавь API-ключ в настройках." }

    val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 20000
        readTimeout = 60000
        doOutput = true
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Authorization", "Bearer $apiKey")
    }

    try {
        val chat = JSONArray()
        chat.put(JSONObject().put("role", "system").put(
            "content",
            "Ты EMPURRA AI. Отвечай естественно и ясно на языке пользователя. " +
                "Ты программная система, не утверждай, что обладаешь сознанием или собственной волей."
        ))
        history.takeLast(24).forEach {
            chat.put(JSONObject().put("role", it.role).put("content", it.content))
        }
        val payload = JSONObject()
            .put("model", model)
            .put("messages", chat)
            .put("temperature", 0.7)

        connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val response = stream.bufferedReader().use { it.readText() }
        if (status !in 200..299) {
            val detail = runCatching { JSONObject(response).optString("error", response) }.getOrDefault(response)
            throw IllegalStateException("API $status: $detail")
        }
        val root = JSONObject(response)
        return root.getJSONArray("choices").getJSONObject(0)
            .getJSONObject("message").getString("content").trim()
    } finally {
        connection.disconnect()
    }
}
