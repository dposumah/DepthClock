package com.depthclock.wallpaper.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.nio.FloatBuffer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min

/**
 * Handles loading user gallery photos at Galaxy S23-optimal dimensions and extracting
 * foreground subject masks using on-device Google Play Services ML Kit Subject Segmentation.
 */
object SubjectSegmenterHelper {

    data class SegmentationOutput(
        val background: Bitmap,
        val foregroundCutout: Bitmap,
        val rawConfidenceMask: Bitmap,
        val usedMlKit: Boolean,
        val message: String
    )

    private const val MAX_WIDTH = 1200
    private const val MAX_HEIGHT = 2600

    suspend fun loadScaledBitmapFromUri(context: Context, uri: Uri): Bitmap =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver

            // 1. Read bounds only
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            require(bounds.outWidth > 0 && bounds.outHeight > 0) {
                "Gagal membaca gambar dari galeri."
            }

            // 2. Compute power-of-two sample size to keep RAM low
            var sampleSize = 1
            while (
                (bounds.outWidth / sampleSize) > MAX_WIDTH * 2 ||
                (bounds.outHeight / sampleSize) > MAX_HEIGHT * 2
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: throw IllegalStateException("Gagal membuka file gambar.")

            // 3. Apply EXIF orientation if present
            val rotationDegrees = readExifRotation(context, uri)
            val oriented = if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                    .also { if (it !== decoded) decoded.recycle() }
            } else {
                decoded
            }

