package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

object ImageCompressor {
    suspend fun compressUriToDataUrl(
        context: Context,
        uri: Uri,
        maxDimension: Int = 720,
        quality: Int = 72,
        maxBytes: Int = 300_000
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.applicationContext.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }

            val longest = max(boundsOpts.outWidth, boundsOpts.outHeight)
            var sampleSize = 1
            while (longest / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected image"))

            val scaled = if (max(decoded.width, decoded.height) > maxDimension) {
                val ratio = maxDimension.toFloat() / max(decoded.width, decoded.height).toFloat()
                val w = (decoded.width * ratio).toInt().coerceAtLeast(1)
                val h = (decoded.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, w, h, true).also {
                    if (it != decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            var currentQuality = quality
            var bytes: ByteArray
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, currentQuality, out)
                bytes = out.toByteArray()
                currentQuality -= 10
            } while (bytes.size > maxBytes && currentQuality >= 30)

            scaled.recycle()

            if (bytes.size > 440_000) {
                return@withContext Result.failure(IllegalArgumentException("Image exceeds maximum allowed size"))
            }

            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            Result.success("data:image/jpeg;base64,$encoded")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun decodeDataUrlToBitmap(dataUrl: String): Bitmap? {
        if (!dataUrl.startsWith("data:image")) return null
        val commaIndex = dataUrl.indexOf(',')
        if (commaIndex == -1) return null
        return try {
            val base64Part = dataUrl.substring(commaIndex + 1)
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
