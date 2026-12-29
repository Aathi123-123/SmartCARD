package com.smartcard.ai.ocr

import android.content.Context
import android.graphics.*
import androidx.exifinterface.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

data class ImageAnalysisResult(
    val bitmap: Bitmap,
    val isBlurry: Boolean,
    val blurScore: Float,
    val message: String? = null
)

class ImageProcessor(private val context: Context) {

    suspend fun load(uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        val original = requireNotNull(uriToBitmap(uri))
        rotateBitmapIfRequired(original, uri)
    }

    fun analyze(bitmap: Bitmap): ImageAnalysisResult {
        val score = calculateBlurScore(bitmap)
        return ImageAnalysisResult(bitmap, score < 20f, score)
    }

    // Boost contrast for faint lettering without changing the saved card photo.
    fun enhanceForOcr(source: Bitmap): Bitmap {
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val matrix = ColorMatrix().apply {
            setSaturation(0f)
            postConcat(ColorMatrix(floatArrayOf(
                1.5f, 0f, 0f, 0f, -64f,
                0f, 1.5f, 0f, 0f, -64f,
                0f, 0f, 1.5f, 0f, -64f,
                0f, 0f, 0f, 1f, 0f
            )))
        }
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
        Canvas(output).drawBitmap(source, 0f, 0f, paint)
        return output
    }

    private fun uriToBitmap(uri: Uri): Bitmap? {
        return try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,options) }
            val longest = max(options.outWidth, options.outHeight)
            if (longest !in 1..32768 || minOf(options.outWidth,options.outHeight) < 32) return null
            var sample = 1
            while (longest / sample > 2560) sample *= 2
            val decode = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,decode) }
        } catch (_: Exception) {
            null
        }
    }

    private fun rotateBitmapIfRequired(bitmap: Bitmap, uri: Uri): Bitmap {
        return try {
            val ei = context.contentResolver.openInputStream(uri)?.use { ExifInterface(it) } ?: return bitmap
            val orientation = ei.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                else -> return bitmap
            }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (e: Exception) {
            bitmap
        }
    }

    private fun calculateBlurScore(bitmap: Bitmap): Float {
        val scaledWidth = 100
        val scaledHeight = max(1, (bitmap.height * (100.0 / bitmap.width)).toInt())

        val scaled = Bitmap.createScaledBitmap(bitmap, scaledWidth, scaledHeight, false)
        val pixels = IntArray(scaledWidth * scaledHeight)
        scaled.getPixels(pixels, 0, scaledWidth, 0, 0, scaledWidth, scaledHeight)

        var totalVariance = 0.0
        var count = 0

        for (y in 1 until scaledHeight - 1) {
            for (x in 1 until scaledWidth - 1) {
                val current = (pixels[y * scaledWidth + x] and 0xFF)
                val left = (pixels[y * scaledWidth + (x - 1)] and 0xFF)
                val right = (pixels[y * scaledWidth + (x + 1)] and 0xFF)
                val top = (pixels[(y - 1) * scaledWidth + x] and 0xFF)
                val bottom = (pixels[(y + 1) * scaledWidth + x] and 0xFF)

                val laplacian = current * 4 - left - right - top - bottom
                totalVariance += laplacian * laplacian
                count++
            }
        }

        return if (count > 0) (totalVariance / count).toFloat() else 200f
    }

    // Only commit images after the user has confirmed the contact.
    fun save(bitmap: Bitmap): File {
        val directory = File(context.filesDir, "card_images").apply { mkdirs() }
        val file = File.createTempFile("card_", ".jpg", directory)
        try {
            FileOutputStream(file).use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 94, it)) }
            return file
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }
}
