package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.domain.ExaminerAssignment
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream

sealed class QrResolveResult {
    data class Matched(val assignment: ExaminerAssignment) : QrResolveResult()
    data class MultipleMatches(
        val officerName: String,
        val candidates: List<ExaminerAssignment>
    ) : QrResolveResult()

    data class NotFound(val rawText: String, val reason: String) : QrResolveResult()
}

object QrAttendanceManager {

    private fun sanitizeField(value: String): String =
        value.trim().replace("|", "/").replace("\n", " ")

    fun encodeAssignmentQr(assignment: ExaminerAssignment): String {
        return listOf(
            "PUMPAKTAB",
            "ABSENSI",
            sanitizeField(assignment.id),
            sanitizeField(assignment.officerName),
            sanitizeField(assignment.dutyRole),
            sanitizeField(assignment.phase),
            sanitizeField(assignment.classOrRegu)
        ).joinToString("|")
    }

    fun resolveScannedQr(
        rawText: String,
        assignments: List<ExaminerAssignment>,
        activePhaseFilter: String = "Semua",
        activeRoleFilter: String = "Semua"
    ): QrResolveResult {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) {
            return QrResolveResult.NotFound(rawText, "Kode QR kosong.")
        }

        // 1. Format resmi PUMPAKTAB|ABSENSI|<id>|<name>|<role>|<phase>|<class>
        if (trimmed.startsWith("PUMPAKTAB|ABSENSI|", ignoreCase = true)) {
            val parts = trimmed.split("|")
            val id = parts.getOrNull(2)?.trim().orEmpty()
            val name = parts.getOrNull(3)?.trim().orEmpty()
            val role = parts.getOrNull(4)?.trim().orEmpty()
            val phase = parts.getOrNull(5)?.trim().orEmpty()

            if (id.isNotBlank()) {
                assignments.firstOrNull { it.id == id }?.let {
                    return QrResolveResult.Matched(it)
                }
            }
            if (name.isNotBlank()) {
                val fallback = assignments.filter { a ->
                    a.officerName.trim().equals(name, ignoreCase = true) &&
                        (role.isBlank() || a.dutyRole.equals(role, ignoreCase = true)) &&
                        (phase.isBlank() || a.phase.equals(phase, ignoreCase = true))
                }
                if (fallback.size == 1) return QrResolveResult.Matched(fallback.first())
                if (fallback.size > 1) return QrResolveResult.MultipleMatches(name, fallback)
            }
            val label = name.ifBlank { id }
            return QrResolveResult.NotFound(
                trimmed,
                "Petugas '$label' tidak ditemukan di daftar Petugas aktif."
            )
        }

        // 2. Format alternatif PUMPAKTAB:ABSENSI:<id> atau JSON id/assignmentId
        if (trimmed.startsWith("PUMPAKTAB:ABSENSI:", ignoreCase = true)) {
            val id = trimmed.substringAfter("PUMPAKTAB:ABSENSI:", "").trim()
            assignments.firstOrNull { it.id == id }?.let {
                return QrResolveResult.Matched(it)
            }
        }
        if (trimmed.startsWith("{") && trimmed.contains("PUMPAKTAB", ignoreCase = true)) {
            val idMatch = Regex("\"(?:assignmentId|id)\"\\s*:\\s*\"([^\"]+)\"").find(trimmed)
            val id = idMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
            if (id.isNotBlank()) {
                assignments.firstOrNull { it.id == id }?.let {
                    return QrResolveResult.Matched(it)
                }
            }
        }

        // 3. Kecocokan langsung ID penugasan
        assignments.firstOrNull { it.id.equals(trimmed, ignoreCase = true) }?.let {
            return QrResolveResult.Matched(it)
        }

        // 4. Kecocokan nama petugas (misal QR eksternal berisi nama ustadz)
        val byName = assignments.filter { it.officerName.trim().equals(trimmed, ignoreCase = true) }
        if (byName.isNotEmpty()) {
            val scoped = byName.filter { a ->
                val pOk = activePhaseFilter == "Semua" || a.phase.equals(activePhaseFilter, ignoreCase = true)
                val rOk = activeRoleFilter == "Semua" || a.dutyRole.equals(activeRoleFilter, ignoreCase = true)
                pOk && rOk
            }.ifEmpty { byName }

            return if (scoped.size == 1) {
                QrResolveResult.Matched(scoped.first())
            } else {
                QrResolveResult.MultipleMatches(trimmed, scoped)
            }
        }

        return QrResolveResult.NotFound(
            trimmed,
            "QR tidak cocok dengan data Penyimak, Korektor, atau Badal."
        )
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap {
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 1,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val w = matrix.width
        val h = matrix.height
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            val offset = y * w
            for (x in 0 until w) {
                pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    fun createShareableQrCardPng(context: Context, assignment: ExaminerAssignment): File {
        val width = 760
        val height = 960
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#F8FAFC"))

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(28f, 28f, width - 28f, height - 28f), 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        })
        canvas.drawRoundRect(RectF(28f, 28f, width - 28f, height - 28f), 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        })
        canvas.drawRoundRect(RectF(28f, 28f, width - 28f, 168f), 36f, 36f, headerPaint)
        canvas.drawRect(28f, 128f, width - 28f, 168f, headerPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#93C5FD")
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("KARTU QR ABSENSI PETUGAS", width / 2f, 88f, titlePaint)
        canvas.drawText("PUMPAKTAB • ${assignment.dutyRole.uppercase()} (${assignment.phase.uppercase()})", width / 2f, 130f, subTitlePaint)

        val qrBmp = generateQrBitmap(encodeAssignmentQr(assignment), 470)
        val qrLeft = (width - qrBmp.width) / 2f
        canvas.drawBitmap(qrBmp, qrLeft, 210f, null)
        qrBmp.recycle()

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val infoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 20f
            textAlign = Paint.Align.CENTER
        }

        canvas.drawText(assignment.officerName.take(30), width / 2f, 740f, namePaint)
        canvas.drawText(
            "${assignment.classOrRegu} (${assignment.gender}) • ${assignment.examType}",
            width / 2f,
            785f,
            infoPaint
        )
        canvas.drawText(
            "${assignment.dayName}${if (assignment.dateText.isNotBlank()) " (${assignment.dateText})" else ""} • ${assignment.timeRange}",
            width / 2f,
            825f,
            infoPaint
        )
        if (assignment.location.isNotBlank()) {
            canvas.drawText("Tempat: ${assignment.location}", width / 2f, 862f, mutedPaint)
        }
        canvas.drawText("Scan QR ini di menu Absensi untuk otomatis tercatat HADIR", width / 2f, 908f, mutedPaint)

        val dir = File(context.cacheDir, "qr_cards").apply { mkdirs() }
        val safeName = assignment.officerName.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24)
        val outFile = File(dir, "QR_${safeName}_${assignment.id}.png")
        FileOutputStream(outFile).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bmp.recycle()
        return outFile
    }

    fun shareQrCardPng(context: Context, file: File, officerName: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Kartu QR Absensi Petugas PUMPAKTAB: $officerName")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan Kartu QR $officerName"))
    }
}
