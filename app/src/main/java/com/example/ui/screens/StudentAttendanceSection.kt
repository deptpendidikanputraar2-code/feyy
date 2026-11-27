package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.core.QrAttendanceManager
import com.example.domain.AttendanceTimePolicy
import com.example.domain.OperationalAnalyticsEngine
import com.example.domain.StudentAttendanceRecord
import com.example.domain.StudentItem
import com.example.ui.components.PumpaktabCard
import com.example.ui.components.StudentBarcodeCardDialog
import com.example.ui.components.StudentBarcodeScannerDialog
import com.example.ui.theme.LocalPumpaktabColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudentAttendanceSection(
    students: List<StudentItem>,
    records: List<StudentAttendanceRecord>,
    attendanceTimePolicy: AttendanceTimePolicy,
    isAdmin: Boolean,
    canRecord: Boolean,
    onSaveTimePolicy: (AttendanceTimePolicy) -> Unit,
    onRecordSingle: (StudentItem, String, String, String, String, String, Int) -> Unit,
    onRecordBatch: (List<StudentItem>, String, String, String, String, String, Int) -> Unit,
    onMarkAllPresent: (List<StudentItem>, String, String) -> Unit,
    onExportBarcodeCardsPdf: (List<StudentItem>) -> Unit,
    onExportRecapPdf: (phaseFilter: String, classFilter: String, genderFilter: String) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalPumpaktabColors.current
    val defaultDate = remember { SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).format(Date()) }

    var viewMode by remember { mutableStateOf("input") } // "input" | "rekap"
    var sessionDate by remember { mutableStateOf(defaultDate) }
    var phase by remember { mutableStateOf("utama") } // "harian" | "pra" | "utama" | "remidi"
    var genderFilter by remember { mutableStateOf("Semua") }
    var classFilter by remember { mutableStateOf("Semua Kelas") }
    var classDropdownOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var showScanner by remember { mutableStateOf(false) }
    var showPolicyDialog by remember { mutableStateOf(false) }
    var cardPreviewStudent by remember { mutableStateOf<StudentItem?>(null) }

    val availableClasses = remember(students, genderFilter) {
        val gScoped = if (genderFilter == "Semua") students else students.filter { it.gender.equals(genderFilter, true) }
        listOf("Semua Kelas") + gScoped.map { it.classId }.distinct().sorted()
    }

    val filteredStudents = remember(students, genderFilter, classFilter, searchQuery) {
        students.filter { st ->
            val gOk = genderFilter == "Semua" || st.gender.equals(genderFilter, true)
            val cOk = classFilter == "Semua Kelas" || st.classId.equals(classFilter, true)
            val qOk = searchQuery.isBlank() ||
                st.name.contains(searchQuery, ignoreCase = true) ||
                st.classId.contains(searchQuery, ignoreCase = true) ||
                st.id.contains(searchQuery, ignoreCase = true)
            gOk && cOk && qOk
        }
    }

    val sessionRecordsByStudentId = remember(records, sessionDate, phase) {
        records
            .filter {
                it.sessionDate.equals(sessionDate.trim(), ignoreCase = true) &&
                    it.phase.equals(phase.trim(), ignoreCase = true)
            }
            .associateBy { it.studentId }
    }

    val hadirInScope = remember(filteredStudents, sessionRecordsByStudentId) {
        filteredStudents.count { st ->
            val status = sessionRecordsByStudentId[st.id]?.status
            status.equals("Hadir", true) || status.equals("Telat", true)
        }
    }
    val progressFraction = if (filteredStudents.isEmpty()) 0f else (hadirInScope.toFloat() / filteredStudents.size.toFloat()).coerceIn(0f, 1f)

    val recaps = remember(students, records, phase, classFilter, genderFilter) {
        OperationalAnalyticsEngine.computeStudentAttendanceRecaps(
            students = students,
            records = records,
            phaseFilter = phase,
            classFilter = classFilter,
            genderFilter = genderFilter
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PumpaktabCard(accentBorderColor = semantic.success.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Bolt, contentDescription = null, tint = semantic.success)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Absensi Barcode Cepat Santri", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Scan QR otomatis catat waktu hadir & deteksi telat ke rekap",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                // Cutoff Time Policy Banner (Editable by Admin)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (attendanceTimePolicy.autoDetectLate) {
                        semantic.warning.copy(alpha = 0.12f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (attendanceTimePolicy.autoDetectLate) semantic.warning.copy(alpha = 0.38f) else semantic.cardBorder
                    ),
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
                            Icon(
                                Icons.Default.Schedule,
                                contentDescription = null,
                                tint = if (attendanceTimePolicy.autoDetectLate) semantic.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = if (attendanceTimePolicy.autoDetectLate) {
                                        "Batas Tepat Waktu Santri: ${attendanceTimePolicy.studentLateCutoff}"
                                    } else {
                                        "Deteksi Telat Otomatis: Nonaktif"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (attendanceTimePolicy.autoDetectLate) {
                                        "Scan QR setelah ${attendanceTimePolicy.studentLateCutoff} otomatis tercatat TELAT"
                                    } else {
                                        "Waktu scan tetap dicatat ke rekap tanpa penandaan telat otomatis"
                                    },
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
                                modifier = Modifier.height(36.dp).testTag("admin_late_cutoff_btn")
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
                        selected = viewMode == "input",
                        onClick = { viewMode = "input" },
                        label = { Text("Scan & Input") },
                        modifier = Modifier.weight(1f).testTag("santri_absensi_mode_input")
                    )
                    FilterChip(
                        selected = viewMode == "rekap",
                        onClick = { viewMode = "rekap" },
                        label = { Text("Rekap (${recaps.size})") },
                        modifier = Modifier.weight(1f).testTag("santri_absensi_mode_rekap")
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("harian" to "Harian", "pra" to "Pra", "utama" to "Utama", "remidi" to "Remidi").forEach { (key, lbl) ->
                        FilterChip(
                            selected = phase == key,
                            onClick = { phase = key },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Semua", "Putra", "Putri").forEach { g ->
                        FilterChip(
                            selected = genderFilter == g,
                            onClick = {
                                genderFilter = g
                                classFilter = "Semua Kelas"
                            },
                            label = { Text(g, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                ExposedDropdownMenuBox(
                    expanded = classDropdownOpen,
                    onExpandedChange = { classDropdownOpen = !classDropdownOpen }
                ) {
                    OutlinedTextField(
                        value = classFilter,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Filter Kelas Santri") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = classDropdownOpen) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        shape = RoundedCornerShape(12.dp)
                    )
                    ExposedDropdownMenu(
                        expanded = classDropdownOpen,
                        onDismissRequest = { classDropdownOpen = false }
                    ) {
                        availableClasses.forEach { cls ->
                            DropdownMenuItem(
                                text = { Text(cls) },
                                onClick = {
                                    classFilter = cls
                                    classDropdownOpen = false
                                }
                            )
                        }
                    }
                }

                if (viewMode == "input") {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = sessionDate,
                        onValueChange = { sessionDate = it },
                        label = { Text("Tanggal Sesi Absensi") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // Live Progress Indicator
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Progres Kehadiran ($classFilter)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "$hadirInScope / ${filteredStudents.size} (${(progressFraction * 100).toInt()}%)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = semantic.success
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(6.dp)),
                            color = semantic.success,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }

                    if (canRecord && students.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { showScanner = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier.weight(1.35f).height(50.dp).testTag("santri_scan_barcode_btn"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(19.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Scan Cepat Massal", maxLines = 1, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onExportBarcodeCardsPdf(filteredStudents.ifEmpty { students }) },
                                modifier = Modifier.weight(0.9f).height(50.dp).testTag("santri_export_barcode_pdf"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Kartu", maxLines = 1)
                            }
                        }
                        if (filteredStudents.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = { onMarkAllPresent(filteredStudents, sessionDate, phase) },
                                colors = ButtonDefaults.buttonColors(containerColor = semantic.success),
                                modifier = Modifier.fillMaxWidth().height(44.dp).testTag("santri_mark_all_hadir"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tandai Semua Hadir (${filteredStudents.size})")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        placeholder = { Text("Cari nama santri atau ID...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onExportRecapPdf(phase, classFilter, genderFilter) },
                            enabled = recaps.isNotEmpty(),
                            modifier = Modifier.weight(1.2f).height(46.dp).testTag("santri_rekap_export_pdf"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ekspor Rekap PDF", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val sb = StringBuilder("*REKAP ABSENSI SANTRI PUMPAKTAB*\n")
                                sb.append("Fase: ${phase.uppercase()} | Kelas: $classFilter | Gender: $genderFilter\n")
                                sb.append("Batas Tepat Waktu: ${attendanceTimePolicy.studentLateCutoff}\n\n")
                                recaps.forEachIndexed { idx, r ->
                                    val timeInfo = buildString {
                                        if (r.lastScanTime.isNotBlank()) {
                                            append(" | Jam: ${r.lastScanTime}")
                                            if (r.avgScanTime.isNotBlank() && r.totalSessions > 1) {
                                                append(" (Avg ${r.avgScanTime})")
                                            }
                                        }
                                        if (r.totalLateMinutes > 0) {
                                            append(" | Telat ${r.totalLateMinutes} mnt")
                                        }
                                    }
                                    sb.append("${idx + 1}. *${r.studentName}* (${r.classId}) — Hadir: ${r.hadirCount}, Telat: ${r.telatCount}, Izin: ${r.izinCount}, Sakit: ${r.sakitCount}, Alpha: ${r.alphaCount} (${r.attendanceRatePercent}%)$timeInfo\n")
                                }
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Rekap Absensi Santri", sb.toString()))
                                Toast.makeText(context, "Rekap absensi santri disalin ke Clipboard!", Toast.LENGTH_SHORT).show()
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

        if (viewMode == "input") {
            if (filteredStudents.isEmpty()) {
                item {
                    PumpaktabCard {
                        Text(
                            "Tidak ada data santri yang cocok dengan filter saat ini. Lakukan sinkronisasi data dari menu Pengaturan jika daftar masih kosong.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredStudents, key = { it.id }) { st ->
                    val rec = sessionRecordsByStudentId[st.id]
                    val accent = remember(st.id) { Color(QrAttendanceManager.distinctAccentColorInt(st.id)) }
                    val initials = remember(st.name) { QrAttendanceManager.personInitials(st.name) }
                    val curStatus = rec?.status ?: "Belum"
                    val stColor = when (curStatus) {
                        "Hadir" -> semantic.success
                        "Telat" -> semantic.warning
                        "Izin", "Sakit" -> semantic.info
                        "Alpha" -> semantic.danger
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (curStatus == "Hadir" || curStatus == "Telat") 1.5.dp else 1.dp,
                            color = if (curStatus == "Hadir" || curStatus == "Telat") accent.copy(alpha = 0.65f) else semantic.cardBorder
                        ),
                        tonalElevation = 1.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = accent,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            initials,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        st.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "Kelas ${st.classId} • ${st.gender} • ID: ${st.id}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { cardPreviewStudent = st }) {
                                    Icon(
                                        Icons.Default.QrCode2,
                                        contentDescription = "Lihat Kartu Barcode ${st.name}",
                                        tint = accent,
                                        modifier = Modifier.size(22.dp)
                                    )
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

                            if (rec != null && (rec.scanTimeText.isNotBlank() || rec.notes.isNotBlank())) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (rec.scanTimeText.isNotBlank()) {
                                        val isLateRec = rec.status.equals("Telat", true) || rec.lateMinutes > 0
                                        val badgeColor = if (isLateRec) semantic.warning else semantic.success
                                        Surface(
                                            color = badgeColor.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.AccessTime,
                                                    contentDescription = null,
                                                    tint = badgeColor,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = buildString {
                                                        append(rec.scanTimeText.take(5))
                                                        if (rec.lateMinutes > 0) append(" (+${rec.lateMinutes}m)")
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = badgeColor,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                    if (rec.notes.isNotBlank()) {
                                        Text(
                                            rec.notes,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            if (canRecord) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("Hadir", "Telat", "Izin", "Sakit", "Alpha").forEach { stOpt ->
                                        FilterChip(
                                            selected = rec?.status == stOpt,
                                            onClick = {
                                                val nowStr = SimpleDateFormat("HH:mm:ss", Locale("id", "ID")).format(Date())
                                                val scanT = if (stOpt == "Hadir" || stOpt == "Telat") nowStr else ""
                                                val lateM = if (stOpt == "Telat") {
                                                    OperationalAnalyticsEngine.computeLateMinutes(nowStr, attendanceTimePolicy.studentLateCutoff)
                                                } else 0
                                                onRecordSingle(st, sessionDate, phase, stOpt, "Input manual", scanT, lateM)
                                            },
                                            label = { Text(stOpt, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                val totalHadir = recaps.sumOf { it.hadirCount }
                val totalTelat = recaps.sumOf { it.telatCount }
                val totalIzinSkt = recaps.sumOf { it.izinCount + it.sakitCount }
                val totalAlpha = recaps.sumOf { it.alphaCount }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudentRecapTile("Hadir", totalHadir, semantic.success, Modifier.weight(1f))
                    StudentRecapTile("Telat", totalTelat, semantic.warning, Modifier.weight(1f))
                    StudentRecapTile("Izin/Skt", totalIzinSkt, semantic.info, Modifier.weight(1f))
                    StudentRecapTile("Alpha", totalAlpha, semantic.danger, Modifier.weight(1f))
                }
            }

            if (recaps.isEmpty()) {
                item {
                    PumpaktabCard {
                        Text(
                            "Belum ada catatan absensi santri untuk direkap.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(recaps, key = { it.studentId }) { r ->
                    val accent = remember(r.studentId) { Color(QrAttendanceManager.distinctAccentColorInt(r.studentId)) }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        tonalElevation = 1.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = accent,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                QrAttendanceManager.personInitials(r.studentName),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                    Column {
                                        Text(r.studentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "Kelas ${r.classId} • ${r.gender}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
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
                                Text("Alpha: ${r.alphaCount}", style = MaterialTheme.typography.labelMedium, color = semantic.danger)
                            }
                            if (r.lastScanTime.isNotBlank() || r.totalLateMinutes > 0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.AccessTime,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = buildString {
                                                if (r.lastScanTime.isNotBlank()) append("Jam Scan: ${r.lastScanTime}")
                                                if (r.avgScanTime.isNotBlank() && r.totalSessions > 1) {
                                                    append(" • Rata-rata: ${r.avgScanTime}")
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    if (r.totalLateMinutes > 0) {
                                        Surface(
                                            color = semantic.warning.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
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

    if (showScanner) {
        StudentBarcodeScannerDialog(
            sessionDate = sessionDate,
            phase = phase,
            activeClassFilter = classFilter,
            students = students,
            targetScopeCount = filteredStudents.size.coerceAtLeast(1),
            existingRecords = records,
            attendanceTimePolicy = attendanceTimePolicy,
            onBatchScanned = { batch, status, scanTimeText, lateMinutes, note ->
                onRecordBatch(batch, sessionDate, phase, status, note, scanTimeText, lateMinutes)
            },
            onDismiss = { showScanner = false }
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

    val previewSt = cardPreviewStudent
    if (previewSt != null) {
        StudentBarcodeCardDialog(
            student = previewSt,
            onDismiss = { cardPreviewStudent = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceLatePolicyDialog(
    initialPolicy: AttendanceTimePolicy,
    onDismiss: () -> Unit,
    onSave: (AttendanceTimePolicy) -> Unit
) {
    val semantic = LocalPumpaktabColors.current
    var autoDetectLate by remember(initialPolicy) { mutableStateOf(initialPolicy.autoDetectLate) }
    var studentCutoff by remember(initialPolicy) { mutableStateOf(initialPolicy.studentLateCutoff) }
    var officerCutoff by remember(initialPolicy) { mutableStateOf(initialPolicy.officerLateCutoff) }
    val presets = remember { listOf("06:45", "07:00", "07:15", "07:30", "08:00", "13:30", "19:00", "20:00") }

    fun shiftMinutes(raw: String, delta: Int, fallback: String): String {
        val current = OperationalAnalyticsEngine.parseTimeToMinutesOfDay(raw)
            ?: OperationalAnalyticsEngine.parseTimeToMinutesOfDay(fallback)
            ?: (7 * 60 + 30)
        return OperationalAnalyticsEngine.formatMinutesOfDay((current + delta).coerceIn(0, 23 * 60 + 59))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = semantic.warning)
                        Column {
                            Text("Atur Batas Waktu Telat", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Pengaturan Admin • Berlaku otomatis saat scan QR",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Deteksi Telat Otomatis", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Otomatis ubah status jadi TELAT & hitung menit keterlambatan bila melewati batas",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = autoDetectLate,
                            onCheckedChange = { autoDetectLate = it },
                            modifier = Modifier.testTag("late_policy_auto_switch")
                        )
                    }
                }

                HorizontalDivider()

                // Batas Telat Santri
                Text("Batas Tepat Waktu Santri (Format 24 Jam JJ:MM)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { studentCutoff = shiftMinutes(studentCutoff, -5, "07:30") },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp)
                    ) { Text("-5m") }
                    OutlinedTextField(
                        value = studentCutoff,
                        onValueChange = { studentCutoff = it.take(5) },
                        label = { Text("Santri (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("student_late_cutoff_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedButton(
                        onClick = { studentCutoff = shiftMinutes(studentCutoff, 5, "07:30") },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp)
                    ) { Text("+5m") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = studentCutoff == preset,
                            onClick = { studentCutoff = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                HorizontalDivider()

                // Batas Telat Petugas
                Text("Batas Tepat Waktu Petugas (Format 24 Jam JJ:MM)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { officerCutoff = shiftMinutes(officerCutoff, -5, "07:15") },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp)
                    ) { Text("-5m") }
                    OutlinedTextField(
                        value = officerCutoff,
                        onValueChange = { officerCutoff = it.take(5) },
                        label = { Text("Petugas (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("officer_late_cutoff_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedButton(
                        onClick = { officerCutoff = shiftMinutes(officerCutoff, 5, "07:15") },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp)
                    ) { Text("+5m") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = officerCutoff == preset,
                            onClick = { officerCutoff = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(0.8f).height(48.dp)) {
                        Text("Batal")
                    }
                    Button(
                        onClick = {
                            onSave(
                                AttendanceTimePolicy(
                                    autoDetectLate = autoDetectLate,
                                    studentLateCutoff = OperationalAnalyticsEngine.normalizeCutoffTime(studentCutoff, "07:30"),
                                    officerLateCutoff = OperationalAnalyticsEngine.normalizeCutoffTime(officerCutoff, "07:15")
                                )
                            )
                        },
                        modifier = Modifier.weight(1.4f).height(48.dp).testTag("save_late_policy_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Simpan Batas Waktu", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentRecapTile(label: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(count.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}
