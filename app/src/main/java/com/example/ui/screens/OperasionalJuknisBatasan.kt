package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.PdfService
import com.example.domain.CurriculumData
import com.example.domain.ExamScheduleItem
import com.example.domain.ExaminerAssignment
import com.example.domain.JuknisDocument
import com.example.ui.components.PumpaktabCard
import com.example.ui.theme.LocalPumpaktabColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun JuknisTabContent(
    documents: List<JuknisDocument>,
    canManage: Boolean,
    onUploadPdf: (Uri, String, String, String, String, String) -> Unit,
    onOpenInApk: (JuknisDocument) -> Unit,
    onDownloadPdf: (JuknisDocument) -> Unit,
    onSharePdf: (JuknisDocument) -> Unit,
    onDeleteDocument: (JuknisDocument) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalPumpaktabColors.current
    var categoryFilter by remember { mutableStateOf("Semua") }
    var pendingPickedUri by remember { mutableStateOf<Uri?>(null) }
    var pendingFileName by remember { mutableStateOf("juknis.pdf") }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingPickedUri = uri
            pendingFileName = resolveUriFileName(context, uri)
        }
    }

    val filtered = remember(documents, categoryFilter) {
        if (categoryFilter == "Semua") documents
        else documents.filter { it.category.equals(categoryFilter, ignoreCase = true) }
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PumpaktabCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dokumen Juknis & Teknis (PDF)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Lihat langsung di dalam APK atau unduh ke folder Downloads",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Semua", "Juknis Ujian", "Petunjuk Teknis", "Tata Tertib", "Panduan Penilaian").forEach { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                if (canManage) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("juknis_upload_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Upload Juknis / Teknis PDF")
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                PumpaktabCard {
                    Text(
                        "Belum ada dokumen Juknis / Teknis PDF. Panitia/Admin dapat mengunggah PDF agar bisa dibaca & diunduh seluruh petugas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { doc ->
                val hasLocal = doc.localPdfPath.isNotBlank() && File(doc.localPdfPath).exists()
                val syncedDrive = doc.driveUrl.isNotBlank()
                val sizeLabel = if (doc.fileSizeBytes > 0) {
                    val kb = doc.fileSizeBytes / 1024.0
                    if (kb >= 1024) String.format(Locale.US, "%.1f MB", kb / 1024.0)
                    else "${kb.toInt().coerceAtLeast(1)} KB"
                } else "-"

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    tonalElevation = 1.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${doc.category} • Fase: ${doc.phase.uppercase()} • ${doc.pageCount} Hal • $sizeLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "Oleh ${doc.uploadedBy.ifBlank { "Panitia" }} • ${dateFmt.format(Date(doc.uploadedAt))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (syncedDrive) Icons.Default.CloudDone else Icons.Default.CloudQueue,
                                    contentDescription = if (syncedDrive) "Tersinkron Drive" else "Menunggu Upload",
                                    tint = if (syncedDrive) semantic.success else semantic.warning,
                                    modifier = Modifier.size(18.dp)
                                )
                                if (canManage) {
                                    IconButton(onClick = { onDeleteDocument(doc) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Hapus Juknis", tint = semantic.danger)
                                    }
                                }
                            }
                        }

                        if (doc.description.isNotBlank()) {
                            Text(
                                text = doc.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onOpenInApk(doc) },
                                modifier = Modifier.weight(1.2f).height(46.dp).testTag("juknis_view_${doc.id}"),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Lihat di APK", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { onDownloadPdf(doc) },
                                modifier = Modifier.weight(1.1f).height(46.dp).testTag("juknis_dl_${doc.id}"),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (hasLocal || syncedDrive) "Download" else "Lokal", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                            IconButton(
                                onClick = { onSharePdf(doc) },
                                modifier = Modifier.size(46.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Bagikan PDF")
                            }
                        }
                    }
                }
            }
        }
    }

    val pickedUri = pendingPickedUri
    if (pickedUri != null) {
        JuknisUploadDialog(
            initialFileName = pendingFileName,
            onDismiss = { pendingPickedUri = null },
            onConfirm = { title, category, phase, desc ->
                onUploadPdf(pickedUri, title, category, phase, desc, pendingFileName)
                pendingPickedUri = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BatasanTabContent(
    muhafadzohLimits: Map<String, Map<String, CurriculumData.MemorizationLimit>>,
    taftisyCurriculum: Map<String, List<String>>,
    canManage: Boolean,
    onSaveMuhafadzoh: (tingkatan: String, semester: String, nadhom: String, r: String, m: String, j: String) -> Unit,
    onDeleteMuhafadzoh: (tingkatan: String, semester: String) -> Unit,
    onResetMuhafadzoh: () -> Unit,
    onSaveTaftisy: (angkatan: String, books: List<String>) -> Unit,
    onDeleteTaftisy: (angkatan: String) -> Unit,
    onResetTaftisy: () -> Unit
) {
    val semantic = LocalPumpaktabColors.current
    var mode by remember { mutableStateOf("muhafadzoh") }
    var editingMuh by remember { mutableStateOf<Triple<String, String, CurriculumData.MemorizationLimit>?>(null) }
    var addingMuh by remember { mutableStateOf(false) }
    var editingTaf by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    var addingTaf by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PumpaktabCard(accentBorderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Column {
                        Text("Pengaturan Batasan Ujian", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Ubah atau tambah batasan hafalan Muhafadzoh per tingkatan & kitab Taftisy per angkatan",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = mode == "muhafadzoh",
                        onClick = { mode = "muhafadzoh" },
                        label = { Text("Batasan Muhafadzoh") },
                        modifier = Modifier.weight(1f).testTag("batasan_mode_muh")
                    )
                    FilterChip(
                        selected = mode == "taftisy",
                        onClick = { mode = "taftisy" },
                        label = { Text("Batasan Taftisy") },
                        modifier = Modifier.weight(1f).testTag("batasan_mode_taf")
                    )
                }

                if (canManage) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { if (mode == "muhafadzoh") addingMuh = true else addingTaf = true },
                            modifier = Modifier.weight(1.4f).height(46.dp).testTag("batasan_add_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (mode == "muhafadzoh") "Tambah Tingkatan" else "Tambah Angkatan")
                        }
                        OutlinedButton(
                            onClick = { if (mode == "muhafadzoh") onResetMuhafadzoh() else onResetTaftisy() },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset")
                        }
                    }
                }
            }
        }

        if (mode == "muhafadzoh") {
            val entries = muhafadzohLimits.entries.sortedBy { it.key }
            items(entries, key = { it.key }) { (tingkatan, semMap) ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    tonalElevation = 1.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Tingkatan $tingkatan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        semMap.entries.sortedBy { it.key }.forEach { (sem, lim) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Semester $sem • ${lim.nadhom}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (canManage) {
                                            Row {
                                                IconButton(onClick = { editingMuh = Triple(tingkatan, sem, lim) }) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Ubah Batasan", modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(onClick = { onDeleteMuhafadzoh(tingkatan, sem) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Hapus Batasan", tint = semantic.danger, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        "Rodi' (R): ${lim.r}  |  Mutawasit (M): ${lim.m}  |  Jayyid (J): ${lim.j}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val entries = taftisyCurriculum.entries.sortedBy { it.key }
            items(entries, key = { it.key }) { (angkatan, books) ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    tonalElevation = 1.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Angkatan / Tipe $angkatan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text("${books.size} kitab wajib Taftisy", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (canManage) {
                                Row {
                                    IconButton(onClick = { editingTaf = angkatan to books }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Ubah Kitab")
                                    }
                                    IconButton(onClick = { onDeleteTaftisy(angkatan) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Hapus Angkatan", tint = semantic.danger)
                                    }
                                }
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            books.forEach { book ->
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = book,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (addingMuh || editingMuh != null) {
        MuhafadzohLimitDialog(
            initialTingkatan = editingMuh?.first ?: "",
            initialSemester = editingMuh?.second ?: "1",
            initialLimit = editingMuh?.third,
            isNew = addingMuh,
            onDismiss = { addingMuh = false; editingMuh = null },
            onSave = { t, s, n, r, m, j ->
                onSaveMuhafadzoh(t, s, n, r, m, j)
                addingMuh = false
                editingMuh = null
            }
        )
    }

    if (addingTaf || editingTaf != null) {
        TaftisyLimitDialog(
            initialAngkatan = editingTaf?.first ?: "",
            initialBooks = editingTaf?.second ?: emptyList(),
            isNew = addingTaf,
            onDismiss = { addingTaf = false; editingTaf = null },
            onSave = { angkatan, books ->
                onSaveTaftisy(angkatan, books)
                addingTaf = false
                editingTaf = null
            }
        )
    }
}

@Composable
internal fun ScheduleEditorDialog(
    initial: ExamScheduleItem?,
    onDismiss: () -> Unit,
    onSave: (ExamScheduleItem) -> Unit
) {
    var phase by remember { mutableStateOf(initial?.phase ?: "utama") }
    var examType by remember { mutableStateOf(initial?.examType ?: "Muhafadzoh") }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var dayName by remember { mutableStateOf(initial?.dayName ?: "Senin") }
    var dateText by remember { mutableStateOf(initial?.dateText ?: "") }
    var startTime by remember { mutableStateOf(initial?.startTime ?: "08:00") }
    var endTime by remember { mutableStateOf(initial?.endTime ?: "10:00") }
    var location by remember { mutableStateOf(initial?.location ?: "") }
    var targetGroup by remember { mutableStateOf(initial?.targetGroup ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (initial == null) "Tambah Jadwal Ujian" else "Ubah Jadwal Ujian",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text("Fase Ujian", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("pra" to "Pra", "utama" to "Utama", "remidi" to "Remidi").forEach { (k, l) ->
                        FilterChip(selected = phase == k, onClick = { phase = k }, label = { Text(l) }, modifier = Modifier.weight(1f))
                    }
                }
                Text("Jenis Ujian", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Muhafadzoh", "Taftisy", "Keduanya").forEach { t ->
                        FilterChip(selected = examType == t, onClick = { examType = t }, label = { Text(t, style = MaterialTheme.typography.labelSmall) }, modifier = Modifier.weight(1f))
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul / Sesi Ujian") }, placeholder = { Text("cth: Sesi 1 Muhafadzoh Putra") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dayName, onValueChange = { dayName = it }, label = { Text("Hari") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = dateText, onValueChange = { dateText = it }, label = { Text("Tanggal") }, placeholder = { Text("26 Nov 2026") }, singleLine = true, modifier = Modifier.weight(1.2f), shape = RoundedCornerShape(12.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = startTime, onValueChange = { startTime = it }, label = { Text("Jam Mulai") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = endTime, onValueChange = { endTime = it }, label = { Text("Jam Selesai") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                }
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Tempat / Ruang") }, placeholder = { Text("Aula Madrasah Lt. 2") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = targetGroup, onValueChange = { targetGroup = it }, label = { Text("Kelas / Regu / Angkatan Sasaran") }, placeholder = { Text("Kelas 1A - 3B / Regu 1-4") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Keterangan Tambahan") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Batal") }
                    Button(
                        onClick = {
                            onSave(
                                ExamScheduleItem(
                                    id = initial?.id ?: "jdw_${System.currentTimeMillis()}",
                                    phase = phase,
                                    examType = examType,
                                    title = title.trim().ifBlank { "Ujian $examType (${phase.uppercase()})" },
                                    dayName = dayName.trim(),
                                    dateText = dateText.trim(),
                                    startTime = startTime.trim(),
                                    endTime = endTime.trim(),
                                    location = location.trim(),
                                    targetGroup = targetGroup.trim(),
                                    notes = notes.trim()
                                )
                            )
                        },
                        enabled = location.isNotBlank() || title.isNotBlank(),
                        modifier = Modifier.weight(1.5f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Simpan Jadwal")
                    }
                }
            }
        }
    }
}

@Composable
internal fun ExaminerAssignmentDialog(
    initial: ExaminerAssignment?,
    onDismiss: () -> Unit,
    onSave: (ExaminerAssignment) -> Unit
) {
    var officerName by remember { mutableStateOf(initial?.officerName ?: "") }
    var dutyRole by remember { mutableStateOf(initial?.dutyRole ?: "Penyimak") }
    var phase by remember { mutableStateOf(initial?.phase ?: "utama") }
    var examType by remember { mutableStateOf(initial?.examType ?: "Muhafadzoh") }
    var classOrRegu by remember { mutableStateOf(initial?.classOrRegu ?: "") }
    var gender by remember { mutableStateOf(initial?.gender ?: "Putra") }
    var dayName by remember { mutableStateOf(initial?.dayName ?: "Senin") }
    var dateText by remember { mutableStateOf(initial?.dateText ?: "") }
    var timeRange by remember { mutableStateOf(initial?.timeRange ?: "08:00 - 10:00") }
    var location by remember { mutableStateOf(initial?.location ?: "") }
    var replacingOfficer by remember { mutableStateOf(initial?.replacingOfficer ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (initial == null) "Tambah Penugasan Petugas" else "Ubah Penugasan Petugas",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = officerName,
                    onValueChange = { officerName = it },
                    label = { Text("Nama Ustadz / Petugas") },
                    placeholder = { Text("cth: Ustadz Amir") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Text("Peran Petugas", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Penyimak", "Korektor", "Badal").forEach { role ->
                        FilterChip(selected = dutyRole == role, onClick = { dutyRole = role }, label = { Text(role) }, modifier = Modifier.weight(1f))
                    }
                }
                Text("Fase & Jenis Ujian", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("pra" to "Pra", "utama" to "Utama", "remidi" to "Remidi").forEach { (k, l) ->
                        FilterChip(selected = phase == k, onClick = { phase = k }, label = { Text(l) }, modifier = Modifier.weight(1f))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Muhafadzoh", "Taftisy", "Keduanya").forEach { t ->
                        FilterChip(selected = examType == t, onClick = { examType = t }, label = { Text(t, style = MaterialTheme.typography.labelSmall) }, modifier = Modifier.weight(1f))
                    }
                }
                OutlinedTextField(
                    value = classOrRegu,
                    onValueChange = { classOrRegu = it },
                    label = { Text("Kelas / Regu") },
                    placeholder = { Text("cth: Kelas 1A / Regu 1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Putra", "Putri", "Putra/Putri").forEach { g ->
                        FilterChip(selected = gender == g, onClick = { gender = g }, label = { Text(g, style = MaterialTheme.typography.labelSmall) }, modifier = Modifier.weight(1f))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dayName, onValueChange = { dayName = it }, label = { Text("Hari") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = dateText, onValueChange = { dateText = it }, label = { Text("Tanggal") }, placeholder = { Text("Senin, 26 Nov") }, singleLine = true, modifier = Modifier.weight(1.2f), shape = RoundedCornerShape(12.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = timeRange, onValueChange = { timeRange = it }, label = { Text("Jam Bertugas") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Tempat / Ruang") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                }
                if (dutyRole == "Badal") {
                    OutlinedTextField(
                        value = replacingOfficer,
                        onValueChange = { replacingOfficer = it },
                        label = { Text("Menggantikan Petugas (Opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Keterangan Detail") },
                    placeholder = { Text("cth: Menyimak nadhom Jurumiyyah sesi pagi") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Batal") }
                    Button(
                        onClick = {
                            onSave(
                                ExaminerAssignment(
                                    id = initial?.id ?: "ptg_${System.currentTimeMillis()}",
                                    officerName = officerName.trim(),
                                    dutyRole = dutyRole,
                                    phase = phase,
                                    examType = examType,
                                    classOrRegu = classOrRegu.trim(),
                                    gender = gender,
                                    dayName = dayName.trim(),
                                    dateText = dateText.trim(),
                                    timeRange = timeRange.trim(),
                                    location = location.trim(),
                                    replacingOfficer = replacingOfficer.trim(),
                                    notes = notes.trim()
                                )
                            )
                        },
                        enabled = officerName.isNotBlank() && classOrRegu.isNotBlank(),
                        modifier = Modifier.weight(1.5f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Simpan Petugas")
                    }
                }
            }
        }
    }
}

@Composable
private fun JuknisUploadDialog(
    initialFileName: String,
    onDismiss: () -> Unit,
    onConfirm: (title: String, category: String, phase: String, description: String) -> Unit
) {
    var title by remember(initialFileName) { mutableStateOf(initialFileName.removeSuffix(".pdf")) }
    var category by remember { mutableStateOf("Juknis Ujian") }
    var phase by remember { mutableStateOf("Semua") }
    var desc by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Detail Dokumen Juknis PDF", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Berkas: $initialFileName", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul Dokumen") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                Text("Kategori", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Juknis Ujian", "Petunjuk Teknis", "Tata Tertib").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c, style = MaterialTheme.typography.labelSmall) }, modifier = Modifier.weight(1f))
                    }
                }
                Text("Fase Berlaku", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Semua", "pra", "utama", "remidi").forEach { p ->
                        FilterChip(selected = phase == p, onClick = { phase = p }, label = { Text(p.uppercase(), style = MaterialTheme.typography.labelSmall) }, modifier = Modifier.weight(1f))
                    }
                }
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Ringkasan / Catatan Dokumen") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Batal") }
                    Button(
                        onClick = { onConfirm(title, category, phase, desc) },
                        enabled = title.isNotBlank(),
                        modifier = Modifier.weight(1.5f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Unggah & Sinkronkan")
                    }
                }
            }
        }
    }
}

@Composable
private fun MuhafadzohLimitDialog(
    initialTingkatan: String,
    initialSemester: String,
    initialLimit: CurriculumData.MemorizationLimit?,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (tingkatan: String, semester: String, nadhom: String, r: String, m: String, j: String) -> Unit
) {
    var tingkatan by remember { mutableStateOf(initialTingkatan) }
    var semester by remember { mutableStateOf(initialSemester) }
    var nadhom by remember { mutableStateOf(initialLimit?.nadhom ?: "") }
    var r by remember { mutableStateOf(initialLimit?.r ?: "") }
    var m by remember { mutableStateOf(initialLimit?.m ?: "") }
    var j by remember { mutableStateOf(initialLimit?.j ?: "") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (isNew) "Tambah Batasan Muhafadzoh" else "Ubah Batasan Tingkatan $tingkatan", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tingkatan,
                        onValueChange = { tingkatan = it },
                        enabled = isNew,
                        label = { Text("Tingkatan/Tipe") },
                        placeholder = { Text("1, 4I, 7...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = semester,
                        onValueChange = { semester = it },
                        enabled = isNew,
                        label = { Text("Semester") },
                        placeholder = { Text("1 / 2") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
                OutlinedTextField(value = nadhom, onValueChange = { nadhom = it }, label = { Text("Nama Kitab / Nadhom") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = r, onValueChange = { r = it }, label = { Text("Batas Rodi' (R)") }, placeholder = { Text("cth: 1-76") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = m, onValueChange = { m = it }, label = { Text("Batas Mutawasit (M)") }, placeholder = { Text("cth: 77-86") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = j, onValueChange = { j = it }, label = { Text("Batas Jayyid (J)") }, placeholder = { Text("cth: 87-100") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Batal") }
                    Button(
                        onClick = { onSave(tingkatan, semester, nadhom, r, m, j) },
                        enabled = tingkatan.isNotBlank() && semester.isNotBlank() && nadhom.isNotBlank(),
                        modifier = Modifier.weight(1.4f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Simpan Batasan")
                    }
                }
            }
        }
    }
}

@Composable
private fun TaftisyLimitDialog(
    initialAngkatan: String,
    initialBooks: List<String>,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (angkatan: String, books: List<String>) -> Unit
) {
    var angkatan by remember { mutableStateOf(initialAngkatan) }
    var booksText by remember { mutableStateOf(initialBooks.joinToString("\n")) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (isNew) "Tambah Batasan Taftisy" else "Ubah Kitab Angkatan $angkatan", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = angkatan,
                    onValueChange = { angkatan = it },
                    enabled = isNew,
                    label = { Text("Angkatan / Tipe Santri") },
                    placeholder = { Text("cth: 1, 4N, 7") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = booksText,
                    onValueChange = { booksText = it },
                    label = { Text("Daftar Kitab (1 kitab per baris atau pisah koma)") },
                    minLines = 5,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Batal") }
                    Button(
                        onClick = {
                            val parsed = booksText.split("\n", ",").map { it.trim() }.filter { it.isNotEmpty() }
                            onSave(angkatan, parsed)
                        },
                        enabled = angkatan.isNotBlank() && booksText.isNotBlank(),
                        modifier = Modifier.weight(1.4f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Simpan Kitab")
                    }
                }
            }
        }
    }
}

private fun resolveUriFileName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                val name = cursor.getString(idx)
                if (!name.isNullOrBlank()) return name
            }
        }
    }
    return "juknis_${System.currentTimeMillis()}.pdf"
}
