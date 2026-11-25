package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.PdfService
import com.example.data.local.LetterArchiveEntity
import com.example.data.local.LetterTemplateEntity
import com.example.data.local.RecipientReminderEntity
import com.example.ui.components.PumpaktabCard
import com.example.ui.theme.LocalPumpaktabColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CorrespondenceScreen(
    templates: List<LetterTemplateEntity>,
    archives: List<LetterArchiveEntity>,
    reminders: List<RecipientReminderEntity>,
    onImportPdfTemplate: (uri: Uri, name: String, category: String, numberPrefix: String, bodyPattern: String, reminderHours: Int) -> Unit,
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
        reminderIntervalHours: Int
    ) -> Unit,
    onAcknowledgeRecipient: (RecipientReminderEntity) -> Unit,
    onSendManualReminder: (RecipientReminderEntity) -> Unit
) {
    var selectedSubTab by remember { mutableIntStateOf(0) }
    val subTabs = listOf("Arsip Surat", "Template PDF", "Buat & Pengingat")

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = selectedSubTab,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            subTabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedSubTab == idx,
                    onClick = { selectedSubTab = idx },
                    text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge) },
                    modifier = Modifier.testTag("surat_subtab_$idx")
                )
            }
        }

        when (selectedSubTab) {
            0 -> ArchiveAndReminderTab(
                archives = archives,
                reminders = reminders,
                onAcknowledgeRecipient = onAcknowledgeRecipient,
                onSendManualReminder = onSendManualReminder
            )
            1 -> PdfTemplateTab(
                templates = templates,
                onImportPdfTemplate = onImportPdfTemplate,
                onDeleteTemplate = onDeleteTemplate
            )
            else -> ComposeLetterTab(
                templates = templates,
                archiveCount = archives.size,
                onCreateLetter = { num, title, cat, dir, tpl, recs, body, days, hrs ->
                    onCreateLetter(num, title, cat, dir, tpl, recs, body, days, hrs)
                    selectedSubTab = 0
                }
            )
        }
    }
}

