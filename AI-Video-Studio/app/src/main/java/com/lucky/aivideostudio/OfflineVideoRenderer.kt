package com.lucky.aivideostudio

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.Surface
import java.io.File
import java.nio.ByteBuffer

/**
 * Renders a prompt-based animated scene video locally. This is procedural motion graphics,
 * not footage synthesized by a generative AI model.
 */
object OfflineVideoRenderer {
    fun render(context: Context, prompt: String, scenes: List<String>, portrait: Boolean, onDone: (Result<Uri>) -> Unit) {
        Thread {
            val temp = File(context.cacheDir, "studio-${System.currentTimeMillis()}.mp4")
            try {
                val width = if (portrait) 720 else 1280
                val height = if (portrait) 1280 else 720
                val format = MediaFormat.createVideoFormat("video/avc", width, height).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                    setInteger(MediaFormat.KEY_BIT_RATE, 4_000_000)
                    setInteger(MediaFormat.KEY_FRAME_RATE, 24)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
                }
                val codec = MediaCodec.createEncoderByType("video/avc")
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                val inputSurface = codec.createInputSurface()
                codec.start()
                val muxer = MediaMuxer(temp.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                val info = MediaCodec.BufferInfo()
                var track = -1
                var muxerStarted = false

                fun drain(end: Boolean) {
                    var idle = 0
                    while (true) {
                        val index = codec.dequeueOutputBuffer(info, if (end) 10_000 else 0)
                        when {
                            index == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                                if (!end || idle++ > 100) return
                            }
                            index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                track = muxer.addTrack(codec.outputFormat)
                                muxer.start()
                                muxerStarted = true
                            }
                            index >= 0 -> {
                                val buffer: ByteBuffer? = codec.getOutputBuffer(index)
                                if (buffer != null && info.size > 0 && muxerStarted) {
                                    buffer.position(info.offset)
                                    buffer.limit(info.offset + info.size)
                                    muxer.writeSampleData(track, buffer, info)
                                }
                                codec.releaseOutputBuffer(index, false)
                                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return
                            }
                        }
                    }
                }

                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
                val totalFrames = scenes.size.coerceAtLeast(1) * 72
                for (frame in 0 until totalFrames) {
                    val sceneIndex = (frame / 72).coerceIn(0, scenes.lastIndex.coerceAtLeast(0))
                    val scene = scenes.getOrElse(sceneIndex) { prompt }
                    val progress = (frame % 72) / 72f
                    val canvas: Canvas = inputSurface.lockCanvas(null)
                    try {
                        val bg = android.graphics.LinearGradient(
                            0f, 0f, width.toFloat(), height.toFloat(),
                            intArrayOf(0xFF101B3D.toInt(), 0xFF42256F.toInt(), 0xFF155B72.toInt()),
                            null, android.graphics.Shader.TileMode.CLAMP
                        )
                        paint.shader = bg
                        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                        paint.shader = null
                        // Moving glow/orb gives the exported MP4 visible motion.
                        paint.color = 0x5570E0C0
                        val cx = width * (0.25f + 0.5f * progress)
                        val cy = height * (0.28f + 0.08f * kotlin.math.sin(progress * Math.PI * 2).toFloat())
                        canvas.drawCircle(cx, cy, width * 0.16f, paint)
                        paint.color = 0xFF70E0C0.toInt()
                        paint.textSize = width * 0.025f
                        paint.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                        canvas.drawText("AI VIDEO STUDIO  •  SCENE ${sceneIndex + 1}", width / 2f, height * 0.16f, paint)
                        paint.color = android.graphics.Color.WHITE
                        paint.textSize = width * 0.052f
                        paint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                        val words = scene.split(" ")
                        val lines = mutableListOf<String>()
                        var line = ""
                        for (word in words) {
                            val candidate = if (line.isEmpty()) word else "$line $word"
                            if (paint.measureText(candidate) > width * 0.82f && line.isNotEmpty()) {
                                lines.add(line); line = word
                            } else line = candidate
                        }
                        if (line.isNotEmpty()) lines.add(line)
                        val visible = lines.take(5)
                        val startY = height * 0.48f - visible.size * paint.textSize * 0.65f
                        visible.forEachIndexed { i, text ->
                            canvas.drawText(text, width / 2f, startY + i * paint.textSize * 1.3f, paint)
                        }
                        paint.color = 0xFFBFC8E8.toInt()
                        paint.textSize = width * 0.025f
                        canvas.drawText("OFFLINE MOTION VIDEO  •  NO API", width / 2f, height * 0.9f, paint)
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }
                    drain(false)
                }
                codec.signalEndOfInputStream()
                drain(true)
                codec.stop()
                codec.release()
                inputSurface.release()
                if (muxerStarted) muxer.stop()
                muxer.release()

                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, "AI_Studio_${System.currentTimeMillis()}.mp4")
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/AI Video Studio")
                }
                val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create a video file")
                context.contentResolver.openOutputStream(uri)?.use { output -> temp.inputStream().use { it.copyTo(output) } }
                    ?: error("Could not save the video")
                temp.delete()
                onDone(Result.success(uri))
            } catch (e: Exception) {
                temp.delete()
                onDone(Result.failure(e))
            }
        }.start()
    }
}
