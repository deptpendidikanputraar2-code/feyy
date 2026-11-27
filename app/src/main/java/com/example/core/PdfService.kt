package com.example.core

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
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
import com.example.domain.FinanceAnalyticsEngine
import com.example.domain.FinanceSummary
import com.example.domain.FinanceTransaction
import com.example.domain.LetterFormatConfig
import com.example.domain.OfficerAttendanceRecap
import com.example.domain.OfficerAttendanceRecord
import com.example.domain.StudentAttendanceRecap
import com.example.domain.StudentAttendanceRecord
import com.example.domain.StudentItem
import com.example.domain.TemplateLayoutConfig
import com.example.domain.TemplateRenderMode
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

    fun getSignaturesDir(context: Context): File {
        return File(context.filesDir, "signatures").apply { if (!exists()) mkdirs() }
    }

    fun saveSignatureBitmap(context: Context, bitmap: Bitmap, slot: String): String {
        val dir = getSignaturesDir(context)
        val out = File(dir, "sig_${slot}_${System.currentTimeMillis()}.png")
        FileOutputStream(out).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        return out.absolutePath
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

    private fun readTemplatePageDimensions(templatePdfPath: String?): Pair<Int, Int>? {
        if (templatePdfPath.isNullOrBlank()) return null
        val file = File(templatePdfPath)
        if (!file.exists()) return null
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return null
                    renderer.openPage(0).use { page ->
                        val w = page.width.coerceIn(300, 1200)
                        val h = page.height.coerceIn(400, 1600)
                        w to h
                    }
                }
            }
        }.getOrNull()
    }

    /**
     * Auto-detects clean Kop cutoff (below horizontal Kop rule) and TTD top boundary (above signature ink).
     * Returns Pair(headerHeightFraction, footerHeightFraction).
     */
    fun detectTemplateCropFractions(templatePdfPath: String): Pair<Float, Float> {
        val dims = readTemplatePageDimensions(templatePdfPath) ?: return 0.135f to 0.30f
        val sampleW = 420
        val sampleH = ((sampleW.toFloat() / dims.first.coerceAtLeast(1)) * dims.second).toInt().coerceIn(500, 900)
        val bmp = renderTemplatePageBitmap(templatePdfPath, sampleW, sampleH) ?: return 0.135f to 0.30f

        return try {
            val pixels = IntArray(sampleW * sampleH)
            bmp.getPixels(pixels, 0, sampleW, 0, 0, sampleW, sampleH)

            fun isDark(px: Int): Boolean {
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                return r < 215 || g < 215 || b < 215
            }

            // 1. Scan 7%..22% for horizontal divider line (Kop bottom border)
            val scanStartX = (sampleW * 0.10f).toInt()
            val scanEndX = (sampleW * 0.90f).toInt()
            val spanW = (scanEndX - scanStartX).coerceAtLeast(1)
            val kopMinY = (sampleH * 0.07f).toInt()
            val kopMaxY = (sampleH * 0.22f).toInt()
            var detectedLineY = -1

            for (y in kopMinY..kopMaxY) {
                var darkCount = 0
                val rowOff = y * sampleW
                for (x in scanStartX until scanEndX) {
                    if (isDark(pixels[rowOff + x])) darkCount++
                }
                if (darkCount.toFloat() / spanW >= 0.38f) {
                    detectedLineY = y
                }
            }

            val headerFrac = if (detectedLineY > 0) {
                ((detectedLineY.toFloat() / sampleH) + 0.008f).coerceIn(0.08f, 0.22f)
            } else {
                0.135f
            }

            // 2. Scan upward from 86% up to 58% to find clean whitespace gap above bottom signature block
            val inkRowThreshold = 3
            val hasInkRow = BooleanArray(sampleH)
            for (y in (sampleH * 0.56f).toInt() until (sampleH * 0.92f).toInt()) {
                var darkCount = 0
                val rowOff = y * sampleW
                for (x in scanStartX until scanEndX) {
                    if (isDark(pixels[rowOff + x])) {
                        darkCount++
                        if (darkCount >= inkRowThreshold) break
                    }
                }
                hasInkRow[y] = darkCount >= inkRowThreshold
            }

            var seenSignatureInk = false
            var whiteStreak = 0
            val requiredWhiteRows = (sampleH * 0.026f).toInt().coerceAtLeast(12)
            var ttdTopY = (sampleH * 0.70f).toInt()

            for (y in (sampleH * 0.85f).toInt() downTo (sampleH * 0.58f).toInt()) {
                if (hasInkRow[y]) {
                    seenSignatureInk = true
                    whiteStreak = 0
                } else if (seenSignatureInk) {
                    whiteStreak++
                    if (whiteStreak >= requiredWhiteRows) {
                        // y is inside white gap above signatures; y + whiteStreak is top pixel of signature ink
                        val sigInkTop = y + whiteStreak
                        val safeTop = (sigInkTop - (sampleH * 0.015f).toInt()).coerceAtLeast(y + 2)
                        ttdTopY = safeTop
                        break
                    }
                }
            }

            val footerFrac = (1f - (ttdTopY.toFloat() / sampleH)).coerceIn(0.20f, 0.38f)
            headerFrac to footerFrac
        } finally {
            bmp.recycle()
        }
    }

    private fun renderTemplatePageBitmap(templatePdfPath: String, targetW: Int, targetH: Int): Bitmap? {
        val file = File(templatePdfPath)
        if (!file.exists()) return null
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return null
                    renderer.openPage(0).use { page ->
                        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        val bg = Canvas(bmp)
                        bg.drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                        bmp
                    }
                }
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
        blangkoLogoPath: String? = null,
        layoutConfig: TemplateLayoutConfig? = null,
        formatConfig: LetterFormatConfig = LetterFormatConfig()
    ): File {
        val doc = PdfDocument()

        val hasTemplateFile = !templatePdfPath.isNullOrBlank() && File(templatePdfPath).exists()
        val effectiveRenderMode = when {
            !hasTemplateFile -> TemplateRenderMode.STANDAR_APP
            !formatConfig.renderModeOverride.isNullOrBlank() -> formatConfig.renderModeOverride
            layoutConfig != null -> layoutConfig.renderMode
            else -> TemplateRenderMode.KOP_DAN_TTD_PDF
        }

        // Preserve exact paper dimensions (A4 / F4 / Folio) from template PDF when template is active
        val tplDims = if (hasTemplateFile && effectiveRenderMode != TemplateRenderMode.STANDAR_APP) {
            readTemplatePageDimensions(templatePdfPath)
        } else null
        val pageWidth = tplDims?.first ?: 595
        val pageHeight = tplDims?.second ?: 842

        val headerFrac = (formatConfig.headerHeightFractionOverride
            ?: layoutConfig?.headerHeightFraction
            ?: 0.135f).coerceIn(0.05f, 0.45f)
        val footerFrac = (formatConfig.footerHeightFractionOverride
            ?: layoutConfig?.footerHeightFraction
            ?: 0.30f).coerceIn(0.06f, 0.45f)
        val marginX = (formatConfig.horizontalMarginPtOverride
            ?: layoutConfig?.horizontalMarginPt
            ?: 54f).coerceIn(24f, 96f)
        val topPadAfterKop = (layoutConfig?.bodyTopPaddingPt ?: 12f).coerceIn(0f, 48f)

        val renderScale = 2
        val tplBitmap = if (hasTemplateFile && effectiveRenderMode != TemplateRenderMode.STANDAR_APP) {
            renderTemplatePageBitmap(templatePdfPath!!, pageWidth * renderScale, pageHeight * renderScale)
        } else null

        val typefaceFamily = if (formatConfig.useSerifFont) Typeface.SERIF else Typeface.SANS_SERIF
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = formatConfig.fontSizePt.coerceIn(8.5f, 15f)
            typeface = Typeface.create(typefaceFamily, Typeface.NORMAL)
        }
        val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = formatConfig.fontSizePt.coerceIn(8.5f, 15f)
            typeface = Typeface.create(typefaceFamily, Typeface.BOLD)
        }
        val italicPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = (formatConfig.fontSizePt - 0.8f).coerceAtLeast(8.5f)
            typeface = Typeface.create(typefaceFamily, Typeface.ITALIC)
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            strokeWidth = 0.9f
        }
        val whiteFill = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }

        val defaultDateStr = SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID")).format(Date())
        val resolvedDateStr = formatConfig.letterDateText.trim().ifBlank { defaultDateStr }
        val resolvedPlace = formatConfig.placeText.trim().ifBlank { layoutConfig?.defaultCity ?: "Gondanglegi" }
        val recipientSummary = if (recipients.isEmpty()) "-" else recipients.joinToString(", ")

        val resolvedBody = bodyContent
            .replace("{{nomor_surat}}", letterNumber)
            .replace("{{perihal}}", title)
            .replace("{{tanggal}}", resolvedDateStr)
            .replace("{{tempat}}", resolvedPlace)
            .replace("{{nama_penerima}}", recipientSummary)
            .replace("{{pengirim}}", sender)

        // Start Page 1
        var currentPageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNum).create())
        var canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        var cursorY: Float
        if (tplBitmap != null) {
            val bmpW = tplBitmap.width
            val bmpH = tplBitmap.height
            when (effectiveRenderMode) {
                TemplateRenderMode.HALAMAN_PENUH_BERSIH -> {
                    canvas.drawBitmap(
                        tplBitmap,
                        Rect(0, 0, bmpW, bmpH),
                        RectF(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat()),
                        null
                    )
                    val bodyTopY = headerFrac * pageHeight
                    val bodyBottomY = if (formatConfig.signatureMode == "TEMPLATE_ORIGINAL") {
                        (1f - footerFrac) * pageHeight
                    } else {
                        pageHeight - 28f
                    }
                    canvas.drawRect(20f, bodyTopY, pageWidth - 20f, bodyBottomY, whiteFill)
                    cursorY = bodyTopY + topPadAfterKop
                }
                else -> {
                    val kopSrcBottom = (bmpH * headerFrac).toInt().coerceIn(1, bmpH)
                    val kopDstBottom = pageHeight * headerFrac
                    canvas.drawBitmap(
                        tplBitmap,
                        Rect(0, 0, bmpW, kopSrcBottom),
                        RectF(0f, 0f, pageWidth.toFloat(), kopDstBottom),
                        null
                    )
                    cursorY = kopDstBottom + topPadAfterKop
                }
            }
        } else {
            // Standar Kop Madrasah APK (only used when no template or mode == STANDAR_APP)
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
            val greenLinePaint = Paint().apply {
                color = Color.parseColor("#0B4F3A")
                strokeWidth = 2.2f
            }
            val thinLinePaint = Paint().apply {
                color = Color.parseColor("#CBD5E1")
                strokeWidth = 1f
            }
            val kopLogo = loadLogoBitmap(context, blangkoLogoPath)
            if (kopLogo != null) {
                canvas.drawBitmap(kopLogo, null, RectF(marginX, 30f, marginX + 46f, 76f), null)
                kopLogo.recycle()
            }
            var y = 50f
            canvas.drawText("MADRASAH DINIYYAH AL-RIFA'IE 2", pageWidth / 2f + 16f, y, titlePaint)
            y += 15f
            canvas.drawText("PANITIA UJIAN MUHAFADZOH & TAFTISY (PUMPAKTAB)", pageWidth / 2f + 16f, y, subtitlePaint)
            y += 14f
            canvas.drawText("Sekretariat: Kompleks Pondok Pesantren Al-Rifa'ie 2 Gondanglegi Malang", pageWidth / 2f + 16f, y, subtitlePaint)
            y += 14f
            canvas.drawLine(marginX, y, pageWidth - marginX, y, greenLinePaint)
            canvas.drawLine(marginX, y + 3f, pageWidth - marginX, y + 3f, thinLinePaint)
            cursorY = y + 22f
        }

        // Metadata Header Block
        val dateTextFormatted = "$resolvedPlace, $resolvedDateStr"
        if (formatConfig.showMetadataBlock) {
            if (formatConfig.datePosition == "TOP_RIGHT") {
                val rightDatePaint = TextPaint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
                canvas.drawText(dateTextFormatted, pageWidth - marginX, cursorY, rightDatePaint)
            }

            val labelW = 68f
            val colonX = marginX + labelW
            val valueX = colonX + 10f
            canvas.drawText("Nomor", marginX, cursorY, bodyPaint)
            canvas.drawText(": $letterNumber", colonX, cursorY, bodyPaint)
            cursorY += 16f

            val lamp = formatConfig.attachmentText.trim().ifBlank { "-" }
            canvas.drawText("Lampiran", marginX, cursorY, bodyPaint)
            canvas.drawText(": $lamp", colonX, cursorY, bodyPaint)
            cursorY += 16f

            canvas.drawText("Perihal", marginX, cursorY, bodyPaint)
            canvas.drawText(": ", colonX, cursorY, bodyPaint)
            val perihalLayout = StaticLayout.Builder
                .obtain(title, 0, title.length, boldPaint, ((pageWidth - marginX) - valueX).toInt().coerceAtLeast(120))
                .build()
            canvas.save()
            canvas.translate(valueX, cursorY - boldPaint.textSize + 2f)
            perihalLayout.draw(canvas)
            canvas.restore()
            cursorY += perihalLayout.height.toFloat().coerceAtLeast(16f) + 10f

            if (recipients.isNotEmpty()) {
                canvas.drawText("Kepada Yth.", marginX, cursorY, bodyPaint)
                cursorY += 15f
                val recBlockText = recipients.joinToString("\n")
                val recLayout = StaticLayout.Builder
                    .obtain(recBlockText, 0, recBlockText.length, boldPaint, (pageWidth - marginX * 2f).toInt().coerceAtLeast(180))
                    .build()
                canvas.save()
                canvas.translate(marginX, cursorY - boldPaint.textSize + 2f)
                recLayout.draw(canvas)
                canvas.restore()
                cursorY += recLayout.height.toFloat().coerceAtLeast(15f) + 4f
                canvas.drawText("Di tempat", marginX + 10f, cursorY, bodyPaint)
                cursorY += 20f
            } else {
                cursorY += 8f
            }
        }

        // Body Layout with Alignment, Font Size, Line Spacing & Clean Pagination
        val textWidth = (pageWidth - marginX * 2f).toInt().coerceAtLeast(180)
        val layoutAlign = when (formatConfig.textAlign.uppercase(Locale.ROOT)) {
            "CENTER" -> Layout.Alignment.ALIGN_CENTER
            else -> Layout.Alignment.ALIGN_NORMAL
        }
        val builder = StaticLayout.Builder
            .obtain(resolvedBody, 0, resolvedBody.length, bodyPaint, textWidth)
            .setAlignment(layoutAlign)
            .setLineSpacing(2f, formatConfig.lineSpacingMult.coerceIn(1.0f, 1.8f))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && formatConfig.textAlign.equals("JUSTIFY", ignoreCase = true)) {
            builder.setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD)
        }
        val bodyLayout = builder.build()

        val hasBottomDateInTpl = formatConfig.datePosition == "BOTTOM_RIGHT" &&
            formatConfig.signatureMode == "TEMPLATE_ORIGINAL" &&
            tplBitmap != null &&
            (effectiveRenderMode == TemplateRenderMode.KOP_DAN_TTD_PDF || effectiveRenderMode == TemplateRenderMode.HALAMAN_PENUH_BERSIH)

        val sigReservedHeight = when (formatConfig.signatureMode) {
            "TANPA_TTD" -> if (formatConfig.datePosition == "BOTTOM_RIGHT") 54f else 34f
            "TEMPLATE_ORIGINAL" -> if (tplBitmap != null && effectiveRenderMode != TemplateRenderMode.KOP_PDF_SAJA) {
                (pageHeight * footerFrac + if (hasBottomDateInTpl) 22f else 0f).coerceAtLeast(100f)
            } else 156f
            else -> 158f
        }

        var lineIdx = 0
        while (lineIdx < bodyLayout.lineCount) {
            val bottomLimit = pageHeight - sigReservedHeight - 10f
            if (cursorY + 18f > bottomLimit) {
                doc.finishPage(page)
                currentPageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNum).create())
                canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                cursorY = 54f
            }

            val firstLineOnPage = lineIdx
            val firstLineTop = bodyLayout.getLineTop(firstLineOnPage)
            var lastLineOnPage = firstLineOnPage
            while (lastLineOnPage + 1 < bodyLayout.lineCount) {
                val nextBottom = bodyLayout.getLineBottom(lastLineOnPage + 1) - firstLineTop
                if (cursorY + nextBottom > pageHeight - sigReservedHeight - 8f) break
                lastLineOnPage++
            }

            val sliceHeight = bodyLayout.getLineBottom(lastLineOnPage) - firstLineTop
            canvas.save()
            canvas.translate(marginX, cursorY - firstLineTop)
            canvas.clipRect(0f, firstLineTop.toFloat(), textWidth.toFloat(), (firstLineTop + sliceHeight).toFloat())
            bodyLayout.draw(canvas)
            canvas.restore()

            cursorY += sliceHeight + 8f
            lineIdx = lastLineOnPage + 1
        }

        // Signature / Footer Rendering
        val bottomDateLine = if (formatConfig.datePosition == "BOTTOM_RIGHT") dateTextFormatted else ""
        val titleBelowName = formatConfig.signatureTitlePosition != "ABOVE_SIG"
        val footerTopY = (pageHeight - sigReservedHeight).coerceAtLeast(cursorY + 12f)

        when (formatConfig.signatureMode) {
            "TANPA_TTD" -> {
                if (bottomDateLine.isNotBlank()) {
                    val rightDatePaint = TextPaint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
                    canvas.drawText(bottomDateLine, pageWidth - marginX, (cursorY + 18f).coerceAtMost(pageHeight - 30f), rightDatePaint)
                }
            }
            "TEMPLATE_ORIGINAL" -> {
                if (tplBitmap != null &&
                    (effectiveRenderMode == TemplateRenderMode.KOP_DAN_TTD_PDF || effectiveRenderMode == TemplateRenderMode.HALAMAN_PENUH_BERSIH)
                ) {
                    val bmpW = tplBitmap.width
                    val bmpH = tplBitmap.height
                    val srcTop = (bmpH * (1f - footerFrac)).toInt().coerceIn(0, bmpH - 1)
                    val dstTop = pageHeight * (1f - footerFrac)
                    if (bottomDateLine.isNotBlank()) {
                        val rightDatePaint = TextPaint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
                        canvas.drawText(bottomDateLine, pageWidth - marginX, (dstTop - 8f).coerceAtLeast(cursorY + 14f), rightDatePaint)
                    }
                    if (effectiveRenderMode == TemplateRenderMode.KOP_DAN_TTD_PDF || currentPageNum > 1) {
                        canvas.drawBitmap(
                            tplBitmap,
                            Rect(0, srcTop, bmpW, bmpH),
                            RectF(0f, dstTop, pageWidth.toFloat(), pageHeight.toFloat()),
                            null
                        )
                    }
                } else {
                    drawSingleSignatureBlock(
                        canvas = canvas,
                        dateLine = bottomDateLine,
                        title = formatConfig.signer1Title.ifBlank { "Ketua Panitia" },
                        name = formatConfig.signer1Name.ifBlank { sender.ifBlank { "Admin PUMPAKTAB" } },
                        sigPath = formatConfig.signer1SignaturePath,
                        centerX = pageWidth - marginX - 95f,
                        startY = footerTopY.coerceAtMost(pageHeight - 144f),
                        titleBelowName = titleBelowName,
                        bodyPaint = bodyPaint,
                        boldPaint = boldPaint,
                        italicPaint = italicPaint,
                        linePaint = linePaint
                    )
                }
            }
            "IN_APP_SINGLE" -> {
                drawSingleSignatureBlock(
                    canvas = canvas,
                    dateLine = bottomDateLine,
                    title = formatConfig.signer1Title.ifBlank { "Ketua Panitia" },
                    name = formatConfig.signer1Name.ifBlank { sender.ifBlank { "Admin PUMPAKTAB" } },
                    sigPath = formatConfig.signer1SignaturePath,
                    centerX = pageWidth - marginX - 95f,
                    startY = footerTopY.coerceAtMost(pageHeight - 144f),
                    titleBelowName = titleBelowName,
                    bodyPaint = bodyPaint,
                    boldPaint = boldPaint,
                    italicPaint = italicPaint,
                    linePaint = linePaint
                )
            }
            "IN_APP_DOUBLE" -> {
                val baseSigY = footerTopY.coerceAtMost(pageHeight - 144f)
                val leftCenterX = marginX + 95f
                val rightCenterX = pageWidth - marginX - 95f
                drawSingleSignatureBlock(
                    canvas = canvas,
                    dateLine = "",
                    title = formatConfig.signer1Title.ifBlank { "Ketua Dewan Harian" },
                    name = formatConfig.signer1Name.ifBlank { sender.ifBlank { "Ketua" } },
                    sigPath = formatConfig.signer1SignaturePath,
                    centerX = leftCenterX,
                    startY = baseSigY,
                    titleBelowName = titleBelowName,
                    bodyPaint = bodyPaint,
                    boldPaint = boldPaint,
                    italicPaint = italicPaint,
                    linePaint = linePaint
                )
                drawSingleSignatureBlock(
                    canvas = canvas,
                    dateLine = bottomDateLine,
                    title = formatConfig.signer2Title.ifBlank { "Sekretaris Umum" },
                    name = formatConfig.signer2Name.ifBlank { "Sekretaris" },
                    sigPath = formatConfig.signer2SignaturePath,
                    centerX = rightCenterX,
                    startY = baseSigY,
                    titleBelowName = titleBelowName,
                    bodyPaint = bodyPaint,
                    boldPaint = boldPaint,
                    italicPaint = italicPaint,
                    linePaint = linePaint
                )
            }
        }

        tplBitmap?.recycle()
        doc.finishPage(page)

        val outFile = File(getExportsDir(context), "Surat_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    private fun drawSingleSignatureBlock(
        canvas: Canvas,
        dateLine: String,
        title: String,
        name: String,
        sigPath: String,
        centerX: Float,
        startY: Float,
        titleBelowName: Boolean,
        bodyPaint: TextPaint,
        boldPaint: TextPaint,
        italicPaint: TextPaint,
        linePaint: Paint
    ) {
        val centeredBody = TextPaint(bodyPaint).apply { textAlign = Paint.Align.CENTER }
        val centeredBold = TextPaint(boldPaint).apply { textAlign = Paint.Align.CENTER }
        val centeredItalic = TextPaint(italicPaint).apply { textAlign = Paint.Align.CENTER }

        var y = startY
        if (dateLine.isNotBlank()) {
            canvas.drawText(dateLine, centerX, y, centeredBody)
        }
        y += 16f

        if (!titleBelowName) {
            canvas.drawText(title, centerX, y, centeredBody)
            y += 6f
        }

        val sigHeight = 56f
        val sigTop = y
        val sigBottom = sigTop + sigHeight
        if (sigPath.isNotBlank() && File(sigPath).exists()) {
            runCatching {
                val bmp = BitmapFactory.decodeFile(sigPath)
                if (bmp != null) {
                    val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
                    val targetW = (sigHeight * aspect).coerceIn(56f, 156f)
                    val dst = RectF(centerX - targetW / 2f, sigTop, centerX + targetW / 2f, sigBottom)
                    canvas.drawBitmap(bmp, null, dst, null)
                    bmp.recycle()
                }
            }
        }

        val nameY = sigBottom + 14f
        canvas.drawText(name, centerX, nameY, centeredBold)
        val textW = boldPaint.measureText(name).coerceAtLeast(90f)
        canvas.drawLine(centerX - textW / 2f, nameY + 3f, centerX + textW / 2f, nameY + 3f, linePaint)

        if (titleBelowName) {
            canvas.drawText(title, centerX, nameY + 15f, centeredItalic)
        }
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
        // A4 Landscape (842 x 595 pt) so Pra, Utama, and Remidi columns fit crisply
        val pageWidth = 842
        val pageHeight = 595
        val rowsPerPage = 20
        val chunks = rows.chunked(rowsPerPage).ifEmpty { listOf(emptyList()) }

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 8.5f
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.2f
        }
        val boldCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val groupHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.75f
        }
        val groupBgDark = Paint().apply {
            color = Color.parseColor("#0F172A")
            style = Paint.Style.FILL
        }
        val groupBgPra = Paint().apply {
            color = Color.parseColor("#0369A1")
            style = Paint.Style.FILL
        }
        val groupBgUtama = Paint().apply {
            color = Color.parseColor("#0B4F3A")
            style = Paint.Style.FILL
        }
        val groupBgRemidi = Paint().apply {
            color = Color.parseColor("#B45309")
            style = Paint.Style.FILL
        }
        val subHeaderBg = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            style = Paint.Style.FILL
        }
        val zebraBg = Paint().apply {
            color = Color.parseColor("#F8FAFC")
            style = Paint.Style.FILL
        }

        val kopLogo = loadLogoBitmap(context, blangkoLogoPath)
        val genDate = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")).format(Date())

        chunks.forEachIndexed { pageIdx, pageRows ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            if (kopLogo != null) {
                canvas.drawBitmap(kopLogo, null, RectF(24f, 16f, 56f, 48f), null)
            }
            canvas.drawText("LAPORAN DATA PEROLEHAN SANTRI PUMPAKTAB (PRA, UTAMA & REMIDI)", pageWidth / 2f + 10f, 32f, headerPaint)
            canvas.drawText(
                "Cakupan: $phaseLabel  |  Gender: $gender  |  Kelas: $classFilter  |  Total: ${rows.size} Santri  |  Dicetak: $genDate  |  Hal ${pageIdx + 1}/${chunks.size}",
                24f,
                54f,
                smallPaint
            )

            // Columns:
            // 0: NO (24..48)
            // 1: NAMA SANTRI (48..184)
            // 2: KLS (184..220)
            // 3: PRA MUH (220..294)
            // 4: PRA TAF (294..366)
            // 5: UTAMA MUH (366..440)
            // 6: UTAMA TAF (440..512)
            // 7: REMIDI MUH (512..586)
            // 8: REMIDI TAF (586..658)
            // 9: KET / KURANG KITAB (658..818)
            val colX = floatArrayOf(24f, 48f, 184f, 220f, 294f, 366f, 440f, 512f, 586f, 658f, 818f)
            var y = 64f
            val groupH = 18f
            val subH = 18f
            val rowH = 22f

            // Group Header Row
            canvas.drawRect(colX[0], y, colX[3], y + groupH, groupBgDark)
            canvas.drawRect(colX[3], y, colX[5], y + groupH, groupBgPra)
            canvas.drawRect(colX[5], y, colX[7], y + groupH, groupBgUtama)
            canvas.drawRect(colX[7], y, colX[9], y + groupH, groupBgRemidi)
            canvas.drawRect(colX[9], y, colX[10], y + groupH, groupBgDark)
            canvas.drawRect(colX.first(), y, colX.last(), y + groupH, borderPaint)
            canvas.drawLine(colX[3], y, colX[3], y + groupH, borderPaint)
            canvas.drawLine(colX[5], y, colX[5], y + groupH, borderPaint)
            canvas.drawLine(colX[7], y, colX[7], y + groupH, borderPaint)
            canvas.drawLine(colX[9], y, colX[9], y + groupH, borderPaint)

            canvas.drawText("IDENTITAS SANTRI", (colX[0] + colX[3]) / 2f, y + 12.5f, groupHeaderPaint)
            canvas.drawText("FASE PRA", (colX[3] + colX[5]) / 2f, y + 12.5f, groupHeaderPaint)
            canvas.drawText("FASE UTAMA", (colX[5] + colX[7]) / 2f, y + 12.5f, groupHeaderPaint)
            canvas.drawText("REMIDI", (colX[7] + colX[9]) / 2f, y + 12.5f, groupHeaderPaint)
            canvas.drawText("KETERANGAN", (colX[9] + colX[10]) / 2f, y + 12.5f, groupHeaderPaint)
            y += groupH

            // Sub Header Row
            canvas.drawRect(colX.first(), y, colX.last(), y + subH, subHeaderBg)
            canvas.drawRect(colX.first(), y, colX.last(), y + subH, borderPaint)
            val titles = listOf("NO", "NAMA SANTRI", "KLS", "MUHAFADZOH", "TAFTISY", "MUHAFADZOH", "TAFTISY", "MUHAFADZOH", "TAFTISY", "KURANG KITAB / STATUS")
            titles.forEachIndexed { idx, t ->
                canvas.drawText(t, colX[idx] + 3f, y + 12.5f, boldCellPaint)
                if (idx > 0) canvas.drawLine(colX[idx], y, colX[idx], y + subH, borderPaint)
            }
            y += subH

            // Data Rows
            pageRows.forEachIndexed { idx, r ->
                val globalNo = pageIdx * rowsPerPage + idx + 1
                if (idx % 2 == 1) {
                    canvas.drawRect(colX.first(), y, colX.last(), y + rowH, zebraBg)
                }
                canvas.drawRect(colX.first(), y, colX.last(), y + rowH, borderPaint)
                for (c in 1 until colX.size - 1) {
                    canvas.drawLine(colX[c], y, colX[c], y + rowH, borderPaint)
                }
                val baseline = y + 14f
                canvas.drawText(globalNo.toString(), colX[0] + 4f, baseline, cellPaint)
                canvas.drawText(r.name.take(25), colX[1] + 3f, baseline, boldCellPaint)
                canvas.drawText(r.classId.take(6), colX[2] + 4f, baseline, cellPaint)
                canvas.drawText(r.praMuhafadzoh.take(14), colX[3] + 3f, baseline, cellPaint)
                canvas.drawText(r.praTaftisy.take(13), colX[4] + 3f, baseline, cellPaint)
                canvas.drawText(r.utamaMuhafadzoh.take(14), colX[5] + 3f, baseline, boldCellPaint)
                canvas.drawText(r.utamaTaftisy.take(13), colX[6] + 3f, baseline, boldCellPaint)
                canvas.drawText(r.remidiMuhafadzoh.take(14), colX[7] + 3f, baseline, cellPaint)
                canvas.drawText(r.remidiTaftisy.take(13), colX[8] + 3f, baseline, cellPaint)
                canvas.drawText(r.keterangan.ifBlank { r.missing }.take(31), colX[9] + 3f, baseline, smallPaint)
                y += rowH
            }

            canvas.drawText(
                "Catatan: Peserta Remidi mencakup santri Rodi' (R), Naqish, dan Ghoib pada Ujian Utama (Muhafadzoh & Taftisy).",
                24f,
                pageHeight - 20f,
                smallPaint
            )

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

                canvas.drawText(student.name.uppercase().take(22), left + 10f, top + 52f, boldPaint)
                canvas.drawText("Kelas: ${student.classId} (${student.gender})", left + 10f, top + 66f, bodyPaint)
                runCatching {
                    val qrBmp = QrAttendanceManager.generateQrBitmap(
                        QrAttendanceManager.encodeStudentQr(student),
                        160
                    )
                    canvas.drawBitmap(qrBmp, null, RectF(left + cardW - 44f, top + 39f, left + cardW - 10f, top + 73f), null)
                    qrBmp.recycle()
                }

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
            val colX = floatArrayOf(26f, 48f, 174f, 232f, 266f, 298f, 328f, 358f, 388f, 424f, 496f, 586f)
            val rowH = 24f

            canvas.drawRect(colX.first(), y, colX.last(), y + rowH, headerBg)
            canvas.drawRect(colX.first(), y, colX.last(), y + rowH, borderPaint)
            val titles = listOf("NO", "NAMA PETUGAS", "PERAN", "HDR", "TLT", "IZN", "SKT", "ALP", "BDL", "JAM SCAN", "PERSEN")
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
                val jamLabel = buildString {
                    append(r.lastScanTime.ifBlank { "-" })
                    if (r.totalLateMinutes > 0) append(" (+${r.totalLateMinutes}m)")
                }
                canvas.drawText(globalNo.toString(), colX[0] + 4f, y + 15f, cellPaint)
                canvas.drawText(r.officerName.take(19), colX[1] + 3f, y + 15f, boldCellPaint)
                canvas.drawText(r.dutyRoles.joinToString("/").take(9), colX[2] + 3f, y + 15f, smallPaint)
                canvas.drawText(r.hadirCount.toString(), colX[3] + 8f, y + 15f, boldCellPaint)
                canvas.drawText(r.telatCount.toString(), colX[4] + 8f, y + 15f, cellPaint)
                canvas.drawText(r.izinCount.toString(), colX[5] + 8f, y + 15f, cellPaint)
                canvas.drawText(r.sakitCount.toString(), colX[6] + 8f, y + 15f, cellPaint)
                canvas.drawText(r.alphaCount.toString(), colX[7] + 8f, y + 15f, cellPaint)
                canvas.drawText("${r.servedAsBadalCount}x", colX[8] + 6f, y + 15f, cellPaint)
                canvas.drawText(jamLabel.take(12), colX[9] + 3f, y + 15f, smallPaint)
                canvas.drawText("${r.attendanceRatePercent}% (${r.totalSessions})", colX[10] + 4f, y + 15f, boldCellPaint)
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

    fun generateFinanceReportPdf(
        context: Context,
        title: String,
        filterLabel: String,
        summary: FinanceSummary,
        transactions: List<FinanceTransaction>,
        blangkoLogoPath: String? = null
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val rowsPerPage = 22
        val chunks = transactions.chunked(rowsPerPage).ifEmpty { listOf(emptyList()) }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 9.5f
            textAlign = Paint.Align.CENTER
        }
        val cardBg = Paint().apply {
            color = Color.parseColor("#F1F5F9")
            style = Paint.Style.FILL
        }
        val headerBg = Paint().apply {
            color = Color.parseColor("#0B4F3A")
            style = Paint.Style.FILL
        }
        val headerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 8.5f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val incomePaint = Paint(boldPaint).apply { color = Color.parseColor("#047857") }
        val expensePaint = Paint(boldPaint).apply { color = Color.parseColor("#BE123C") }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }

        val kopLogo = loadLogoBitmap(context, blangkoLogoPath)
        val genDate = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())

        chunks.forEachIndexed { pageIdx, pageRows ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            if (kopLogo != null) {
                canvas.drawBitmap(kopLogo, null, RectF(32f, 22f, 66f, 56f), null)
            }
            canvas.drawText(title.uppercase(Locale.ROOT), pageWidth / 2f + 12f, 38f, titlePaint)
            canvas.drawText(
                "$filterLabel  |  Dicetak: $genDate  |  Hal ${pageIdx + 1}/${chunks.size}",
                pageWidth / 2f + 12f,
                54f,
                subPaint
            )

            var y = 72f
            if (pageIdx == 0) {
                canvas.drawRoundRect(RectF(32f, y, pageWidth - 32f, y + 48f), 8f, 8f, cardBg)
                canvas.drawRoundRect(RectF(32f, y, pageWidth - 32f, y + 48f), 8f, 8f, borderPaint)
                canvas.drawText("TOTAL PEMASUKAN", 46f, y + 17f, subPaint.apply { textAlign = Paint.Align.LEFT })
                canvas.drawText(FinanceAnalyticsEngine.formatRupiah(summary.totalIncome), 46f, y + 34f, incomePaint)

                canvas.drawText("TOTAL PENGELUARAN", 220f, y + 17f, subPaint)
                canvas.drawText(FinanceAnalyticsEngine.formatRupiah(summary.totalExpense), 220f, y + 34f, expensePaint)

                canvas.drawText("SALDO AKHIR KAS", 404f, y + 17f, subPaint)
                canvas.drawText(FinanceAnalyticsEngine.formatRupiah(summary.balance), 404f, y + 34f, boldPaint)
                y += 62f
            }

            val colX = floatArrayOf(32f, 56f, 120f, 274f, 362f, 434f, 563f)
            val rowH = 24f
            canvas.drawRect(colX.first(), y, colX.last(), y + rowH, headerBg)
            val headers = listOf("NO", "TANGGAL", "URAIAN TRANSAKSI", "KATEGORI", "JENIS", "NOMINAL")
            headers.forEachIndexed { idx, h ->
                canvas.drawText(h, colX[idx] + 4f, y + 16f, headerText)
            }
            y += rowH

            pageRows.forEachIndexed { idx, item ->
                val no = pageIdx * rowsPerPage + idx + 1
                canvas.drawRect(colX.first(), y, colX.last(), y + rowH, borderPaint)
                for (c in 1 until colX.size - 1) {
                    canvas.drawLine(colX[c], y, colX[c], y + rowH, borderPaint)
                }
                val isIncome = item.type.equals("PEMASUKAN", ignoreCase = true)
                canvas.drawText(no.toString(), colX[0] + 5f, y + 15f, cellPaint)
                canvas.drawText(item.dateText.take(12), colX[1] + 4f, y + 15f, cellPaint)
                canvas.drawText(item.title.take(26), colX[2] + 4f, y + 15f, boldPaint)
                canvas.drawText(item.category.take(15), colX[3] + 4f, y + 15f, cellPaint)
                canvas.drawText(
                    if (isIncome) "Masuk" else "Keluar",
                    colX[4] + 4f,
                    y + 15f,
                    if (isIncome) incomePaint else expensePaint
                )
                val nominalTxt = (if (isIncome) "+" else "-") + FinanceAnalyticsEngine.formatRupiah(item.amount)
                canvas.drawText(
                    nominalTxt.take(19),
                    colX[5] + 4f,
                    y + 15f,
                    if (isIncome) incomePaint else expensePaint
                )
                y += rowH
            }

            doc.finishPage(page)
        }
        kopLogo?.recycle()

        val outFile = File(getExportsDir(context), "Laporan_Keuangan_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateStudentBarcodeCardsPdf(
        context: Context,
        students: List<StudentItem>,
        blangkoLogoPath: String? = null
    ): File {
        val doc = PdfDocument()
        // F4 Portrait (609 x 935 pt), 3 kolom x 4 baris = 12 kartu per halaman
        val pageWidth = 609
        val pageHeight = 935
        val chunks = students.chunked(12).ifEmpty { listOf(emptyList()) }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 9f
            textAlign = Paint.Align.CENTER
        }
        val cardBorder = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val headerTagText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 7.8f
            textAlign = Paint.Align.CENTER
        }
        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 7.2f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }

        val kopLogo = loadLogoBitmap(context, blangkoLogoPath)

        chunks.forEachIndexed { pageIdx, pageItems ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            if (kopLogo != null) {
                canvas.drawBitmap(kopLogo, null, RectF(24f, 16f, 52f, 44f), null)
            }
            canvas.drawText("KARTU BARCODE ABSENSI CEPAT SANTRI", pageWidth / 2f + 10f, 30f, titlePaint)
            canvas.drawText(
                "Jejerkan di meja untuk Scan Massal Multi-Kartu sekaligus • Hal ${pageIdx + 1}/${chunks.size}",
                pageWidth / 2f + 10f,
                44f,
                subPaint
            )

            val marginX = 20f
            val startY = 58f
            val gapX = 10f
            val gapY = 10f
            val cardW = (pageWidth - marginX * 2 - gapX * 2) / 3f
            val cardH = (pageHeight - startY - 22f - gapY * 3) / 4f

            pageItems.forEachIndexed { idx, student ->
                val col = idx % 3
                val row = idx / 3
                val left = marginX + col * (cardW + gapX)
                val top = startY + row * (cardH + gapY)
                val cx = left + cardW / 2f

                canvas.drawRoundRect(RectF(left, top, left + cardW, top + cardH), 10f, 10f, cardBorder)

                val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = QrAttendanceManager.distinctAccentColorInt(student.id)
                    style = Paint.Style.FILL
                }
                canvas.drawRoundRect(RectF(left, top, left + cardW, top + 24f), 10f, 10f, bandPaint)
                canvas.drawRect(left, top + 14f, left + cardW, top + 24f, bandPaint)
                canvas.drawText(
                    "SANTRI • ${student.classId} (${student.gender})".take(26),
                    cx,
                    top + 16f,
                    headerTagText
                )

                canvas.drawText(student.name.take(22), cx, top + 40f, namePaint)

                val qrSize = 78f
                val qrBmp = QrAttendanceManager.generateQrBitmap(
                    QrAttendanceManager.encodeStudentQr(student),
                    240
                )
                canvas.drawBitmap(qrBmp, null, RectF(cx - qrSize / 2f, top + 46f, cx + qrSize / 2f, top + 46f + qrSize), null)
                qrBmp.recycle()

                val compact = QrAttendanceManager.encodeStudentCompactCode(student)
                val barBmp = QrAttendanceManager.generateCode128Bitmap(compact, 320, 72)
                val barW = cardW - 26f
                val barTop = top + 130f
                canvas.drawBitmap(barBmp, null, RectF(cx - barW / 2f, barTop, cx + barW / 2f, barTop + 34f), null)
                barBmp.recycle()

                canvas.drawText(compact, cx, barTop + 45f, codePaint)
                canvas.drawText("PUMPAKTAB • Scan QR / Barcode", cx, top + cardH - 8f, metaPaint)
            }

            doc.finishPage(page)
        }
        kopLogo?.recycle()

        val outFile = File(getExportsDir(context), "Kartu_Barcode_Santri_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateStudentAttendanceRecapPdf(
        context: Context,
        title: String,
        subtitle: String,
        recaps: List<StudentAttendanceRecap>,
        blangkoLogoPath: String? = null
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val rowsPerPage = 26
        val chunks = recaps.chunked(rowsPerPage).ifEmpty { listOf(emptyList()) }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 9.5f
            textAlign = Paint.Align.CENTER
        }
        val headerBg = Paint().apply {
            color = Color.parseColor("#0F172A")
            style = Paint.Style.FILL
        }
        val headerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.5f
        }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }

        val kopLogo = loadLogoBitmap(context, blangkoLogoPath)
        val genDate = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")).format(Date())

        chunks.forEachIndexed { pageIdx, pageRows ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            if (kopLogo != null) {
                canvas.drawBitmap(kopLogo, null, RectF(32f, 22f, 64f, 54f), null)
            }
            canvas.drawText(title.uppercase(Locale.ROOT), pageWidth / 2f + 12f, 36f, titlePaint)
            canvas.drawText(
                "$subtitle • Dicetak: $genDate • Hal ${pageIdx + 1}/${chunks.size}",
                pageWidth / 2f + 12f,
                52f,
                subPaint
            )

            val colX = floatArrayOf(26f, 48f, 184f, 232f, 266f, 298f, 330f, 362f, 394f, 466f, 518f, 569f)
            var y = 72f
            val rowH = 24f

            canvas.drawRect(colX.first(), y, colX.last(), y + rowH, headerBg)
            val headers = listOf("NO", "NAMA SANTRI", "KLS", "HDR", "TLT", "IZN", "SKT", "ALP", "JAM SCAN", "TLT(M)", "%")
            headers.forEachIndexed { idx, h ->
                canvas.drawText(h, colX[idx] + 3f, y + 16f, headerText)
            }
            y += rowH

            pageRows.forEachIndexed { idx, r ->
                val no = pageIdx * rowsPerPage + idx + 1
                canvas.drawRect(colX.first(), y, colX.last(), y + rowH, borderPaint)
                for (c in 1 until colX.size - 1) {
                    canvas.drawLine(colX[c], y, colX[c], y + rowH, borderPaint)
                }
                val scanTimeDisplay = when {
                    r.lastScanTime.isBlank() -> "-"
                    r.avgScanTime.isNotBlank() && r.totalSessions > 1 -> "${r.lastScanTime} (${r.avgScanTime})"
                    else -> r.lastScanTime
                }
                val lateMinDisplay = if (r.totalLateMinutes > 0) "${r.totalLateMinutes}m" else "-"
                canvas.drawText(no.toString(), colX[0] + 4f, y + 15f, cellPaint)
                canvas.drawText(r.studentName.take(21), colX[1] + 3f, y + 15f, cellPaint)
                canvas.drawText(r.classId.take(7), colX[2] + 3f, y + 15f, cellPaint)
                canvas.drawText(r.hadirCount.toString(), colX[3] + 8f, y + 15f, cellPaint)
                canvas.drawText(r.telatCount.toString(), colX[4] + 8f, y + 15f, cellPaint)
                canvas.drawText(r.izinCount.toString(), colX[5] + 8f, y + 15f, cellPaint)
                canvas.drawText(r.sakitCount.toString(), colX[6] + 8f, y + 15f, cellPaint)
                canvas.drawText(r.alphaCount.toString(), colX[7] + 8f, y + 15f, cellPaint)
                canvas.drawText(scanTimeDisplay.take(13), colX[8] + 3f, y + 15f, cellPaint)
                canvas.drawText(lateMinDisplay, colX[9] + 6f, y + 15f, cellPaint)
                canvas.drawText("${r.attendanceRatePercent}%", colX[10] + 6f, y + 15f, cellPaint)
                y += rowH
            }

            doc.finishPage(page)
        }
        kopLogo?.recycle()

        val outFile = File(getExportsDir(context), "Rekap_Absensi_Santri_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateStudentAchievementDetailPdf(
        context: Context,
        student: StudentItem,
        scoresMap: Map<String, Map<String, ExamScoreValue>>,
        checksMap: Map<String, Map<String, Map<String, Boolean>>>,
        taftisyCurriculum: Map<String, List<String>> = CurriculumData.CURRICULUM,
        blangkoLogoPath: String? = null
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val marginX = 34f
        val contentW = pageWidth - marginX * 2f

        val curriculum = taftisyCurriculum[student.type].orEmpty()
        val praScore = scoresMap["pra"]?.get(student.id)
        val praChecks = checksMap["pra"]?.get(student.id).orEmpty()
        val utamaScore = scoresMap["utama"]?.get(student.id)
        val utamaChecks = checksMap["utama"]?.get(student.id).orEmpty()
        val remidiScore = scoresMap["remidi"]?.get(student.id)
        val remidiChecks = checksMap["remidi"]?.get(student.id).orEmpty()

        val needRemidiMuh = com.example.domain.DashboardAnalyticsEngine.isMuhafadzohRemidiParticipant(utamaScore?.bayan)
        val needRemidiTaf = com.example.domain.DashboardAnalyticsEngine.isTaftisyRemidiParticipant(student, utamaChecks, taftisyCurriculum)
        val isRemidiParticipant = needRemidiMuh || needRemidiTaf

        val remidiReasons = buildList {
            if (needRemidiMuh) {
                val b = utamaScore?.bayan?.trim()?.uppercase().orEmpty()
                add("Muhafadzoh Utama (${if (b == "R") "Rodi'" else "Ghoib"})")
            }
            if (needRemidiTaf) {
                val reason = if (utamaChecks.isEmpty()) "Ghoib" else "Naqish"
                add("Taftisy Utama ($reason)")
            }
        }

        val mergedRemidiChecks = utamaChecks.toMutableMap().apply {
            remidiChecks.forEach { (k, v) -> if (v) put(k, true) }
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B4F3A")
            textSize = 14.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 9.2f
            textAlign = Paint.Align.CENTER
        }
        val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 9.2f
        }
        val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.4f
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        val softBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
            style = Paint.Style.FILL
        }

        val genDate = SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale("id", "ID")).format(Date())
        val kopLogo = loadLogoBitmap(context, blangkoLogoPath)

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        if (kopLogo != null) {
            canvas.drawBitmap(kopLogo, null, RectF(marginX, 24f, marginX + 42f, 66f), null)
        }
        canvas.drawText("LAPORAN DETAIL PEROLEHAN SANTRI PUMPAKTAB", pageWidth / 2f + 12f, 40f, titlePaint)
        canvas.drawText("Rincian Lengkap Fase Pra, Fase Utama, dan Hasil Remidi", pageWidth / 2f + 12f, 54f, subPaint)
        canvas.drawText("Dicetak: $genDate", pageWidth / 2f + 12f, 66f, subPaint)

        val greenRule = Paint().apply { color = Color.parseColor("#0B4F3A"); strokeWidth = 2f }
        canvas.drawLine(marginX, 74f, pageWidth - marginX, 74f, greenRule)

        var y = 88f

        // Identity Box
        val idBoxH = 62f
        canvas.drawRoundRect(RectF(marginX, y, pageWidth - marginX, y + idBoxH), 10f, 10f, softBgPaint)
        canvas.drawRoundRect(RectF(marginX, y, pageWidth - marginX, y + idBoxH), 10f, 10f, borderPaint)
        val nameTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(student.name, marginX + 14f, y + 22f, nameTitlePaint)
        canvas.drawText(
            "ID Santri: ${student.id}   •   Kelas: ${student.classId}   •   Gender: ${student.gender}   •   Tipe Kurikulum: ${student.type}",
            marginX + 14f,
            y + 40f,
            labelPaint
        )
        val statusText = if (isRemidiParticipant) {
            "STATUS: PESERTA REMIDI — Wajib: ${remidiReasons.joinToString(" & ")}"
        } else {
            "STATUS: TUNTAS UJIAN UTAMA (Muhafadzoh & Taftisy Utama lulus)"
        }
        val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isRemidiParticipant) Color.parseColor("#B45309") else Color.parseColor("#047857")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(statusText.take(92), marginX + 14f, y + 54f, statusPaint)
        y += idBoxH + 14f

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 36f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                y = 36f
            }
        }

        fun drawPhaseSection(
            headerTitle: String,
            headerColorHex: String,
            scoreValue: ExamScoreValue?,
            checks: Map<String, Boolean>,
            treatEmptyAsGhoib: Boolean,
            emptySubtitle: String = "Belum dinilai"
        ) {
            val bayanRaw = scoreValue?.bayan?.trim()?.uppercase().orEmpty()
            val scoreRaw = scoreValue?.score?.trim().orEmpty()
            val bayanFull = when (bayanRaw) {
                "J" -> "Jayyid (J)"
                "M" -> "Mutawasit (M)"
                "R" -> "Rodi' (R)"
                "G" -> "Ghoib (G)"
                else -> if (treatEmptyAsGhoib) "Ghoib (Belum Ujian)" else emptySubtitle
            }
            val hafalanText = if (bayanRaw == "G" || scoreRaw.isBlank()) "-" else scoreRaw

            val checkedCount = curriculum.count { checks[it] == true }
            val missingBooks = curriculum.filter { checks[it] != true }
            val tafStatus = when {
                checks.isEmpty() -> if (treatEmptyAsGhoib) "Ghoib" else emptySubtitle
                curriculum.isNotEmpty() && checkedCount == curriculum.size -> "Tam"
                else -> "Naqish ($checkedCount/${curriculum.size})"
            }

            val kitabDetailStr = if (curriculum.isEmpty()) {
                "Tidak ada daftar kitab terdaftar untuk tipe ${student.type}."
            } else {
                curriculum.joinToString("   |   ") { book ->
                    val mark = if (checks[book] == true) "[✓]" else "[✕]"
                    "$mark $book"
                }
            }
            val kitabLayout = StaticLayout.Builder
                .obtain(kitabDetailStr, 0, kitabDetailStr.length, bodyPaint, (contentW - 28f).toInt().coerceAtLeast(200))
                .setLineSpacing(2f, 1.15f)
                .build()

            val missingLine = if (checks.isNotEmpty() && missingBooks.isNotEmpty()) {
                "Kitab kurang: ${missingBooks.joinToString(", ")}"
            } else ""
            val missingLayout = if (missingLine.isNotBlank()) {
                StaticLayout.Builder
                    .obtain(missingLine, 0, missingLine.length, boldPaint, (contentW - 28f).toInt().coerceAtLeast(200))
                    .build()
            } else null

            val headerH = 24f
            val bodyH = 66f + kitabLayout.height + (missingLayout?.height?.plus(8f) ?: 0f)
            val totalH = headerH + bodyH
            ensureSpace(totalH + 14f)

            val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(headerColorHex)
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(RectF(marginX, y, pageWidth - marginX, y + totalH), 10f, 10f, softBgPaint)
            canvas.drawRoundRect(RectF(marginX, y, pageWidth - marginX, y + headerH), 10f, 10f, headerBg)
            canvas.drawRect(marginX, y + headerH - 8f, pageWidth - marginX, y + headerH, headerBg)
            canvas.drawRoundRect(RectF(marginX, y, pageWidth - marginX, y + totalH), 10f, 10f, borderPaint)
            canvas.drawText(headerTitle, marginX + 12f, y + 16f, sectionTitlePaint)

            var cy = y + headerH + 18f
            canvas.drawText("Muhafadzoh :", marginX + 14f, cy, labelPaint)
            canvas.drawText("Hafalan $hafalanText  •  Al-Bayan: $bayanFull", marginX + 94f, cy, boldPaint)
            cy += 18f
            canvas.drawText("Taftisy Kitab :", marginX + 14f, cy, labelPaint)
            canvas.drawText(
                "Tuntas ${if (checks.isEmpty()) 0 else checkedCount}/${curriculum.size} kitab  •  Status: $tafStatus",
                marginX + 94f,
                cy,
                boldPaint
            )
            cy += 14f

            canvas.save()
            canvas.translate(marginX + 14f, cy)
            kitabLayout.draw(canvas)
            canvas.restore()
            cy += kitabLayout.height + 6f

            if (missingLayout != null) {
                val warnPaint = TextPaint(boldPaint).apply { color = Color.parseColor("#B91C1C") }
                val warnLayout = StaticLayout.Builder
                    .obtain(missingLine, 0, missingLine.length, warnPaint, (contentW - 28f).toInt().coerceAtLeast(200))
                    .build()
                canvas.save()
                canvas.translate(marginX + 14f, cy)
                warnLayout.draw(canvas)
                canvas.restore()
            }

            y += totalH + 12f
        }

        drawPhaseSection(
            headerTitle = "FASE PRA (Pra Muhafadzoh & Pra Taftisy)",
            headerColorHex = "#0369A1",
            scoreValue = praScore,
            checks = praChecks,
            treatEmptyAsGhoib = false
        )

        drawPhaseSection(
            headerTitle = "FASE UTAMA (Muhafadzoh & Taftisy Utama)",
            headerColorHex = "#0B4F3A",
            scoreValue = utamaScore,
            checks = utamaChecks,
            treatEmptyAsGhoib = true
        )

        drawPhaseSection(
            headerTitle = "HASIL REMIDI (Perbaikan Ujian Utama)",
            headerColorHex = "#B45309",
            scoreValue = remidiScore,
            checks = if (remidiChecks.isEmpty()) emptyMap() else mergedRemidiChecks,
            treatEmptyAsGhoib = false,
            emptySubtitle = if (isRemidiParticipant) "Belum ada catatan nilai remidi" else "Tidak perlu remidi"
        )

        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.2f
        }
        canvas.drawText(
            "Dokumen resmi hasil deteksi QR PUMPAKTAB • Peserta remidi mencakup santri Rodi' (R), Naqish, dan Ghoib pada Ujian Utama.",
            marginX,
            pageHeight - 22f,
            footPaint
        )

        kopLogo?.recycle()
        doc.finishPage(page)

        val safeName = student.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(26).ifBlank { student.id }
        val outFile = File(getExportsDir(context), "Perolehan_${safeName}_${System.currentTimeMillis()}.pdf")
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
    val missing: String,
    val praMuhafadzoh: String = "-",
    val praTaftisy: String = "-",
    val utamaMuhafadzoh: String = if (bayan == "Ghoib") "Ghoib" else "$hafalan ($bayan)",
    val utamaTaftisy: String = predikat,
    val remidiMuhafadzoh: String = "-",
    val remidiTaftisy: String = "-",
    val keterangan: String = missing
)
