package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.core.AttendanceFeedbackEngine
import com.example.core.QrAttendanceManager
import com.example.core.QrResolveResult
import com.example.core.ScanFeedbackType
import com.example.domain.AttendanceTimePolicy
import com.example.domain.ExaminerAssignment
import com.example.domain.OfficerAttendanceRecord
import com.example.domain.OperationalAnalyticsEngine
import com.example.ui.theme.LocalPumpaktabColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class QrScanBannerState(
    val isSuccess: Boolean,
    val isDuplicate: Boolean = false,
    val title: String,
    val subtitle: String,
    val initials: String = "PT",
    val accentColor: Color = Color(0xFF34D399),
    val timestamp: Long = System.currentTimeMillis()
)

@Composable
fun QrAttendanceScannerDialog(
    sessionDate: String,
    assignments: List<ExaminerAssignment>,
    existingRecords: List<OfficerAttendanceRecord>,
    activePhaseFilter: String,
    activeRoleFilter: String,
    attendanceTimePolicy: AttendanceTimePolicy = AttendanceTimePolicy(),
    onAttendanceScanned: (assignment: ExaminerAssignment, status: String, scanTimeText: String, lateMinutes: Int, qrNote: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalPumpaktabColors.current
    val feedbackEngine = remember(context) { AttendanceFeedbackEngine(context) }
    DisposableEffect(feedbackEngine) {
        onDispose { feedbackEngine.release() }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var torchEnabled by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var voiceEnabled by remember { mutableStateOf(true) }
    var continuousMode by remember { mutableStateOf(true) }
    var liveClockText by remember {
        mutableStateOf(SimpleDateFormat("HH:mm:ss", Locale("id", "ID")).format(Date()))
    }
    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm:ss", Locale("id", "ID"))
        while (true) {
            liveClockText = fmt.format(Date())
            delay(1000L)
        }
    }
    var lastBanner by remember { mutableStateOf<QrScanBannerState?>(null) }
    var ambiguousMatches by remember { mutableStateOf<QrResolveResult.MultipleMatches?>(null) }
    val scannedInSession = remember { mutableStateListOf<Triple<ExaminerAssignment, String, String>>() } // assignment, timeHHmm, status
    val perCodeCooldown = remember { mutableMapOf<String, Long>() }

    val latestAssignments by rememberUpdatedState(assignments)
    val latestRecords by rememberUpdatedState(existingRecords)
    val latestPhase by rememberUpdatedState(activePhaseFilter)
    val latestRole by rememberUpdatedState(activeRoleFilter)
    val latestSessionDate by rememberUpdatedState(sessionDate)
    val latestContinuous by rememberUpdatedState(continuousMode)
    val latestVoice by rememberUpdatedState(voiceEnabled)
    val latestPolicy by rememberUpdatedState(attendanceTimePolicy)

    fun isOfficerRecorded(assignmentId: String): Boolean {
        return latestRecords.any {
            it.assignmentId == assignmentId &&
                it.sessionDate.equals(latestSessionDate.trim(), ignoreCase = true) &&
                (it.status.equals("Hadir", ignoreCase = true) || it.status.equals("Telat", ignoreCase = true))
        } || scannedInSession.any { it.first.id == assignmentId }
    }

    fun processMatchedAssignment(matched: ExaminerAssignment) {
        val alreadyHadir = isOfficerRecorded(matched.id)
        val timeText = SimpleDateFormat("HH:mm:ss", Locale("id", "ID")).format(Date())
        val shortTime = timeText.take(5)
        val accent = Color(QrAttendanceManager.distinctAccentColorInt(matched.id))

        if (alreadyHadir) {
            feedbackEngine.trigger(
                type = ScanFeedbackType.DUPLICATE,
                personKey = matched.id,
                spokenText = "${matched.officerName}, sudah absen",
                voiceEnabled = latestVoice
            )
            lastBanner = QrScanBannerState(
                isSuccess = true,
                isDuplicate = true,
                title = "${matched.officerName} sudah tercatat absen",
                subtitle = "${matched.dutyRole} • ${matched.classOrRegu} • ${matched.phase.uppercase()}",
                initials = QrAttendanceManager.personInitials(matched.officerName),
                accentColor = Color(0xFF38BDF8)
            )
            return
        }

        val (effectiveStatus, lateMin) = OperationalAnalyticsEngine.evaluateScanAttendanceTime(
            scanTimeText = timeText,
            cutoffTime = latestPolicy.officerLateCutoff,
            autoDetectLate = latestPolicy.autoDetectLate
        )
        val isLate = effectiveStatus == "Telat"
        val noteText = if (isLate && lateMin > 0) {
            "Scan QR pukul $timeText (Telat $lateMin mnt)"
        } else {
            "Scan QR pukul $timeText (Tepat waktu)"
        }
        onAttendanceScanned(matched, effectiveStatus, timeText, lateMin, noteText)
        scannedInSession.add(0, Triple(matched, shortTime, effectiveStatus))
        val spoken = if (isLate && lateMin > 0) {
            "${matched.officerName}, ${matched.dutyRole}, terlambat $lateMin menit"
        } else {
            "${matched.officerName}, ${matched.dutyRole}, hadir pukul $shortTime"
        }
        feedbackEngine.trigger(
            type = ScanFeedbackType.NEW_SINGLE,
            personKey = matched.id,
            spokenText = spoken,
            voiceEnabled = latestVoice
        )
        lastBanner = QrScanBannerState(
            isSuccess = true,
            isDuplicate = false,
            title = if (isLate) "${matched.officerName} • TELAT (+${lateMin}m)" else "${matched.officerName} • HADIR ($shortTime)",
            subtitle = "${matched.dutyRole} • ${matched.classOrRegu} • Pukul $timeText • Batas ${latestPolicy.officerLateCutoff}",
            initials = QrAttendanceManager.personInitials(matched.officerName),
            accentColor = if (isLate) Color(0xFFF59E0B) else accent
        )
        if (!latestContinuous) {
            onDismiss()
        }
    }

    fun handleDetectedBatch(detected: List<RawDetectedBarcode>) {
        if (detected.isEmpty()) return
        val nowElapsed = SystemClock.elapsedRealtime()
        val working = if (latestContinuous) detected else detected.take(1)
        val newlyMatched = mutableListOf<ExaminerAssignment>()

        for (item in working) {
            val raw = item.rawValue.trim()
            if (raw.isBlank()) continue
            val lastSeen = perCodeCooldown[raw] ?: 0L
            if ((nowElapsed - lastSeen) < 3000L) continue
            perCodeCooldown[raw] = nowElapsed

            when (val result = QrAttendanceManager.resolveScannedQr(
                rawText = raw,
                assignments = latestAssignments,
                activePhaseFilter = latestPhase,
                activeRoleFilter = latestRole
            )) {
                is QrResolveResult.Matched -> {
                    val m = result.assignment
                    val alreadyHadir = isOfficerRecorded(m.id) || newlyMatched.any { it.id == m.id }

                    if (alreadyHadir) {
                        if (newlyMatched.isEmpty()) {
                            processMatchedAssignment(m)
                        }
                    } else {
                        newlyMatched.add(m)
                    }
                }
                is QrResolveResult.MultipleMatches -> {
                    if (newlyMatched.isEmpty()) {
                        feedbackEngine.trigger(
                            type = ScanFeedbackType.AMBIGUOUS,
                            spokenText = "Pilih tugas untuk ${result.officerName}",
                            voiceEnabled = latestVoice
                        )
                        ambiguousMatches = result
                        lastBanner = QrScanBannerState(
                            isSuccess = false,
                            title = "Pilih tugas untuk ${result.officerName}",
                            subtitle = "Ditemukan ${result.candidates.size} jadwal tugas yang cocok",
                            initials = QrAttendanceManager.personInitials(result.officerName),
                            accentColor = Color(0xFFF59E0B)
                        )
                    }
                }
                is QrResolveResult.NotFound -> {
                    if (newlyMatched.isEmpty()) {
                        feedbackEngine.trigger(
                            type = ScanFeedbackType.ERROR,
                            spokenText = "QR tidak terdaftar",
                            voiceEnabled = latestVoice
                        )
                        lastBanner = QrScanBannerState(
                            isSuccess = false,
                            title = "QR Tidak Cocok",
                            subtitle = result.reason,
                            initials = "!",
                            accentColor = Color(0xFFEF4444)
                        )
                    }
                }
            }
        }

        if (newlyMatched.size == 1) {
            ambiguousMatches = null
            processMatchedAssignment(newlyMatched.first())
        } else if (newlyMatched.size > 1) {
            ambiguousMatches = null
            val timeText = SimpleDateFormat("HH:mm:ss", Locale("id", "ID")).format(Date())
            val shortTime = timeText.take(5)
            val (effectiveStatus, lateMin) = OperationalAnalyticsEngine.evaluateScanAttendanceTime(
                scanTimeText = timeText,
                cutoffTime = latestPolicy.officerLateCutoff,
                autoDetectLate = latestPolicy.autoDetectLate
            )
            val isLate = effectiveStatus == "Telat"
            val noteText = if (isLate && lateMin > 0) {
                "Scan Multi-QR pukul $timeText (Telat $lateMin mnt)"
            } else {
                "Scan Multi-QR pukul $timeText (Tepat waktu)"
            }
            newlyMatched.forEach { m ->
                onAttendanceScanned(m, effectiveStatus, timeText, lateMin, noteText)
                scannedInSession.add(0, Triple(m, shortTime, effectiveStatus))
            }
            val head = newlyMatched.last()
            val accent = if (isLate) Color(0xFFF59E0B) else Color(QrAttendanceManager.distinctAccentColorInt(head.id))
            val spoken = if (isLate && lateMin > 0) {
                "${newlyMatched.size} petugas terlambat $lateMin menit"
            } else {
                "${newlyMatched.size} petugas hadir pukul $shortTime"
            }
            feedbackEngine.trigger(
                type = ScanFeedbackType.NEW_BATCH,
                personKey = head.id,
                spokenText = spoken,
                voiceEnabled = latestVoice
            )
            lastBanner = QrScanBannerState(
                isSuccess = true,
                isDuplicate = false,
                title = if (isLate) "⚡ +${newlyMatched.size} Petugas TELAT (+${lateMin}m) • $shortTime" else "⚡ +${newlyMatched.size} Petugas Hadir • $shortTime",
                subtitle = newlyMatched.joinToString(" • ") { it.officerName },
                initials = "+${newlyMatched.size}",
                accentColor = accent
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF090D16)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (hasCameraPermission) {
                    MultiFormatCameraPreview(
                        torchEnabled = torchEnabled && !useFrontCamera,
                        useFrontCamera = useFrontCamera,
                        zoomRatio = 1.0f,
                        onBarcodesDetected = ::handleDetectedBatch,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Scanner frame overlay
                    ScannerReticleOverlay(modifier = Modifier.fillMaxSize())
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "Izin Kamera Diperlukan",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Aktifkan izin kamera untuk memindai Kartu QR Penyimak, Korektor, dan Badal secara otomatis.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Izinkan Kamera")
                        }
                    }
                }

                // Top Bar Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                tint = Color(0xFF34D399),
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    "Scan QR • $liveClockText",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    "Batas: ${attendanceTimePolicy.officerLateCutoff} • Hadir: ${scannedInSession.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            color = if (voiceEnabled) Color(0xFF059669) else Color.Black.copy(alpha = 0.62f),
                            shape = CircleShape
                        ) {
                            IconButton(
                                onClick = { voiceEnabled = !voiceEnabled },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    Icons.Default.RecordVoiceOver,
                                    contentDescription = "Suara Sebut Nama",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (hasCameraPermission) {
                            Surface(
                                color = if (useFrontCamera) Color(0xFF38BDF8) else Color.Black.copy(alpha = 0.62f),
                                shape = CircleShape
                            ) {
                                IconButton(
                                    onClick = {
                                        useFrontCamera = !useFrontCamera
                                        if (useFrontCamera) torchEnabled = false
                                    },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Cameraswitch,
                                        contentDescription = "Ganti Kamera",
                                        tint = if (useFrontCamera) Color.Black else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (!useFrontCamera) {
                                Surface(
                                    color = if (torchEnabled) Color(0xFFF59E0B) else Color.Black.copy(alpha = 0.62f),
                                    shape = CircleShape
                                ) {
                                    IconButton(
                                        onClick = { torchEnabled = !torchEnabled },
                                        modifier = Modifier.size(44.dp).testTag("qr_scanner_torch_btn")
                                    ) {
                                        Icon(
                                            if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                            contentDescription = "Lampu Flash",
                                            tint = if (torchEnabled) Color.Black else Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Surface(
                            color = Color.Black.copy(alpha = 0.62f),
                            shape = CircleShape
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("qr_scanner_close_btn")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Tutup Scanner", tint = Color.White)
                            }
                        }
                    }
                }

                // Bottom Overlay Panel
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val multi = ambiguousMatches
                    if (multi != null) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF0F172A).copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, semantic.warning)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Pilih Penugasan (${multi.officerName})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                multi.candidates.forEach { candidate ->
                                    Button(
                                        onClick = {
                                            ambiguousMatches = null
                                            processMatchedAssignment(candidate)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(
                                            "${candidate.dutyRole} • ${candidate.classOrRegu} • ${candidate.phase.uppercase()} (${candidate.timeRange})",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val banner = lastBanner
                    if (banner != null) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF09101E).copy(alpha = 0.94f),
                            border = BorderStroke(2.dp, banner.accentColor)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = banner.accentColor,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            banner.initials,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        banner.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        banner.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                                Icon(
                                    imageVector = when {
                                        banner.isDuplicate -> Icons.Default.Info
                                        banner.isSuccess -> Icons.Default.CheckCircle
                                        else -> Icons.Default.ErrorOutline
                                    },
                                    contentDescription = null,
                                    tint = banner.accentColor,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }

                    if (scannedInSession.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(scannedInSession, key = { it.first.id }) { (item, timeShort, statusVal) ->
                                val isLate = statusVal.equals("Telat", true)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isLate) Color(0xFF92400E).copy(alpha = 0.90f) else Color(0xFF065F46).copy(alpha = 0.88f),
                                    border = BorderStroke(1.dp, (if (isLate) Color(0xFFFBBF24) else Color(0xFF34D399)).copy(alpha = 0.6f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = if (isLate) Color(0xFFFDE68A) else Color(0xFF6EE7B7),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            "${item.officerName} • $timeShort${if (isLate) " (Telat)" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF0F172A).copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = continuousMode,
                                onClick = { continuousMode = !continuousMode },
                                label = {
                                    Text(
                                        if (continuousMode) "Scan Massal: AKTIF" else "Scan 1x Lalu Tutup",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                            Button(
                                onClick = onDismiss,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Selesai (${scannedInSession.size})")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannerReticleOverlay(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val boxSize = minOf(size.width, size.height) * 0.64f
            val left = (size.width - boxSize) / 2f
            val top = (size.height - boxSize) / 2f

            // Subtle dark frame border
            drawRoundRect(
                color = Color.White.copy(alpha = 0.28f),
                topLeft = Offset(left, top),
                size = Size(boxSize, boxSize),
                cornerRadius = CornerRadius(24f, 24f),
                style = Stroke(width = 3f)
            )

            // Crisp emerald corner brackets
            val stroke = 9f
            val len = boxSize * 0.17f
            val accent = Color(0xFF34D399)
            val right = left + boxSize
            val bottom = top + boxSize

            // Top-left
            drawLine(accent, Offset(left, top + len), Offset(left, top), strokeWidth = stroke)
            drawLine(accent, Offset(left, top), Offset(left + len, top), strokeWidth = stroke)
            // Top-right
            drawLine(accent, Offset(right - len, top), Offset(right, top), strokeWidth = stroke)
            drawLine(accent, Offset(right, top), Offset(right, top + len), strokeWidth = stroke)
            // Bottom-left
            drawLine(accent, Offset(left, bottom - len), Offset(left, bottom), strokeWidth = stroke)
            drawLine(accent, Offset(left, bottom), Offset(left + len, bottom), strokeWidth = stroke)
            // Bottom-right
            drawLine(accent, Offset(right - len, bottom), Offset(right, bottom), strokeWidth = stroke)
            drawLine(accent, Offset(right, bottom - len), Offset(right, bottom), strokeWidth = stroke)
        }

        Text(
            text = "Arahkan kamera ke Kartu QR Petugas",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 290.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun OfficerQrCardDialog(
    assignment: ExaminerAssignment,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val qrBitmap = remember(assignment.id, assignment.officerName, assignment.dutyRole, assignment.phase, assignment.classOrRegu) {
        QrAttendanceManager.generateQrBitmap(
            QrAttendanceManager.encodeAssignmentQr(assignment),
            540
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Kartu QR Absensi", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "QR Absensi ${assignment.officerName}",
                        modifier = Modifier
                            .padding(14.dp)
                            .size(210.dp)
                    )
                }

                Text(assignment.officerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text(
                    "${assignment.dutyRole} • ${assignment.phase.uppercase()} • ${assignment.classOrRegu}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                Text(
                    "${assignment.dayName}${if (assignment.dateText.isNotBlank()) " (${assignment.dateText})" else ""} • ${assignment.timeRange}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (assignment.location.isNotBlank()) {
                    Text(
                        "Tempat: ${assignment.location}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(0.8f)) {
                        Text("Tutup")
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val file = QrAttendanceManager.createShareableQrCardPng(context, assignment)
                                QrAttendanceManager.shareQrCardPng(context, file, assignment.officerName)
                            }.onFailure {
                                Toast.makeText(context, "Gagal membagikan QR: ${it.message}", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1.4f).height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bagikan QR")
                    }
                }
            }
        }
    }
}