@Composable
private fun ArchiveAndReminderTab(
    archives: List<LetterArchiveEntity>,
    reminders: List<RecipientReminderEntity>,
    onAcknowledgeRecipient: (RecipientReminderEntity) -> Unit,
    onSendManualReminder: (RecipientReminderEntity) -> Unit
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active Per-Recipient Reminders Section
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
                                    Text(rem.recipientName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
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
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Ingatkan", style = MaterialTheme.typography.labelMedium)
                                    }
                                    Button(
                                        onClick = { onAcknowledgeRecipient(rem) },
                                        colors = ButtonDefaults.buttonColors(containerColor = semantic.success),
                                        modifier = Modifier.weight(1f).height(44.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Konfirmasi", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Archive Filter & Search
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("SEMUA", "KELUAR", "MASUK").forEach { dir ->
                        FilterChip(
                            selected = filterDir == dir,
                            onClick = { filterDir = dir },
                            label = { Text(dir) }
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
                        Text(letter.letterNumber, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Surface(color = statusColor.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                letter.status,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor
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
                                onClick = { PdfService.openPdfFile(context, pdfFile) },
                                modifier = Modifier.weight(1f).height(44.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Buka PDF")
                            }
                            Button(
                                onClick = { PdfService.sharePdfFile(context, pdfFile, "Bagikan Surat PDF") },
                                modifier = Modifier.weight(1f).height(44.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Bagikan")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PdfTemplateTab(
    templates: List<LetterTemplateEntity>,
    onImportPdfTemplate: (uri: Uri, name: String, category: String, numberPrefix: String, bodyPattern: String, reminderHours: Int) -> Unit,
    onDeleteTemplate: (String) -> Unit
) {
    val context = LocalContext.current
    var tplName by remember { mutableStateOf("") }
    var tplCategory by remember { mutableStateOf("Undangan Ujian") }
    var numberPrefix by remember { mutableStateOf("01/PUMPAKTAB/MD-AR2") }
    var bodyPattern by remember {
        mutableStateOf(
            "Assalamu'alaikum Wr. Wb.\n\nDengan hormat, disampaikan kepada {{nama_penerima}} perihal {{perihal}} pada {{tanggal}}.\n\nMohon konfirmasi dan tindak lanjut sesuai jadwal panitia."
        )
    }
    var reminderHours by remember { mutableStateOf("24") }
    var catExpanded by remember { mutableStateOf(false) }

    // Zero-permission SAF OpenDocument launcher for PDF files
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
                reminderHours.toIntOrNull() ?: 24
            )
            tplName = ""
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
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
                            "Pilih file PDF surat resmi sebagai patokan tata letak, nomor otomatis, dan pengingat.",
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
                OutlinedTextField(
                    value = bodyPattern,
                    onValueChange = { bodyPattern = it },
                    label = { Text("Patokan Isi ({{nama_penerima}}, {{perihal}}, {{tanggal}})") },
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
                    Text("Pilih Berkas PDF Template")
                }
            }
        }

        items(templates, key = { it.id }) { tpl ->
            PumpaktabCard {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (File(tpl.thumbnailPath).exists()) {
                        AsyncImage(
                            model = File(tpl.thumbnailPath),
                            contentDescription = "Pratinjau ${tpl.name}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(width = 68.dp, height = 92.dp).clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        Surface(
                            modifier = Modifier.size(width = 68.dp, height = 92.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.padding(18.dp))
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tpl.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${tpl.category} • ${tpl.pageCount} halaman", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text("Prefix: ${tpl.numberPrefix}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Pengingat otomatis: tiap ${tpl.defaultReminderHours} jam", style = MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val f = File(tpl.localPdfPath)
                                    if (f.exists()) PdfService.openPdfFile(context, f)
                                },
                                modifier = Modifier.height(40.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Lihat PDF", style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick = { onDeleteTemplate(tpl.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus Template", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComposeLetterTab(
    templates: List<LetterTemplateEntity>,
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
        reminderIntervalHours: Int
    ) -> Unit
) {
    var selectedTemplate by remember(templates) { mutableStateOf(templates.firstOrNull()) }
    var tplDropdownOpen by remember { mutableStateOf(false) }

    val defaultNum = remember(selectedTemplate, archiveCount) {
        val prefix = selectedTemplate?.numberPrefix ?: "01/PUMPAKTAB/MD-AR2"
        val seq = (archiveCount + 1).toString().padStart(3, '0')
        "$seq/$prefix"
    }
    var letterNumber by remember(defaultNum) { mutableStateOf(defaultNum) }
    var title by remember { mutableStateOf("") }
    var category by remember(selectedTemplate) { mutableStateOf(selectedTemplate?.category ?: "Undangan Ujian") }
    var direction by remember { mutableStateOf("KELUAR") }
    var recipientsRaw by remember { mutableStateOf("Ust. Ahmad (Wali 1A), Ust. Yusuf (Wali 2B)") }
    var bodyContent by remember(selectedTemplate) {
        mutableStateOf(
            selectedTemplate?.bodyPattern
                ?: "Assalamu'alaikum Wr. Wb.\n\nDengan hormat, kami mengundang {{nama_penerima}} terkait {{perihal}} pada {{tanggal}}.\n\nAtas perhatiannya kami sampaikan jazakumullahu khairan."
        )
    }
    var dueDays by remember { mutableStateOf("3") }
    var reminderHours by remember(selectedTemplate) {
        mutableStateOf((selectedTemplate?.defaultReminderHours ?: 24).toString())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PumpaktabCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.MailOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Buat Surat Otomatis & Jadwal Pengingat", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(10.dp))

                ExposedDropdownMenuBox(expanded = tplDropdownOpen, onExpandedChange = { tplDropdownOpen = !tplDropdownOpen }) {
                    OutlinedTextField(
                        value = selectedTemplate?.name ?: "Tanpa Template PDF (Standar Madrasah)",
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("KELUAR", "MASUK").forEach { dir ->
                        FilterChip(
                            selected = direction == dir,
                            onClick = { direction = dir },
                            label = { Text("Surat $dir") }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = letterNumber,
                    onValueChange = { letterNumber = it },
                    label = { Text("Nomor Surat Otomatis") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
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
                    label = { Text("Daftar Penerima (pisahkan dengan koma)") },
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
                        label = { Text("Interval Pengingat (Jam)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = bodyContent,
                    onValueChange = { bodyContent = it },
                    label = { Text("Isi Surat") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        val parsedRecipients = recipientsRaw
                            .split(",")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .map { raw ->
                                val name = raw.substringBefore("(").trim()
                                val roleOrClass = raw.substringAfter("(", "").substringBefore(")").ifBlank { "Penerima" }
                                Triple(name, roleOrClass, "")
                            }
                        onCreateLetter(
                            letterNumber,
                            title.ifBlank { "Surat Resmi PUMPAKTAB" },
                            category,
                            direction,
                            selectedTemplate,
                            parsedRecipients,
                            bodyContent,
                            dueDays.toIntOrNull() ?: 3,
                            reminderHours.toIntOrNull() ?: 24
                        )
                    },
                    enabled = letterNumber.isNotBlank() && bodyContent.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("create_archive_letter_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Cetak PDF, Arsipkan & Aktifkan Pengingat")
                }
            }
        }
    }
}
