package com.lucky.aivideostudio

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ink = Color(0xFF0B1020)
private val surface = Color(0xFF171F35)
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
    var prompt by remember { mutableStateOf("") }
    var style by remember { mutableStateOf("Cinematic") }
    var ratio by remember { mutableStateOf("9:16 Shorts") }
    var scenes by remember { mutableStateOf(listOf<String>()) }
    var storyboard by remember { mutableStateOf("") }
    var rendering by remember { mutableStateOf(false) }
    var renderMessage by remember { mutableStateOf("") }
    var cloudGenerating by remember { mutableStateOf(false) }
    var cloudMessage by remember { mutableStateOf("") }
    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var videoName by remember { mutableStateOf("No video selected") }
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
                        Text("AI VIDEO STUDIO", fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                        Text("Text to scenes • Animated preview • Offline", fontSize = 11.sp, color = mint)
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
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Text to Video", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("Apna idea likho. App usse short video ke scenes aur script mein badlega — bina API key.", color = Color.LightGray, fontSize = 13.sp)
                        OutlinedTextField(
                            value = prompt, onValueChange = { prompt = it }, modifier = Modifier.fillMaxWidth(),
                            label = { Text("Describe your video") },
                            placeholder = { Text("A lone ninja walking through a rainy neon city...") },
                            minLines = 3, shape = RoundedCornerShape(14.dp)
                        )
                        Text("Visual style", color = mint, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            listOf("Cinematic", "Anime", "Dreamy").forEach {
                                FilterChip(selected = style == it, onClick = { style = it }, label = { Text(it) })
                            }
                        }
                        Text("Video format", color = mint, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("9:16 Shorts", "16:9 YouTube").forEach {
                                FilterChip(selected = ratio == it, onClick = { ratio = it }, label = { Text(it, fontSize = 12.sp) })
                            }
                        }
                        Button(
                            onClick = {
                                val idea = prompt.trim().ifBlank { "A beautiful journey through a glowing futuristic city" }
                                scenes = buildScenes(idea, style)
                                storyboard = makeStoryboard(idea, style, ratio)
                            },
                            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)
                        ) { Text("✨  Generate Video Scenes") }
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Real AI Text-to-Video • Cloud", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("LTX-Video 13B Distilled • Hugging Face shared GPU. Default clip: 5 seconds. Phone par model download nahi hota. Free queue busy ho sakti hai.", color = Color.LightGray, fontSize = 12.sp)
                        Button(
                            enabled = !cloudGenerating && prompt.isNotBlank(),
                            onClick = {
                                cloudGenerating = true
                                cloudMessage = "Real AI video server queue mein hai… kuch minutes lag sakte hain."
                                RemoteTextToVideo.generate(context, prompt, ratio.startsWith("9:16")) { result ->
                                    (context as? ComponentActivity)?.runOnUiThread {
                                        cloudGenerating = false
                                        cloudMessage = result.fold(
                                            { uri ->
                                                val open = Intent(Intent.ACTION_VIEW).apply {
                                                    setDataAndType(uri, "video/mp4")
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                try { context.startActivity(open) } catch (_: Exception) {}
                                                "Real AI MP4 saved in Movies/AI Video Studio"
                                            },
                                            { err -> "AI generation failed: " + (err.message ?: "Try again later") }
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text(if (cloudGenerating) "Generating real AI video…" else "✨ Generate Real AI Video") }
                        if (cloudMessage.isNotBlank()) Text(cloudMessage, color = mint, fontSize = 12.sp)
                    }
                }

                if (scenes.isNotEmpty()) {
                    AnimatedPreview(scenes = scenes, style = style)
                    Card(colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Create MP4 video (Free • Offline)", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("Prompt ke scenes se moving graphics wala MP4 banega aur phone ke Movies folder mein save hoga. Ye generative-AI footage nahi hai.", color = Color.LightGray, fontSize = 12.sp)
                            Button(
                                enabled = !rendering,
                                onClick = {
                                    rendering = true
                                    renderMessage = "Video ban raha hai… app ko khula rakhein."
                                    OfflineVideoRenderer.render(context, prompt, scenes, ratio.startsWith("9:16")) { result ->
                                        (context as? ComponentActivity)?.runOnUiThread {
                                            rendering = false
                                            renderMessage = result.fold(
                                                { uri ->
                                                    val open = Intent(Intent.ACTION_VIEW).apply {
                                                        setDataAndType(uri, "video/mp4")
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    try { context.startActivity(open) } catch (_: Exception) {}
                                                    "MP4 saved in Movies/AI Video Studio"
                                                },
                                                { err -> "Video export failed: " + (err.message ?: "Unknown error") }
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(if (rendering) "Creating MP4…" else "🎬  Generate & Save MP4")
                            }
                            if (renderMessage.isNotBlank()) Text(renderMessage, color = mint, fontSize = 12.sp)
                        }
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Your storyboard", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            scenes.forEachIndexed { index, scene ->
                                Row(verticalAlignment = Alignment.Top) {
                                    Text("0${index + 1}", color = mint, fontWeight = FontWeight.Bold, modifier = Modifier.width(42.dp))
                                    Text(scene, color = Color(0xFFE5E7F2), fontSize = 14.sp)
                                }
                            }
                            Text("Script & scene prompts", color = mint, fontWeight = FontWeight.SemiBold)
                            Text(storyboard, color = Color.LightGray, fontSize = 13.sp, lineHeight = 19.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    val clip = android.content.ClipData.newPlainText("Storyboard", storyboard)
                                    (context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(clip)
                                }) { Icon(Icons.Default.ContentCopy, null); Spacer(Modifier.width(5.dp)); Text("Copy") }
                                Button(onClick = {
                                    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, storyboard) }
                                    context.startActivity(Intent.createChooser(send, "Share storyboard"))
                                }) { Icon(Icons.Default.Share, null); Spacer(Modifier.width(5.dp)); Text("Share") }
                            }
                        }
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = surface), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("My videos", fontSize = 18.sp, fontWeight = FontWeight.Bold)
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
                            enabled = selectedVideo != null, modifier = Modifier.fillMaxWidth()
                        ) { Text("Preview selected video") }
                    }
                }
                Text("Works offline • No API key • No paid credits", color = mint, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                Text("Honest note: MP4 export creates an offline animated motion-graphics video from your scenes. It is not generative-AI footage. Real AI video needs a compatible on-device model or an online generation service.", color = Color.LightGray, fontSize = 11.sp, lineHeight = 16.sp)
            }
        }
    }
}

