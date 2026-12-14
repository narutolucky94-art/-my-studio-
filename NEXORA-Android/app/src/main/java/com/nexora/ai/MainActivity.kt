package com.nexora.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val bg = Color(0xFF090D18)
private val panel = Color(0xFF151C2D)
private val accent = Color(0xFF8B7CFF)
private data class Message(val text: String, val user: Boolean)

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { NexoraApp() } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NexoraApp() {
 val context = androidx.compose.ui.platform.LocalContext.current
 val prefs = remember { context.getSharedPreferences("nexora", 0) }
 var apiKey by remember { mutableStateOf(prefs.getString("api_key", "") ?: "") }
 var keyDraft by remember { mutableStateOf(apiKey) }
 var showSettings by remember { mutableStateOf(apiKey.isBlank()) }
 var input by remember { mutableStateOf("") }
 var busy by remember { mutableStateOf(false) }
 val chat = remember { mutableStateListOf(Message("Namaste! Main NEXORA AI hoon. Hindi ya English mein baat karo. Settings mein Google Gemini API key save karo.", false)) }
 val scope = rememberCoroutineScope()
 MaterialTheme(colorScheme = darkColorScheme(background = bg, surface = panel, primary = accent)) {
  Scaffold(containerColor = bg, topBar = { TopAppBar(title = { Column { Text("NEXORA", fontWeight = FontWeight.Bold, letterSpacing = 2.sp); Text("Your personal AI", fontSize = 11.sp, color = Color.LightGray) } }, actions = { IconButton(onClick = { keyDraft = apiKey; showSettings = true }) { Icon(Icons.Default.Settings, "Settings") } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = bg)) }, bottomBar = {
   Row(Modifier.fillMaxWidth().background(panel).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
    BasicTextField(value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f).background(Color(0xFF222B40), RoundedCornerShape(24.dp)).padding(15.dp), textStyle = androidx.compose.ui.text.TextStyle(color = Color.White), decorationBox = { inner -> if (input.isEmpty()) Text("NEXORA se kuch bhi poochho…", color = Color.Gray); inner() })
    IconButton(enabled = input.isNotBlank() && !busy, onClick = {
     val prompt = input.trim(); input = ""; chat.add(Message(prompt, true))
     if (apiKey.isBlank()) chat.add(Message("Pehle Settings mein Google Gemini API key save karo.", false)) else { busy = true; scope.launch { val answer = withContext(Dispatchers.IO) { askAI(apiKey, chat.takeLast(12)) }; chat.add(Message(answer, false)); busy = false } }
    }) { Icon(Icons.Default.Send, "Send", tint = accent) }
   }
  }) { padding ->
   LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp), contentPadding = PaddingValues(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    item { Text("Aapka AI assistant", color = accent, fontSize = 13.sp) }
    items(chat) { m -> Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.user) Arrangement.End else Arrangement.Start) { Text(m.text, Modifier.widthIn(max = 310.dp).background(if (m.user) Color(0xFF393064) else panel, RoundedCornerShape(18.dp)).padding(14.dp), color = Color.White) } }
    if (busy) item { Text("NEXORA soch raha hai…", color = accent) }
   }
  }
  if (showSettings) AlertDialog(onDismissRequest = { if (apiKey.isNotBlank()) showSettings = false }, title = { Text("NEXORA Settings") }, text = { Column { Text("Google Gemini API key"); OutlinedTextField(value = keyDraft, onValueChange = { keyDraft = it }, singleLine = true, placeholder = { Text("Paste Gemini API key") }); Text("Gemini key private app storage mein save hogi. GitHub par share mat karna.", fontSize = 12.sp) } }, confirmButton = { TextButton(onClick = { apiKey = keyDraft.trim(); prefs.edit().putString("api_key", apiKey).apply(); showSettings = false }) { Text("Save") } }, dismissButton = { if (apiKey.isNotBlank()) TextButton(onClick = { showSettings = false }) { Text("Cancel") } }, containerColor = panel)
 }
}

private fun askAI(key: String, history: List<Message>): String = try {
 val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent")
 val conn = (url.openConnection() as HttpURLConnection).apply {
  requestMethod = "POST"
  connectTimeout = 20000
  readTimeout = 60000
  doOutput = true
  setRequestProperty("x-goog-api-key", key)
  setRequestProperty("Content-Type", "application/json")
 }
 val contents = JSONArray()
 history.forEach { message ->
  contents.put(JSONObject()
   .put("role", if (message.user) "user" else "model")
   .put("parts", JSONArray().put(JSONObject().put("text", message.text))))
 }
 val body = JSONObject()
  .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", "You are NEXORA, a helpful assistant. Reply in the user's language, especially Hindi/Hinglish. Never claim to control the phone."))))
  .put("contents", contents)
 conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
 val code = conn.responseCode
 val stream = if (code in 200..299) conn.inputStream else conn.errorStream
 val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
 conn.disconnect()
 if (code !in 200..299) {
  val detail = try { JSONObject(raw).getJSONObject("error").optString("message", "Unknown API error") } catch (_: Exception) { "Unknown API error" }
  "Gemini API error $code: $detail"
 } else {
  JSONObject(raw).getJSONArray("candidates").getJSONObject(0)
   .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text").trim()
 }
} catch (e: Exception) { "Connection error. Internet aur Gemini API key check karo." }
