package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.PdfService
import com.example.data.ActiveUserSession
import com.example.domain.AttendanceTimePolicy
import com.example.domain.CurriculumData
import com.example.domain.ExamScheduleItem
import com.example.domain.ExaminerAssignment
import com.example.domain.JuknisDocument
import com.example.domain.OfficerAttendanceRecap
import com.example.domain.OfficerAttendanceRecord
import com.example.domain.OperationalAnalyticsEngine
import com.example.domain.StudentAttendanceRecord
import com.example.domain.StudentItem
import com.example.ui.components.InAppPdfViewerDialog
import com.example.ui.components.OfficerQrCardDialog
import com.example.ui.components.PumpaktabCard
import com.example.ui.components.QrAttendanceScannerDialog
import com.example.ui.theme.LocalPumpaktabColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OperasionalScreen(
    session: ActiveUserSession,
    initialSubTab: Int = 0,
    muhafadzohLimits: Map<String, Map<String, CurriculumData.MemorizationLimit>>,
    taftisyCurriculum: Map<String, List<String>>,
    examSchedules: List<ExamScheduleItem>,
    examinerAssignments: List<ExaminerAssignment>,
    officerAttendance: List<OfficerAttendanceRecord>,
    students: List<StudentItem> = emptyList(),
    studentAttendance: List<StudentAttendanceRecord> = emptyList(),
    attendanceTimePolicy: AttendanceTimePolicy = AttendanceTimePolicy(),
    juknisDocuments: List<JuknisDocument>,
    onSaveMuhafadzohLimit: (String, String, String, String, String, String) -> Unit,
    onDeleteMuhafadzohLimit: (String, String) -> Unit,
    onResetMuhafadzohLimits: () -> Unit,
    onSaveTaftisyCurriculum: (String, List<String>) -> Unit,
    onDeleteTaftisyCurriculum: (String) -> Unit,
    onResetTaftisyCurriculum: () -> Unit,
    onSaveSchedule: (ExamScheduleItem) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onSaveAssignment: (ExaminerAssignment) -> Unit,
    onDeleteAssignment: (String) -> Unit,
    onSaveAttendanceTimePolicy: (AttendanceTimePolicy) -> Unit = {},
    onRecordAttendance: (ExaminerAssignment, String, String, String, String, String, Int) -> Unit,
    onMarkAllPresent: (List<ExaminerAssignment>, String) -> Unit,
    onRecordStudentAttendance: (StudentItem, String, String, String, String, String, Int) -> Unit = { _, _, _, _, _, _, _ -> },
    onRecordStudentAttendanceBatch: (List<StudentItem>, String, String, String, String, String, Int) -> Unit = { _, _, _, _, _, _, _ -> },
    onMarkAllStudentsPresent: (List<StudentItem>, String, String) -> Unit = { _, _, _ -> },
    onExportStudentBarcodeCardsPdf: (List<StudentItem>, (File) -> Unit) -> Unit = { _, _ -> },
    onExportStudentAttendanceRecapPdf: (String, String, String, (File) -> Unit) -> Unit = { _, _, _, _ -> },
    onUploadJuknisPdf: (Uri, String, String, String, String, String) -> Unit,
    onDeleteJuknisDocument: (JuknisDocument) -> Unit,
    onOpenOrDownloadJuknis: (JuknisDocument, (File) -> Unit) -> Unit,
    onExportAttendanceRecapPdf: (String, String, (File) -> Unit) -> Unit,
    onExportOfficerQrCardsPdf: (List<ExaminerAssignment>, (File) -> Unit) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    var selectedSubTab by remember { mutableIntStateOf(initialSubTab.coerceIn(0, 4)) }
    LaunchedEffect(initialSubTab) {
        if (initialSubTab in 0..4) selectedSubTab = initialSubTab
    }

    var viewerPayload by remember { mutableStateOf<Triple<String, File, String>?>(null) }
    var pendingSafSourceFile by remember { mutableStateOf<File?>(null) }

    val safDownloadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val src = pendingSafSourceFile
        if (uri != null && src != null && src.exists()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    src.inputStream().use { inp -> inp.copyTo(out) }
                } ?: error("Gagal menulis PDF.")
                Toast.makeText(context, "PDF berhasil disimpan!", Toast.LENGTH_LONG).show()
            }.onFailure {
                Toast.makeText(context, "Gagal menyimpan PDF: ${it.message}", Toast.LENGTH_LONG).show()
            }
        }
        pendingSafSourceFile = null
    }

    val canManageMaster = session.role in listOf("Admin", "Panitia")
    val canRecordAttendance = session.role in listOf("Admin", "Panitia", "Penyimak", "Korektor")

    val subTabs = listOf("Jadwal", "Petugas", "Absensi", "Juknis", "Batasan")

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = selectedSubTab,
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
        ) {
            subTabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedSubTab == idx,
                    onClick = { selectedSubTab = idx },
                    text = { Text(label, fontWeight = if (selectedSubTab == idx) FontWeight.Bold else FontWeight.Medium) },
                    modifier = Modifier.testTag("operasional_tab_${label.lowercase()}")
                )
            }
        }

        when (selectedSubTab) {
            0 -> JadwalTabContent(
                schedules = examSchedules,
                canManage = canManageMaster,
                onSaveSchedule = onSaveSchedule,
                onDeleteSchedule = onDeleteSchedule
            )
            1 -> PetugasTabContent(
                assignments = examinerAssignments,
                canManage = canManageMaster,
                onSaveAssignment = onSaveAssignment,
                onDeleteAssignment = onDeleteAssignment,
                onExportQrCardsPdf = { list ->
                    onExportOfficerQrCardsPdf(list) { file ->
                        viewerPayload = Triple("Kartu QR Petugas PUMPAKTAB", file, file.name)
                    }
                }
            )
            2 -> {
                var absensiTarget by remember { mutableStateOf("santri") } // "santri" | "petugas"
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = absensiTarget == "santri",
                            onClick = { absensiTarget = "santri" },
                            leadingIcon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Absensi Santri (${students.size})", maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("absensi_target_santri")
                        )
                        FilterChip(
                            selected = absensiTarget == "petugas",
                            onClick = { absensiTarget = "petugas" },
                            leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Petugas (${examinerAssignments.size})", maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("absensi_target_petugas")
                        )
                    }

                    val isAdminUser = session.role.equals("Admin", ignoreCase = true)
                    if (absensiTarget == "santri") {
                        StudentAttendanceSection(
                            students = students,
                            records = studentAttendance,
                            attendanceTimePolicy = attendanceTimePolicy,
                            isAdmin = isAdminUser,
                            canRecord = canRecordAttendance,
                            onSaveTimePolicy = onSaveAttendanceTimePolicy,
                            onRecordSingle = onRecordStudentAttendance,
                            onRecordBatch = onRecordStudentAttendanceBatch,
                            onMarkAllPresent = onMarkAllStudentsPresent,
                            onExportBarcodeCardsPdf = { list ->
                                onExportStudentBarcodeCardsPdf(list) { file ->
                                    viewerPayload = Triple("Kartu Barcode Santri PUMPAKTAB", file, file.name)
                                }
                            },
                            onExportRecapPdf = { ph, cls, gen ->
                                onExportStudentAttendanceRecapPdf(ph, cls, gen) { file ->
                                    viewerPayload = Triple("Rekap Absensi Santri", file, file.name)
                                }
                            }
                        )
                    } else {
                        AbsensiTabContent(
                            assignments = examinerAssignments,
                            records = officerAttendance,
                            attendanceTimePolicy = attendanceTimePolicy,
                            isAdmin = isAdminUser,
                            canRecord = canRecordAttendance,
                            onSaveTimePolicy = onSaveAttendanceTimePolicy,
                            onRecordAttendance = onRecordAttendance,
                            onMarkAllPresent = onMarkAllPresent,
                            onExportRecapPdf = { phaseFilter, roleFilter ->
                                onExportAttendanceRecapPdf(phaseFilter, roleFilter) { file ->
                                    viewerPayload = Triple("Rekap Kehadiran Petugas", file, file.name)
                                }
                            },
                            onExportQrCardsPdf = { list ->
                                onExportOfficerQrCardsPdf(list) { file ->
                                    viewerPayload = Triple("Kartu QR Petugas PUMPAKTAB", file, file.name)
                                }
                            }
                        )
                    }
                }
            }
            3 -> JuknisTabContent(
                documents = juknisDocuments,
                canManage = canManageMaster,
                onUploadPdf = onUploadJuknisPdf,
                onOpenInApk = { doc ->
                    onOpenOrDownloadJuknis(doc) { file ->
                        viewerPayload = Triple(doc.title, file, doc.fileName)
                    }
                },
                onDownloadPdf = { doc ->
                    onOpenOrDownloadJuknis(doc) { file ->
                        val res = PdfService.savePdfToDownloads(context, file, doc.fileName)
                        res.onSuccess { msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }.onFailure { err ->
                            if (err is UnsupportedOperationException) {
                                pendingSafSourceFile = file
                                val safeName = if (doc.fileName.endsWith(".pdf", true)) doc.fileName else "${doc.fileName}.pdf"
                                safDownloadLauncher.launch(safeName)
                            } else {
                                Toast.makeText(context, err.message ?: "Gagal menyimpan PDF.", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                },
                onSharePdf = { doc ->
                    onOpenOrDownloadJuknis(doc) { file ->
                        PdfService.sharePdfFile(context, file, "Bagikan ${doc.title}")
                    }
                },
                onDeleteDocument = onDeleteJuknisDocument
            )
            4 -> BatasanTabContent(
                muhafadzohLimits = muhafadzohLimits,
                taftisyCurriculum = taftisyCurriculum,
                canManage = canManageMaster,
                onSaveMuhafadzoh = onSaveMuhafadzohLimit,
                onDeleteMuhafadzoh = onDeleteMuhafadzohLimit,
                onResetMuhafadzoh = onResetMuhafadzohLimits,
                onSaveTaftisy = onSaveTaftisyCurriculum,
                onDeleteTaftisy = onDeleteTaftisyCurriculum,
                onResetTaftisy = onResetTaftisyCurriculum
            )
        }
    }

    val activeViewer = viewerPayload
    if (activeViewer != null) {
        InAppPdfViewerDialog(
            title = activeViewer.first,
            file = activeViewer.second,
            downloadFileName = activeViewer.third,
            onDismiss = { viewerPayload = null }
        )
    }
}

@Composable
private fun JadwalTabContent(
    schedules: List<ExamScheduleItem>,
    canManage: Boolean,
    onSaveSchedule: (ExamScheduleItem) -> Unit,
    onDeleteSchedule: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalPumpaktabColors.current
    var phaseFilter by remember { mutableStateOf("Semua") }
    var editingItem by remember { mutableStateOf<ExamScheduleItem?>(null) }
    var addingNew by remember { mutableStateOf(false) }

    val filtered = remember(schedules, phaseFilter) {
        if (phaseFilter == "Semua") schedules
        else schedules.filter { it.phase.equals(phaseFilter, ignoreCase = true) }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PumpaktabCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Jadwal Pelaksanaan Ujian", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Atur jadwal Pra, Utama, dan Remidi beserta waktu & tempat",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Semua", "pra", "utama", "remidi").forEach { ph ->
                        FilterChip(
                            selected = phaseFilter == ph,
                            onClick = { phaseFilter = ph },
                            label = { Text(if (ph == "Semua") "Semua" else ph.uppercase(), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (canManage) {
                        Button(
                            onClick = { addingNew = true },
                            modifier = Modifier.weight(1.3f).height(46.dp).testTag("jadwal_add_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tambah Jadwal")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (filtered.isEmpty()) return@OutlinedButton
                            val sb = StringBuilder("*JADWAL UJIAN PUMPAKTAB*\n\n")
                            filtered.forEachIndexed { i, s ->
                                sb.append("${i + 1}. *${s.title}* [${s.phase.uppercase()} - ${s.examType}]\n")
                                sb.append("   Hari/Tgl: ${s.dayName}, ${s.dateText}\n")
                                sb.append("   Waktu: ${s.startTime} - ${s.endTime}\n")
                                sb.append("   Tempat: ${s.location}\n")
                                if (s.targetGroup.isNotBlank()) sb.append("   Peserta: ${s.targetGroup}\n")
                                if (s.notes.isNotBlank()) sb.append("   Ket: ${s.notes}\n")
                                sb.append("\n")
                            }
                            copyToClipboard(context, "Jadwal Ujian", sb.toString(), "Jadwal ujian disalin ke Clipboard (siap tempel WA)")
                        },
                        enabled = filtered.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Salin WA")
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                PumpaktabCard {
                    Text(
                        "Belum ada jadwal ujian untuk filter ini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                val badgeColor = when (item.phase.lowercase()) {
                    "pra" -> semantic.info
                    "remidi" -> semantic.warning
                    else -> semantic.success
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    tonalElevation = 1.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Surface(color = badgeColor.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        item.phase.uppercase(),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        item.examType,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            if (canManage) {
                                Row {
                                    IconButton(onClick = { editingItem = item }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Ubah Jadwal", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDeleteSchedule(item.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Hapus Jadwal", tint = semantic.danger, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(
                                "${item.dayName}${if (item.dateText.isNotBlank()) ", ${item.dateText}" else ""} • ${item.startTime} - ${item.endTime}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (item.location.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.secondary)
                                Text(item.location, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (item.targetGroup.isNotBlank()) {
                            Text("Sasaran: ${item.targetGroup}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        if (item.notes.isNotBlank()) {
                            Text(item.notes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (addingNew || editingItem != null) {
        ScheduleEditorDialog(
            initial = editingItem,
            onDismiss = { addingNew = false; editingItem = null },
            onSave = {
                onSaveSchedule(it)
                addingNew = false
                editingItem = null
            }
        )
    }
}

@Composable
private fun PetugasTabContent(
    assignments: List<ExaminerAssignment>,
    canManage: Boolean,
    onSaveAssignment: (ExaminerAssignment) -> Unit,
    onDeleteAssignment: (String) -> Unit,
    onExportQrCardsPdf: (List<ExaminerAssignment>) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalPumpaktabColors.current
    var phaseFilter by remember { mutableStateOf("Semua") }
    var roleFilter by remember { mutableStateOf("Semua") }
    var search by remember { mutableStateOf("") }
    var addingNew by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ExaminerAssignment?>(null) }
    var qrPreviewTarget by remember { mutableStateOf<ExaminerAssignment?>(null) }

    val filtered = remember(assignments, phaseFilter, roleFilter, search) {
        assignments.filter { a ->
            val pMatch = phaseFilter == "Semua" || a.phase.equals(phaseFilter, ignoreCase = true)
            val rMatch = roleFilter == "Semua" || a.dutyRole.equals(roleFilter, ignoreCase = true)
            val qMatch = search.isBlank() ||
                a.officerName.contains(search, true) ||
                a.classOrRegu.contains(search, true) ||
                a.dayName.contains(search, true) ||
                a.location.contains(search, true)
            pMatch && rMatch && qMatch
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PumpaktabCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Penugasan Penyimak, Korektor & Badal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Detail nama ustadz, tugas kelas/regu, hari, jam, tempat & fase",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    placeholder = { Text("Cari nama ustadz, kelas/regu, hari...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Semua", "pra", "utama", "remidi").forEach { ph ->
                        FilterChip(
                            selected = phaseFilter == ph,
                            onClick = { phaseFilter = ph },
                            label = { Text(if (ph == "Semua") "Semua" else ph.uppercase(), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Semua", "Penyimak", "Korektor", "Badal").forEach { r ->
                        FilterChip(
                            selected = roleFilter == r,
                            onClick = { roleFilter = r },
                            label = { Text(r, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (canManage) {
                        Button(
                            onClick = { addingNew = true },
                            modifier = Modifier.weight(1.2f).height(46.dp).testTag("petugas_add_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tambah", maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = { onExportQrCardsPdf(filtered) },
                        enabled = filtered.isNotEmpty(),
                        modifier = Modifier.weight(1.1f).height(46.dp).testTag("petugas_export_qr_pdf"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Kartu QR", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            if (filtered.isEmpty()) return@OutlinedButton
                            val sb = StringBuilder("*DAFTAR PETUGAS UJIAN PUMPAKTAB*\n\n")
                            filtered.forEachIndexed { idx, a ->
                                sb.append("${idx + 1}. *${a.officerName}* (${a.dutyRole} - ${a.phase.uppercase()})\n")
                                sb.append("   Tugas: ${a.classOrRegu} (${a.gender}) • ${a.examType}\n")
                                sb.append("   Waktu: ${a.dayName}${if (a.dateText.isNotBlank()) " ${a.dateText}" else ""}, ${a.timeRange}\n")
                                if (a.location.isNotBlank()) sb.append("   Tempat: ${a.location}\n")
                                if (a.replacingOfficer.isNotBlank()) sb.append("   Menggantikan: ${a.replacingOfficer}\n")
                                if (a.notes.isNotBlank()) sb.append("   Ket: ${a.notes}\n")
                                sb.append("\n")
                            }
                            copyToClipboard(context, "Petugas Ujian", sb.toString(), "Daftar penugasan petugas disalin ke Clipboard (siap tempel WA)")
                        },
                        enabled = filtered.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Salin WA", maxLines = 1)
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                PumpaktabCard {
                    Text(
                        "Belum ada penugasan Penyimak, Korektor, atau Badal.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { a ->
                val roleColor = when (a.dutyRole) {
                    "Penyimak" -> semantic.success
                    "Korektor" -> semantic.info
                    else -> semantic.warning
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    tonalElevation = 1.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(color = roleColor.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        a.dutyRole,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = roleColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        "${a.phase.uppercase()} • ${a.examType}",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { qrPreviewTarget = a }) {
                                    Icon(Icons.Default.QrCode2, contentDescription = "Lihat Kartu QR", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                }
                                if (canManage) {
                                    IconButton(onClick = { editingItem = a }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Ubah Petugas", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDeleteAssignment(a.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Hapus Petugas", tint = semantic.danger, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        Text(a.officerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Text(
                            "${a.classOrRegu} (${a.gender})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Hari ${a.dayName}${if (a.dateText.isNotBlank()) " (${a.dateText})" else ""} • Jam ${a.timeRange}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (a.location.isNotBlank()) {
                            Text("Tempat: ${a.location}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (a.replacingOfficer.isNotBlank()) {
                            Text("Badal dari: ${a.replacingOfficer}", style = MaterialTheme.typography.labelMedium, color = semantic.warning, fontWeight = FontWeight.SemiBold)
                        }
                        if (a.notes.isNotBlank()) {
                            Text(a.notes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (addingNew || editingItem != null) {
        ExaminerAssignmentDialog(
            initial = editingItem,
            onDismiss = { addingNew = false; editingItem = null },
            onSave = {
                onSaveAssignment(it)
                addingNew = false
                editingItem = null
            }
        )
    }

    val qrTarget = qrPreviewTarget
    if (qrTarget != null) {
        OfficerQrCardDialog(
            assignment = qrTarget,
            onDismiss = { qrPreviewTarget = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AbsensiTabContent(
    assignments: List<ExaminerAssignment>,
    records: List<OfficerAttendanceRecord>,
    attendanceTimePolicy: AttendanceTimePolicy,
    isAdmin: Boolean,
    canRecord: Boolean,
    onSaveTimePolicy: (AttendanceTimePolicy) -> Unit,
    onRecordAttendance: (ExaminerAssignment, String, String, String, String, String, Int) -> Unit,
    onMarkAllPresent: (List<ExaminerAssignment>, String) -> Unit,
    onExportRecapPdf: (String, String) -> Unit,
    onExportQrCardsPdf: (List<ExaminerAssignment>) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalPumpaktabColors.current
    val defaultDate = remember { SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).format(Date()) }
    var absensiMode by remember { mutableStateOf("input") } // "input" | "rekap"
    var sessionDate by remember { mutableStateOf(defaultDate) }
    var phaseFilter by remember { mutableStateOf("Semua") }
    var roleFilter by remember { mutableStateOf("Semua") }
    var badalPromptTarget by remember { mutableStateOf<Pair<ExaminerAssignment, OfficerAttendanceRecord?>?>(null) }
    var showQrScanner by remember { mutableStateOf(false) }
    var showPolicyDialog by remember { mutableStateOf(false) }
    var qrPreviewTarget by remember { mutableStateOf<ExaminerAssignment?>(null) }

    val filteredAssignments = remember(assignments, phaseFilter, roleFilter) {
        assignments.filter { a ->
            val pMatch = phaseFilter == "Semua" || a.phase.equals(phaseFilter, ignoreCase = true)
            val rMatch = roleFilter == "Semua" || a.dutyRole.equals(roleFilter, ignoreCase = true)
            pMatch && rMatch
        }
    }

    val recaps = remember(assignments, records, phaseFilter, roleFilter) {
        OperationalAnalyticsEngine.computeAttendanceRecaps(assignments, records, phaseFilter, roleFilter)
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PumpaktabCard(accentBorderColor = semantic.success.copy(alpha = 0.4f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.HowToReg, contentDescription = null, tint = semantic.success)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Absensi & Rekap Kehadiran Petugas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Scan QR otomatis catat waktu & deteksi telat petugas",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (attendanceTimePolicy.autoDetectLate) semantic.warning.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, if (attendanceTimePolicy.autoDetectLate) semantic.warning.copy(alpha = 0.38f) else semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = semantic.warning, modifier = Modifier.size(18.dp))
                            Column {
                                Text(
                                    if (attendanceTimePolicy.autoDetectLate) {
                                        "Batas Tepat Waktu Petugas: ${attendanceTimePolicy.officerLateCutoff}"
                                    } else {
                                        "Deteksi Telat Otomatis: Nonaktif"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Waktu scan QR tercatat otomatis ke rekap petugas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (isAdmin) {
                            OutlinedButton(
                                onClick = { showPolicyDialog = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Atur", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = absensiMode == "input",
                        onClick = { absensiMode = "input" },
                        label = { Text("Input Absensi") },
                        modifier = Modifier.weight(1f).testTag("absensi_mode_input")
                    )
                    FilterChip(
                        selected = absensiMode == "rekap",
                        onClick = { absensiMode = "rekap" },
                        label = { Text("Rekap Kehadiran (${recaps.size})") },
                        modifier = Modifier.weight(1f).testTag("absensi_mode_rekap")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Semua", "pra", "utama", "remidi").forEach { ph ->
                        FilterChip(
                            selected = phaseFilter == ph,
                            onClick = { phaseFilter = ph },
                            label = { Text(if (ph == "Semua") "Semua" else ph.uppercase(), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Semua", "Penyimak", "Korektor", "Badal").forEach { r ->
                        FilterChip(
                            selected = roleFilter == r,
                            onClick = { roleFilter = r },
                            label = { Text(r, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (absensiMode == "input") {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = sessionDate,
                        onValueChange = { sessionDate = it },
                        label = { Text("Tanggal Sesi Absensi") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    if (canRecord && filteredAssignments.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { showQrScanner = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier.weight(1.25f).height(48.dp).testTag("absensi_scan_qr_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Scan QR Hadir", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onExportQrCardsPdf(filteredAssignments) },
                                modifier = Modifier.weight(0.95f).height(48.dp).testTag("absensi_export_qr_pdf"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Kartu QR", maxLines = 1)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = { onMarkAllPresent(filteredAssignments, sessionDate) },
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.success),
                            modifier = Modifier.fillMaxWidth().height(44.dp).testTag("absensi_mark_all_hadir"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tandai Semua Hadir (${filteredAssignments.size})")
                        }
                    } else if (filteredAssignments.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onExportQrCardsPdf(filteredAssignments) },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cetak / Lihat Kartu QR Petugas")
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onExportRecapPdf(phaseFilter, roleFilter) },
                            enabled = recaps.isNotEmpty(),
                            modifier = Modifier.weight(1.2f).height(46.dp).testTag("absensi_export_pdf"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ekspor Rekap PDF", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val sb = StringBuilder("*REKAP KEHADIRAN PETUGAS PUMPAKTAB*\n")
                                sb.append("Filter: $phaseFilter | $roleFilter | Batas Tepat Waktu: ${attendanceTimePolicy.officerLateCutoff}\n\n")
                                recaps.forEachIndexed { idx, r ->
                                    val timeInfo = buildString {
                                        if (r.lastScanTime.isNotBlank()) append(" | Jam: ${r.lastScanTime}")
                                        if (r.totalLateMinutes > 0) append(" | Telat ${r.totalLateMinutes} mnt")
                                    }
                                    sb.append("${idx + 1}. *${r.officerName}* (${r.dutyRoles.joinToString("/")})\n")
                                    sb.append("   Hadir: ${r.hadirCount} | Telat: ${r.telatCount} | Izin: ${r.izinCount} | Sakit: ${r.sakitCount} | Alpha: ${r.alphaCount} | Badal: ${r.servedAsBadalCount}x (${r.attendanceRatePercent}%)$timeInfo\n")
                                }
                                copyToClipboard(context, "Rekap Kehadiran", sb.toString(), "Rekap kehadiran petugas disalin ke Clipboard!")
                            },
                            enabled = recaps.isNotEmpty(),
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Salin WA", maxLines = 1)
                        }
                    }
                }
            }
        }

        if (absensiMode == "input") {
            if (filteredAssignments.isEmpty()) {
                item {
                    PumpaktabCard {
                        Text(
                            "Belum ada daftar petugas untuk diabsen. Silakan tambahkan petugas terlebih dahulu di tab 'Petugas'.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredAssignments, key = { it.id }) { a ->
                    val existingRec = records.firstOrNull {
                        it.assignmentId == a.id && it.sessionDate.equals(sessionDate.trim(), ignoreCase = true)
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        tonalElevation = 1.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(a.officerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${a.dutyRole} • ${a.classOrRegu} • ${a.phase.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        "${a.dayName} ${a.timeRange}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(onClick = { qrPreviewTarget = a }) {
                                        Icon(
                                            Icons.Default.QrCode2,
                                            contentDescription = "Lihat QR ${a.officerName}",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    val curStatus = existingRec?.status ?: "Belum"
                                    val stColor = when (curStatus) {
                                        "Hadir" -> semantic.success
                                        "Telat" -> semantic.warning
                                        "Izin", "Sakit" -> semantic.info
                                        "Badal" -> semantic.warning
                                        "Alpha" -> semantic.danger
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    Surface(color = stColor.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            curStatus,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = stColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            if (existingRec != null && (existingRec.scanTimeText.isNotBlank() || existingRec.notes.isNotBlank())) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (existingRec.scanTimeText.isNotBlank()) {
                                        val isLateRec = existingRec.status.equals("Telat", true) || existingRec.lateMinutes > 0
                                        val badgeColor = if (isLateRec) semantic.warning else semantic.success
                                        Surface(color = badgeColor.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Default.AccessTime, contentDescription = null, tint = badgeColor, modifier = Modifier.size(13.dp))
                                                Text(
                                                    text = buildString {
                                                        append(existingRec.scanTimeText.take(5))
                                                        if (existingRec.lateMinutes > 0) append(" (+${existingRec.lateMinutes}m)")
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = badgeColor,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                    if (existingRec.notes.isNotBlank()) {
                                        Text(
                                            existingRec.notes,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            if (!existingRec?.substituteName.isNullOrBlank()) {
                                Text(
                                    "Digantikan oleh Badal: ${existingRec?.substituteName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.warning,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            if (canRecord) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("Hadir", "Telat", "Izin", "Sakit", "Alpha", "Badal").forEach { st ->
                                        val selected = existingRec?.status == st
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                if (st == "Badal") {
                                                    badalPromptTarget = a to existingRec
                                                } else {
                                                    val nowStr = SimpleDateFormat("HH:mm:ss", Locale("id", "ID")).format(Date())
                                                    val scanT = if (st == "Hadir" || st == "Telat") nowStr else ""
                                                    val lateM = if (st == "Telat") {
                                                        OperationalAnalyticsEngine.computeLateMinutes(nowStr, attendanceTimePolicy.officerLateCutoff)
                                                    } else 0
                                                    onRecordAttendance(a, sessionDate, st, "", "", scanT, lateM)
                                                }
                                            },
                                            label = { Text(st, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Rekap Kehadiran Summary + Per Officer Cards
            item {
                val totalHadir = recaps.sumOf { it.hadirCount }
                val totalIzinSakit = recaps.sumOf { it.izinCount + it.sakitCount }
                val totalBadal = recaps.sumOf { it.servedAsBadalCount }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RecapSummaryTile("Petugas", recaps.size, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    RecapSummaryTile("Hadir", totalHadir, semantic.success, Modifier.weight(1f))
                    RecapSummaryTile("Izin/Skt", totalIzinSakit, semantic.info, Modifier.weight(1f))
                    RecapSummaryTile("Badal", totalBadal, semantic.warning, Modifier.weight(1f))
                }
            }

            if (recaps.isEmpty()) {
                item {
                    PumpaktabCard {
                        Text(
                            "Belum ada catatan kehadiran petugas untuk direkap.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(recaps, key = { it.officerName.lowercase() }) { r ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        tonalElevation = 1.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(r.officerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${r.dutyRoles.joinToString(" / ")} • ${r.assignedClasses.joinToString(", ").ifBlank { "-" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(color = semantic.success.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        "${r.attendanceRatePercent}% (${r.hadirCount + r.telatCount}/${r.totalSessions})",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = semantic.success,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Hadir: ${r.hadirCount}", style = MaterialTheme.typography.labelMedium, color = semantic.success)
                                Text("Telat: ${r.telatCount}", style = MaterialTheme.typography.labelMedium, color = semantic.warning)
                                Text("Izin: ${r.izinCount}", style = MaterialTheme.typography.labelMedium, color = semantic.info)
                                Text("Sakit: ${r.sakitCount}", style = MaterialTheme.typography.labelMedium, color = semantic.info)
                                Text("Badal: ${r.servedAsBadalCount}x", style = MaterialTheme.typography.labelMedium, color = semantic.warning, fontWeight = FontWeight.Bold)
                            }
                            if (r.lastScanTime.isNotBlank() || r.totalLateMinutes > 0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Default.AccessTime, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = buildString {
                                                if (r.lastScanTime.isNotBlank()) append("Jam Scan: ${r.lastScanTime}")
                                                if (r.avgScanTime.isNotBlank() && r.totalSessions > 1) append(" • Avg: ${r.avgScanTime}")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (r.totalLateMinutes > 0) {
                                        Surface(color = semantic.warning.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                "Telat ${r.totalLateMinutes} mnt",
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = semantic.warning,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val badalTarget = badalPromptTarget
    if (badalTarget != null) {
        BadalSubstituteDialog(
            officerName = badalTarget.first.officerName,
            initialSubstitute = badalTarget.second?.substituteName ?: "",
            initialNotes = badalTarget.second?.notes ?: "",
            onDismiss = { badalPromptTarget = null },
            onConfirm = { subName, note ->
                onRecordAttendance(badalTarget.first, sessionDate, "Badal", subName, note, "", 0)
                badalPromptTarget = null
            }
        )
    }

    if (showQrScanner) {
        QrAttendanceScannerDialog(
            sessionDate = sessionDate,
            assignments = assignments,
            existingRecords = records,
            activePhaseFilter = phaseFilter,
            activeRoleFilter = roleFilter,
            attendanceTimePolicy = attendanceTimePolicy,
            onAttendanceScanned = { assignment, status, scanTimeText, lateMinutes, qrNote ->
                onRecordAttendance(assignment, sessionDate, status, "", qrNote, scanTimeText, lateMinutes)
            },
            onDismiss = { showQrScanner = false }
        )
    }

    if (showPolicyDialog) {
        AttendanceLatePolicyDialog(
            initialPolicy = attendanceTimePolicy,
            onDismiss = { showPolicyDialog = false },
            onSave = { updated ->
                onSaveTimePolicy(updated)
                showPolicyDialog = false
            }
        )
    }

    val previewTarget = qrPreviewTarget
    if (previewTarget != null) {
        OfficerQrCardDialog(
            assignment = previewTarget,
            onDismiss = { qrPreviewTarget = null }
        )
    }
}

@Composable
private fun RecapSummaryTile(label: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(count.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
        }
    }
}

@Composable
private fun BadalSubstituteDialog(
    officerName: String,
    initialSubstitute: String,
    initialNotes: String,
    onDismiss: () -> Unit,
    onConfirm: (substituteName: String, notes: String) -> Unit
) {
    var subName by remember { mutableStateOf(initialSubstitute) }
    var notes by remember { mutableStateOf(initialNotes) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Keterangan Badal Pengganti", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Petugas utama: $officerName", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(
                    value = subName,
                    onValueChange = { subName = it },
                    label = { Text("Nama Ustadz Badal Pengganti") },
                    placeholder = { Text("cth: Ustadz Ahmad") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Alasan / Keterangan") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Batal") }
                    Button(
                        onClick = { onConfirm(subName, notes) },
                        enabled = subName.isNotBlank(),
                        modifier = Modifier.weight(1.4f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Simpan Badal")
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String, toastMessage: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
}
