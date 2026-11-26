package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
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
        if (path.isBlank() || path.startsWith("http")) return
        runCatching {
            val f = File(path)
            if (f.exists()) f.delete()
        }
    }

    fun encodeFileToBase64DataUri(path: String, maxDimension: Int = 1080): String? {
        if (path.isBlank() || path.startsWith("http")) return null
        return runCatching {
            val file = File(path)
            if (!file.exists()) return null
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDimension)
            val decoded = BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sampleSize }
            ) ?: return null
            val scaled = scaleDownIfNeeded(decoded, maxDimension)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, baos)
            if (scaled !== decoded) decoded.recycle()
            scaled.recycle()
            val encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            "data:image/jpeg;base64,$encoded"
        }.getOrNull()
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
