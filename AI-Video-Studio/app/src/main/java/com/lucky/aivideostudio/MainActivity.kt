package com.lucky.aivideostudio

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ink = Color(0xFF101323)
private val surface = Color(0xFF1B2035)
private val purple = Color(0xFF9B8CFF)
private val mint = Color(0xFF70E0C0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { StudioApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioApp() {
    val context = LocalContext.current
    var topic by remember { mutableStateOf("") }
    var style by remember { mutableStateOf("Anime edit") }
    var platform by remember { mutableStateOf("YouTube Shorts") }
    var result by remember { mutableStateOf("Apna video topic likho aur Generate dabao. Tumhe script, caption aur hashtags milenge.") }
    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var videoName by remember { mutableStateOf("Abhi koi video select nahi hai") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selectedVideo = uri
            videoName = uri.lastPathSegment?.substringAfterLast('/') ?: "Video selected"
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = ink, surface = surface, primary = purple,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(
            containerColor = ink,
            topBar = {
                TopAppBar(
                    title = { Column {
                        Text("AI VIDEO STUDIO", fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                        Text("Create • Caption • Share", fontSize = 11.sp, color = mint)
                    } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = ink)
                )
            }
        ) { pad ->
            Column(
                Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Card(colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Aaj kya create karna hai?", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("Shorts aur Reels ke liye ready-to-use content banao.", color = Color.LightGray, fontSize = 13.sp)
                        OutlinedTextField(
                            value = topic, onValueChange = { topic = it }, modifier = Modifier.fillMaxWidth(),
                            label = { Text("Video ka topic") }, placeholder = { Text("Jaise: Naruto vs Sasuke fight") },
                            minLines = 2, shape = RoundedCornerShape(14.dp)
                        )
                        Text("Video type", color = mint, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Anime edit", "Motivation", "Facts").forEach { item ->
                                FilterChip(selected = style == item, onClick = { style = item }, label = { Text(item) })
                            }
                        }
                        Text("Platform", color = mint, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("YouTube Shorts", "Instagram Reels").forEach { item ->
                                FilterChip(selected = platform == item, onClick = { platform = item }, label = { Text(item, fontSize = 12.sp) })
                            }
                        }
                        Button(
                            onClick = { result = makeContent(topic, style, platform) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("✨  Generate Content") }
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Your content", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(result, color = Color(0xFFE5E7F2), lineHeight = 22.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = {
                                val clip = android.content.ClipData.newPlainText("AI Video Studio content", result)
                                (context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(clip)
                            }) { Icon(Icons.Default.ContentCopy, null); Spacer(Modifier.width(6.dp)); Text("Copy") }
                            Button(onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, result) }
                                context.startActivity(Intent.createChooser(send, "Share content"))
                            }) { Icon(Icons.Default.Share, null); Spacer(Modifier.width(6.dp)); Text("Share") }
                        }
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("My video", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(videoName, color = Color.LightGray, fontSize = 12.sp)
                        Button(onClick = { picker.launch(arrayOf("video/*")) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Movie, null); Spacer(Modifier.width(8.dp)); Text("Choose video from phone")
                        }
                        OutlinedButton(
                            onClick = {
                                selectedVideo?.let { uri ->
                                    val view = Intent(Intent.ACTION_VIEW).apply { setDataAndType(uri, "video/*"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                                    context.startActivity(view)
                                }
                            },
                            enabled = selectedVideo != null,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Preview video") }
                        Text("Note: Is first version mein video select, preview aur share hoga. Timeline editing, effects aur music tools agle version mein add honge.", color = Color.LightGray, fontSize = 12.sp)
                    }
                }
                Text("Offline starter • API key ki zaroorat nahi", color = mint, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

private fun makeContent(topicRaw: String, style: String, platform: String): String {
    val topic = topicRaw.trim().ifBlank { "Aaj ka special moment" }
    val hook = when (style) {
        "Anime edit" -> "Wait for the final moment! 🔥"
        "Motivation" -> " हार मत मानना — कहानी अभी बाकी है! 💪"
        else -> "Kya tumhe ye fact pata tha? 🤯"
    }
    val caption = when (style) {
        "Anime edit" -> "Power, emotions aur attitude — $topic ⚡"
        "Motivation" -> "$topic — khud par bharosa rakho. Aaj ki mehnat kal ki pehchaan banegi. 🚀"
        else -> "$topic ke baare mein ye interesting baat miss mat karna! 👀"
    }
    val tags = when (style) {
        "Anime edit" -> "#anime #animeedit #amv #naruto #animefans #shorts #viral"
        "Motivation" -> "#motivation #success #mindset #inspiration #shorts #reels"
        else -> "#facts #amazingfacts #knowledge #didyouknow #shorts #reels"
    }
    return "🎬 $platform\n\nHOOK\n$hook\n\nVIDEO SCRIPT\n1. Shuruaat mein hook dikhao: $hook\n2. Main scene ya point: $topic\n3. End mein audience se poochho: Tumhara favourite part kaunsa tha?\n\nCAPTION\n$caption\n\nHASHTAGS\n$tags\n\nTITLE\n$topic | Must Watch 🔥"
}
