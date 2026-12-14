package com.lucky.aivideostudio

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Hosted LTX-Video inference; the phone only sends a prompt and downloads MP4. */
object RemoteTextToVideo {
    private const val BASE = "https://lightricks-ltx-video-distilled.hf.space"
    private const val API = "text_to_video"

    fun generate(context: Context, prompt: String, portrait: Boolean, done: (Result<Uri>) -> Unit) {
        Thread {
            try {
                require(prompt.isNotBlank()) { "Please enter a video prompt first." }
                val height = if (portrait) 704 else 512
                val width = if (portrait) 384 else 704
                val data = JSONArray().apply {
                    put(prompt.trim())
                    put("worst quality, inconsistent motion, blurry, jittery, distorted, watermark")
                    put(JSONObject.NULL)
                    put(JSONObject.NULL)
                    put(height)
                    put(width)
                    put("text-to-video")
                    put(5.0)
                    put(9)
                    put(42)
                    put(true)
                    put(1.0)
                    put(false)
                }
                val post = (URL("$BASE/gradio_api/call/$API").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 30000
                    readTimeout = 30000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                post.outputStream.use { it.write(JSONObject().put("data", data).toString().toByteArray(Charsets.UTF_8)) }
                val postCode = post.responseCode
                val postBody = (if (postCode in 200..299) post.inputStream else post.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                post.disconnect()
                if (postCode !in 200..299) error("Free video server rejected the request (HTTP $postCode). Try again later.")
                val eventId = JSONObject(postBody).optString("event_id")
                if (eventId.isBlank()) error("The free server did not return a job ID.")

                val get = (URL("$BASE/gradio_api/call/$API/$eventId").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 30000
                    readTimeout = 360000
                }
                val code = get.responseCode
                if (code !in 200..299) {
                    val err = get.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    error("Video generation request failed (HTTP $code). $err")
                }
                val sse = get.inputStream.bufferedReader().use { it.readText() }
                get.disconnect()

                val complete = Regex("event:\\s*complete\\s*\\ndata:\\s*(.+)", RegexOption.DOT_MATCHES_ALL)
                    .findAll(sse).lastOrNull()?.groupValues?.get(1)?.trim()
                    ?: error("The free GPU queue ended without a video. Try again later.")
                val payloadText = complete.lineSequence().firstOrNull()?.trim() ?: error("Empty video response.")
                val payload = JSONArray(payloadText)
                val videoField = payload.optJSONObject(0) ?: error("No generated video was returned.")
                val video = videoField.optJSONObject("video") ?: videoField
                val videoUrl = video.optString("url").ifBlank { video.optString("path") }
                if (videoUrl.isBlank()) error("The model returned no downloadable MP4.")
                val absoluteUrl = if (videoUrl.startsWith("http")) videoUrl else "$BASE${filePath(videoUrl)}"

                val download = (URL(absoluteUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 30000
                    readTimeout = 180000
                }
                if (download.responseCode !in 200..299) error("Could not download generated MP4 (HTTP ${download.responseCode}).")
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, "AI_Video_${System.currentTimeMillis()}.mp4")
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/AI Video Studio")
                }
                val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create the MP4 file on this phone.")
                try {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        download.inputStream.use { input -> input.copyTo(output) }
                    } ?: error("Could not save the generated MP4.")
                } catch (e: Exception) {
                    context.contentResolver.delete(uri, null, null)
                    throw e
                } finally {
                    download.disconnect()
                }
                done(Result.success(uri))
            } catch (e: Exception) {
                done(Result.failure(e))
            }
        }.start()
    }

    private fun filePath(path: String): String = if (path.startsWith("/")) path else "/$path"
}
