package com.example.core

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.domain.CurriculumData
import com.example.domain.ExamScoreValue
import com.example.domain.ExaminerAssignment
import com.example.domain.OfficerAttendanceRecap
import com.example.domain.OfficerAttendanceRecord
import com.example.domain.StudentItem
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ImportedPdfTemplate(
    val localPdfPath: String,
    val thumbnailPath: String,
    val pageCount: Int,
    val displayName: String
)

object PdfService {

    private fun getTemplatesDir(context: Context): File {
        return File(context.filesDir, "letter_templates").apply { if (!exists()) mkdirs() }
    }

    private fun getExportsDir(context: Context): File {
        return File(context.filesDir, "exported_pdfs").apply { if (!exists()) mkdirs() }
    }

    fun getJuknisDir(context: Context): File {
        return File(context.filesDir, "juknis_pdfs").apply { if (!exists()) mkdirs() }
    }

    fun importJuknisPdf(context: Context, uri: Uri, fileName: String): Triple<String, Long, Int> {
        val dir = getJuknisDir(context)
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "juknis.pdf" }
        val dest = File(dir, "juknis_${System.currentTimeMillis()}_$safeName")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output)
            }
        } ?: error("Gagal membaca berkas PDF yang dipilih.")
        val sizeBytes = dest.length()
        val pageCount = countPdfPages(dest)
        return Triple(dest.absolutePath, sizeBytes, pageCount)
    }

    fun countPdfPages(file: File): Int {
        if (!file.exists()) return 1
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    renderer.pageCount.coerceAtLeast(1)
                }
            }
        }.getOrDefault(1)
    }

    fun encodePdfToBase64DataUri(path: String, maxBytes: Long = 10L * 1024L * 1024L): String? {
        val f = File(path)
        if (!f.exists() || f.length() > maxBytes) return null
        val bytes = runCatching { f.readBytes() }.getOrNull() ?: return null
        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return "data:application/pdf;base64,$b64"
    }

    fun savePdfToDownloads(context: Context, sourceFile: File, displayFileName: String): Result<String> {
        if (!sourceFile.exists()) return Result.failure(IllegalStateException("File PDF belum tersedia."))
        val safeTitle = if (displayFileName.endsWith(".pdf", ignoreCase = true)) displayFileName else "$displayFileName.pdf"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeTitle)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/PUMPAKTAB")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("Gagal membuat berkas di folder Downloads.")
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { inp -> inp.copyTo(out) }
                } ?: error("Gagal menulis berkas PDF.")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Tersimpan di Downloads/PUMPAKTAB/$safeTitle"
            }
        } else {
            Result.failure(UnsupportedOperationException("USE_SAF"))
        }
    }

    fun importPdfTemplate(context: Context, uri: Uri, customName: String): ImportedPdfTemplate {
        val dir = getTemplatesDir(context)
        val stamp = System.currentTimeMillis()
        val pdfFile = File(dir, "template_$stamp.pdf")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(pdfFile).use { output ->
                input.copyTo(output)
            }
        } ?: error("Gagal membaca berkas PDF yang dipilih.")

        var pageCount = 1
        val thumbFile = File(dir, "thumb_$stamp.png")
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                pageCount = renderer.pageCount.coerceAtLeast(1)
                renderer.openPage(0).use { page ->
                    val width = 600
                    val height = ((width.toFloat() / page.width.coerceAtLeast(1)) * page.height).toInt().coerceAtLeast(400)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bitmap)
                    canvas.drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    FileOutputStream(thumbFile).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
                    }
                    bitmap.recycle()
                }
            }
        }

        val resolvedName = customName.ifBlank { "Template Surat $stamp" }
        return ImportedPdfTemplate(
            localPdfPath = pdfFile.absolutePath,
            thumbnailPath = thumbFile.absolutePath,
            pageCount = pageCount,
            displayName = resolvedName
        )
    }

    private fun loadLogoBitmap(context: Context, customLogoPath: String?): Bitmap? {
        return runCatching {
            if (!customLogoPath.isNullOrBlank() && File(customLogoPath).exists()) {
                android.graphics.BitmapFactory.decodeFile(customLogoPath)
            } else {
                android.graphics.BitmapFactory.decodeResource(context.resources, com.example.R.drawable.pumpaktab_logo)
            }
        }.getOrNull()
    }

    fun generateOfficialLetterPdf(
        context: Context,
        letterNumber: String,
        title: String,
        category: String,
        sender: String,
        recipients: List<String>,
        bodyContent: String,
        dueDateMillis: Long?,
        templatePdfPath: String?,
        blangkoLogoPath: String? = null
    ): File {
        val doc = PdfDocument()
        // A4 in points (72 dpi): 595 x 842
        val pageWidth = 595
        val pageHeight = 842
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        canvas.drawColor(Color.WHITE)

        // Optional watermark / header strip from uploaded PDF template if available
        if (!templatePdfPath.isNullOrBlank() && File(templatePdfPath).exists()) {
            runCatching {
                ParcelFileDescriptor.open(File(templatePdfPath), ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (renderer.pageCount > 0) {
                            renderer.openPage(0).use { tplPage ->
                                val bmp = Bitmap.createBitmap(pageWidth, pageHeight, Bitmap.Config.ARGB_8888)
                                val bgCanvas = Canvas(bmp)
                                bgCanvas.drawColor(Color.WHITE)
                                tplPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                val alphaPaint = Paint().apply { alpha = 42 }
                                canvas.drawBitmap(bmp, 0f, 0f, alphaPaint)
                                bmp.recycle()
                            }
                        }
                    }
                }
            }
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B4F3A")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 10f
            textAlign = Paint.Align.CENTER
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#0B4F3A")
            strokeWidth = 2.2f
        }
        val thinLinePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 11f
        }

        val kopLogo = loadLogoBitmap(context, blangkoLogoPath)
        if (kopLogo != null) {
            val destRect = RectF(46f, 32f, 94f, 80f)
            canvas.drawBitmap(kopLogo, null, destRect, null)
            kopLogo.recycle()
        }

        var y = 52f
        canvas.drawText("MADRASAH DINIYYAH AL-RIFA'IE 2", pageWidth / 2f + 16f, y, titlePaint)
        y += 16f
        canvas.drawText("PANITIA UJIAN MUHAFADZOH & TAFTISY (PUMPAKTAB)", pageWidth / 2f + 16f, y, subtitlePaint)
        y += 14f
        canvas.drawText("Sekretariat: Kompleks Pondok Pesantren Al-Rifa'ie 2 Gondanglegi Malang", pageWidth / 2f + 16f, y, subtitlePaint)
        y += 14f
        canvas.drawLine(44f, y, pageWidth - 44f, y, linePaint)
        canvas.drawLine(44f, y + 3f, pageWidth - 44f, y + 3f, thinLinePaint)

        y += 26f
        val dateStr = SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID")).format(Date())
        canvas.drawText("Nomor      : $letterNumber", 48f, y, bodyPaint)
        canvas.drawText("Tanggal    : $dateStr", 355f, y, bodyPaint)
        y += 16f
        canvas.drawText("Kategori   : $category", 48f, y, bodyPaint)
        dueDateMillis?.let {
            val dueStr = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).format(Date(it))
            canvas.drawText("Batas Tindak Lanjut: $dueStr", 355f, y, bodyPaint)
        }
        y += 16f
        canvas.drawText("Perihal    : $title", 48f, y, labelPaint)
        y += 20f

        val recipientSummary = if (recipients.isEmpty()) "-" else recipients.joinToString(", ")
        canvas.drawText("Kepada Yth. $recipientSummary", 48f, y, labelPaint)
        y += 24f

        val resolvedBody = bodyContent
            .replace("{{nomor_surat}}", letterNumber)
            .replace("{{perihal}}", title)
            .replace("{{tanggal}}", dateStr)
            .replace("{{nama_penerima}}", recipientSummary)
            .replace("{{pengirim}}", sender)

        val textWidth = pageWidth - 96
        val staticLayout = StaticLayout.Builder
            .obtain(resolvedBody, 0, resolvedBody.length, bodyPaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.15f)
            .build()

        canvas.save()
        canvas.translate(48f, y)
        staticLayout.draw(canvas)
        canvas.restore()

        val sigY = (y + staticLayout.height + 54f).coerceAtMost(pageHeight - 130f)
        canvas.drawText("Hormat kami,", 390f, sigY, bodyPaint)
        canvas.drawText(sender.ifBlank { "Panitia PUMPAKTAB" }, 390f, sigY + 14f, labelPaint)
        canvas.drawLine(390f, sigY + 62f, 535f, sigY + 62f, thinLinePaint)
        canvas.drawText("Madrasah Diniyyah Al-Rifa'ie 2", 390f, sigY + 76f, subtitlePaint.apply { textAlign = Paint.Align.LEFT })

        doc.finishPage(page)

        val outFile = File(getExportsDir(context), "Surat_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateDataSantriPdf(
        context: Context,
        phaseLabel: String,
        gender: String,
        classFilter: String,
        rows: List<DataSantriPdfRow>,
        blangkoLogoPath: String? = null
    ): File {
        val doc = PdfDocument()
        val pageWidth = 612
        val pageHeight = 792
        val rowsPerPage = 24
        val chunks = rows.chunked(rowsPerPage).ifEmpty { listOf(emptyList()) }

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 9.5f
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9f
        }
        val boldCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val headerBg = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            style = Paint.Style.FILL
        }

        val kopLogo = loadLogoBitmap(context, blangkoLogoPath)

        chunks.forEachIndexed { pageIdx, pageRows ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            if (kopLogo != null) {
                canvas.drawBitmap(kopLogo, null, RectF(32f, 20f, 64f, 52f), null)
            }
            canvas.drawText("LAPORAN DATA PEROLEHAN UJIAN PUMPAKTAB", pageWidth / 2f + 12f, 38f, headerPaint)
            canvas.drawText("Fase: $phaseLabel  |  Gender: $gender  |  Kelas: $classFilter  |  Hal ${pageIdx + 1}/${chunks.size}", 32f, 60f, smallPaint)

            var y = 74f
            val colX = floatArrayOf(32f, 58f, 228f, 282f, 360f, 412f, 472f, 580f)
            val rowH = 24f

            canvas.drawRect(colX.first(), y, colX.last(), y + rowH, headerBg)
            canvas.drawRect(colX.first(), y, colX.last(), y + rowH, borderPaint)
            val titles = listOf("NO", "NAMA SANTRI", "KLS", "HAFALAN", "BAYAN", "TAFTISY", "KET. NAQISH")
            titles.forEachIndexed { idx, t ->
                canvas.drawText(t, colX[idx] + 4f, y + 16f, boldCellPaint)
                if (idx > 0) canvas.drawLine(colX[idx], y, colX[idx], y + rowH, borderPaint)
            }
            y += rowH

            pageRows.forEachIndexed { idx, r ->
                val globalNo = pageIdx * rowsPerPage + idx + 1
                canvas.drawRect(colX.first(), y, colX.last(), y + rowH, borderPaint)
                for (c in 1 until colX.size - 1) {
                    canvas.drawLine(colX[c], y, colX[c], y + rowH, borderPaint)
                }
                canvas.drawText(globalNo.toString(), colX[0] + 5f, y + 15f, cellPaint)
                canvas.drawText(r.name.take(26), colX[1] + 4f, y + 15f, boldCellPaint)
                canvas.drawText(r.classId, colX[2] + 5f, y + 15f, cellPaint)
                canvas.drawText(r.hafalan.take(12), colX[3] + 4f, y + 15f, cellPaint)
                canvas.drawText(r.bayan.take(8), colX[4] + 5f, y + 15f, boldCellPaint)
                canvas.drawText(r.predikat.take(9), colX[5] + 5f, y + 15f, boldCellPaint)
                canvas.drawText(r.missing.take(18), colX[6] + 4f, y + 15f, smallPaint)
                y += rowH
            }

            doc.finishPage(page)
        }
        kopLogo?.recycle()

        val outFile = File(getExportsDir(context), "Data_Santri_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateKartuPumpaktabPdf(
        context: Context,
        students: List<StudentItem>,
        scoresMap: Map<String, Map<String, ExamScoreValue>>,
        checksMap: Map<String, Map<String, Map<String, Boolean>>>,
        blangkoLogoPath: String? = null,
        taftisyCurriculum: Map<String, List<String>> = CurriculumData.CURRICULUM
    ): File {
        val doc = PdfDocument()
        // F4 Portrait in points (~215mm x 330mm -> 609 x 935 pt)
        val pageWidth = 609
        val pageHeight = 935
        val chunks = students.chunked(8).ifEmpty { listOf(emptyList()) }

        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.8f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val kopLogo = loadLogoBitmap(context, blangkoLogoPath)

        chunks.forEachIndexed { pageIdx, cardStudents ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val margin = 24f
            val gap = 14f
            val cardW = (pageWidth - margin * 2 - gap) / 2f
            val cardH = (pageHeight - margin * 2 - gap * 3) / 4f

            cardStudents.forEachIndexed { idx, student ->
                val col = idx % 2
                val row = idx / 2
                val left = margin + col * (cardW + gap)
                val top = margin + row * (cardH + gap)
                val rect = RectF(left, top, left + cardW, top + cardH)
                canvas.drawRoundRect(rect, 6f, 6f, borderPaint)

                if (kopLogo != null) {
                    canvas.drawBitmap(kopLogo, null, RectF(left + 10f, top + 6f, left + 36f, top + 32f), null)
                }

                val cx = left + cardW / 2f + 10f
                canvas.drawText("KARTU UJIAN PUMPAKTAB", cx, top + 18f, titlePaint)
                canvas.drawText("Madrasah Diniyyah Al-Rifa'ie 2", cx, top + 30f, bodyPaint.apply { textAlign = Paint.Align.CENTER })
                bodyPaint.textAlign = Paint.Align.LEFT
                canvas.drawLine(left + 8f, top + 36f, left + cardW - 8f, top + 36f, borderPaint)

                canvas.drawText(student.name.uppercase().take(28), left + 10f, top + 52f, boldPaint)
                canvas.drawText("Kelas: ${student.classId} (${student.gender})", left + 10f, top + 66f, bodyPaint)

                fun muhLabel(phase: String): String = scoresMap[phase]?.get(student.id)?.let {
                    if (it.bayan == "G") "Ghoib" else "${it.score.ifBlank { "-" }}(${it.bayan.ifBlank { "-" }})"
                } ?: "-"

                fun tafStatus(phase: String): String {
                    val curr = taftisyCurriculum[student.type].orEmpty()
                    val checks = checksMap[phase]?.get(student.id).orEmpty()
                    if (checks.isEmpty()) return "-"
                    val cnt = curr.count { checks[it] == true }
                    return if (curr.isNotEmpty() && cnt == curr.size) "Tam" else "Naqish"
                }

                val tblTop = top + 76f
                canvas.drawRect(left + 10f, tblTop, left + cardW - 10f, tblTop + 62f, borderPaint)
                canvas.drawLine(left + 10f, tblTop + 20f, left + cardW - 10f, tblTop + 20f, borderPaint)
                canvas.drawLine(left + 10f, tblTop + 41f, left + cardW - 10f, tblTop + 41f, borderPaint)

                canvas.drawText("Ujian", left + 14f, tblTop + 14f, boldPaint)
                canvas.drawText("Pra", left + 84f, tblTop + 14f, boldPaint)
                canvas.drawText("Utama", left + 142f, tblTop + 14f, boldPaint)
                canvas.drawText("Remidi", left + 204f, tblTop + 14f, boldPaint)

                canvas.drawText("Muhaf.", left + 14f, tblTop + 34f, bodyPaint)
                canvas.drawText(muhLabel("pra").take(8), left + 84f, tblTop + 34f, bodyPaint)
                canvas.drawText(muhLabel("utama").take(8), left + 142f, tblTop + 34f, bodyPaint)
                canvas.drawText(muhLabel("remidi").take(8), left + 204f, tblTop + 34f, bodyPaint)

                canvas.drawText("Taftisy", left + 14f, tblTop + 55f, bodyPaint)
                canvas.drawText(tafStatus("pra"), left + 84f, tblTop + 55f, bodyPaint)
                canvas.drawText(tafStatus("utama"), left + 142f, tblTop + 55f, bodyPaint)
                canvas.drawText(tafStatus("remidi"), left + 204f, tblTop + 55f, bodyPaint)

                val signY = top + cardH - 18f
                canvas.drawText("Wali Kelas,", left + 18f, signY - 22f, bodyPaint)
                canvas.drawLine(left + 18f, signY, left + 90f, signY, borderPaint)
                canvas.drawText("Panitia,", left + cardW - 95f, signY - 22f, bodyPaint)
                canvas.drawLine(left + cardW - 95f, signY, left + cardW - 18f, signY, borderPaint)
            }

            doc.finishPage(page)
        }
        kopLogo?.recycle()

        val outFile = File(getExportsDir(context), "Kartu_Pumpaktab_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateBlangkoPdf(
        context: Context,
        title: String,
        subtitle: String,
        students: List<StudentItem>,
        isTaftisy: Boolean,
        phase: String,
        scoresMap: Map<String, Map<String, ExamScoreValue>>,
        checksMap: Map<String, Map<String, Map<String, Boolean>>>,
        blangkoLogoPath: String? = null,
        taftisyCurriculum: Map<String, List<String>> = CurriculumData.CURRICULUM
    ): File {
        val doc = PdfDocument()
        // F4 Landscape: 935 x 609 pt
        val pageWidth = 935
        val pageHeight = 609
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 10.5f
            textAlign = Paint.Align.CENTER
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.5f
        }
        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }

        val kopLogo = loadLogoBitmap(context, blangkoLogoPath)
        if (kopLogo != null) {
            canvas.drawBitmap(kopLogo, null, RectF(34f, 18f, 76f, 60f), null)
            kopLogo.recycle()
        }

        canvas.drawText(title.uppercase(), pageWidth / 2f, 38f, headPaint)
        canvas.drawText(subtitle, pageWidth / 2f, 54f, subPaint)

        var y = 76f
        val rowH = 24f
        canvas.drawRect(32f, y, pageWidth - 32f, y + rowH, borderPaint)
        canvas.drawText("NO", 40f, y + 16f, boldPaint)
        canvas.drawText("NAMA SANTRI", 76f, y + 16f, boldPaint)
        canvas.drawText("KELAS", 330f, y + 16f, boldPaint)
        if (isTaftisy) {
            canvas.drawText("STATUS KITAB", 410f, y + 16f, boldPaint)
            canvas.drawText("PREDIKAT", 760f, y + 16f, boldPaint)
        } else {
            canvas.drawText("ANGKA HAFALAN", 420f, y + 16f, boldPaint)
            canvas.drawText("AL-BAYAN", 640f, y + 16f, boldPaint)
        }
        y += rowH

        students.take(18).forEachIndexed { idx, s ->
            canvas.drawRect(32f, y, pageWidth - 32f, y + rowH, borderPaint)
            canvas.drawText("${idx + 1}", 40f, y + 16f, cellPaint)
            canvas.drawText(s.name.uppercase().take(34), 76f, y + 16f, boldPaint)
            canvas.drawText(s.classId, 330f, y + 16f, cellPaint)
            if (isTaftisy) {
                val curr = taftisyCurriculum[s.type].orEmpty()
                val checks = checksMap[phase]?.get(s.id).orEmpty()
                val cnt = curr.count { checks[it] == true }
                val pred = when {
                    checks.isEmpty() -> "Ghoib"
                    curr.isNotEmpty() && cnt == curr.size -> "Tam"
                    else -> "Naqish"
                }
                canvas.drawText("$cnt / ${curr.size} Kitab", 410f, y + 16f, cellPaint)
                canvas.drawText(pred, 760f, y + 16f, boldPaint)
            } else {
                val sc = scoresMap[phase]?.get(s.id)
                canvas.drawText(sc?.score?.ifBlank { "-" } ?: "-", 420f, y + 16f, cellPaint)
                canvas.drawText(sc?.bayan?.ifBlank { "-" } ?: "-", 640f, y + 16f, boldPaint)
            }
            y += rowH
        }

        doc.finishPage(page)
        val outFile = File(getExportsDir(context), "Blangko_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun sharePdfFile(context: Context, file: File, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun generateAttendanceRecapPdf(
        context: Context,
        title: String,
        subtitle: String,
        recaps: List<OfficerAttendanceRecap>,
        records: List<OfficerAttendanceRecord>,
        blangkoLogoPath: String? = null
    ): File {
        val doc = PdfDocument()
        val pageWidth = 612
        val pageHeight = 792
        val rowsPerPage = 22
        val chunks = recaps.chunked(rowsPerPage).ifEmpty { listOf(emptyList()) }

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 9f
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.8f
        }
        val boldCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val headerBg = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            style = Paint.Style.FILL
        }

        val kopLogo = loadLogoBitmap(context, blangkoLogoPath)
        val totalHadir = recaps.sumOf { it.hadirCount }
        val totalBadal = recaps.sumOf { it.servedAsBadalCount }

        chunks.forEachIndexed { pageIdx, pageRows ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            if (kopLogo != null) {
                canvas.drawBitmap(kopLogo, null, RectF(30f, 18f, 62f, 50f), null)
            }
            canvas.drawText(title.uppercase(), pageWidth / 2f + 12f, 35f, headerPaint)
            canvas.drawText(
                "$subtitle  |  Total Catatan: ${records.size} • Hadir: $totalHadir • Badal: $totalBadal  |  Hal ${pageIdx + 1}/${chunks.size}",
                30f,
                58f,
                smallPaint
            )

            var y = 72f
            val colX = floatArrayOf(30f, 54f, 200f, 278f, 320f, 362f, 404f, 446f, 496f, 582f)
            val rowH = 24f

            canvas.drawRect(colX.first(), y, colX.last(), y + rowH, headerBg)
            canvas.drawRect(colX.first(), y, colX.last(), y + rowH, borderPaint)
            val titles = listOf("NO", "NAMA PETUGAS", "PERAN", "HDR", "IZN", "SKT", "ALP", "BADAL", "PERSEN")
            titles.forEachIndexed { idx, t ->
                canvas.drawText(t, colX[idx] + 3f, y + 16f, boldCellPaint)
                if (idx > 0) canvas.drawLine(colX[idx], y, colX[idx], y + rowH, borderPaint)
            }
            y += rowH

            pageRows.forEachIndexed { idx, r ->
                val globalNo = pageIdx * rowsPerPage + idx + 1
                canvas.drawRect(colX.first(), y, colX.last(), y + rowH, borderPaint)
                for (c in 1 until colX.size - 1) {
                    canvas.drawLine(colX[c], y, colX[c], y + rowH, borderPaint)
                }
                canvas.drawText(globalNo.toString(), colX[0] + 4f, y + 15f, cellPaint)
                canvas.drawText(r.officerName.take(22), colX[1] + 4f, y + 15f, boldCellPaint)
                canvas.drawText(r.dutyRoles.joinToString("/").take(12), colX[2] + 3f, y + 15f, smallPaint)
                canvas.drawText(r.hadirCount.toString(), colX[3] + 10f, y + 15f, boldCellPaint)
                canvas.drawText(r.izinCount.toString(), colX[4] + 10f, y + 15f, cellPaint)
                canvas.drawText(r.sakitCount.toString(), colX[5] + 10f, y + 15f, cellPaint)
                canvas.drawText(r.alphaCount.toString(), colX[6] + 10f, y + 15f, cellPaint)
                canvas.drawText("${r.servedAsBadalCount}x", colX[7] + 10f, y + 15f, cellPaint)
                canvas.drawText("${r.attendanceRatePercent}% (${r.totalSessions})", colX[8] + 4f, y + 15f, boldCellPaint)
                y += rowH
            }

            doc.finishPage(page)
        }
        kopLogo?.recycle()

        val outFile = File(getExportsDir(context), "Rekap_Kehadiran_Petugas_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateOfficerQrCardsPdf(
        context: Context,
        assignments: List<ExaminerAssignment>,
        blangkoLogoPath: String? = null
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val cardsPerPage = 6
        val chunks = assignments.chunked(cardsPerPage).ifEmpty { listOf(emptyList()) }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 8.5f
            textAlign = Paint.Align.CENTER
        }
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val cardHeaderBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            style = Paint.Style.FILL
        }
        val cardHeaderText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 8.5f
            textAlign = Paint.Align.CENTER
        }
        val kopLogo = loadLogoBitmap(context, blangkoLogoPath)

        chunks.forEachIndexed { pageIdx, pageCards ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            if (kopLogo != null) {
                canvas.drawBitmap(kopLogo, null, RectF(28f, 16f, 54f, 42f), null)
            }
            canvas.drawText("KARTU QR ABSENSI PETUGAS PUMPAKTAB", pageWidth / 2f, 30f, titlePaint)
            canvas.drawText(
                "Potong kartu & scan pada menu Absensi untuk otomatis tercatat HADIR • Hal ${pageIdx + 1}/${chunks.size}",
                pageWidth / 2f,
                44f,
                subPaint
            )

            val cols = 2
            val marginX = 28f
            val gapX = 16f
            val cardW = (pageWidth - marginX * 2f - gapX) / cols
            val cardH = 236f
            val startY = 58f
            val gapY = 14f

            pageCards.forEachIndexed { idx, asg ->
                val row = idx / cols
                val col = idx % cols
                val left = marginX + col * (cardW + gapX)
                val top = startY + row * (cardH + gapY)
                val right = left + cardW
                val bottom = top + cardH
                val cx = (left + right) / 2f

                canvas.drawRoundRect(RectF(left, top, right, bottom), 12f, 12f, cardBorder)
                canvas.drawRoundRect(RectF(left, top, right, top + 28f), 12f, 12f, cardHeaderBg)
                canvas.drawRect(left, top + 18f, right, top + 28f, cardHeaderBg)
                canvas.drawText(
                    "${asg.dutyRole.uppercase()} • FASE ${asg.phase.uppercase()}",
                    cx,
                    top + 18f,
                    cardHeaderText
                )

                val qrBmp = QrAttendanceManager.generateQrBitmap(
                    QrAttendanceManager.encodeAssignmentQr(asg),
                    240
                )
                val qrSize = 122f
                val qrLeft = cx - qrSize / 2f
                val qrTop = top + 36f
                canvas.drawBitmap(qrBmp, null, RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize), null)
                qrBmp.recycle()

                canvas.drawText(asg.officerName.take(26), cx, qrTop + qrSize + 18f, namePaint)
                canvas.drawText("${asg.classOrRegu} (${asg.gender}) • ${asg.examType}", cx, qrTop + qrSize + 32f, metaPaint)
                canvas.drawText(
                    "${asg.dayName}${if (asg.dateText.isNotBlank()) " ${asg.dateText}" else ""} • ${asg.timeRange}".take(40),
                    cx,
                    qrTop + qrSize + 45f,
                    metaPaint
                )
                if (asg.location.isNotBlank()) {
                    canvas.drawText("Tempat: ${asg.location.take(32)}", cx, qrTop + qrSize + 58f, metaPaint)
                }
            }

            doc.finishPage(page)
        }
        kopLogo?.recycle()

        val outFile = File(getExportsDir(context), "Kartu_QR_Petugas_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun openPdfFile(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Buka Dokumen PDF"))
        }
    }
}

data class DataSantriPdfRow(
    val name: String,
    val classId: String,
    val hafalan: String,
    val bayan: String,
    val predikat: String,
    val missing: String
)