@Composable
private fun AnimatedPreview(scenes: List<String>, style: String) {
    val transition = rememberInfiniteTransition(label = "scene")
    val phase by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600), RepeatMode.Reverse),
        label = "background"
    )
    val colors = when (style) {
        "Anime" -> listOf(Color(0xFF32145F), Color(0xFFB13B79))
        "Dreamy" -> listOf(Color(0xFF155B72), Color(0xFF7358A8))
        else -> listOf(Color(0xFF101B3D), Color(0xFF286B78))
    }
    Card(shape = RoundedCornerShape(22.dp)) {
        Box(
            Modifier.fillMaxWidth().height(220.dp).background(
                Brush.linearGradient(listOf(
                    Color(
                        red = colors[0].red + (colors[1].red - colors[0].red) * phase,
                        green = colors[0].green + (colors[1].green - colors[0].green) * phase,
                        blue = colors[0].blue + (colors[1].blue - colors[0].blue) * phase
                    ), colors[1])
                )
            ).padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("▶  ANIMATED PREVIEW", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, letterSpacing = 2.sp)
                Text(scenes[(phase * scenes.size).toInt().coerceIn(0, scenes.lastIndex)], color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 27.sp)
                Text("Scene ${(phase * scenes.size).toInt().coerceIn(0, scenes.lastIndex) + 1} / ${scenes.size}", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            }
        }
    }
}

private fun buildScenes(prompt: String, style: String): List<String> {
    val look = when (style) {
        "Anime" -> "anime illustration, expressive character, dramatic motion"
        "Dreamy" -> "soft dreamy light, floating particles, pastel atmosphere"
        else -> "cinematic lighting, wide camera movement, high detail"
    }
    return listOf(
        "Opening shot: $prompt — $look.",
        "Build-up: camera slowly moves closer; the atmosphere becomes more intense.",
        "Main moment: reveal the key action from the idea with dynamic movement.",
        "Final shot: pull back, show the full scene, and fade out."
    )
}

private fun makeStoryboard(prompt: String, style: String, ratio: String): String {
    val scenes = buildScenes(prompt, style)
    return "AI VIDEO STUDIO — OFFLINE STORYBOARD\nFormat: $ratio\nStyle: $style\n\nIDEA\n$prompt\n\nSCENE PROMPTS\n" +
        scenes.mapIndexed { i, s -> "Scene ${i + 1}: $s" }.joinToString("\n\n") +
        "\n\nVOICEOVER\nWrite a short narration that builds curiosity, reaches the main moment, and ends with a memorable line.\n\nNOTE\nThese are editable scene prompts, not rendered AI footage."
}
