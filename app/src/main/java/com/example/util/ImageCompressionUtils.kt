package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

object ImageCompressionUtils {
    private const val MAX_BYTES = 100 * 1024 // 100 KB max limit
    private const val MAX_DIMENSION = 900

    suspend fun compressUriToBase64(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("Gagal membaca gambar terpilih."))
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: return@withContext Result.failure(IllegalStateException("Format gambar tidak didukung."))

            var scaled = scaleDown(decoded, MAX_DIMENSION)
            if (scaled !== decoded) decoded.recycle()

            var quality = 85
            val out = ByteArrayOutputStream()
            while (true) {
                out.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                if (out.size() <= MAX_BYTES || quality <= 25) {
                    break
                }
                quality -= 10
            }

            // If still > 100KB at quality 25, scale down further
            if (out.size() > MAX_BYTES) {
                val smaller = scaleDown(scaled, 520)
                if (smaller !== scaled) scaled.recycle()
                scaled = smaller
                out.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, 55, out)
            }
            scaled.recycle()

            val finalBytes = out.toByteArray()
            if (finalBytes.size > MAX_BYTES) {
                return@withContext Result.failure(IllegalStateException("Ukuran foto masih melebihi 100 KB."))
            }
            Result.success(Base64.encodeToString(finalBytes, Base64.NO_WRAP))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun decodeBase64ToBitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = w.toFloat() / h.toFloat()
        val newW = if (w >= h) maxDim else (maxDim * ratio).toInt().coerceAtLeast(1)
        val newH = if (h > w) maxDim else (maxDim / ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