            // 4. Cap exact resolution to Galaxy S23 FHD+ sweet spot
            val scale = min(
                1f,
                min(
                    MAX_WIDTH.toFloat() / oriented.width.toFloat(),
                    MAX_HEIGHT.toFloat() / oriented.height.toFloat()
                )
            )
            if (scale < 0.99f) {
                val targetW = max(1, (oriented.width * scale).toInt())
                val targetH = max(1, (oriented.height * scale).toInt())
                Bitmap.createScaledBitmap(oriented, targetW, targetH, true)
                    .also { if (it !== oriented) oriented.recycle() }
            } else {
                oriented
            }
        }

    private fun readExifRotation(context: Context, uri: Uri): Float {
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val exif = ExifInterface(input)
                when (exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }
    }

    suspend fun segmentSubject(
        context: Context,
        sourceBitmap: Bitmap,
        threshold: Float,
        feather: Float,
        onStatus: (String) -> Unit = {}
    ): SegmentationOutput = withContext(Dispatchers.Default) {
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundConfidenceMask()
            .build()
        val segmenter = SubjectSegmentation.getClient(options)

        try {
            // Ensure Play Services ML module is ready
            onStatus("Memeriksa modul AI on-device...")
            ensureModuleInstalled(context, segmenter)

            onStatus("Mendeteksi objek utama...")
            val inputImage = InputImage.fromBitmap(sourceBitmap, 0)
            val result = segmenter.process(inputImage).awaitResult()
            val confidenceBuffer: FloatBuffer? = result.foregroundConfidenceMask

            if (confidenceBuffer != null) {
                onStatus("Menyusun lapisan depth...")
                val rawMask = confidenceBufferToMaskBitmap(
                    confidenceBuffer,
                    sourceBitmap.width,
                    sourceBitmap.height
                )
                val foreground = applyConfidenceMask(
                    sourceBitmap,
                    rawMask,
                    threshold,
                    feather
                )
                return@withContext SegmentationOutput(
                    background = sourceBitmap,
                    foregroundCutout = foreground,
                    rawConfidenceMask = rawMask,
                    usedMlKit = true,
                    message = "Objek terdeteksi otomatis dengan AI!"
                )
            }
        } catch (e: Exception) {
            // Fallback cleanly if offline before first Play Services model download
            onStatus("Menggunakan deteksi kontras lokal...")
        } finally {
            try {
                segmenter.close()
            } catch (_: Exception) {
            }
        }

        // Fallback: fast center-salience edge mask so user still gets a working preview
        val fallbackMask = buildCenterContrastFallbackMask(sourceBitmap)
        val fallbackFg = applyConfidenceMask(sourceBitmap, fallbackMask, threshold, feather)
        SegmentationOutput(
            background = sourceBitmap,
            foregroundCutout = fallbackFg,
            rawConfidenceMask = fallbackMask,
            usedMlKit = false,
            message = "Modul AI belum terunduh (butuh internet pertama kali). Mode lokal aktif — Anda juga bisa impor cutout PNG manual."
        )
    }

    private suspend fun ensureModuleInstalled(
        context: Context,
        segmenter: com.google.mlkit.vision.segmentation.subject.SubjectSegmenter
    ) {
        try {
            val client = ModuleInstall.getClient(context)
            val availability = client.areModulesAvailable(segmenter).awaitResult()
            if (!availability.areModulesAvailable()) {
                val request = ModuleInstallRequest.newBuilder()
                    .addApi(segmenter)
                    .build()
                client.installModules(request).awaitResult()
            }
        } catch (_: Exception) {
            // Proceed to segmenter.process(), which handles fallback if unavailable
        }
    }

    private fun confidenceBufferToMaskBitmap(
        buffer: FloatBuffer,
        width: Int,
        height: Int
    ): Bitmap {
        buffer.rewind()
        val size = width * height
        val pixels = IntArray(size)
        val limit = min(size, buffer.remaining())
        for (i in 0 until limit) {
            val v = (buffer.get() * 255f).toInt().coerceIn(0, 255)
            pixels[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        val mask = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        mask.setPixels(pixels, 0, width, 0, 0, width, height)
        return mask
    }

    fun applyConfidenceMask(
        source: Bitmap,
        rawMask: Bitmap,
        threshold: Float,
        feather: Float
    ): Bitmap {
        val w = source.width
        val h = source.height
        val srcPixels = IntArray(w * h)
        val maskPixels = IntArray(w * h)
        source.getPixels(srcPixels, 0, w, 0, 0, w, h)
        rawMask.getPixels(maskPixels, 0, w, 0, 0, w, h)

        val halfFeather = (feather * 0.25f).coerceAtLeast(0.01f)
        val low = (threshold - halfFeather).coerceIn(0f, 0.99f)
        val high = (threshold + halfFeather).coerceIn(low + 0.01f, 1f)
        val range = high - low

        val outPixels = IntArray(w * h)
        for (i in srcPixels.indices) {
            val conf = ((maskPixels[i] ushr 16) and 0xFF) / 255f
            val alpha = when {
                conf <= low -> 0
                conf >= high -> 255
                else -> {
                    val t = (conf - low) / range
                    val smooth = t * t * (3f - 2f * t)
                    (smooth * 255f).toInt().coerceIn(0, 255)
                }
            }
            outPixels[i] = (alpha shl 24) or (srcPixels[i] and 0x00FFFFFF)
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(outPixels, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * Lightweight fallback mask based on contrast difference against top-edge sky color
     * (useful when completely offline on first launch).
     */
    private fun buildCenterContrastFallbackMask(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        // Average top border color as background estimate
        var bgR = 0L
        var bgG = 0L
        var bgB = 0L
        var samples = 0L
        val topRows = max(1, h / 12)
        for (y in 0 until topRows step 2) {
            for (x in 0 until w step 4) {
                val p = pixels[y * w + x]
                bgR += (p ushr 16) and 0xFF
                bgG += (p ushr 8) and 0xFF
                bgB += p and 0xFF
                samples++
            }
        }
        val refR = (bgR / max(1L, samples)).toInt()
        val refG = (bgG / max(1L, samples)).toInt()
        val refB = (bgB / max(1L, samples)).toInt()

        val maskPixels = IntArray(w * h)
        for (y in 0 until h) {
            // Gently bias toward lower 75% where subjects stand
            val verticalPrior = ((y.toFloat() / h - 0.16f) / 0.25f).coerceIn(0f, 1f)
            for (x in 0 until w) {
                val idx = y * w + x
                val p = pixels[idx]
                val dr = ((p ushr 16) and 0xFF) - refR
                val dg = ((p ushr 8) and 0xFF) - refG
                val db = (p and 0xFF) - refB
                val dist = kotlin.math.sqrt((dr * dr + dg * dg + db * db).toFloat()) / 441.67f
                val score = (dist * 1.85f * verticalPrior).coerceIn(0f, 1f)
                val v = (score * 255f).toInt()
                maskPixels[idx] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
            }
        }
        val mask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        mask.setPixels(maskPixels, 0, w, 0, 0, w, h)
        return mask
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { e ->
            if (cont.isActive) cont.resumeWithException(e)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }
}
