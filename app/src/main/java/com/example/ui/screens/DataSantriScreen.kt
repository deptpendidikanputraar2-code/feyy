package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableView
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.DataSantriPdfRow
import com.example.core.PdfService
import com.example.domain.CurriculumData
import com.example.domain.DashboardAnalyticsEngine
import com.example.domain.ExamScoreValue
import com.example.domain.StudentItem
import com.example.ui.components.PumpaktabCard
import com.example.ui.components.StudentAchievementQrDialog
import com.example.ui.components.StudentBarcodeCardDialog
import com.example.ui.theme.LocalPumpaktabColors
import java.io.File

private data class StudentDisplaySummary(
    val student: StudentItem,
    val hafalan: String,
    val bayan: String,
    val predikat: String,
    val missing: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataSantriScreen(
    students: List<StudentItem>,
    scoresMap: Map<String, Map<String, ExamScoreValue>>,
    checksMap: Map<String, Map<String, Map<String, Boolean>>>,
    taftisyCurriculum: Map<String, List<String>> = CurriculumData.CURRICULUM,
    onExportDataPdf: (String, String, String, List<DataSantriPdfRow>, (File) -> Unit) -> Unit,
    onExportKartuPdf: (List<StudentItem>, (File) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalPumpaktabColors.current

    var examPhase by remember { mutableStateOf("utama") }
    var gender by remember { mutableStateOf("Semua (Pa/Pi)") }
    var selectedClass by remember { mutableStateOf("Semua Kelas") }
    var searchQuery by remember { mutableStateOf("") }
    var showQrAchievementDialog by remember { mutableStateOf(false) }
    var selectedDetailStudent by remember { mutableStateOf<StudentItem?>(null) }
    var selectedQrCardStudent by remember { mutableStateOf<StudentItem?>(null) }

    val availableClasses = remember(students, gender) {
        val gFiltered = when (gender) {
            "Putra" -> students.filter { it.gender.equals("Putra", true) }
            "Putri" -> students.filter { it.gender.equals("Putri", true) }
            else -> students
        }
        listOf("Semua Kelas") + gFiltered.map { it.classId }.distinct().sorted()
    }

    val displayList = remember(students, scoresMap, checksMap, examPhase, gender, selectedClass, searchQuery, taftisyCurriculum) {
        students
            .filter { s ->
                val gMatch = when (gender) {
                    "Putra" -> s.gender.equals("Putra", true)
                    "Putri" -> s.gender.equals("Putri", true)
                    else -> true
                }
                val cMatch = selectedClass == "Semua Kelas" || s.classId == selectedClass
                val qMatch = searchQuery.isBlank() ||
                    s.name.contains(searchQuery, ignoreCase = true) ||
                    s.classId.contains(searchQuery, ignoreCase = true)
                gMatch && cMatch && qMatch
            }
            .map { s ->
                val sc = if (examPhase == "gabungan") {
                    val u = scoresMap["utama"]?.get(s.id)
                    val r = scoresMap["remidi"]?.get(s.id)
                    if (com.example.domain.DashboardAnalyticsEngine.isMuhafadzohPassed(u?.bayan)) u
                    else if (com.example.domain.DashboardAnalyticsEngine.isMuhafadzohRemidiParticipant(u?.bayan) &&
                        r != null && (r.bayan.isNotBlank() || r.score.isNotBlank())
                    ) r
                    else u
                } else {
                    scoresMap[examPhase]?.get(s.id)
                }
                val bayanRaw = sc?.bayan.orEmpty()
                val bayanDisplay = when (bayanRaw) {
                    "G" -> "Ghoib"
                    "" -> "-"
                    else -> bayanRaw
                }
                val hafalanDisplay = when {
                    bayanRaw == "G" -> "-"
                    !sc?.score.isNullOrBlank() -> sc?.score.orEmpty()
                    else -> "-"
                }

                val curr = taftisyCurriculum[s.type].orEmpty()
                val checks = if (examPhase == "gabungan") {
                    val uChecks = checksMap["utama"]?.get(s.id).orEmpty()
                    val rChecks = checksMap["remidi"]?.get(s.id).orEmpty()
                    if (com.example.domain.DashboardAnalyticsEngine.isTaftisyPassed(s, uChecks, taftisyCurriculum)) {
                        uChecks
                    } else if (com.example.domain.DashboardAnalyticsEngine.isTaftisyRemidiParticipant(s, uChecks, taftisyCurriculum) && rChecks.isNotEmpty()) {
                        val merged = uChecks.toMutableMap()
                        rChecks.forEach { (k, v) -> if (v) merged[k] = true }
                        merged
                    } else {
                        uChecks
                    }
                } else {
                    checksMap[examPhase]?.get(s.id).orEmpty()
                }
                val missingList = curr.filter { checks[it] != true }
                val predikat = when {
                    checks.isEmpty() -> "-"
                    curr.isNotEmpty() && missingList.isEmpty() -> "Tam"
                    else -> "Naqish"
                }

                StudentDisplaySummary(
                    student = s,
                    hafalan = hafalanDisplay,
                    bayan = bayanDisplay,
                    predikat = predikat,
                    missing = if (predikat == "Naqish") missingList.joinToString(", ") else "-"
                )
            }
    }

    if (showQrAchievementDialog || selectedDetailStudent != null) {
        StudentAchievementQrDialog(
            students = students,
            scoresMap = scoresMap,
            checksMap = checksMap,
            taftisyCurriculum = taftisyCurriculum,
            initialStudent = selectedDetailStudent,
            onDismiss = {
                showQrAchievementDialog = false
                selectedDetailStudent = null
            }
        )
    }

    selectedQrCardStudent?.let { qrStudent ->
        StudentBarcodeCardDialog(
            student = qrStudent,
            onDismiss = { selectedQrCardStudent = null }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PumpaktabCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.TableView, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Data Perolehan Santri", style = MaterialTheme.typography.titleLarge)
                            Text("${displayList.size} santri ditampilkan", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Button(
                        onClick = {
                            selectedDetailStudent = null
                            showQrAchievementDialog = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(48.dp).testTag("data_scan_qr_achievement")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan QR Perolehan Santri", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Scan QR", maxLines = 1)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    placeholder = { Text("Cari nama santri atau kelas...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("data_search_input"),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        "pra" to "Pra",
                        "utama" to "Utama",
                        "remidi" to "Remidi",
                        "gabungan" to "Akhir"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = examPhase == key,
                            onClick = { examPhase = key },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("data_phase_$key")
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Semua (Pa/Pi)", "Putra", "Putri").forEach { g ->
                        FilterChip(
                            selected = gender == g,
                            onClick = {
                                gender = g
                                selectedClass = "Semua Kelas"
                            },
                            label = { Text(if (g.startsWith("Semua")) "Pa/Pi" else g) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                var classExpanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = classExpanded, onExpandedChange = { classExpanded = !classExpanded }) {
                    OutlinedTextField(
                        value = selectedClass,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Filter Kelas") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = classExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        shape = RoundedCornerShape(14.dp)
                    )
                    ExposedDropdownMenu(expanded = classExpanded, onDismissRequest = { classExpanded = false }) {
                        availableClasses.forEach { cls ->
                            DropdownMenuItem(text = { Text(cls) }, onClick = { selectedClass = cls; classExpanded = false })
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            if (displayList.isEmpty()) return@Button
                            val sb = StringBuilder("*DATA PEROLEHAN SANTRI PUMPAKTAB*\n")
                            sb.append("Fase: *${examPhase.uppercase()}* | Gender: *$gender* | Kelas: *$selectedClass*\n\n")
                            displayList.forEachIndexed { idx, row ->
                                sb.append("*${idx + 1}. ${row.student.name}* (${row.student.classId})\n")
                                sb.append("  ├ Hafalan: ${row.hafalan} (${row.bayan})\n")
                                sb.append("  └ Taftisy: ${row.predikat}${if (row.predikat == "Naqish") " (${row.missing})" else ""}\n\n")
                            }
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Data Santri PUMPAKTAB", sb.toString()))
                            Toast.makeText(context, "Data santri disalin ke Clipboard (siap tempel WA)", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.success),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("data_copy_wa"),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Salin WA", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            fun formatMuh(sc: ExamScoreValue?, fallbackGhoib: Boolean = false): String {
                                val b = sc?.bayan?.trim()?.uppercase().orEmpty()
                                val sVal = sc?.score?.trim().orEmpty()
                                return when {
                                    b == "G" -> "Ghoib"
                                    sVal.isNotBlank() || b.isNotBlank() -> "${sVal.ifBlank { "-" }} (${b.ifBlank { "-" }})"
                                    fallbackGhoib -> "Ghoib"
                                    else -> "-"
                                }
                            }

                            fun formatTaf(student: StudentItem, checks: Map<String, Boolean>, fallbackGhoib: Boolean = false): String {
                                val curr = taftisyCurriculum[student.type].orEmpty()
                                if (checks.isEmpty()) return if (fallbackGhoib) "Ghoib" else "-"
                                val cnt = curr.count { checks[it] == true }
                                return if (curr.isNotEmpty() && cnt == curr.size) "Tam" else "Naqish ($cnt/${curr.size})"
                            }

                            val pdfRows = displayList.map { row ->
                                val st = row.student
                                val curr = taftisyCurriculum[st.type].orEmpty()
                                val praSc = scoresMap["pra"]?.get(st.id)
                                val praChk = checksMap["pra"]?.get(st.id).orEmpty()
                                val utamaSc = scoresMap["utama"]?.get(st.id)
                                val utamaChk = checksMap["utama"]?.get(st.id).orEmpty()
                                val remidiSc = scoresMap["remidi"]?.get(st.id)
                                val remidiChk = checksMap["remidi"]?.get(st.id).orEmpty()

                                val needRemMuh = DashboardAnalyticsEngine.isMuhafadzohRemidiParticipant(utamaSc?.bayan)
                                val needRemTaf = DashboardAnalyticsEngine.isTaftisyRemidiParticipant(st, utamaChk, taftisyCurriculum)

                                val remMuhLabel = when {
                                    remidiSc != null && (remidiSc.score.isNotBlank() || remidiSc.bayan.isNotBlank()) -> formatMuh(remidiSc)
                                    needRemMuh -> "Wajib"
                                    else -> "-"
                                }
                                val mergedRemidiChecks = utamaChk.toMutableMap().apply {
                                    remidiChk.forEach { (k, v) -> if (v) put(k, true) }
                                }
                                val remTafLabel = when {
                                    remidiChk.isNotEmpty() -> formatTaf(st, mergedRemidiChecks)
                                    needRemTaf -> "Wajib"
                                    else -> "-"
                                }

                                val remainingMissing = curr.filter { mergedRemidiChecks[it] != true }
                                val ketLabel = buildString {
                                    if (row.predikat == "Naqish" && row.missing != "-") {
                                        append(row.missing)
                                    } else if (needRemTaf && remainingMissing.isNotEmpty() && mergedRemidiChecks.isNotEmpty()) {
                                        append("Kurang: ${remainingMissing.joinToString(", ")}")
                                    } else if (needRemMuh || needRemTaf) {
                                        val tags = buildList {
                                            if (needRemMuh) add("Muh")
                                            if (needRemTaf) add("Taf")
                                        }
                                        append("Remidi: ${tags.joinToString("/")}")
                                    } else {
                                        append("Tuntas")
                                    }
                                }

                                DataSantriPdfRow(
                                    name = st.name,
                                    classId = st.classId,
                                    hafalan = row.hafalan,
                                    bayan = row.bayan,
                                    predikat = row.predikat,
                                    missing = row.missing,
                                    praMuhafadzoh = formatMuh(praSc),
                                    praTaftisy = formatTaf(st, praChk),
                                    utamaMuhafadzoh = formatMuh(utamaSc, fallbackGhoib = true),
                                    utamaTaftisy = formatTaf(st, utamaChk, fallbackGhoib = true),
                                    remidiMuhafadzoh = remMuhLabel,
                                    remidiTaftisy = remTafLabel,
                                    keterangan = ketLabel
                                )
                            }
                            onExportDataPdf("PRA, UTAMA & REMIDI", gender, selectedClass, pdfRows) { file ->
                                PdfService.sharePdfFile(context, file, "Unduh / Bagikan Data Santri PDF")
                            }
                        },
                        enabled = displayList.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("data_export_pdf"),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Data PDF", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            onExportKartuPdf(displayList.map { it.student }) { file ->
                                PdfService.sharePdfFile(context, file, "Cetak Kartu Pumpaktab PDF")
                            }
                        },
                        enabled = displayList.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("data_export_kartu"),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Kartu", maxLines = 1)
                    }
                }
            }
        }

        if (displayList.isEmpty()) {
            item {
                PumpaktabCard {
                    Text(
                        "Tidak ada data santri yang cocok dengan filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(displayList, key = { it.student.id }) { row ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { selectedDetailStudent = row.student }
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(row.student.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Kelas ${row.student.classId} • ${row.student.gender}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    "Muh: ${row.hafalan} (${row.bayan})",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            IconButton(
                                onClick = { selectedQrCardStudent = row.student },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("data_student_qr_${row.student.id}")
                            ) {
                                Icon(
                                    Icons.Default.QrCode2,
                                    contentDescription = "QR & Bagikan ${row.student.name}",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            val tafColor = when (row.predikat) {
                                "Tam" -> semantic.success
                                "Naqish" -> semantic.warning
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Text(
                                text = "Taftisy: ${row.predikat}",
                                style = MaterialTheme.typography.labelLarge,
                                color = tafColor,
                                fontWeight = FontWeight.Bold
                            )
                            if (row.predikat == "Naqish") {
                                Text(
                                    text = "Kurang: ${row.missing}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.danger,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
