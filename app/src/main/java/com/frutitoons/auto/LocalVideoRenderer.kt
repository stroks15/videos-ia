package com.frutitoons.auto

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.min

/**
 * Renderizador local ligero. Genera una animación 2D MP4 en el propio dispositivo:
 * Canvas -> RGB -> YUV420 -> MediaCodec -> MediaMuxer.
 * No necesita API, cuenta de nube ni claves. No sustituye los motores 3D/Remotion.
 */
object LocalVideoRenderer {
    data class Result(val file: File, val width: Int, val height: Int, val fps: Int, val frames: Int)

    fun render(
        output: File,
        prompt: String,
        styleName: String,
        durationSeconds: Int,
        onProgress: (Int) -> Unit = {}
    ): Result {
        require(prompt.isNotBlank()) { "Escribe una idea para el video." }
        require(durationSeconds in listOf(8, 12, 16)) { "Duración no permitida." }
        output.parentFile?.mkdirs()

        val width = 480
        val height = 854
        val fps = 15
        val totalFrames = durationSeconds * fps
        val bitrate = 1_500_000
        val codec = findEncoder() ?: error("Este dispositivo no ofrece un codificador H.264 compatible con el render local.")
        val colorFormat = codec.second
        val encoder = MediaCodec.createByCodecName(codec.first)
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, colorFormat)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
        }
        val temporary = File(output.parentFile, output.nameWithoutExtension + ".tmp.mp4")
        var muxer: MediaMuxer? = null
        var track = -1
        var muxerStarted = false
        var frameIndex = 0
        var encoderDone = false
        var eosQueued = false
        val info = MediaCodec.BufferInfo()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()
            muxer = MediaMuxer(temporary.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            while (!encoderDone) {
                if (frameIndex < totalFrames) {
                    val inputIndex = encoder.dequeueInputBuffer(10_000)
                    if (inputIndex >= 0) {
                        val input = encoder.getInputBuffer(inputIndex) ?: error("No se pudo obtener el buffer del codificador.")
                        input.clear()
                        drawFrame(bitmap, prompt, styleName, frameIndex, totalFrames)
                        val bytes = toYuv420(bitmap, colorFormat)
                        require(bytes.size <= input.remaining()) { "El buffer YUV del dispositivo es demasiado pequeño." }
                        input.put(bytes)
                        val pts = frameIndex * 1_000_000L / fps
                        encoder.queueInputBuffer(inputIndex, 0, bytes.size, pts, 0)
                        frameIndex++
                        if (frameIndex % fps == 0) onProgress((frameIndex * 90 / totalFrames).coerceIn(1, 90))
                    }
                } else if (!eosQueued) {
                    val inputIndex = encoder.dequeueInputBuffer(10_000)
                    if (inputIndex >= 0) {
                        encoder.queueInputBuffer(inputIndex, 0, 0, totalFrames * 1_000_000L / fps, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        eosQueued = true
                    }
                }

                var outputIndex = encoder.dequeueOutputBuffer(info, 10_000)
                while (outputIndex >= 0) {
                    val encoded = encoder.getOutputBuffer(outputIndex)
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                    if (info.size > 0 && encoded != null) {
                        if (!muxerStarted) error("El codificador no publicó el formato de salida.")
                        encoded.position(info.offset)
                        encoded.limit(info.offset + info.size)
                        muxer.writeSampleData(track, encoded, info)
                    }
                    encoder.releaseOutputBuffer(outputIndex, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) encoderDone = true
                    outputIndex = encoder.dequeueOutputBuffer(info, 0)
                }
                if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (muxerStarted) error("El formato del codificador cambió más de una vez.")
                    track = muxer.addTrack(encoder.outputFormat)
                    muxer.start()
                    muxerStarted = true
                }
            }
            check(muxerStarted && temporary.exists() && temporary.length() > 1024) { "No se pudo finalizar el MP4." }
            if (output.exists()) output.delete()
            check(temporary.renameTo(output)) { "No se pudo guardar el MP4 en la biblioteca." }
            onProgress(100)
            return Result(output, width, height, fps, totalFrames)
        } catch (error: Exception) {
            temporary.delete()
            throw error
        } finally {
            bitmap.recycle()
            try { encoder.stop() } catch (_: Exception) {}
            encoder.release()
            try { if (muxerStarted) muxer?.stop() } catch (_: Exception) {}
            muxer?.release()
        }
    }

    private fun findEncoder(): Pair<String, Int>? {
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        for (info in list.codecInfos) {
            if (!info.isEncoder || !info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) }) continue
            val caps = info.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)
            val color = caps.colorFormats.firstOrNull {
                it == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar ||
                    it == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
            } ?: continue
            return info.name to color
        }
        return null
    }

    private fun drawFrame(bitmap: Bitmap, prompt: String, style: String, frame: Int, total: Int) {
        val canvas = Canvas(bitmap)
        val progress = frame.toFloat() / max(1, total - 1)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.rgb(13, 20, 36))
        paint.shader = android.graphics.LinearGradient(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(),
            Color.rgb(18, 55, 75), Color.rgb(57, 31, 91), android.graphics.Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(), paint)
        paint.shader = null

        paint.color = Color.argb(45, 130, 240, 210)
        val shift = (progress * 90f) % 90f
        for (i in -1..6) {
            val x = i * 95f + shift
            canvas.drawCircle(x, 180f + (i % 2) * 55f, 38f, paint)
        }

        paint.color = Color.WHITE
        paint.textSize = 17f
        paint.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
        canvas.drawText("LIZH4CK VIDEOS  /  LOCAL STUDIO", 28f, 58f, paint)
        paint.color = Color.rgb(131, 240, 189)
        paint.textSize = 13f
        canvas.drawText(style.uppercase().take(42), 28f, 91f, paint)

        val centerX = bitmap.width / 2f
        val centerY = 355f + kotlin.math.sin(progress * Math.PI * 2).toFloat() * 20f
        paint.color = Color.argb(225, 131, 240, 189)
        canvas.drawCircle(centerX, centerY, 74f + 7f * kotlin.math.sin(progress * Math.PI * 4).toFloat(), paint)
        paint.color = Color.rgb(16, 28, 42)
        canvas.drawCircle(centerX, centerY, 56f, paint)
        paint.color = Color.WHITE
        paint.textSize = 38f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("✦", centerX, centerY + 13f, paint)
        paint.textAlign = Paint.Align.LEFT

        paint.color = Color.WHITE
        paint.textSize = 22f
        paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        drawWrapped(canvas, prompt.trim(), 28f, 500f, bitmap.width - 56f, paint, 3)
        paint.color = Color.rgb(194, 207, 223)
        paint.textSize = 14f
        canvas.drawText("Animación creada directamente en este teléfono", 28f, 760f, paint)
        paint.color = Color.argb(90, 255, 255, 255)
        canvas.drawRoundRect(28f, 790f, bitmap.width - 28f, 800f, 5f, 5f, paint)
        paint.color = Color.rgb(131, 240, 189)
        canvas.drawRoundRect(28f, 790f, 28f + (bitmap.width - 56f) * progress, 800f, 5f, 5f, paint)
        paint.color = Color.WHITE
        paint.textSize = 12f
        canvas.drawText("PREVIEW  ·  ${(progress * 100).toInt()}%", 28f, 827f, paint)
    }

    private fun drawWrapped(canvas: Canvas, text: String, x: Float, startY: Float, maxWidth: Float, paint: Paint, maxLines: Int) {
        val words = text.split(Regex("\\s+"))
        var line = ""
        var y = startY
        var lines = 0
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                canvas.drawText(line, x, y, paint)
                y += paint.textSize * 1.35f
                lines++
                line = word
                if (lines >= maxLines - 1) break
            } else line = candidate
        }
        if (line.isNotEmpty() && lines < maxLines) canvas.drawText(line.take(54), x, y, paint)
    }

    private fun toYuv420(bitmap: Bitmap, colorFormat: Int): ByteArray {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val frameSize = width * height
        val output = ByteArray(frameSize * 3 / 2)
        var yIndex = 0
        var uIndex = frameSize
        var vIndex = frameSize + frameSize / 4
        val semiPlanar = colorFormat == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
        for (row in 0 until height) {
            for (col in 0 until width) {
                val c = pixels[row * width + col]
                val r = Color.red(c)
                val g = Color.green(c)
                val b = Color.blue(c)
                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                output[yIndex++] = y.coerceIn(0, 255).toByte()
                if (row % 2 == 0 && col % 2 == 0) {
                    val u = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255).toByte()
                    val v = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255).toByte()
                    if (semiPlanar) {
                        output[uIndex++] = u
                        output[uIndex++] = v
                    } else {
                        output[uIndex++] = u
                        output[vIndex++] = v
                    }
                }
            }
        }
        return output
    }
}
