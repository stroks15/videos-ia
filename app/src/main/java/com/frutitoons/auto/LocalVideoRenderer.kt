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
    data class SceneSpec(val visual: String, val caption: String, val seconds: Int, val imagen: Bitmap? = null)

    fun render(
        output: File,
        prompt: String,
        styleName: String,
        durationSeconds: Int,
        onProgress: (Int) -> Unit = {}
    ): Result {
        require(prompt.isNotBlank()) { "Escribe una idea para el video." }
        require(durationSeconds in listOf(8, 12, 16)) { "Duración no permitida." }
        val fps = 15
        return encode(output, durationSeconds * fps, fps, onProgress) { bitmap, frame ->
            drawFrame(bitmap, prompt, styleName, frame, durationSeconds * fps)
        }
    }

    /** Render por escenas del Estudio Viral: gancho, subtítulo con palabra activa y cierre. */
    fun renderScenes(
        output: File,
        title: String,
        scenes: List<SceneSpec>,
        captionStyle: String,
        onProgress: (Int) -> Unit = {}
    ): Result {
        require(scenes.isNotEmpty()) { "Añade al menos una escena." }
        val fps = 15
        val totalSeconds = scenes.sumOf { it.seconds.coerceIn(2, 20) }.coerceIn(8, 90)
        val totalFrames = totalSeconds * fps
        // Fotograma inicial de cada escena, escalado si el total se recortó a 90 s.
        val rawTotal = scenes.sumOf { it.seconds.coerceIn(2, 20) }.toFloat()
        val starts = mutableListOf<Int>()
        var acc = 0
        scenes.forEach { scene ->
            starts += (acc / rawTotal * totalFrames).toInt()
            acc += scene.seconds.coerceIn(2, 20)
        }
        return encode(output, totalFrames, fps, onProgress) { bitmap, frame ->
            var index = starts.indexOfLast { frame >= it }
            if (index < 0) index = 0
            val sceneStart = starts[index]
            val sceneEnd = if (index < starts.lastIndex) starts[index + 1] else totalFrames
            val sceneProgress = (frame - sceneStart).toFloat() / max(1, sceneEnd - sceneStart)
            drawSceneFrame(bitmap, title, scenes[index], index, scenes.size, sceneProgress, captionStyle, frame.toFloat() / max(1, totalFrames - 1))
        }
    }

    private fun encode(
        output: File,
        totalFrames: Int,
        fps: Int,
        onProgress: (Int) -> Unit,
        draw: (Bitmap, Int) -> Unit
    ): Result {
        output.parentFile?.mkdirs()
        val width = 480
        val height = 854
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
                        draw(bitmap, frameIndex)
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

    private fun drawSceneFrame(
        bitmap: Bitmap, title: String, scene: SceneSpec, index: Int, totalScenes: Int,
        sceneProgress: Float, captionStyle: String, progress: Float
    ) {
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val hues = listOf(
            intArrayOf(18, 55, 75) to intArrayOf(57, 31, 91),
            intArrayOf(83, 20, 52) to intArrayOf(109, 40, 217),
            intArrayOf(22, 78, 99) to intArrayOf(15, 118, 110),
            intArrayOf(124, 45, 18) to intArrayOf(190, 24, 93),
            intArrayOf(30, 58, 138) to intArrayOf(14, 116, 144),
            intArrayOf(20, 83, 45) to intArrayOf(21, 128, 61)
        )
        val (a, b) = hues[index % hues.size]
        paint.shader = android.graphics.LinearGradient(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(),
            Color.rgb(a[0], a[1], a[2]), Color.rgb(b[0], b[1], b[2]), android.graphics.Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(), paint)
        paint.shader = null
        // Imagen real del elenco con paneo y zoom (Ken Burns) sobre el fondo.
        scene.imagen?.let { foto ->
            val escala = max(bitmap.width.toFloat() / foto.width, bitmap.height.toFloat() / foto.height) * (1.05f + 0.10f * sceneProgress)
            val ancho = foto.width * escala
            val alto = foto.height * escala
            val izquierda = (bitmap.width - ancho) / 2f + (sceneProgress - 0.5f) * 24f
            val arriba = (bitmap.height - alto) / 2f
            canvas.drawBitmap(foto, null, android.graphics.RectF(izquierda, arriba, izquierda + ancho, arriba + alto), paint)
            paint.color = Color.argb(105, 0, 0, 0)
            canvas.drawRect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(), paint)
        }
        // Zoom suave de entrada por escena (patrón de retención de CapCut/Captions).
        val zoom = 1f + 0.06f * sceneProgress
        canvas.save()
        canvas.scale(zoom, zoom, bitmap.width / 2f, bitmap.height / 2f)
        paint.color = Color.argb(38, 255, 255, 255)
        for (i in 0..5) {
            val x = (i * 97f + sceneProgress * 60f) % (bitmap.width + 80f) - 40f
            canvas.drawCircle(x, 150f + (i % 3) * 90f, 34f, paint)
        }
        canvas.restore()

        paint.color = Color.WHITE
        paint.textSize = 15f
        paint.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
        canvas.drawText("LIZH4CK  /  ESTUDIO VIRAL", 28f, 54f, paint)
        paint.color = Color.rgb(131, 240, 189)
        paint.textSize = 13f
        canvas.drawText("ESCENA ${index + 1}/$totalScenes · ${captionStyle.uppercase().take(28)}", 28f, 80f, paint)

        paint.color = Color.WHITE
        paint.textSize = if (index == 0) 30f else 24f
        paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        drawWrapped(canvas, scene.visual, 28f, 210f, bitmap.width - 90f, paint, 4)

        paint.color = Color.argb(210, 255, 255, 255)
        paint.textSize = 15f
        paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
        drawWrapped(canvas, title.take(90), 28f, 420f, bitmap.width - 90f, paint, 3)

        // Subtítulo con palabra activa, dentro de la zona segura (sobre la descripción).
        val words = scene.caption.split(Regex("\\s+")).filter { it.isNotBlank() }
        val chunkSize = 5
        val chunkIndex = min(words.size / chunkSize, (sceneProgress * max(1, (words.size + chunkSize - 1) / chunkSize)).toInt())
        val chunk = words.drop(chunkIndex * chunkSize).take(chunkSize)
        val activeInChunk = if (chunk.isEmpty()) -1 else
            min(chunk.lastIndex, ((sceneProgress * words.size).toInt() - chunkIndex * chunkSize).coerceAtLeast(0))
        paint.color = Color.argb(205, 0, 0, 0)
        canvas.drawRoundRect(22f, 610f, bitmap.width - 78f, 724f, 18f, 18f, paint)
        paint.textSize = 24f
        paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        var x = 38f
        var y = 652f
        chunk.forEachIndexed { i, word ->
            val label = if (i == activeInChunk) word.uppercase() else word
            val w = paint.measureText(label + " ")
            if (x + w > bitmap.width - 92f && x > 38f) { x = 38f; y += 34f }
            paint.color = if (i == activeInChunk) Color.rgb(255, 213, 79) else Color.WHITE
            canvas.drawText(label, x, y, paint)
            x += w
        }

        paint.color = Color.argb(90, 255, 255, 255)
        canvas.drawRoundRect(28f, 792f, bitmap.width - 28f, 802f, 5f, 5f, paint)
        paint.color = Color.rgb(131, 240, 189)
        canvas.drawRoundRect(28f, 792f, 28f + (bitmap.width - 56f) * progress, 802f, 5f, 5f, paint)
        paint.color = Color.WHITE
        paint.textSize = 12f
        canvas.drawText(if (index == totalScenes - 1) "GUARDA Y COMENTA" else "MIRA HASTA EL FINAL", 28f, 828f, paint)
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
