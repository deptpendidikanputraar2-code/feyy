package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.core.PdfService
import com.example.data.local.LetterArchiveEntity
import com.example.data.local.LetterTemplateEntity
import com.example.data.local.RecipientReminderEntity
import com.example.domain.LetterFormatConfig
import com.example.domain.TemplateLayoutConfig
import com.example.domain.TemplateRenderMode
import com.example.ui.components.InAppPdfViewerDialog
import com.example.ui.components.PumpaktabCard
import com.example.ui.theme.LocalPumpaktabColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CorrespondenceScreen(
    templates: List<LetterTemplateEntity>,
    templateConfigs: Map<String, TemplateLayoutConfig>,
    archives: List<LetterArchiveEntity>,
    reminders: List<RecipientReminderEntity>,
    onImportPdfTemplate: (uri: Uri, name: String, category: String, numberPrefix: String, bodyPattern: String, reminderHours: Int, renderMode: String) -> Unit,
    onUpdateTemplate: (LetterTemplateEntity, TemplateLayoutConfig) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onCreateLetter: (
        letterNumber: String,
        title: String,
        category: String,
        direction: String,
        template: LetterTemplateEntity?,
        recipients: List<Triple<String, String, String>>,
        bodyContent: String,
        dueInDays: Int,
        reminderIntervalHours: Int,
        formatConfig: LetterFormatConfig,
        onPdfReady: (String, File) -> Unit
    ) -> Unit,
    onAcknowledgeRecipient: (RecipientReminderEntity) -> Unit,
    onSendManualReminder: (RecipientReminderEntity) -> Unit
) {
    val context = LocalContext.current
    var selectedSubTab by remember { mutableIntStateOf(0) }
    val subTabs = listOf("Arsip Surat", "Template PDF", "Buat & TTD")

    var viewerPayload by remember { mutableStateOf<Triple<String, File, String>?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = selectedSubTab,
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
        ) {
            subTabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedSubTab == idx,
                    onClick = { selectedSubTab = idx },
                    text = {
                        Text(
                            label,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    modifier = Modifier.testTag("surat_subtab_$idx")
                )
            }
        }

        when (selectedSubTab) {
            0 -> ArchiveAndReminderTab(
                archives = archives,
                reminders = reminders,
                onAcknowledgeRecipient = onAcknowledgeRecipient,
                onSendManualReminder = onSendManualReminder,
                onPreviewPdf = { title, file ->
                    viewerPayload = Triple(title, file, file.name)
                }
            )
            1 -> PdfTemplateTab(
                templates = templates,
                templateConfigs = templateConfigs,
                onImportPdfTemplate = onImportPdfTemplate,
                onUpdateTemplate = onUpdateTemplate,
                onDeleteTemplate = onDeleteTemplate,
                onPreviewPdf = { title, file ->
                    viewerPayload = Triple(title, file, file.name)
                }
            )
            else -> ComposeLetterTab(
                templates = templates,
                templateConfigs = templateConfigs,
                archiveCount = archives.size,
                onCreateLetter = { num, title, cat, dir, tpl, recs, body, days, hrs, fmt ->
                    onCreateLetter(num, title, cat, dir, tpl, recs, body, days, hrs, fmt) { readyTitle, readyFile ->
                        viewerPayload = Triple(readyTitle, readyFile, readyFile.name)
                    }
                    selectedSubTab = 0
                }
            )
        }
    }

    viewerPayload?.let { (docTitle, file, suggestedName) ->
        InAppPdfViewerDialog(
            title = docTitle,
            file = file,
            downloadFileName = suggestedName,
            onDismiss = { viewerPayload = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArchiveAndReminderTab(
    archives: List<LetterArchiveEntity>,
    reminders: List<RecipientReminderEntity>,
    onAcknowledgeRecipient: (RecipientReminderEntity) -> Unit,
    onSendManualReminder: (RecipientReminderEntity) -> Unit,
    onPreviewPdf: (String, File) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalPumpaktabColors.current
    var search by remember { mutableStateOf("") }
    var filterDir by remember { mutableStateOf("SEMUA") }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")) }

    val filteredArchives = remember(archives, search, filterDir) {
        archives.filter { item ->
            val dirMatch = filterDir == "SEMUA" || item.direction == filterDir
            val qMatch = search.isBlank() ||
                item.title.contains(search, true) ||
                item.letterNumber.contains(search, true) ||
                item.recipientsSummary.contains(search, true)
            dirMatch && qMatch
        }
    }

    val pendingReminders = remember(reminders) { reminders.filter { !it.acknowledged } }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PumpaktabCard(accentBorderColor = semantic.warning.copy(alpha = 0.45f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = semantic.warning)
                        Column {
                            Text("Pengingat Otomatis Penerima Dokumen", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${pendingReminders.size} penerima menunggu tindak lanjut/konfirmasi",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (pendingReminders.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        pendingReminders.take(8).forEach { rem ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(
                                            rem.recipientName,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Terkirim ${rem.reminderCount}x", style = MaterialTheme.typography.labelSmall, color = semantic.warning)
                                    }
                                    Text(
                                        "${rem.letterNumber} • ${rem.letterTitle}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onSendManualReminder(rem) },
                                            modifier = Modifier.weight(1f).height(44.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Ingatkan", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                        }
                                        Button(
                                            onClick = { onAcknowledgeRecipient(rem) },
                                            colors = ButtonDefaults.buttonColors(containerColor = semantic.success),
                                            modifier = Modifier.weight(1f).height(44.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Konfirmasi", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                PumpaktabCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Sistem Arsip Surat", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        placeholder = { Text("Cari nomor surat, perihal, atau penerima...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("archive_search_input"),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SEMUA", "KELUAR", "MASUK").forEach { dir ->
                            FilterChip(
                                selected = filterDir == dir,
                                onClick = { filterDir = dir },
                                label = { Text(dir, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
            }

            if (filteredArchives.isEmpty()) {
                item {
                    PumpaktabCard {
                        Text(
                            "Belum ada arsip surat. Unggah template PDF atau buat surat baru pada tab di atas.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredArchives, key = { it.id }) { letter ->
                    val statusColor = when (letter.status) {
                        "Selesai" -> semantic.success
                        "Menunggu Konfirmasi" -> semantic.warning
                        else -> MaterialTheme.colorScheme.primary
                    }
                    PumpaktabCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                letter.letterNumber,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(color = statusColor.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    letter.status,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    maxLines = 1
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(letter.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${letter.direction} • ${letter.category} • ${dateFmt.format(Date(letter.createdAt))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Penerima: ${letter.recipientsSummary.ifBlank { "-" }}", style = MaterialTheme.typography.bodyMedium)

                        val pdfFile = letter.generatedPdfPath?.let { File(it) }?.takeIf { it.exists() }
                        if (pdfFile != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onPreviewPdf(letter.title, pdfFile) },
                                    modifier = Modifier.weight(1f).height(44.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Lihat PDF", maxLines = 1, softWrap = false)
                                }
                                Button(
                                    onClick = { PdfService.sharePdfFile(context, pdfFile, "Bagikan Surat PDF") },
                                    modifier = Modifier.weight(1f).height(44.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Bagikan", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PdfTemplateTab(
    templates: List<LetterTemplateEntity>,
    templateConfigs: Map<String, TemplateLayoutConfig>,
    onImportPdfTemplate: (uri: Uri, name: String, category: String, numberPrefix: String, bodyPattern: String, reminderHours: Int, renderMode: String) -> Unit,
    onUpdateTemplate: (LetterTemplateEntity, TemplateLayoutConfig) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onPreviewPdf: (String, File) -> Unit
) {
    var tplName by remember { mutableStateOf("") }
    var tplCategory by remember { mutableStateOf("Undangan Ujian") }
    var numberPrefix by remember { mutableStateOf("01/PUMPAKTAB/MD-AR2") }
    var bodyPattern by remember {
        mutableStateOf(
            "Assalamu'alaikum Wr. Wb.\n\nDengan hormat, disampaikan kepada {{nama_penerima}} perihal {{perihal}} pada {{tanggal}}.\n\nMohon konfirmasi dan tindak lanjut sesuai jadwal panitia."
        )
    }
    var reminderHours by remember { mutableStateOf("24") }
    var selectedRenderMode by remember { mutableStateOf(TemplateRenderMode.KOP_DAN_TTD_PDF) }
    var catExpanded by remember { mutableStateOf(false) }
    var editingPair by remember { mutableStateOf<Pair<LetterTemplateEntity, TemplateLayoutConfig>?>(null) }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportPdfTemplate(
                uri,
                tplName,
                tplCategory,
                numberPrefix,
                bodyPattern,
                reminderHours.toIntOrNull() ?: 24,
                selectedRenderMode
            )
            tplName = ""
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PumpaktabCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Unggah PDF Patokan & Template Surat", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Kop surat & area TTD dari PDF Anda diambil jernih 100% tanpa bertumpuk dengan isi surat lama.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = tplName,
                        onValueChange = { tplName = it },
                        label = { Text("Nama Template Surat (mis. Surat Tugas Pengawas)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("template_name_input"),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
                        OutlinedTextField(
                            value = tplCategory,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Kategori Surat") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            shape = RoundedCornerShape(14.dp)
                        )
                        ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                            listOf("Undangan Ujian", "Surat Tugas", "Pemberitahuan Wali", "Surat Keterangan", "Edaran Panitia").forEach { cat ->
                                DropdownMenuItem(text = { Text(cat) }, onClick = { tplCategory = cat; catExpanded = false })
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = numberPrefix,
                            onValueChange = { numberPrefix = it },
                            label = { Text("Format Nomor") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = reminderHours,
                            onValueChange = { reminderHours = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Pengingat (Jam)") },
                            singleLine = true,
                            modifier = Modifier.weight(0.9f),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Mode Pengambilan Format PDF:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TemplateRenderMode.ALL.filter { it.first != TemplateRenderMode.STANDAR_APP }.forEach { (modeId, label) ->
                            FilterChip(
                                selected = selectedRenderMode == modeId,
                                onClick = { selectedRenderMode = modeId },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = bodyPattern,
                        onValueChange = { bodyPattern = it },
                        label = { Text("Patokan Isi ({{nama_penerima}}, {{perihal}}, {{tanggal}}, {{tempat}})") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("upload_pdf_template_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pilih Berkas PDF Template", maxLines = 1, softWrap = false)
                    }
                }
            }

            items(templates, key = { it.id }) { tpl ->
                val cfg = templateConfigs[tpl.id] ?: TemplateLayoutConfig(templateId = tpl.id)
                PumpaktabCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        if (File(tpl.thumbnailPath).exists()) {
                            AsyncImage(
                                model = File(tpl.thumbnailPath),
                                contentDescription = "Pratinjau ${tpl.name}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(width = 68.dp, height = 96.dp).clip(RoundedCornerShape(10.dp))
                            )
                        } else {
                            Surface(
                                modifier = Modifier.size(width = 68.dp, height = 96.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.padding(18.dp))
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(tpl.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${tpl.category} • ${tpl.pageCount} halaman", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text("Mode: ${TemplateRenderMode.labelFor(cfg.renderMode)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text(
                                "Kop ${(cfg.headerHeightFraction * 100).roundToInt()}% • TTD ${(cfg.footerHeightFraction * 100).roundToInt()}% • Margin ${cfg.horizontalMarginPt.roundToInt()}pt",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text("Prefix: ${tpl.numberPrefix}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    onClick = { editingPair = tpl to cfg },
                                    modifier = Modifier.height(38.dp).testTag("edit_template_${tpl.id}"),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Ubah Patokan", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val f = File(tpl.localPdfPath)
                                        if (f.exists()) onPreviewPdf(tpl.name, f)
                                    },
                                    modifier = Modifier.height(38.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp)
                                ) {
                                    Text("Lihat PDF", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                }
                                IconButton(
                                    onClick = { onDeleteTemplate(tpl.id) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Hapus Template", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingPair?.let { (tpl, cfg) ->
        EditTemplatePatokanDialog(
            template = tpl,
            initialConfig = cfg,
            onSave = { updatedTpl, updatedCfg ->
                onUpdateTemplate(updatedTpl, updatedCfg)
                editingPair = null
            },
            onDismiss = { editingPair = null }
        )
    }
}

@Composable
private fun TemplateCropPreviewAndSliders(
    template: LetterTemplateEntity,
    headerFrac: Float,
    onHeaderFracChange: (Float) -> Unit,
    footerFrac: Float,
    onFooterFracChange: (Float) -> Unit,
    marginPt: Float,
    onMarginPtChange: (Float) -> Unit,
    showTtdArea: Boolean = true
) {
    val context = LocalContext.current
    val thumbAspect = remember(template.thumbnailPath) {
        if (File(template.thumbnailPath).exists()) {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(template.thumbnailPath, opts)
            if (opts.outWidth > 0 && opts.outHeight > 0) {
                opts.outWidth.toFloat() / opts.outHeight.toFloat()
            } else 595f / 842f
        } else 595f / 842f
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (File(template.thumbnailPath).exists()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pratinjau Batas Kop & TTD:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                OutlinedButton(
                    onClick = {
                        val (autoH, autoF) = PdfService.detectTemplateCropFractions(template.localPdfPath)
                        onHeaderFracChange(autoH)
                        onFooterFracChange(autoF)
                        Toast.makeText(
                            context,
                            "Otomatis disetel: Kop ${(autoH * 100).roundToInt()}% • TTD ${(autoF * 100).roundToInt()}%",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Deteksi Otomatis", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 240.dp)
                    .fillMaxWidth(0.74f)
                    .aspectRatio(thumbAspect)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                AsyncImage(
                    model = File(template.thumbnailPath),
                    contentDescription = "Preview Potongan Kop & TTD",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val kopH = h * headerFrac
                    val footerH = if (showTtdArea) h * footerFrac else 0f
                    val footerTop = h - footerH

                    // Clean white overlay on middle area so user sees old text will be wiped!
                    drawRect(
                        color = Color.White.copy(alpha = 0.70f),
                        topLeft = Offset(0f, kopH),
                        size = Size(w, (footerTop - kopH).coerceAtLeast(0f))
                    )

                    // Top Kop band
                    drawRect(
                        color = Color(0xFF10B981).copy(alpha = 0.24f),
                        topLeft = Offset.Zero,
                        size = Size(w, kopH)
                    )
                    drawLine(
                        color = Color(0xFF059669),
                        start = Offset(0f, kopH),
                        end = Offset(w, kopH),
                        strokeWidth = 2.dp.toPx()
                    )

                    if (showTtdArea) {
                        drawRect(
                            color = Color(0xFF0EA5E9).copy(alpha = 0.22f),
                            topLeft = Offset(0f, footerTop),
                            size = Size(w, footerH)
                        )
                        drawLine(
                            color = Color(0xFF0284C7),
                            start = Offset(0f, footerTop),
                            end = Offset(w, footerTop),
                            strokeWidth = 2.dp.toPx()
                        )
                    }

                    // Margin guides
                    val marginPx = (marginPt / 595f) * w
                    drawLine(
                        color = Color(0xFFF59E0B),
                        start = Offset(marginPx, kopH),
                        end = Offset(marginPx, footerTop),
                        strokeWidth = 1.5.dp.toPx()
                    )
                    drawLine(
                        color = Color(0xFFF59E0B),
                        start = Offset(w - marginPx, kopH),
                        end = Offset(w - marginPx, footerTop),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
            }
            Text(
                "Hijau = Kop Atas • Putih Pudar = Teks Lama Dihapus • Biru = Area TTD Bawah (Pastikan tidak memotong tanda tangan!)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Batas Kop Atas: ${(headerFrac * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { onHeaderFracChange((headerFrac - 0.01f).coerceIn(0.05f, 0.45f)) },
                        modifier = Modifier.size(32.dp)
                    ) { Icon(Icons.Default.Remove, contentDescription = "Kurangi Kop", modifier = Modifier.size(16.dp)) }
                    IconButton(
                        onClick = { onHeaderFracChange((headerFrac + 0.01f).coerceIn(0.05f, 0.45f)) },
                        modifier = Modifier.size(32.dp)
                    ) { Icon(Icons.Default.Add, contentDescription = "Tambah Kop", modifier = Modifier.size(16.dp)) }
                }
            }
            Slider(value = headerFrac, onValueChange = onHeaderFracChange, valueRange = 0.05f..0.45f)
        }

        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Area TTD Bawah: ${(footerFrac * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { onFooterFracChange((footerFrac - 0.01f).coerceIn(0.06f, 0.45f)) },
                        modifier = Modifier.size(32.dp)
                    ) { Icon(Icons.Default.Remove, contentDescription = "Kurangi TTD", modifier = Modifier.size(16.dp)) }
                    IconButton(
                        onClick = { onFooterFracChange((footerFrac + 0.01f).coerceIn(0.06f, 0.45f)) },
                        modifier = Modifier.size(32.dp)
                    ) { Icon(Icons.Default.Add, contentDescription = "Tambah TTD", modifier = Modifier.size(16.dp)) }
                }
            }
            Slider(value = footerFrac, onValueChange = onFooterFracChange, valueRange = 0.06f..0.45f)
        }

        Column {
            Text("Margin Kiri/Kanan Isi Surat: ${marginPt.roundToInt()} pt", style = MaterialTheme.typography.labelMedium)
            Slider(value = marginPt, onValueChange = onMarginPtChange, valueRange = 24f..90f)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditTemplatePatokanDialog(
    template: LetterTemplateEntity,
    initialConfig: TemplateLayoutConfig,
    onSave: (LetterTemplateEntity, TemplateLayoutConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(template.name) }
    var category by remember { mutableStateOf(template.category) }
    var numberPrefix by remember { mutableStateOf(template.numberPrefix) }
    var reminderHours by remember { mutableStateOf(template.defaultReminderHours.toString()) }
    var bodyPattern by remember { mutableStateOf(template.bodyPattern) }

    var renderMode by remember { mutableStateOf(initialConfig.renderMode) }
    var headerFrac by remember { mutableFloatStateOf(initialConfig.headerHeightFraction) }
    var footerFrac by remember { mutableFloatStateOf(initialConfig.footerHeightFraction) }
    var marginPt by remember { mutableFloatStateOf(initialConfig.horizontalMarginPt) }
    var defaultCity by remember { mutableStateOf(initialConfig.defaultCity) }
    var defaultAlign by remember { mutableStateOf(initialConfig.defaultTextAlign) }
    var defaultFontPt by remember { mutableFloatStateOf(initialConfig.defaultFontSizePt) }
    var defaultLineSpacing by remember { mutableFloatStateOf(initialConfig.defaultLineSpacing) }
    var useSerif by remember { mutableStateOf(initialConfig.useSerifFont) }
    var defaultDatePos by remember { mutableStateOf(initialConfig.defaultDatePosition) }
    var defaultSigTitlePos by remember { mutableStateOf(initialConfig.defaultSignatureTitlePosition) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ubah Patokan & Tata Letak PDF", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Pastikan garis hijau tepat di bawah Kop & garis biru di atas tanda tangan.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup")
                    }
                }

                TemplateCropPreviewAndSliders(
                    template = template,
                    headerFrac = headerFrac,
                    onHeaderFracChange = { headerFrac = it },
                    footerFrac = footerFrac,
                    onFooterFracChange = { footerFrac = it },
                    marginPt = marginPt,
                    onMarginPtChange = { marginPt = it },
                    showTtdArea = renderMode != TemplateRenderMode.KOP_PDF_SAJA && renderMode != TemplateRenderMode.STANDAR_APP
                )

                Text("Mode Template PDF", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TemplateRenderMode.ALL.forEach { (id, lbl) ->
                        FilterChip(
                            selected = renderMode == id,
                            onClick = { renderMode = id },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                        )
                    }
                }

                Text("Posisi Tanggal & Jabatan TTD:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "BOTTOM_RIGHT" to "Tgl: Bawah Kanan",
                        "TOP_RIGHT" to "Tgl: Atas Kanan",
                        "NONE" to "Tanpa Tgl"
                    ).forEach { (id, lbl) ->
                        FilterChip(
                            selected = defaultDatePos == id,
                            onClick = { defaultDatePos = id },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    listOf(
                        "BELOW_NAME" to "Jabatan Bawah Nama",
                        "ABOVE_SIG" to "Jabatan Atas TTD"
                    ).forEach { (id, lbl) ->
                        FilterChip(
                            selected = defaultSigTitlePos == id,
                            onClick = { defaultSigTitlePos = id },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Patokan Template") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Kategori") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = defaultCity,
                        onValueChange = { defaultCity = it },
                        label = { Text("Kota Default") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = numberPrefix,
                        onValueChange = { numberPrefix = it },
                        label = { Text("Format Nomor") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = reminderHours,
                        onValueChange = { reminderHours = it.filter { c -> c.isDigit() } },
                        label = { Text("Pengingat (Jam)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                Text("Format Penulisan Baku:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LEFT" to "Rata Kiri", "JUSTIFY" to "Rata Kanan-Kiri", "CENTER" to "Tengah").forEach { (id, lbl) ->
                        FilterChip(
                            selected = defaultAlign == id,
                            onClick = { defaultAlign = id },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    FilterChip(
                        selected = useSerif,
                        onClick = { useSerif = !useSerif },
                        label = { Text(if (useSerif) "Font: Resmi (Serif)" else "Font: Modern (Sans)", style = MaterialTheme.typography.labelSmall) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ukuran: ${defaultFontPt.roundToInt()} pt", style = MaterialTheme.typography.labelSmall)
                        Slider(value = defaultFontPt, onValueChange = { defaultFontPt = it }, valueRange = 9f..14f)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Spasi: ${String.format(Locale.US, "%.2f", defaultLineSpacing)}x", style = MaterialTheme.typography.labelSmall)
                        Slider(value = defaultLineSpacing, onValueChange = { defaultLineSpacing = it }, valueRange = 1.0f..1.75f)
                    }
                }

                OutlinedTextField(
                    value = bodyPattern,
                    onValueChange = { bodyPattern = it },
                    label = { Text("Patokan Isi Surat") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Button(
                    onClick = {
                        val updatedTpl = template.copy(
                            name = name.trim().ifBlank { template.name },
                            category = category.trim().ifBlank { template.category },
                            numberPrefix = numberPrefix.trim().ifBlank { template.numberPrefix },
                            defaultReminderHours = (reminderHours.toIntOrNull() ?: template.defaultReminderHours).coerceIn(1, 168),
                            bodyPattern = bodyPattern
                        )
                        val updatedCfg = initialConfig.copy(
                            templateId = template.id,
                            renderMode = renderMode,
                            headerHeightFraction = headerFrac,
                            footerHeightFraction = footerFrac,
                            horizontalMarginPt = marginPt,
                            defaultCity = defaultCity.trim().ifBlank { "Gondanglegi" },
                            defaultTextAlign = defaultAlign,
                            defaultFontSizePt = defaultFontPt,
                            defaultLineSpacing = defaultLineSpacing,
                            useSerifFont = useSerif,
                            defaultDatePosition = defaultDatePos,
                            defaultSignatureTitlePosition = defaultSigTitlePos
                        )
                        onSave(updatedTpl, updatedCfg)
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_template_patokan_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Simpan Perubahan Patokan", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ComposeLetterTab(
    templates: List<LetterTemplateEntity>,
    templateConfigs: Map<String, TemplateLayoutConfig>,
    archiveCount: Int,
    onCreateLetter: (
        letterNumber: String,
        title: String,
        category: String,
        direction: String,
        template: LetterTemplateEntity?,
        recipients: List<Triple<String, String, String>>,
        bodyContent: String,
        dueInDays: Int,
        reminderIntervalHours: Int,
        formatConfig: LetterFormatConfig
    ) -> Unit
) {
    val context = LocalContext.current
    var selectedTemplate by remember(templates) { mutableStateOf(templates.firstOrNull()) }
    var tplDropdownOpen by remember { mutableStateOf(false) }

    val selectedTplConfig = remember(selectedTemplate, templateConfigs) {
        selectedTemplate?.id?.let { templateConfigs[it] }
    }

    val defaultNum = remember(selectedTemplate, archiveCount) {
        val prefix = selectedTemplate?.numberPrefix ?: "01/PUMPAKTAB/MD-AR2"
        val seq = (archiveCount + 1).toString().padStart(3, '0')
        "$seq/$prefix"
    }
    val todayFormatted = remember { SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID")).format(Date()) }

    var letterNumber by remember(defaultNum) { mutableStateOf(defaultNum) }
    var title by remember { mutableStateOf("") }
    var category by remember(selectedTemplate) { mutableStateOf(selectedTemplate?.category ?: "Undangan Ujian") }
    var direction by remember { mutableStateOf("KELUAR") }
    var recipientsRaw by remember { mutableStateOf("Ketua MPP Putri") }
    var bodyContent by remember(selectedTemplate) {
        mutableStateOf(
            selectedTemplate?.bodyPattern
                ?: "Assalamu'alaikum Wr. Wb.\n\nDengan hormat, disampaikan kepada {{nama_penerima}} perihal {{perihal}} pada {{tanggal}}.\n\nAtas perhatian dan kerjasamanya disampaikan terima kasih."
        )
    }
    var dueDays by remember { mutableStateOf("3") }
    var reminderHours by remember(selectedTemplate) {
        mutableStateOf((selectedTemplate?.defaultReminderHours ?: 24).toString())
    }

    // Format penulisan, tanggal pembuatan, kota, lampiran & TTD
    var placeText by remember(selectedTplConfig) { mutableStateOf(selectedTplConfig?.defaultCity ?: "Gondanglegi") }
    var letterDateText by remember { mutableStateOf(todayFormatted) }
    var showDatePicker by remember { mutableStateOf(false) }
    var attachmentText by remember { mutableStateOf("-") }
    var showMetadataBlock by remember { mutableStateOf(true) }
    var datePosition by remember(selectedTplConfig) { mutableStateOf(selectedTplConfig?.defaultDatePosition ?: "BOTTOM_RIGHT") }

    var textAlign by remember(selectedTplConfig) { mutableStateOf(selectedTplConfig?.defaultTextAlign ?: "JUSTIFY") }
    var fontSizePt by remember(selectedTplConfig) { mutableFloatStateOf(selectedTplConfig?.defaultFontSizePt ?: 11f) }
    var lineSpacing by remember(selectedTplConfig) { mutableFloatStateOf(selectedTplConfig?.defaultLineSpacing ?: 1.25f) }
    var useSerifFont by remember(selectedTplConfig) { mutableStateOf(selectedTplConfig?.useSerifFont ?: true) }
    var renderModeOverride by remember(selectedTplConfig) { mutableStateOf<String?>(null) }
    var headerFracOverride by remember(selectedTplConfig) { mutableFloatStateOf(selectedTplConfig?.headerHeightFraction ?: 0.135f) }
    var footerFracOverride by remember(selectedTplConfig) { mutableFloatStateOf(selectedTplConfig?.footerHeightFraction ?: 0.30f) }
    var marginOverride by remember(selectedTplConfig) { mutableFloatStateOf(selectedTplConfig?.horizontalMarginPt ?: 54f) }
    var showFormatPanel by remember { mutableStateOf(true) }

    var signatureMode by remember { mutableStateOf("TEMPLATE_ORIGINAL") }
    var sigTitlePosition by remember(selectedTplConfig) { mutableStateOf(selectedTplConfig?.defaultSignatureTitlePosition ?: "BELOW_NAME") }
    var signer1Name by remember { mutableStateOf("Ust. Feriyanto") }
    var signer1Title by remember { mutableStateOf("Ketua Dewan Harian") }
    var signer1SigPath by remember { mutableStateOf("") }
    var signer2Name by remember { mutableStateOf("Ust. Bagus Chandra") }
    var signer2Title by remember { mutableStateOf("Sekretaris Umum") }
    var signer2SigPath by remember { mutableStateOf("") }
    var activeSignatureSlot by remember { mutableIntStateOf(0) } // 1 or 2 when pad open

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PumpaktabCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.MailOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Buat Surat Otomatis, Format & TTD", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    ExposedDropdownMenuBox(expanded = tplDropdownOpen, onExpandedChange = { tplDropdownOpen = !tplDropdownOpen }) {
                        OutlinedTextField(
                            value = selectedTemplate?.name ?: "Standar Kop Madrasah (Tanpa Template PDF)",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Patokan Template PDF") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = tplDropdownOpen) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            shape = RoundedCornerShape(14.dp)
                        )
                        ExposedDropdownMenu(expanded = tplDropdownOpen, onDismissRequest = { tplDropdownOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Standar Kop Madrasah (Tanpa Template)") },
                                onClick = { selectedTemplate = null; tplDropdownOpen = false }
                            )
                            templates.forEach { tpl ->
                                DropdownMenuItem(
                                    text = { Text("${tpl.name} (${tpl.category})") },
                                    onClick = { selectedTemplate = tpl; tplDropdownOpen = false }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("KELUAR", "MASUK").forEach { dir ->
                            FilterChip(
                                selected = direction == dir,
                                onClick = { direction = dir },
                                label = { Text("Surat $dir", maxLines = 1) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = placeText,
                            onValueChange = { placeText = it },
                            label = { Text("Tempat Pembuatan") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = letterDateText,
                            onValueChange = { letterDateText = it },
                            label = { Text("Tanggal Surat") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(onClick = { showDatePicker = true }) {
                                    Icon(Icons.Default.CalendarToday, contentDescription = "Pilih Tanggal Surat")
                                }
                            },
                            modifier = Modifier.weight(1.25f).testTag("compose_letter_date"),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = letterNumber,
                            onValueChange = { letterNumber = it },
                            label = { Text("Nomor Surat Otomatis") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = attachmentText,
                            onValueChange = { attachmentText = it },
                            label = { Text("Lampiran") },
                            singleLine = true,
                            modifier = Modifier.weight(0.8f),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Perihal / Judul Surat") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("compose_letter_title"),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = recipientsRaw,
                        onValueChange = { recipientsRaw = it },
                        label = { Text("Kepada Yth. (pisahkan koma atau baris baru)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dueDays,
                            onValueChange = { dueDays = it.filter { c -> c.isDigit() } },
                            label = { Text("Tenggat (Hari)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = reminderHours,
                            onValueChange = { reminderHours = it.filter { c -> c.isDigit() } },
                            label = { Text("Pengingat (Jam)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = bodyContent,
                        onValueChange = { bodyContent = it },
                        label = { Text("Isi Surat (Bisa pakai {{nama_penerima}}, {{perihal}}, {{tanggal}}, {{tempat}})") },
                        minLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            // Format Penulisan & Tata Letak Panel
            item {
                PumpaktabCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Format Penulisan & Tata Letak", style = MaterialTheme.typography.titleMedium)
                        }
                        IconButton(onClick = { showFormatPanel = !showFormatPanel }) {
                            Icon(if (showFormatPanel) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = "Toggle Format")
                        }
                    }

                    AnimatedVisibility(visible = showFormatPanel) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Sertakan Blok Nomor / Lampiran / Perihal", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = showMetadataBlock, onCheckedChange = { showMetadataBlock = it })
                            }

                            Text("Posisi Tanggal Pembuatan Surat:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    "BOTTOM_RIGHT" to "Bawah Kanan (Di Atas TTD)",
                                    "TOP_RIGHT" to "Atas Kanan (Sejajar Nomor)",
                                    "NONE" to "Tanpa Tanggal"
                                ).forEach { (id, lbl) ->
                                    FilterChip(
                                        selected = datePosition == id,
                                        onClick = { datePosition = id },
                                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }

                            Text("Perataan Teks & Jenis Font:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = textAlign == "LEFT",
                                    onClick = { textAlign = "LEFT" },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.FormatAlignLeft, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text("Kiri", style = MaterialTheme.typography.labelSmall) }
                                )
                                FilterChip(
                                    selected = textAlign == "JUSTIFY",
                                    onClick = { textAlign = "JUSTIFY" },
                                    leadingIcon = { Icon(Icons.Default.FormatAlignJustify, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text("Rata Kanan-Kiri", style = MaterialTheme.typography.labelSmall) }
                                )
                                FilterChip(
                                    selected = textAlign == "CENTER",
                                    onClick = { textAlign = "CENTER" },
                                    leadingIcon = { Icon(Icons.Default.FormatAlignCenter, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text("Tengah", style = MaterialTheme.typography.labelSmall) }
                                )
                                FilterChip(
                                    selected = useSerifFont,
                                    onClick = { useSerifFont = true },
                                    label = { Text("Resmi (Serif)", style = MaterialTheme.typography.labelSmall) }
                                )
                                FilterChip(
                                    selected = !useSerifFont,
                                    onClick = { useSerifFont = false },
                                    label = { Text("Modern (Sans)", style = MaterialTheme.typography.labelSmall) }
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Ukuran Font: ${fontSizePt.roundToInt()} pt", style = MaterialTheme.typography.labelSmall)
                                    Slider(value = fontSizePt, onValueChange = { fontSizePt = it }, valueRange = 9f..14f)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Spasi Baris: ${String.format(Locale.US, "%.2f", lineSpacing)}x", style = MaterialTheme.typography.labelSmall)
                                    Slider(value = lineSpacing, onValueChange = { lineSpacing = it }, valueRange = 1.0f..1.75f)
                                }
                            }

                            if (selectedTemplate != null) {
                                val effectiveMode = renderModeOverride ?: selectedTplConfig?.renderMode ?: TemplateRenderMode.KOP_DAN_TTD_PDF
                                Text("Sesuaikan Mode Template untuk Surat Ini:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(
                                        selected = renderModeOverride == null,
                                        onClick = { renderModeOverride = null },
                                        label = { Text("Ikut Patokan", style = MaterialTheme.typography.labelSmall) }
                                    )
                                    TemplateRenderMode.ALL.forEach { (id, lbl) ->
                                        FilterChip(
                                            selected = renderModeOverride == id,
                                            onClick = { renderModeOverride = id },
                                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                                TemplateCropPreviewAndSliders(
                                    template = selectedTemplate!!,
                                    headerFrac = headerFracOverride,
                                    onHeaderFracChange = { headerFracOverride = it },
                                    footerFrac = footerFracOverride,
                                    onFooterFracChange = { footerFracOverride = it },
                                    marginPt = marginOverride,
                                    onMarginPtChange = { marginOverride = it },
                                    showTtdArea = signatureMode == "TEMPLATE_ORIGINAL" &&
                                        effectiveMode != TemplateRenderMode.KOP_PDF_SAJA &&
                                        effectiveMode != TemplateRenderMode.STANDAR_APP
                                )
                            }
                        }
                    }
                }
            }

            // Digital Signature Panel
            item {
                PumpaktabCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Draw, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Tanda Tangan (TTD) di Surat", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Pilih pakai TTD bawaan PDF template atau gambar TTD digital langsung di APK.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "TEMPLATE_ORIGINAL" to "Ikut TTD PDF Asli",
                            "IN_APP_SINGLE" to "1 TTD Digital APK",
                            "IN_APP_DOUBLE" to "2 TTD Digital APK",
                            "TANPA_TTD" to "Tanpa TTD"
                        ).forEach { (id, lbl) ->
                            FilterChip(
                                selected = signatureMode == id,
                                onClick = { signatureMode = id },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                modifier = Modifier.testTag("sig_mode_$id")
                            )
                        }
                    }

                    if (signatureMode == "IN_APP_SINGLE" || signatureMode == "IN_APP_DOUBLE") {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Tata Letak Jabatan TTD:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "BELOW_NAME" to "Jabatan Bawah Nama (Miring)",
                                "ABOVE_SIG" to "Jabatan Atas TTD"
                            ).forEach { (id, lbl) ->
                                FilterChip(
                                    selected = sigTitlePosition == id,
                                    onClick = { sigTitlePosition = id },
                                    label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        SignerConfigBlock(
                            label = if (signatureMode == "IN_APP_DOUBLE") "Penandatangan 1 (Kiri)" else "Penandatangan Surat",
                            title = signer1Title,
                            onTitleChange = { signer1Title = it },
                            name = signer1Name,
                            onNameChange = { signer1Name = it },
                            sigPath = signer1SigPath,
                            buttonTestTag = "draw_signature_1_btn",
                            onDrawClick = { activeSignatureSlot = 1 },
                            onClearSig = { signer1SigPath = "" }
                        )
                    }
                    if (signatureMode == "IN_APP_DOUBLE") {
                        Spacer(modifier = Modifier.height(10.dp))
                        SignerConfigBlock(
                            label = "Penandatangan 2 (Kanan)",
                            title = signer2Title,
                            onTitleChange = { signer2Title = it },
                            name = signer2Name,
                            onNameChange = { signer2Name = it },
                            sigPath = signer2SigPath,
                            buttonTestTag = "draw_signature_2_btn",
                            onDrawClick = { activeSignatureSlot = 2 },
                            onClearSig = { signer2SigPath = "" }
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        val parsedRecipients = recipientsRaw
                            .split(Regex("[,\\n]+"))
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .map { raw ->
                                val name = raw.substringBefore("(").trim()
                                val roleOrClass = raw.substringAfter("(", "").substringBefore(")").ifBlank { "Penerima" }
                                Triple(name, roleOrClass, "")
                            }
                        val formatCfg = LetterFormatConfig(
                            placeText = placeText,
                            letterDateText = letterDateText,
                            attachmentText = attachmentText,
                            showMetadataBlock = showMetadataBlock,
                            datePosition = datePosition,
                            textAlign = textAlign,
                            fontSizePt = fontSizePt,
                            lineSpacingMult = lineSpacing,
                            useSerifFont = useSerifFont,
                            renderModeOverride = renderModeOverride,
                            headerHeightFractionOverride = if (selectedTemplate != null) headerFracOverride else null,
                            footerHeightFractionOverride = if (selectedTemplate != null) footerFracOverride else null,
                            horizontalMarginPtOverride = if (selectedTemplate != null) marginOverride else null,
                            signatureMode = signatureMode,
                            signatureTitlePosition = sigTitlePosition,
                            signer1Name = signer1Name,
                            signer1Title = signer1Title,
                            signer1SignaturePath = signer1SigPath,
                            signer2Name = signer2Name,
                            signer2Title = signer2Title,
                            signer2SignaturePath = signer2SigPath
                        )
                        onCreateLetter(
                            letterNumber,
                            title.ifBlank { "Surat Resmi PUMPAKTAB" },
                            category,
                            direction,
                            selectedTemplate,
                            parsedRecipients,
                            bodyContent,
                            dueDays.toIntOrNull() ?: 3,
                            reminderHours.toIntOrNull() ?: 24,
                            formatCfg
                        )
                    },
                    enabled = letterNumber.isNotBlank() && bodyContent.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("create_archive_letter_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Cetak PDF, Arsipkan & Aktifkan Pengingat", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            letterDateText = SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID")).format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (activeSignatureSlot > 0) {
        SignaturePadDialog(
            title = if (activeSignatureSlot == 1) "Gambar Tanda Tangan 1" else "Gambar Tanda Tangan 2",
            onSaveBitmap = { bmp ->
                val savedPath = PdfService.saveSignatureBitmap(context, bmp, "slot_$activeSignatureSlot")
                bmp.recycle()
                if (activeSignatureSlot == 1) signer1SigPath = savedPath else signer2SigPath = savedPath
                activeSignatureSlot = 0
                Toast.makeText(context, "Tanda tangan digital disimpan!", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { activeSignatureSlot = 0 }
        )
    }
}

@Composable
private fun SignerConfigBlock(
    label: String,
    title: String,
    onTitleChange: (String) -> Unit,
    name: String,
    onNameChange: (String) -> Unit,
    sigPath: String,
    buttonTestTag: String,
    onDrawClick: () -> Unit,
    onClearSig: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    label = { Text("Jabatan") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = { Text("Nama Terang") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (sigPath.isNotBlank() && File(sigPath).exists()) {
                    Surface(
                        modifier = Modifier.size(width = 86.dp, height = 44.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color.LightGray)
                    ) {
                        AsyncImage(
                            model = File(sigPath),
                            contentDescription = "TTD Digital",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(3.dp)
                        )
                    }
                    IconButton(onClick = onClearSig) {
                        Icon(Icons.Default.Delete, contentDescription = "Hapus TTD", tint = MaterialTheme.colorScheme.error)
                    }
                }
                OutlinedButton(
                    onClick = onDrawClick,
                    modifier = Modifier.weight(1f).height(44.dp).testTag(buttonTestTag),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (sigPath.isBlank()) "Gambar TTD di Layar" else "Ubah TTD", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

private data class SignatureStroke(
    val points: List<Offset>,
    val colorInt: Int
)

@Composable
private fun SignaturePadDialog(
    title: String,
    onSaveBitmap: (Bitmap) -> Unit,
    onDismiss: () -> Unit
) {
    val strokes = remember { mutableStateListOf<SignatureStroke>() }
    val currentPoints = remember { mutableStateListOf<Offset>() }
    var canvasSize by remember { mutableStateOf(IntSize(600, 320)) }
    var useBlueInk by remember { mutableStateOf(false) }

    val activeColorInt = if (useBlueInk) android.graphics.Color.parseColor("#0F3B82") else android.graphics.Color.parseColor("#0F172A")
    val activeComposeColor = Color(activeColorInt)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !useBlueInk,
                        onClick = { useBlueInk = false },
                        label = { Text("Tinta Hitam", style = MaterialTheme.typography.labelSmall) }
                    )
                    FilterChip(
                        selected = useBlueInk,
                        onClick = { useBlueInk = true },
                        label = { Text("Tinta Biru", style = MaterialTheme.typography.labelSmall) }
                    )
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { canvasSize = it }
                            .pointerInput(useBlueInk) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        currentPoints.clear()
                                        currentPoints.add(offset)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        currentPoints.add(change.position)
                                    },
                                    onDragEnd = {
                                        if (currentPoints.isNotEmpty()) {
                                            strokes.add(SignatureStroke(currentPoints.toList(), activeColorInt))
                                            currentPoints.clear()
                                        }
                                    },
                                    onDragCancel = {
                                        currentPoints.clear()
                                    }
                                )
                            }
                    ) {
                        // Subtle baseline guide
                        drawLine(
                            color = Color(0xFFE2E8F0),
                            start = Offset(24f, size.height * 0.78f),
                            end = Offset(size.width - 24f, size.height * 0.78f),
                            strokeWidth = 1.5.dp.toPx()
                        )

                        fun drawStrokeList(pts: List<Offset>, color: Color) {
                            if (pts.isEmpty()) return
                            val path = Path().apply {
                                moveTo(pts.first().x, pts.first().y)
                                for (i in 1 until pts.size) {
                                    lineTo(pts[i].x, pts[i].y)
                                }
                            }
                            drawPath(
                                path = path,
                                color = color,
                                style = Stroke(
                                    width = 4.2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }

                        strokes.forEach { st -> drawStrokeList(st.points, Color(st.colorInt)) }
                        if (currentPoints.isNotEmpty()) {
                            drawStrokeList(currentPoints, activeComposeColor)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                        enabled = strokes.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Undo", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = { strokes.clear(); currentPoints.clear() },
                        enabled = strokes.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Bersihkan", maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = {
                            val w = canvasSize.width.coerceAtLeast(300)
                            val h = canvasSize.height.coerceAtLeast(160)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            val androidCanvas = android.graphics.Canvas(bmp)
                            strokes.forEach { st ->
                                if (st.points.isNotEmpty()) {
                                    val p = AndroidPath().apply {
                                        moveTo(st.points.first().x, st.points.first().y)
                                        for (i in 1 until st.points.size) {
                                            lineTo(st.points[i].x, st.points[i].y)
                                        }
                                    }
                                    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                                        color = st.colorInt
                                        style = AndroidPaint.Style.STROKE
                                        strokeWidth = (w / 120f).coerceIn(4f, 10f)
                                        strokeCap = AndroidPaint.Cap.ROUND
                                        strokeJoin = AndroidPaint.Join.ROUND
                                    }
                                    androidCanvas.drawPath(p, paint)
                                }
                            }
                            onSaveBitmap(bmp)
                        },
                        enabled = strokes.isNotEmpty(),
                        modifier = Modifier.weight(1.2f).height(46.dp).testTag("save_signature_pad_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Simpan TTD", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
