package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.PdfService
import com.example.domain.CurriculumData
import com.example.domain.ExamKind
import com.example.domain.ExamScoreValue
import com.example.domain.StudentItem
import com.example.ui.components.PumpaktabCard
import com.example.ui.theme.AmiriArabicFamily
import com.example.ui.theme.LocalPumpaktabColors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PenilaianScreen(
    students: List<StudentItem>,
    scoresMap: Map<String, Map<String, ExamScoreValue>>,
    checksMap: Map<String, Map<String, Map<String, Boolean>>>,
    muhafadzohLimits: Map<String, Map<String, CurriculumData.MemorizationLimit>> = CurriculumData.MEMORIZATION_LIMITS,
    taftisyCurriculum: Map<String, List<String>> = CurriculumData.CURRICULUM,
    canEditLimits: Boolean = false,
    onOpenEditLimits: () -> Unit = {},
    onUpdateScore: (phase: String, studentId: String, score: String, bayan: String) -> Unit,
    onUpdateCheck: (phase: String, studentId: String, subject: String, checked: Boolean) -> Unit,
    onMarkAllTam: (phase: String, student: StudentItem) -> Unit,
    onSaveBulk: (phase: String, isTaftisy: Boolean, displayStudents: List<StudentItem>) -> Unit,
    onExportBlangko: (title: String, subtitle: String, studentsList: List<StudentItem>, isTaftisy: Boolean, phase: String, onReady: (File) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalPumpaktabColors.current

    var selectedExam by remember { mutableStateOf(ExamKind.UTAMA_MUHAFADZOH) }
    var gender by remember { mutableStateOf("Putra") }
    var semester by remember { mutableStateOf("1") }
    var selectedClass by remember { mutableStateOf("") }
    var selectedRegu by remember { mutableStateOf("Regu 1") }
    var onlyNeedRemidi by remember { mutableStateOf(true) }
    var activePopupIndex by remember { mutableStateOf<Int?>(null) }

    val useReguFilter = selectedExam == ExamKind.UTAMA_MUHAFADZOH
    val isRemidi = selectedExam.isRemidi
    val isTaftisy = !selectedExam.isMuhafadzoh
    val phase = selectedExam.phase

    val genderStudents = remember(students, gender) {
        students.filter { it.gender.equals(gender, ignoreCase = true) }
    }
    val remidiScopeStudents = remember(genderStudents, isRemidi, onlyNeedRemidi, isTaftisy, scoresMap, checksMap, taftisyCurriculum) {
        if (isRemidi && onlyNeedRemidi) {
            genderStudents.filter { stu ->
                com.example.domain.DashboardAnalyticsEngine.needsUtamaRemidi(
                    student = stu,
                    isMuhafadzoh = !isTaftisy,
                    scoresMap = scoresMap,
                    checksMap = checksMap,
                    taftisyCurriculum = taftisyCurriculum
                )
            }
        } else {
            genderStudents
        }
    }
    val availableClasses = remember(remidiScopeStudents) {
        listOf("Semua Kelas") + remidiScopeStudents.map { it.classId }.distinct().sorted()
    }
    LaunchedEffect(useReguFilter, availableClasses) {
        if (!useReguFilter && !availableClasses.contains(selectedClass)) {
            selectedClass = availableClasses.firstOrNull().orEmpty()
        }
    }
    LaunchedEffect(selectedExam, gender, selectedClass, selectedRegu, onlyNeedRemidi) {
        activePopupIndex = null
    }

    val studentLimit = if (gender == "Putra") 12 else 15
    val totalRegu = remember(genderStudents.size, studentLimit) {
        ((genderStudents.size + studentLimit - 1) / studentLimit).coerceAtLeast(1)
    }
    val availableRegus = remember(totalRegu) {
        (1..totalRegu).map { "Regu $it" }
    }
    LaunchedEffect(useReguFilter, availableRegus) {
        if (useReguFilter && !availableRegus.contains(selectedRegu)) {
            selectedRegu = availableRegus.firstOrNull() ?: "Regu 1"
        }
    }

    val displayStudents = remember(genderStudents, remidiScopeStudents, useReguFilter, isRemidi, selectedRegu, selectedClass, studentLimit) {
        when {
            useReguFilter -> {
                val reguIdx = selectedRegu.removePrefix("Regu ").toIntOrNull()?.minus(1)?.coerceAtLeast(0) ?: 0
                val start = reguIdx * studentLimit
                if (start < genderStudents.size) {
                    genderStudents.subList(start, (start + studentLimit).coerceAtMost(genderStudents.size))
                } else {
                    emptyList()
                }
            }
            isRemidi -> {
                if (selectedClass.isBlank() || selectedClass == "Semua Kelas") remidiScopeStudents
                else remidiScopeStudents.filter { it.classId == selectedClass }
            }
            else -> {
                if (selectedClass.isBlank() || selectedClass == "Semua Kelas") genderStudents
                else genderStudents.filter { it.classId == selectedClass }
            }
        }
    }

    val uniqueTypes = remember(displayStudents) { displayStudents.map { it.type }.distinct() }
    val sampleLimit = remember(displayStudents, semester, muhafadzohLimits) {
        val type = displayStudents.firstOrNull()?.type
        type?.let { muhafadzohLimits[it]?.get(semester) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PumpaktabCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.EditNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Penilaian Ujian", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ExamKind.entries) { kind ->
                        FilterChip(
                            selected = selectedExam == kind,
                            onClick = { selectedExam = kind },
                            label = { Text(kind.label) },
                            modifier = Modifier.testTag("nilai_tab_${kind.key}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Putra", "Putri").forEach { g ->
                        FilterChip(
                            selected = gender == g,
                            onClick = { gender = g },
                            label = { Text(g) },
                            modifier = Modifier.weight(1f).testTag("nilai_gender_$g")
                        )
                    }
                    FilterChip(
                        selected = true,
                        onClick = { semester = if (semester == "1") "2" else "1" },
                        label = { Text("Semester $semester") },
                        modifier = Modifier.testTag("nilai_semester")
                    )
                }

                if (isRemidi) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = onlyNeedRemidi,
                            onClick = { onlyNeedRemidi = true },
                            label = { Text("Peserta Remidi (${remidiScopeStudents.size})", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f).testTag("nilai_remidi_only")
                        )
                        FilterChip(
                            selected = !onlyNeedRemidi,
                            onClick = { onlyNeedRemidi = false },
                            label = { Text("Semua Santri", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f).testTag("nilai_remidi_all")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                var groupExpanded by remember { mutableStateOf(false) }
                val groupOptions = if (useReguFilter) availableRegus else availableClasses
                val currentGroup = if (useReguFilter) selectedRegu else selectedClass.ifBlank { "Semua Kelas" }
                ExposedDropdownMenuBox(
                    expanded = groupExpanded,
                    onExpandedChange = { groupExpanded = !groupExpanded }
                ) {
                    OutlinedTextField(
                        value = currentGroup,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(if (useReguFilter) "Pilih Regu ($studentLimit santri/regu)" else "Filter Kelas") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = groupExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("nilai_group_dropdown"),
                        shape = RoundedCornerShape(14.dp)
                    )
                    ExposedDropdownMenu(
                        expanded = groupExpanded,
                        onDismissRequest = { groupExpanded = false }
                    ) {
                        groupOptions.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt) },
                                onClick = {
                                    if (useReguFilter) selectedRegu = opt else selectedClass = opt
                                    groupExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Batas Hafalan / Kurikulum Card
        if (displayStudents.isNotEmpty()) {
            item {
                PumpaktabCard {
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
                            Icon(Icons.Default.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = if (isTaftisy) "Kurikulum Kitab (${uniqueTypes.joinToString(", ")})"
                                else "Batas Hafalan • ${sampleLimit?.nadhom ?: "Campuran"}",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        if (canEditLimits) {
                            TextButton(onClick = onOpenEditLimits) {
                                Text("Ubah")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (isTaftisy) {
                        uniqueTypes.forEach { type ->
                            val books = taftisyCurriculum[type].orEmpty()
                            Text(
                                text = "Tipe $type: ${books.joinToString(", ")}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (sampleLimit != null) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            BatasBadge("Rodi' (R)", sampleLimit.r, sampleLimit.isArabic, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                            Spacer(modifier = Modifier.width(6.dp))
                            BatasBadge("Mutawasit (M)", sampleLimit.m, sampleLimit.isArabic, semantic.info, Modifier.weight(1f))
                            Spacer(modifier = Modifier.width(6.dp))
                            BatasBadge("Jayyid (J)", sampleLimit.j, sampleLimit.isArabic, semantic.success, Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Action Bar: Save + PDF Blangko
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onSaveBulk(phase, isTaftisy, displayStudents) },
                    enabled = displayStudents.isNotEmpty(),
                    modifier = Modifier.weight(1.3f).height(48.dp).testTag("nilai_save_bulk"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan Nilai")
                }
                OutlinedButton(
                    onClick = {
                        val title = "Blangko ${selectedExam.label}"
                        val sub = "Gender: $gender • Semester $semester • ${if (useReguFilter) selectedRegu else selectedClass.ifBlank { "Semua Kelas" }}"
                        onExportBlangko(title, sub, displayStudents, isTaftisy, phase) { file ->
                            PdfService.sharePdfFile(context, file, "Bagikan Blangko F4 PDF")
                        }
                    },
                    enabled = displayStudents.isNotEmpty(),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("nilai_export_blangko"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Blangko PDF")
                }
            }
        }

        if (displayStudents.isEmpty()) {
            item {
                PumpaktabCard {
                    Text(
                        text = if (isRemidi && onlyNeedRemidi && genderStudents.isNotEmpty()) {
                            "Tidak ada peserta remidi pada filter ini. Peserta remidi adalah santri berpredikat Rodi' (R), Naqish, atau Ghoib pada ujian Utama."
                        } else {
                            "Belum ada daftar santri untuk kategori ini. Tekan tombol sinkronisasi untuk memuat data dari Google Sheet."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            itemsIndexed(displayStudents, key = { _, s -> s.id }) { idx, student ->
                val stuScore = scoresMap[phase]?.get(student.id)
                val stuChecks = checksMap[phase]?.get(student.id).orEmpty()
                val curriculum = taftisyCurriculum[student.type].orEmpty()
                val checkedCount = curriculum.count { stuChecks[it] == true }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_score_card_${student.id}")
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { activePopupIndex = idx },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    tonalElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${idx + 1}. ${student.name}",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Kelas ${student.classId} • Tipe ${student.type}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isRemidi) {
                                val utamaSummary = if (isTaftisy) {
                                    val uChecks = checksMap["utama"]?.get(student.id).orEmpty()
                                    val uCnt = curriculum.count { uChecks[it] == true }
                                    when {
                                        uChecks.isEmpty() -> "Utama: Ghoib"
                                        curriculum.isNotEmpty() && uCnt == curriculum.size -> "Utama: Tam"
                                        else -> "Utama: Naqish ($uCnt/${curriculum.size})"
                                    }
                                } else {
                                    val uSc = scoresMap["utama"]?.get(student.id)
                                    val ub = uSc?.bayan.orEmpty().ifBlank { "G" }
                                    val us = uSc?.score.orEmpty().ifBlank { "-" }
                                    "Utama: $us ($ub)"
                                }
                                Text(
                                    text = "$utamaSummary → Sesi Remidi",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.warning,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (isTaftisy) {
                            val pred = when {
                                stuChecks.isEmpty() -> "Belum"
                                curriculum.isNotEmpty() && checkedCount == curriculum.size -> "Tam"
                                else -> "Naqish ($checkedCount/${curriculum.size})"
                            }
                            val color = when {
                                pred == "Tam" -> semantic.success
                                pred.startsWith("Naqish") -> semantic.warning
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Surface(color = color.copy(alpha = 0.16f), shape = RoundedCornerShape(10.dp)) {
                                Text(
                                    pred,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = color
                                )
                            }
                        } else {
                            val bayan = stuScore?.bayan.orEmpty()
                            val scoreText = stuScore?.score.orEmpty()
                            val color = when (bayan) {
                                "J" -> semantic.success
                                "M" -> semantic.info
                                "R" -> MaterialTheme.colorScheme.secondary
                                "G" -> semantic.danger
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (scoreText.isNotBlank()) {
                                    Text(
                                        text = scoreText,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(color = color.copy(alpha = 0.16f), shape = RoundedCornerShape(10.dp)) {
                                    Text(
                                        text = if (bayan.isBlank()) "Isi Nilai" else bayan,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = color
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val popupIdx = activePopupIndex
    if (popupIdx != null && popupIdx in displayStudents.indices) {
        val currentStudent = displayStudents[popupIdx]
        val utamaRefText = if (isRemidi) {
            if (isTaftisy) {
                val curr = taftisyCurriculum[currentStudent.type].orEmpty()
                val uChecks = checksMap["utama"]?.get(currentStudent.id).orEmpty()
                val missing = curr.filter { uChecks[it] != true }
                if (uChecks.isEmpty()) "Nilai Utama: Ghoib" else if (missing.isEmpty()) "Nilai Utama: Tam" else "Utama Kurang: ${missing.joinToString(", ")}"
            } else {
                val uSc = scoresMap["utama"]?.get(currentStudent.id)
                "Nilai Utama: ${uSc?.score?.ifBlank { "-" } ?: "-"} (${uSc?.bayan?.ifBlank { "G" } ?: "G"})"
            }
        } else null

        if (isTaftisy) {
            TaftisyScoreDialog(
                student = currentStudent,
                curriculum = taftisyCurriculum[currentStudent.type].orEmpty(),
                checks = checksMap[phase]?.get(currentStudent.id).orEmpty(),
                utamaReference = utamaRefText,
                onToggleSubject = { sub, next -> onUpdateCheck(phase, currentStudent.id, sub, next) },
                onMarkAllTam = { onMarkAllTam(phase, currentStudent) },
                onDismiss = { activePopupIndex = null },
                onNext = {
                    activePopupIndex = if (popupIdx < displayStudents.lastIndex) popupIdx + 1 else null
                }
            )
        } else {
            val limits = muhafadzohLimits[currentStudent.type]?.get(semester)
            val existing = scoresMap[phase]?.get(currentStudent.id) ?: ExamScoreValue()
            MuhafadzohScoreDialog(
                student = currentStudent,
                limits = limits,
                initialScore = existing.score,
                initialBayan = existing.bayan,
                utamaReference = utamaRefText,
                onScoreChanged = { newScore, newBayan ->
                    onUpdateScore(phase, currentStudent.id, newScore, newBayan)
                },
                onDismiss = { activePopupIndex = null },
                onNext = {
                    activePopupIndex = if (popupIdx < displayStudents.lastIndex) popupIdx + 1 else null
                }
            )
        }
    }
}

@Composable
private fun BatasBadge(
    label: String,
    range: String,
    isArabic: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = color)
            Spacer(modifier = Modifier.height(2.dp))
            CompositionLocalProvider(
                LocalLayoutDirection provides if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                Text(
                    text = range,
                    fontFamily = if (isArabic) AmiriArabicFamily else MaterialTheme.typography.labelLarge.fontFamily,
                    fontSize = if (isArabic) 14.sp else 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun MuhafadzohScoreDialog(
    student: StudentItem,
    limits: CurriculumData.MemorizationLimit?,
    initialScore: String,
    initialBayan: String,
    utamaReference: String?,
    onScoreChanged: (String, String) -> Unit,
    onDismiss: () -> Unit,
    onNext: () -> Unit
) {
    val semantic = LocalPumpaktabColors.current
    var scoreText by remember(student.id) { mutableStateOf(initialScore) }
    var bayanText by remember(student.id) { mutableStateOf(initialBayan) }
    val isArabic = limits?.isArabic == true

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
        ) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(student.name.uppercase(), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Text("Kelas ${student.classId} • ${limits?.nadhom ?: "-"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                if (!utamaReference.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(color = semantic.warning.copy(alpha = 0.16f), shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = utamaReference,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = semantic.warning,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = scoreText,
                    onValueChange = { input ->
                        scoreText = input
                        val autoBayan = if (!isArabic) CurriculumData.calculateAlBayan(input, limits) else null
                        val nextBayan = autoBayan ?: bayanText
                        bayanText = nextBayan
                        onScoreChanged(input, nextBayan)
                    },
                    enabled = bayanText != "G",
                    label = { Text(if (isArabic) "Maqro' / Lafadz Tasrif" else "Angka Hafalan") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (isArabic) KeyboardType.Text else KeyboardType.Number
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("popup_score_input"),
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))
                Text("Pilih Al-Bayan", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("R", "M", "J", "G").forEach { b ->
                        val selected = bayanText == b
                        val c = when (b) {
                            "J" -> semantic.success
                            "M" -> semantic.info
                            "R" -> MaterialTheme.colorScheme.secondary
                            else -> semantic.danger
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    val nextB = if (selected) "" else b
                                    if (nextB == "G") scoreText = ""
                                    bayanText = nextB
                                    onScoreChanged(scoreText, nextB)
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) c.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) c else Color.Transparent)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                Text(b, style = MaterialTheme.typography.titleMedium, color = if (selected) c else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp)) {
                        Text("Tutup")
                    }
                    Button(onClick = onNext, modifier = Modifier.weight(1.5f).height(48.dp), shape = RoundedCornerShape(14.dp)) {
                        Text("Simpan & Lanjut")
                    }
                }
            }
        }
    }
}

@Composable
private fun TaftisyScoreDialog(
    student: StudentItem,
    curriculum: List<String>,
    checks: Map<String, Boolean>,
    utamaReference: String?,
    onToggleSubject: (String, Boolean) -> Unit,
    onMarkAllTam: () -> Unit,
    onDismiss: () -> Unit,
    onNext: () -> Unit
) {
    val semantic = LocalPumpaktabColors.current

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(student.name.uppercase(), style = MaterialTheme.typography.titleLarge)
                Text("Taftisy Kitab • Kelas ${student.classId}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                if (!utamaReference.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(color = semantic.warning.copy(alpha = 0.16f), shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = utamaReference,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = semantic.warning
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    curriculum.forEach { sub ->
                        val isChecked = checks[sub] == true
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onToggleSubject(sub, !isChecked) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isChecked) semantic.success.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (isChecked) semantic.success else Color.Transparent)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(sub, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Checkbox(checked = isChecked, onCheckedChange = { onToggleSubject(sub, it) })
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onMarkAllTam,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.success),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tandai Semua Tam")
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp)) {
                        Text("Tutup")
                    }
                    Button(onClick = onNext, modifier = Modifier.weight(1.5f).height(48.dp), shape = RoundedCornerShape(14.dp)) {
                        Text("Simpan & Lanjut")
                    }
                }
            }
        }
    }
}
