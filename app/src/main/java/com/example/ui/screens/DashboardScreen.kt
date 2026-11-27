package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AngkatanRankingItem
import com.example.domain.ClassRecapItem
import com.example.domain.CurriculumData
import com.example.domain.DashboardAnalyticsEngine
import com.example.domain.ExamKind
import com.example.domain.ExamScoreValue
import com.example.domain.RemidiDashboardFilter
import com.example.domain.RemidiEvaluationSummary
import com.example.domain.StudentItem
import com.example.ui.components.PumpaktabCard
import com.example.ui.components.StudentAchievementQrDialog
import com.example.ui.theme.LocalPumpaktabColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    students: List<StudentItem>,
    scoresMap: Map<String, Map<String, ExamScoreValue>>,
    checksMap: Map<String, Map<String, Map<String, Boolean>>>,
    taftisyCurriculum: Map<String, List<String>> = CurriculumData.CURRICULUM
) {
    val context = LocalContext.current
    val semantic = LocalPumpaktabColors.current

    var selectedExam by remember { mutableStateOf(ExamKind.UTAMA_MUHAFADZOH) }
    var selectedRemidiFilter by remember { mutableStateOf(RemidiDashboardFilter.SESI_DIPILIH) }
    var selectedGender by remember { mutableStateOf("Semua (Pa/Pi)") }
    var selectedSemester by remember { mutableStateOf("1") }
    var selectedClass by remember { mutableStateOf("Semua Kelas") }
    var isRadarExpanded by remember { mutableStateOf(false) }
    var showQrAchievementScanner by remember { mutableStateOf(false) }

    val availableClasses = remember(students, selectedGender) {
        val gFiltered = when (selectedGender) {
            "Putra" -> students.filter { it.gender.equals("Putra", true) }
            "Putri" -> students.filter { it.gender.equals("Putri", true) }
            else -> students
        }
        listOf("Semua Kelas") + gFiltered.map { it.classId }.distinct().sorted()
    }

    val analytics = remember(students, scoresMap, checksMap, selectedExam, selectedRemidiFilter, selectedGender, selectedClass, taftisyCurriculum) {
        DashboardAnalyticsEngine.compute(
            students = students,
            scoresMap = scoresMap,
            checksMap = checksMap,
            examKind = selectedExam,
            genderFilter = selectedGender,
            classFilter = if (availableClasses.contains(selectedClass)) selectedClass else "Semua Kelas",
            remidiFilter = selectedRemidiFilter,
            taftisyCurriculum = taftisyCurriculum
        )
    }

    if (showQrAchievementScanner) {
        StudentAchievementQrDialog(
            students = students,
            scoresMap = scoresMap,
            checksMap = checksMap,
            taftisyCurriculum = taftisyCurriculum,
            onDismiss = { showQrAchievementScanner = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Filters & Overall Performance Ring
        item {
            PumpaktabCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Analytics, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Dasbor Analitik Performa", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${analytics.totalStudents} Santri • Semester $selectedSemester",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showQrAchievementScanner = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.height(44.dp).testTag("dash_scan_qr_achievement")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan QR Perolehan Santri", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("QR Santri", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                // ExamKind Selector Chips (Pra, Utama, Remidi Utama)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ExamKind.entries) { kind ->
                        FilterChip(
                            selected = selectedExam == kind,
                            onClick = {
                                selectedExam = kind
                                if (kind.isRemidi && selectedRemidiFilter == RemidiDashboardFilter.SESI_DIPILIH) {
                                    selectedRemidiFilter = RemidiDashboardFilter.KHUSUS_REMIDI
                                } else if (kind.phase == "pra") {
                                    selectedRemidiFilter = RemidiDashboardFilter.SESI_DIPILIH
                                }
                            },
                            label = { Text(kind.label, style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.testTag("dash_exam_${kind.key}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                // Filter Remidi Chips
                Text(
                    text = "Filter Sesi & Remidi",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    RemidiDashboardFilter.entries.forEach { rf ->
                        FilterChip(
                            selected = selectedRemidiFilter == rf,
                            onClick = { selectedRemidiFilter = rf },
                            label = {
                                Text(
                                    rf.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dash_remidi_filter_${rf.key}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                // Gender & Semester Row
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Semua (Pa/Pi)", "Putra", "Putri").forEach { g ->
                        FilterChip(
                            selected = selectedGender == g,
                            onClick = {
                                selectedGender = g
                                selectedClass = "Semua Kelas"
                            },
                            label = { Text(if (g.startsWith("Semua")) "Pa/Pi" else g, style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dash_gender_$g")
                        )
                    }
                    FilterChip(
                        selected = true,
                        onClick = { selectedSemester = if (selectedSemester == "1") "2" else "1" },
                        label = { Text("Smt $selectedSemester", style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag("dash_semester_toggle")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Class Dropdown
                var classExpanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = classExpanded,
                    onExpandedChange = { classExpanded = !classExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedClass,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Filter Kelas") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = classExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("dash_class_dropdown"),
                        shape = RoundedCornerShape(14.dp)
                    )
                    ExposedDropdownMenu(
                        expanded = classExpanded,
                        onDismissRequest = { classExpanded = false }
                    ) {
                        availableClasses.forEach { cls ->
                            DropdownMenuItem(
                                text = { Text(cls) },
                                onClick = {
                                    selectedClass = cls
                                    classExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Animated Success Rate Ring + Breakdown Bars
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    SuccessRateRing(rate = analytics.successRate)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (analytics.examKind.isMuhafadzoh) {
                            BreakdownBar("Jayyid (J)", analytics.jayyid, analytics.pct(analytics.jayyid), semantic.success)
                            BreakdownBar("Mutawasit (M)", analytics.mutawasit, analytics.pct(analytics.mutawasit), semantic.info)
                            BreakdownBar("Rodi' (R)", analytics.rodi, analytics.pct(analytics.rodi), MaterialTheme.colorScheme.secondary)
                            BreakdownBar("Ghoib (G)", analytics.ghoib, analytics.pct(analytics.ghoib), semantic.danger)
                        } else {
                            BreakdownBar("Tam", analytics.tam, analytics.pct(analytics.tam), semantic.success)
                            BreakdownBar("Naqish", analytics.naqish, analytics.pct(analytics.naqish), semantic.warning)
                            BreakdownBar("Ghoib", analytics.ghoib, analytics.pct(analytics.ghoib), semantic.danger)
                        }
                    }
                }
            }
        }

        // 1b. Evaluasi Perolehan Utama & Sesi Remidi
        if (selectedExam.phase != "pra") {
            item {
                RemidiEvaluationCard(
                    summary = analytics.remidiEvaluation,
                    isMuhafadzoh = analytics.examKind.isMuhafadzoh,
                    activeRemidiFilter = analytics.remidiFilter
                )
            }
        }

        // 2. Detailed Per-Class Acquisition Recap Cards (Filtered by Class & Gender)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Rekapan Perolehan Detail Per Kelas",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (analytics.classRecaps.isEmpty()) {
                    PumpaktabCard {
                        Text(
                            "Belum ada data kelas pada filter $selectedGender ($selectedClass).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(analytics.classRecaps, key = { it.classId }) { recap ->
                            ClassRecapCard(
                                recap = recap,
                                isMuhafadzoh = analytics.examKind.isMuhafadzoh
                            )
                        }
                    }
                }
            }
        }

        // 3. Overall Class & Angkatan Best/Worst Rankings (respecting Putra/Putri filter)
        item {
            PumpaktabCard(accentBorderColor = semantic.gold.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = semantic.gold)
                    Column {
                        Text("Peringkat Terbaik & Terburuk", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Filter: $selectedGender • ${analytics.examKind.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))

                // 3a. Seluruh Kelas (Pa/Pi)
                Text(
                    text = "Seluruh Kelas ($selectedGender)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    RankHighlightTile(
                        label = "Kelas Terbaik",
                        title = analytics.overallBestClass?.let { "${it.classId} (${it.bestGenderLabel})" } ?: "-",
                        metric = analytics.overallBestClass?.let { "${it.successRate}% • ${String.format(Locale.US, "%.2f", it.avgPoints)}pt" } ?: "-",
                        isBest = true,
                        modifier = Modifier.weight(1f)
                    )
                    RankHighlightTile(
                        label = "Kelas Terburuk",
                        title = analytics.overallWorstClass?.let { "${it.classId} (${it.worstGenderLabel})" } ?: "-",
                        metric = analytics.overallWorstClass?.let { "${it.successRate}% • ${String.format(Locale.US, "%.2f", it.avgPoints)}pt" } ?: "-",
                        isBest = false,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 3b. Seluruh Angkatan (Pa/Pi)
                Text(
                    text = "Seluruh Angkatan ($selectedGender)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    RankHighlightTile(
                        label = "Angkatan Terbaik",
                        title = analytics.overallBestAngkatan?.let { "${it.angkatan} (${it.bestGenderLabel})" } ?: "-",
                        metric = analytics.overallBestAngkatan?.let { "${it.successRate}% • ${String.format(Locale.US, "%.2f", it.avgPoints)}pt" } ?: "-",
                        isBest = true,
                        modifier = Modifier.weight(1f)
                    )
                    RankHighlightTile(
                        label = "Angkatan Terburuk",
                        title = analytics.overallWorstAngkatan?.let { "${it.angkatan} (${it.worstGenderLabel})" } ?: "-",
                        metric = analytics.overallWorstAngkatan?.let { "${it.successRate}% • ${String.format(Locale.US, "%.2f", it.avgPoints)}pt" } ?: "-",
                        isBest = false,
                        modifier = Modifier.weight(1f)
                    )
                }

                // 3c. Terbaik & Terburuk dari Setiap Angkatan
                if (analytics.angkatanRankings.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Terbaik & Terburuk Setiap Angkatan ($selectedGender)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        analytics.angkatanRankings.forEach { grade ->
                            PerAngkatanRow(grade = grade)
                        }
                    }
                }
            }
        }

        // 4. Radar Santri Bermasalah
        item {
            PumpaktabCard(accentBorderColor = semantic.danger.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isRadarExpanded = !isRadarExpanded }
                        .testTag("radar_toggle"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = semantic.danger)
                        Column {
                            Text("Radar Santri Bermasalah", style = MaterialTheme.typography.titleMedium, color = semantic.danger)
                            Text(
                                "${analytics.problematic.size} santri Rodi' / Naqish / Ghoib",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = if (isRadarExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Buka Radar",
                        tint = semantic.danger
                    )
                }

                AnimatedVisibility(visible = isRadarExpanded) {
                    Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (analytics.problematic.isEmpty()) {
                            Text(
                                "Semua santri pada filter ini tuntas tanpa kendala!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = semantic.success
                            )
                        } else {
                            analytics.problematic.take(30).forEach { p ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(p.student.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(p.student.classId, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Surface(
                                            color = semantic.danger.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                p.status,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = semantic.danger
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    val sb = StringBuilder("*RADAR EVALUASI SANTRI PUMPAKTAB*\n")
                                    sb.append("Filter: $selectedClass | $selectedGender | ${analytics.examKind.label}\n\n")
                                    analytics.problematic.forEachIndexed { idx, item ->
                                        sb.append("${idx + 1}. ${item.student.name} (${item.student.classId}) - *${item.status}*\n")
                                    }
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Radar PUMPAKTAB", sb.toString()))
                                    Toast.makeText(context, "Laporan Radar disalin ke Clipboard (siap tempel WA)", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = semantic.danger),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("copy_radar_wa"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Salin Laporan ke WhatsApp")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuccessRateRing(rate: Int) {
    val animatedSweep by animateFloatAsState(
        targetValue = (rate.coerceIn(0, 100) / 100f) * 360f,
        animationSpec = tween(750),
        label = "ring_sweep"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = MaterialTheme.colorScheme.primary

    Box(modifier = Modifier.size(112.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
            drawArc(color = trackColor, startAngle = 0f, sweepAngle = 360f, useCenter = false, style = stroke)
            drawArc(color = activeColor, startAngle = -90f, sweepAngle = animatedSweep, useCenter = false, style = stroke)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$rate%", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            Text("Sukses", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun BreakdownBar(label: String, count: Int, pct: Int, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$label ($count)", style = MaterialTheme.typography.labelMedium, color = color)
            Text("$pct%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LinearProgressIndicator(
            progress = { (pct / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(50)),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun ClassRecapCard(recap: ClassRecapItem, isMuhafadzoh: Boolean) {
    val semantic = LocalPumpaktabColors.current
    Surface(
        modifier = Modifier.width(210.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Text(recap.classId, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                }
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        "${recap.successRate}%",
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Text(
                "${recap.angkatan} • ${recap.totalStudents} Santri (${recap.genderLabel})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isMuhafadzoh) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MiniStatBadge("J", recap.jayyid, semantic.success)
                    MiniStatBadge("M", recap.mutawasit, semantic.info)
                    MiniStatBadge("R", recap.rodi, MaterialTheme.colorScheme.secondary)
                    MiniStatBadge("G", recap.ghoib, semantic.danger)
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MiniStatBadge("Tam", recap.tam, semantic.success)
                    MiniStatBadge("Naq", recap.naqish, semantic.warning)
                    MiniStatBadge("Ghb", recap.ghoib, semantic.danger)
                }
            }
            Text(
                "Rata-rata: ${String.format(Locale.US, "%.2f", recap.avgPoints)} pt (${recap.totalPoints} total)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun MiniStatBadge(label: String, value: Int, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value.toString(), style = MaterialTheme.typography.labelLarge, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}

@Composable
private fun RankHighlightTile(
    label: String,
    title: String,
    metric: String,
    isBest: Boolean,
    modifier: Modifier = Modifier
) {
    val semantic = LocalPumpaktabColors.current
    val accent = if (isBest) semantic.success else semantic.danger
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(
                    imageVector = if (isBest) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
                Text(label, style = MaterialTheme.typography.labelSmall, color = accent)
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            Text(metric, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PerAngkatanRow(grade: AngkatanRankingItem) {
    val semantic = LocalPumpaktabColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (grade.genderLabel == "Putra" || grade.genderLabel == "Putri") {
                        "${grade.angkatan} (${grade.genderLabel})"
                    } else {
                        grade.angkatan
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Sukses ${grade.successRate}% (${String.format(Locale.US, "%.2f", grade.avgPoints)}pt)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = grade.bestClass?.let { "Terbaik: ${it.classId} (${it.bestGenderLabel}) • ${it.successRate}%" } ?: "Terbaik: -",
                    style = MaterialTheme.typography.labelMedium,
                    color = semantic.success,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = grade.worstClass?.let { "Terburuk: ${it.classId} (${it.worstGenderLabel}) • ${it.successRate}%" } ?: "Terburuk: -",
                    style = MaterialTheme.typography.labelMedium,
                    color = semantic.danger,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun RemidiEvaluationCard(
    summary: RemidiEvaluationSummary,
    isMuhafadzoh: Boolean,
    activeRemidiFilter: RemidiDashboardFilter
) {
    val semantic = LocalPumpaktabColors.current
    val examLabel = if (isMuhafadzoh) "Muhafadzoh Utama" else "Taftisy Utama"
    PumpaktabCard(accentBorderColor = semantic.warning.copy(alpha = 0.45f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Evaluasi $examLabel & Remidi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Filter: ${activeRemidiFilter.label} • Peserta remidi: santri Rodi' (R), Naqish & Ghoib",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(color = semantic.success.copy(alpha = 0.16f), shape = RoundedCornerShape(10.dp)) {
                Text(
                    "Akhir ${summary.finalSuccessRate}%",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = semantic.success,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RemidiStatTile("Tuntas Utama", summary.passedUtamaCount, semantic.info, Modifier.weight(1f))
            RemidiStatTile("Peserta Remidi", summary.needRemidiCount, semantic.warning, Modifier.weight(1f))
            RemidiStatTile("Lulus Remidi", summary.passedViaRemidiCount, semantic.success, Modifier.weight(1f))
            RemidiStatTile("Belum Tuntas", summary.stillFailingAfterRemidiCount, semantic.danger, Modifier.weight(1f))
        }
    }
}

@Composable
private fun RemidiStatTile(label: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(count.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
