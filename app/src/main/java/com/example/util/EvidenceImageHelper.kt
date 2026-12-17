package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Compresses receipt photos and screenshots to <= 1080px and JPEG quality 0.72,
 * ensuring bank/Binance reference numbers stay crisp while staying under 120 KB.
 */
object EvidenceImageHelper {

    const val MAX_DIMENSION_PX = 1080
    const val DEFAULT_JPEG_QUALITY = 72
    const val MAX_EVIDENCE_BYTES = 120 * 1024

    data class CompressedEvidence(
        val bytes: ByteArray,
        val width: Int,
        val height: Int,
        val qualityUsed: Int
    ) {
        val sizeKb: Int
            get() = ((bytes.size + 1023) / 1024).coerceAtLeast(1)
    }

    fun compressEvidenceImage(
        bitmap: Bitmap,
        maxDimensionPx: Int = MAX_DIMENSION_PX,
        initialQuality: Int = DEFAULT_JPEG_QUALITY,
        maxBytes: Int = MAX_EVIDENCE_BYTES
    ): CompressedEvidence {
        var working = resizeToMaxDimension(bitmap, maxDimensionPx)
        var ownsWorking = working !== bitmap

        var quality = initialQuality.coerceIn(30, 95)
        var encoded = encodeJpeg(working, quality)

        // Step down JPEG quality slightly first if a dense high-detail image exceeds 120 KB
        val fallbackQualities = listOf(64, 56, 48)
        for (q in fallbackQualities) {
            if (encoded.size <= maxBytes) break
            if (q < quality) {
                quality = q
                encoded = encodeJpeg(working, quality)
            }
        }

        // If still over 120 KB, scale down moderately while keeping crispness
        var scaleAttempts = 0
        while (encoded.size > maxBytes && scaleAttempts < 3) {
            scaleAttempts++
            val nextMax = (max(working.width, working.height) * 0.82f).roundToInt().coerceAtLeast(480)
            val resized = resizeToMaxDimension(working, nextMax)
            if (ownsWorking && resized !== working) {
                working.recycle()
            }
            working = resized
            ownsWorking = working !== bitmap
            encoded = encodeJpeg(working, quality.coerceAtLeast(52))
        }

        val finalW = working.width
        val finalH = working.height
        if (ownsWorking) {
            working.recycle()
        }
        return CompressedEvidence(
            bytes = encoded,
            width = finalW,
            height = finalH,
            qualityUsed = quality
        )
    }

    fun compressEvidenceImage(context: Context, uri: Uri): Result<CompressedEvidence> = runCatching {
        val decoded = decodeScaledFromUri(context, uri, MAX_DIMENSION_PX)
            ?: throw IOException("No se pudo decodificar la imagen seleccionada.")
        try {
            compressEvidenceImage(decoded)
        } finally {
            decoded.recycle()
        }
    }

    fun persistEvidenceBytes(
        context: Context,
        bytes: ByteArray,
        txIdHint: String = UUID.randomUUID().toString().take(8)
    ): Result<String> = runCatching {
        val dir = File(context.filesDir, "evidence")
        if (!dir.exists() && !dir.mkdirs()) {
            throw IOException("No se pudo crear la carpeta de evidencias.")
        }
        if (dir.usableSpace < bytes.size.toLong() + 64L * 1024L) {
            throw IOException("Espacio de almacenamiento insuficiente.")
        }
        val cleanHint = txIdHint.replace(Regex("[^a-zA-Z0-9_-]"), "").take(16).ifBlank { "ev" }
        val file = File(dir, "ev_${cleanHint}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}.jpg")
        FileOutputStream(file).use { out ->
            out.write(bytes)
            out.flush()
        }
        file.absolutePath
    }

    fun decodeEvidenceBitmap(evidencePathOrData: String?): Bitmap? {
        if (evidencePathOrData.isNullOrBlank()) return null
        return try {
            if (evidencePathOrData.startsWith("data:image", ignoreCase = true)) {
                val base64Part = evidencePathOrData.substringAfter("base64,", "")
                if (base64Part.isBlank()) return null
                val raw = Base64.decode(base64Part, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(raw, 0, raw.size)
            } else {
                val file = File(evidencePathOrData)
                if (!file.exists()) return null
                BitmapFactory.decodeFile(file.absolutePath)
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun deleteEvidenceFileIfOwned(context: Context, evidencePath: String?) {
        if (evidencePath.isNullOrBlank() || evidencePath.startsWith("data:image", ignoreCase = true)) return
        runCatching {
            val evidenceDir = File(context.filesDir, "evidence").canonicalFile
            val target = File(evidencePath).canonicalFile
            if (target.path.startsWith(evidenceDir.path) && target.exists()) {
                target.delete()
            }
        }
    }

    internal fun computeScaledDimensions(width: Int, height: Int, maxDimensionPx: Int): Pair<Int, Int> {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        val currentMax = max(safeW, safeH)
        if (currentMax <= maxDimensionPx) return safeW to safeH
        val ratio = maxDimensionPx.toFloat() / currentMax.toFloat()
        val newW = (safeW * ratio).roundToInt().coerceAtLeast(1)
        val newH = (safeH * ratio).roundToInt().coerceAtLeast(1)
        return newW to newH
    }

    private fun resizeToMaxDimension(source: Bitmap, maxDimensionPx: Int): Bitmap {
        val (targetW, targetH) = computeScaledDimensions(source.width, source.height, maxDimensionPx)
        val prepared = if (source.config == Bitmap.Config.HARDWARE) {
            source.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            source
        }
        if (targetW == prepared.width && targetH == prepared.height) {
            return prepared
        }
        val scaled = Bitmap.createScaledBitmap(prepared, targetW, targetH, true)
        if (prepared !== source && scaled !== prepared) {
            prepared.recycle()
        }
        return scaled
    }

    private fun encodeJpeg(bitmap: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(1, 100), out)
        return out.toByteArray()
    }

    private fun decodeScaledFromUri(context: Context, uri: Uri, maxDimensionPx: Int): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val (w, h) = computeScaledDimensions(info.size.width, info.size.height, maxDimensionPx)
                    decoder.setTargetSize(w, h)
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                var inSample = 1
                while (
                    (bounds.outWidth / inSample) > maxDimensionPx * 2 ||
                    (bounds.outHeight / inSample) > maxDimensionPx * 2
                ) {
                    inSample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = inSample }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }
        } catch (_: Throwable) {
            null
        }
    }
}
