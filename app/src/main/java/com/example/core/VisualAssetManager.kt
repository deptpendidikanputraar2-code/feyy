package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

object VisualAssetManager {

    private fun getVisualDir(context: Context): File {
        return File(context.filesDir, "custom_visuals").apply { if (!exists()) mkdirs() }
    }

    /**
     * Copies and safely scales an image selected via Android Photo Picker into app-private storage
     * so it persists across restarts without requiring broad storage permissions.
     */
    fun savePickedImage(
        context: Context,
        uri: Uri,
        baseName: String,
        maxDimension: Int = 1440
    ): String {
        val dir = getVisualDir(context)
        // Clean previous variants with the same prefix so disk stays tidy
        dir.listFiles()?.filter { it.name.startsWith("${baseName}_") }?.forEach { it.delete() }

        val targetFile = File(dir, "${baseName}_${System.currentTimeMillis()}.png")

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }

        val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDimension)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }

        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: error("Gagal membaca gambar yang dipilih.")

        val finalBitmap = scaleDownIfNeeded(decoded, maxDimension)
        FileOutputStream(targetFile).use { out ->
            finalBitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
        }
        if (finalBitmap !== decoded) {
            decoded.recycle()
        }
        finalBitmap.recycle()

        return targetFile.absolutePath
    }

    fun deleteAsset(path: String) {
        if (path.isBlank()) return
        runCatching {
            val f = File(path)
            if (f.exists()) f.delete()
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        if (width > maxDim || height > maxDim) {
            var halfW = width / 2
            var halfH = height / 2
            while ((halfW / inSampleSize) >= maxDim && (halfH / inSampleSize) >= maxDim) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun scaleDownIfNeeded(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, newW, newH, true)
    }
}
