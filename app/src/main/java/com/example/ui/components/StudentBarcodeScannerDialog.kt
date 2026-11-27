package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import android.widget.Toast
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.AttendanceFeedbackEngine
import com.example.core.QrAttendanceManager
import com.example.core.ScanFeedbackType
import com.example.core.StudentBarcodeResolveResult
import com.example.domain.AttendanceTimePolicy
import com.example.domain.OperationalAnalyticsEngine
import com.example.domain.StudentAttendanceRecord
import com.example.domain.StudentItem
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RawDetectedBarcode(
    val rawValue: String,
    val boundingBox: Rect?
)

private data class LiveOverlayBox(
    val rect: Rect,
    val label: String,
    val accentColor: Color
)

private data class ScannedStudentLogEntry(
    val seqNumber: Int,
    val student: StudentItem,
    val status: String,
    val timeText: String,
    val lateMinutes: Int,
    val accentColor: Color
)

private data class StudentFeedbackBanner(
    val id: Long = System.currentTimeMillis(),
    val statusTag: String,
    val title: String,
    val subtitle: String,
    val initials: String,
    val seqLabel: String,
    val accentColor: Color,
    val isDuplicate: Boolean = false,
    val isError: Boolean = false,
    val batchSummary: List<String> = emptyList()
)

@Composable
fun StudentBarcodeScannerDialog(
    sessionDate: String,
    phase: String,
    activeClassFilter: String,
    students: List<StudentItem>,
    targetScopeCount: Int,
    existingRecords: List<StudentAttendanceRecord>,
    attendanceTimePolicy: AttendanceTimePolicy = AttendanceTimePolicy(),
    onBatchScanned: (students: List<StudentItem>, status: String, scanTimeText: String, lateMinutes: Int, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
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
    ) { granted -> hasCameraPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var torchEnabled by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var zoomRatio by remember { mutableFloatStateOf(1.0f) }
    var voiceEnabled by remember { mutableStateOf(true) }
    var soundEnabled by remember { mutableStateOf(true) }
    var multiFrameMode by remember { mutableStateOf(true) }
    var quickStatusMode by remember { mutableStateOf("Otomatis") } // "Otomatis" | "Hadir" | "Telat"
    var showExternalInput by remember { mutableStateOf(false) }
    var externalInputText by remember { mutableStateOf("") }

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

    var lastBanner by remember { mutableStateOf<StudentFeedbackBanner?>(null) }
    var flashColor by remember { mutableStateOf<Color?>(null) }
    var flashNonce by remember { mutableLongStateOf(0L) }
    var ambiguousMatches by remember { mutableStateOf<StudentBarcodeResolveResult.MultipleMatches?>(null) }
    var liveBoxes by remember { mutableStateOf<List<LiveOverlayBox>>(emptyList()) }
    var scanSequence by remember { mutableIntStateOf(0) }
    val scannedEntries = remember { mutableStateListOf<ScannedStudentLogEntry>() }

    // Per-barcode cooldown map so multiple DIFFERENT cards in 1 frame never block each other!
    val perCodeCooldown = remember { mutableMapOf<String, Long>() }

    LaunchedEffect(flashNonce) {
        if (flashNonce > 0L) {
            delay(420L)
            flashColor = null
        }
    }

    val latestStudents by rememberUpdatedState(students)
    val latestRecords by rememberUpdatedState(existingRecords)
    val latestClassFilter by rememberUpdatedState(activeClassFilter)
    val latestSessionDate by rememberUpdatedState(sessionDate)
    val latestPhase by rememberUpdatedState(phase)
    val latestQuickStatusMode by rememberUpdatedState(quickStatusMode)
    val latestPolicy by rememberUpdatedState(attendanceTimePolicy)
    val latestVoice by rememberUpdatedState(voiceEnabled)
    val latestSound by rememberUpdatedState(soundEnabled)
    val latestMultiMode by rememberUpdatedState(multiFrameMode)

    fun resolveStatusAndLate(timeText: String): Pair<String, Int> {
        return when (latestQuickStatusMode) {
            "Hadir" -> "Hadir" to 0
            "Telat" -> "Telat" to OperationalAnalyticsEngine.computeLateMinutes(timeText, latestPolicy.studentLateCutoff)
            else -> OperationalAnalyticsEngine.evaluateScanAttendanceTime(
                scanTimeText = timeText,
                cutoffTime = latestPolicy.studentLateCutoff,
                autoDetectLate = latestPolicy.autoDetectLate
            )
        }
    }

    val alreadyPresentIds = remember(existingRecords, sessionDate, phase, scannedEntries.size) {
        val fromDb = existingRecords.filter {
            it.sessionDate.equals(sessionDate.trim(), ignoreCase = true) &&
                it.phase.equals(phase.trim(), ignoreCase = true) &&
                (it.status.equals("Hadir", ignoreCase = true) || it.status.equals("Telat", ignoreCase = true))
        }.map { it.studentId }.toSet()
        fromDb + scannedEntries.map { it.student.id }.toSet()
    }

    fun isStudentAlreadyRecorded(studentId: String): Boolean {
        return scannedEntries.any { it.student.id == studentId } ||
            latestRecords.any {
                it.studentId == studentId &&
                    it.sessionDate.equals(latestSessionDate.trim(), ignoreCase = true) &&
                    it.phase.equals(latestPhase.trim(), ignoreCase = true) &&
                    (it.status.equals("Hadir", ignoreCase = true) || it.status.equals("Telat", ignoreCase = true))
            }
    }

    fun recordSingleFromAmbiguous(student: StudentItem) {
        val timeText = SimpleDateFormat("HH:mm:ss", Locale("id", "ID")).format(Date())
        val shortTime = timeText.take(5)
        val accent = Color(QrAttendanceManager.distinctAccentColorInt(student.id))
        if (isStudentAlreadyRecorded(student.id)) {
            feedbackEngine.trigger(
                type = ScanFeedbackType.DUPLICATE,
                personKey = student.id,
                spokenText = "${student.name}, sudah absen",
                soundEnabled = latestSound,
                voiceEnabled = latestVoice
            )
            lastBanner = StudentFeedbackBanner(
                statusTag = "SUDAH ABSEN",
                title = student.name,
                subtitle = "${student.classId} (${student.gender}) • Sudah tercatat sesi ini",
                initials = QrAttendanceManager.personInitials(student.name),
                seqLabel = "↺",
                accentColor = Color(0xFF38BDF8),
                isDuplicate = true
            )
            return
        }

        val (effectiveStatus, lateMin) = resolveStatusAndLate(timeText)
        val noteLabel = if (effectiveStatus == "Telat" && lateMin > 0) {
            "Scan QR pukul $timeText (Telat $lateMin mnt)"
        } else {
            "Scan QR pukul $timeText (Tepat waktu)"
        }
        scanSequence += 1
        onBatchScanned(listOf(student), effectiveStatus, timeText, lateMin, noteLabel)
        scannedEntries.add(0, ScannedStudentLogEntry(scanSequence, student, effectiveStatus, timeText, lateMin, accent))
        flashColor = if (effectiveStatus == "Telat") Color(0xFFF59E0B) else accent
        flashNonce = SystemClock.elapsedRealtime()
        val spoken = if (effectiveStatus == "Telat" && lateMin > 0) {
            "${student.name}, kelas ${student.classId}, terlambat $lateMin menit"
        } else {
            "${student.name}, kelas ${student.classId}, hadir pukul $shortTime"
        }
        feedbackEngine.trigger(
            type = ScanFeedbackType.NEW_SINGLE,
            personKey = student.id,
            spokenText = spoken,
            soundEnabled = latestSound,
            voiceEnabled = latestVoice
        )
        lastBanner = StudentFeedbackBanner(
            statusTag = if (effectiveStatus == "Telat") {
                if (lateMin > 0) "TELAT +$lateMin MNT • $shortTime" else "TERCATAT TELAT • $shortTime"
            } else {
                "HADIR TEPAT WAKTU • $shortTime"
            },
            title = student.name,
            subtitle = "${student.classId} (${student.gender}) • Pukul $timeText",
            initials = QrAttendanceManager.personInitials(student.name),
            seqLabel = "#$scanSequence",
            accentColor = if (effectiveStatus == "Telat") Color(0xFFF59E0B) else accent
        )
    }

    fun handleDetectedBarcodes(detected: List<RawDetectedBarcode>) {
        if (detected.isEmpty()) {
            if (liveBoxes.isNotEmpty()) liveBoxes = emptyList()
            return
        }

        val now = SystemClock.elapsedRealtime()
        val workingList = if (latestMultiMode) detected else detected.take(1)
        val overlays = mutableListOf<LiveOverlayBox>()
        val newlyMatched = mutableListOf<StudentItem>()
        val newlyMatchedIds = mutableSetOf<String>()
        var duplicateStudent: StudentItem? = null
        var unknownRaw: String? = null
        var multiMatchFound: StudentBarcodeResolveResult.MultipleMatches? = null

        for (item in workingList) {
            val raw = item.rawValue.trim()
            if (raw.isBlank()) continue

            val res = QrAttendanceManager.resolveScannedStudentBarcode(
                rawText = raw,
                students = latestStudents,
                activeClassFilter = latestClassFilter
            )

            // Always render live AR overlay box for every visible card in frame
            item.boundingBox?.let { rect ->
                when (res) {
                    is StudentBarcodeResolveResult.Matched -> {
                        val st = res.student
                        val already = isStudentAlreadyRecorded(st.id) || st.id in newlyMatchedIds
                        val stAccent = if (already) Color(0xFF38BDF8) else Color(QrAttendanceManager.distinctAccentColorInt(st.id))
                        val tag = if (already) "✓ ${st.name.take(16)} (${st.classId})" else "★ ${st.name.take(16)} (${st.classId})"
                        overlays.add(LiveOverlayBox(rect, tag, stAccent))
                    }
                    is StudentBarcodeResolveResult.MultipleMatches -> {
                        overlays.add(LiveOverlayBox(rect, "? ${res.studentName.take(16)}", Color(0xFFF59E0B)))
                    }
                    is StudentBarcodeResolveResult.NotFound -> {
                        overlays.add(LiveOverlayBox(rect, "✕ Tidak terdaftar", Color(0xFFEF4444)))
                    }
                }
            }

            // Per-code cooldown check (3.2s per code so different cards fire immediately!)
            val lastSeen = perCodeCooldown[raw] ?: 0L
            val cooldownMs = when (res) {
                is StudentBarcodeResolveResult.Matched -> if (isStudentAlreadyRecorded(res.student.id)) 3600L else 3000L
                else -> 2600L
            }
            if ((now - lastSeen) < cooldownMs) continue
            perCodeCooldown[raw] = now

            when (res) {
                is StudentBarcodeResolveResult.Matched -> {
                    val st = res.student
                    if (isStudentAlreadyRecorded(st.id) || st.id in newlyMatchedIds) {
                        if (duplicateStudent == null) duplicateStudent = st
                    } else {
                        newlyMatched.add(st)
                        newlyMatchedIds.add(st.id)
                    }
                }
                is StudentBarcodeResolveResult.MultipleMatches -> {
                    if (multiMatchFound == null) multiMatchFound = res
                }
                is StudentBarcodeResolveResult.NotFound -> {
                    if (unknownRaw == null) unknownRaw = res.reason
                }
            }
        }

        liveBoxes = overlays

        // Prune stale cooldown entries occasionally
        if (perCodeCooldown.size > 150) {
            perCodeCooldown.entries.removeAll { (now - it.value) > 10_000L }
        }

        if (newlyMatched.isNotEmpty()) {
            ambiguousMatches = null
            val timeText = SimpleDateFormat("HH:mm:ss", Locale("id", "ID")).format(Date())
            val shortTime = timeText.take(5)
            val (effectiveStatus, lateMin) = resolveStatusAndLate(timeText)
            val isLate = effectiveStatus == "Telat"
            val lateSuffix = if (isLate && lateMin > 0) " • Telat $lateMin mnt" else if (isLate) " • Telat" else " • Tepat waktu"
            val noteLabel = if (newlyMatched.size > 1) {
                "Scan Multi-Kartu (${newlyMatched.size}) pukul $timeText$lateSuffix"
            } else {
                "Scan QR pukul $timeText$lateSuffix"
            }
            onBatchScanned(newlyMatched, effectiveStatus, timeText, lateMin, noteLabel)

            newlyMatched.forEach { st ->
                scanSequence += 1
                val accent = Color(QrAttendanceManager.distinctAccentColorInt(st.id))
                scannedEntries.add(0, ScannedStudentLogEntry(scanSequence, st, effectiveStatus, timeText, lateMin, accent))
            }

            val head = newlyMatched.last()
            val headAccent = if (isLate) Color(0xFFF59E0B) else Color(QrAttendanceManager.distinctAccentColorInt(head.id))
            flashColor = headAccent
            flashNonce = now

            if (newlyMatched.size == 1) {
                val spoken = if (isLate && lateMin > 0) {
                    "${head.name}, kelas ${head.classId}, terlambat $lateMin menit"
                } else {
                    "${head.name}, kelas ${head.classId}, ${effectiveStatus.lowercase()} pukul $shortTime"
                }
                feedbackEngine.trigger(
                    type = ScanFeedbackType.NEW_SINGLE,
                    personKey = head.id,
                    spokenText = spoken,
                    soundEnabled = latestSound,
                    voiceEnabled = latestVoice
                )
                lastBanner = StudentFeedbackBanner(
                    statusTag = if (isLate) {
                        if (lateMin > 0) "TELAT +$lateMin MNT • $shortTime" else "TERCATAT TELAT • $shortTime"
                    } else {
                        "HADIR TEPAT WAKTU • $shortTime"
                    },
                    title = head.name,
                    subtitle = "${head.classId} (${head.gender}) • Pukul $timeText • Batas ${latestPolicy.studentLateCutoff}",
                    initials = QrAttendanceManager.personInitials(head.name),
                    seqLabel = "#$scanSequence",
                    accentColor = headAccent
                )
            } else {
                val shortNames = newlyMatched.take(3).joinToString(", ") { it.name.substringBefore(" ") }
                val spoken = if (isLate && lateMin > 0) {
                    "${newlyMatched.size} santri terlambat $lateMin menit: $shortNames"
                } else {
                    "${newlyMatched.size} santri ${effectiveStatus.lowercase()} pukul $shortTime: $shortNames"
                }
                feedbackEngine.trigger(
                    type = ScanFeedbackType.NEW_BATCH,
                    personKey = head.id,
                    spokenText = spoken,
                    soundEnabled = latestSound,
                    voiceEnabled = latestVoice
                )
                lastBanner = StudentFeedbackBanner(
                    statusTag = if (isLate) "⚡ +${newlyMatched.size} TELAT (+${lateMin}m) • $shortTime" else "⚡ +${newlyMatched.size} HADIR • $shortTime",
                    title = newlyMatched.joinToString(" • ") { it.name.substringBefore(" ") },
                    subtitle = "Tercatat ${effectiveStatus.uppercase()} pukul $timeText (Batas ${latestPolicy.studentLateCutoff})",
                    initials = "+${newlyMatched.size}",
                    seqLabel = "#$scanSequence",
                    accentColor = headAccent,
                    batchSummary = newlyMatched.map { "${it.name} (${it.classId})" }
                )
            }
            return
        }

        if (multiMatchFound != null) {
            ambiguousMatches = multiMatchFound
            feedbackEngine.trigger(
                type = ScanFeedbackType.AMBIGUOUS,
                spokenText = "Pilih kelas untuk ${multiMatchFound.studentName}",
                soundEnabled = latestSound,
                voiceEnabled = latestVoice
            )
            lastBanner = StudentFeedbackBanner(
                statusTag = "PILIH SANTRI",
                title = multiMatchFound.studentName,
                subtitle = "Ditemukan ${multiMatchFound.candidates.size} santri dengan nama sama",
                initials = QrAttendanceManager.personInitials(multiMatchFound.studentName),
                seqLabel = "?",
                accentColor = Color(0xFFF59E0B)
            )
            return
        }

        if (duplicateStudent != null) {
            val dup = duplicateStudent
            feedbackEngine.trigger(
                type = ScanFeedbackType.DUPLICATE,
                personKey = dup.id,
                spokenText = "${dup.name}, sudah absen",
                soundEnabled = latestSound,
                voiceEnabled = latestVoice
            )
            lastBanner = StudentFeedbackBanner(
                statusTag = "SUDAH ABSEN",
                title = dup.name,
                subtitle = "${dup.classId} (${dup.gender}) • Sudah tercatat hadir pada sesi ini",
                initials = QrAttendanceManager.personInitials(dup.name),
                seqLabel = "↺",
                accentColor = Color(0xFF38BDF8),
                isDuplicate = true
            )
            return
        }

        if (unknownRaw != null) {
            feedbackEngine.trigger(
                type = ScanFeedbackType.ERROR,
                spokenText = "Barcode tidak terdaftar",
                soundEnabled = latestSound,
                voiceEnabled = latestVoice
            )
            flashColor = Color(0xFFEF4444)
            flashNonce = now
            lastBanner = StudentFeedbackBanner(
                statusTag = "TIDAK TERDAFTAR",
                title = "Barcode Tidak Cocok",
                subtitle = unknownRaw,
                initials = "!",
                seqLabel = "✕",
                accentColor = Color(0xFFEF4444),
                isError = true
            )
        }
    }

    val totalTarget = targetScopeCount.coerceAtLeast(1)
    val presentCount = alreadyPresentIds.size.coerceAtMost(totalTarget)
    val progressRatio by animateFloatAsState(
        targetValue = (presentCount.toFloat() / totalTarget.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(250),
        label = "scan_progress"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF070B14)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (hasCameraPermission) {
                    MultiFormatCameraPreview(
                        torchEnabled = torchEnabled && !useFrontCamera,
                        useFrontCamera = useFrontCamera,
                        zoomRatio = zoomRatio,
                        onBarcodesDetected = ::handleDetectedBarcodes,
                        modifier = Modifier.fillMaxSize()
                    )

                    // AR Bounding Boxes + Distinct Per-Santri Labels directly over live camera!
                    LiveBarcodeOverlayCanvas(
                        boxes = liveBoxes,
                        multiMode = multiFrameMode,
                        edgeFlashColor = flashColor,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(28.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Izin Kamera Diperlukan", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Aktifkan kamera untuk scan barcode & QR santri secara massal serentak.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp)
                        ) { Text("Izinkan Kamera") }
                    }
                }

                // TOP HUD: Progress + Quick Controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color(0xFF090F1E).copy(alpha = 0.80f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                val (liveStatus, liveLateMin) = resolveStatusAndLate(liveClockText)
                                val isLiveLate = liveStatus == "Telat"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.Default.Bolt, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(16.dp))
                                        Text(
                                            "Scan Cepat Santri",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        color = if (isLiveLate) Color(0xFFF59E0B).copy(alpha = 0.25f) else Color(0xFF10B981).copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = if (isLiveLate && liveLateMin > 0) {
                                                "$liveClockText • +${liveLateMin}m"
                                            } else {
                                                "$liveClockText • ≤${attendanceTimePolicy.studentLateCutoff}"
                                            },
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isLiveLate) Color(0xFFFBBF24) else Color(0xFF6EE7B7)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    "$presentCount / $totalTarget hadir (${(progressRatio * 100).toInt()}%) • $activeClassFilter",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCBD5E1),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                LinearProgressIndicator(
                                    progress = { progressRatio },
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                                    color = Color(0xFF34D399),
                                    trackColor = Color.White.copy(alpha = 0.16f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = if (voiceEnabled) Color(0xFF059669) else Color.Black.copy(alpha = 0.65f),
                                shape = CircleShape
                            ) {
                                IconButton(
                                    onClick = { voiceEnabled = !voiceEnabled },
                                    modifier = Modifier.size(44.dp).testTag("student_scanner_voice_btn")
                                ) {
                                    Icon(
                                        Icons.Default.RecordVoiceOver,
                                        contentDescription = "Suara Sebut Nama",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Surface(
                                color = if (soundEnabled) Color(0xFF0284C7) else Color.Black.copy(alpha = 0.65f),
                                shape = CircleShape
                            ) {
                                IconButton(
                                    onClick = { soundEnabled = !soundEnabled },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                        contentDescription = "Nada Beep",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Surface(
                                color = Color.Black.copy(alpha = 0.68f),
                                shape = CircleShape
                            ) {
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.size(44.dp).testTag("student_scanner_close_btn")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Tutup Scanner", tint = Color.White)
                                }
                            }
                        }
                    }

                    // Speed Toolbar: Multi-Card vs 1-by-1, Camera Flip, Flash, Zoom, USB/BT Gun
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = multiFrameMode,
                                onClick = { multiFrameMode = !multiFrameMode },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color.Black.copy(alpha = 0.62f),
                                    labelColor = Color.White,
                                    selectedContainerColor = Color(0xFF10B981),
                                    selectedLabelColor = Color.Black
                                ),
                                leadingIcon = {
                                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = {
                                    Text(
                                        if (multiFrameMode) "Multi-Kartu: ON" else "1 Kartu",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            )
                        }
                        item {
                            FilterChip(
                                selected = quickStatusMode != "Hadir",
                                onClick = {
                                    quickStatusMode = when (quickStatusMode) {
                                        "Otomatis" -> "Hadir"
                                        "Hadir" -> "Telat"
                                        else -> "Otomatis"
                                    }
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color.Black.copy(alpha = 0.62f),
                                    labelColor = Color(0xFF6EE7B7),
                                    selectedContainerColor = if (quickStatusMode == "Telat") Color(0xFFF59E0B) else Color(0xFF0EA5E9),
                                    selectedLabelColor = Color.Black
                                ),
                                leadingIcon = {
                                    Icon(
                                        if (quickStatusMode == "Hadir") Icons.Default.CheckCircle else Icons.Default.Schedule,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = {
                                    val lbl = when (quickStatusMode) {
                                        "Otomatis" -> "Auto ≤${attendanceTimePolicy.studentLateCutoff}"
                                        else -> "Paksa: $quickStatusMode"
                                    }
                                    Text(lbl, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            )
                        }
                        item {
                            FilterChip(
                                selected = useFrontCamera,
                                onClick = {
                                    useFrontCamera = !useFrontCamera
                                    if (useFrontCamera) torchEnabled = false
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color.Black.copy(alpha = 0.62f),
                                    labelColor = Color.White,
                                    selectedContainerColor = Color(0xFF38BDF8),
                                    selectedLabelColor = Color.Black
                                ),
                                leadingIcon = {
                                    Icon(Icons.Default.Cameraswitch, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = {
                                    Text(if (useFrontCamera) "Kios Depan" else "Kamera Blkg", style = MaterialTheme.typography.labelSmall)
                                }
                            )
                        }
                        if (!useFrontCamera) {
                            item {
                                FilterChip(
                                    selected = torchEnabled,
                                    onClick = { torchEnabled = !torchEnabled },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = Color.Black.copy(alpha = 0.62f),
                                        labelColor = Color.White,
                                        selectedContainerColor = Color(0xFFFBBF24),
                                        selectedLabelColor = Color.Black
                                    ),
                                    leadingIcon = {
                                        Icon(
                                            if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    label = { Text("Flash", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        item {
                            FilterChip(
                                selected = zoomRatio > 1.05f,
                                onClick = {
                                    zoomRatio = when {
                                        zoomRatio < 1.3f -> 1.5f
                                        zoomRatio < 1.8f -> 2.0f
                                        else -> 1.0f
                                    }
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color.Black.copy(alpha = 0.62f),
                                    labelColor = Color.White,
                                    selectedContainerColor = Color(0xFF818CF8),
                                    selectedLabelColor = Color.Black
                                ),
                                label = { Text("Zoom ${String.format(Locale.US, "%.1fx", zoomRatio)}", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        item {
                            FilterChip(
                                selected = showExternalInput,
                                onClick = { showExternalInput = !showExternalInput },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color.Black.copy(alpha = 0.62f),
                                    labelColor = Color.White,
                                    selectedContainerColor = Color(0xFFA855F7),
                                    selectedLabelColor = Color.White
                                ),
                                leadingIcon = {
                                    Icon(Icons.Default.Keyboard, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = { Text("Scanner USB/BT", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    // External USB / Bluetooth Barcode Gun Input Bar
                    AnimatedVisibility(visible = showExternalInput) {
                        Surface(
                            color = Color(0xFF0F172A).copy(alpha = 0.92f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFFA855F7).copy(alpha = 0.7f))
                        ) {
                            OutlinedTextField(
                                value = externalInputText,
                                onValueChange = { typed ->
                                    if (typed.contains("\n") || typed.contains("\r")) {
                                        val code = typed.replace("\n", "").replace("\r", "").trim()
                                        externalInputText = ""
                                        if (code.isNotBlank()) {
                                            handleDetectedBarcodes(listOf(RawDetectedBarcode(code, null)))
                                        }
                                    } else {
                                        externalInputText = typed
                                    }
                                },
                                placeholder = {
                                    Text(
                                        "Tempel Barcode Gun (USB/BT) atau ketik ID/Nama lalu Enter...",
                                        color = Color(0xFF94A3B8),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        val code = externalInputText.trim()
                                        externalInputText = ""
                                        if (code.isNotBlank()) {
                                            handleDetectedBarcodes(listOf(RawDetectedBarcode(code, null)))
                                        }
                                    }
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = Color(0xFFA855F7),
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier.fillMaxWidth().padding(8.dp).testTag("external_barcode_input"),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }

                // BOTTOM FEEDBACK & LIVE TICKER PANEL
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val multi = ambiguousMatches
                    if (multi != null) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF0F172A).copy(alpha = 0.95f),
                            border = BorderStroke(1.5.dp, Color(0xFFF59E0B))
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "Pilih Santri (${multi.studentName})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                multi.candidates.forEach { st ->
                                    Button(
                                        onClick = {
                                            ambiguousMatches = null
                                            recordSingleFromAmbiguous(st)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("${st.name} • Kelas ${st.classId} (${st.gender})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }

                    // Distinct Per-Santri Animated Feedback Card
                    AnimatedContent(
                        targetState = lastBanner,
                        transitionSpec = {
                            (fadeIn(tween(150)) + scaleIn(initialScale = 0.94f, animationSpec = tween(170))) togetherWith fadeOut(tween(110))
                        },
                        label = "student_feedback_card"
                    ) { banner ->
                        if (banner != null) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color(0xFF09101E).copy(alpha = 0.94f),
                                border = BorderStroke(2.dp, banner.accentColor)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        // Unique Per-Santri Colored Avatar Monogram
                                        Surface(
                                            shape = CircleShape,
                                            color = banner.accentColor,
                                            modifier = Modifier.size(50.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    banner.initials,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White
                                                )
                                            }
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Surface(
                                                    color = banner.accentColor.copy(alpha = 0.22f),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        banner.statusTag,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = banner.accentColor
                                                    )
                                                }
                                                Text(
                                                    banner.seqLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White.copy(alpha = 0.85f)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                banner.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                banner.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFCBD5E1),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Icon(
                                            imageVector = when {
                                                banner.isError -> Icons.Default.ErrorOutline
                                                banner.isDuplicate -> Icons.Default.Info
                                                else -> Icons.Default.CheckCircle
                                            },
                                            contentDescription = null,
                                            tint = banner.accentColor,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }

                                    if (banner.batchSummary.isNotEmpty()) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(banner.batchSummary) { nameTag ->
                                                Surface(
                                                    color = banner.accentColor.copy(alpha = 0.2f),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        "✓ $nameTag",
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF090F1E).copy(alpha = 0.80f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(22.dp))
                                    Text(
                                        if (multiFrameMode) {
                                            "Tips Cepat: Jejerkan 4–8 kartu santri di meja atau sapu kamera di barisan — semua terbaca serentak!"
                                        } else {
                                            "Arahkan kamera ke barcode atau QR kartu santri (1 per 1)."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFE2E8F0)
                                    )
                                }
                            }
                        }
                    }

                    // Live Color-Coded History Ticker (Distinct per Santri)
                    if (scannedEntries.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(scannedEntries, key = { "${it.seqNumber}_${it.student.id}" }) { entry ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = entry.accentColor.copy(alpha = 0.90f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            "#${entry.seqNumber}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White.copy(alpha = 0.9f)
                                        )
                                        Text(
                                            buildString {
                                                append("${entry.student.name.substringBefore(" ")} (${entry.student.classId}) • ${entry.timeText.take(5)}")
                                                if (entry.status == "Telat") {
                                                    append(if (entry.lateMinutes > 0) " +${entry.lateMinutes}m" else " Telat")
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Footer Action Bar
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF0F172A).copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "Sesi: $sessionDate (${phase.uppercase()})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8)
                                )
                                Text(
                                    "Baru dipindai: ${scannedEntries.size} santri",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF34D399)
                                )
                            }
                            Button(
                                onClick = onDismiss,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(44.dp)
                            ) {
                                Text("Selesai (${scannedEntries.size})", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MultiFormatCameraPreview(
    torchEnabled: Boolean,
    useFrontCamera: Boolean,
    zoomRatio: Float,
    onBarcodesDetected: (List<RawDetectedBarcode>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentCallback by rememberUpdatedState(onBarcodesDetected)

    val cameraController = remember(context) {
        LifecycleCameraController(context).apply {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        }
    }

    LaunchedEffect(useFrontCamera) {
        runCatching {
            cameraController.cameraSelector = if (useFrontCamera) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }
        }
    }

    LaunchedEffect(torchEnabled, useFrontCamera) {
        runCatching { cameraController.enableTorch(torchEnabled && !useFrontCamera) }
    }

    LaunchedEffect(zoomRatio) {
        runCatching { cameraController.setZoomRatio(zoomRatio) }
    }

    DisposableEffect(lifecycleOwner, cameraController) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_CODE_93,
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_CODABAR,
                Barcode.FORMAT_ITF,
                Barcode.FORMAT_DATA_MATRIX,
                Barcode.FORMAT_PDF417,
                Barcode.FORMAT_AZTEC
            )
            .build()
        val scanner = BarcodeScanning.getClient(options)

        val analyzer = MlKitAnalyzer(
            listOf(scanner),
            CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED,
            mainExecutor
        ) { result ->
            val barcodes = result.getValue(scanner).orEmpty()
            val mapped = barcodes.mapNotNull { bc ->
                val raw = bc.rawValue?.trim()
                if (raw.isNullOrBlank()) null else RawDetectedBarcode(raw, bc.boundingBox)
            }
            currentCallback(mapped)
        }

        cameraController.setImageAnalysisAnalyzer(mainExecutor, analyzer)
        cameraController.bindToLifecycle(lifecycleOwner)

        onDispose {
            cameraController.clearImageAnalysisAnalyzer()
            cameraController.unbind()
            runCatching { scanner.close() }
        }
    }

    AndroidView(
        factory = { ctx ->
            PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                controller = cameraController
            }
        },
        modifier = modifier
    )
}

@Composable
private fun LiveBarcodeOverlayCanvas(
    boxes: List<LiveOverlayBox>,
    multiMode: Boolean,
    edgeFlashColor: Color?,
    modifier: Modifier = Modifier
) {
    val textPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val pillBgPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
    }

    Canvas(modifier = modifier) {
        // Wide multi-card scan zone frame (larger in multi-mode so user knows full screen scans!)
        val frameW = if (multiMode) size.width * 0.88f else minOf(size.width, size.height) * 0.66f
        val frameH = if (multiMode) size.height * 0.44f else frameW
        val left = (size.width - frameW) / 2f
        val top = (size.height - frameH) / 2f - 24f

        val frameAccent = edgeFlashColor ?: if (multiMode) Color(0xFF34D399) else Color(0xFF38BDF8)
        drawRoundRect(
            color = frameAccent.copy(alpha = if (edgeFlashColor != null) 0.55f else 0.25f),
            topLeft = Offset(left, top),
            size = Size(frameW, frameH),
            cornerRadius = CornerRadius(24f, 24f),
            style = Stroke(width = if (edgeFlashColor != null) 6f else 2.5f)
        )

        val stroke = 8f
        val len = minOf(frameW, frameH) * 0.14f
        val right = left + frameW
        val bottom = top + frameH

        drawLine(frameAccent, Offset(left, top + len), Offset(left, top), strokeWidth = stroke)
        drawLine(frameAccent, Offset(left, top), Offset(left + len, top), strokeWidth = stroke)
        drawLine(frameAccent, Offset(right - len, top), Offset(right, top), strokeWidth = stroke)
        drawLine(frameAccent, Offset(right, top), Offset(right, top + len), strokeWidth = stroke)
        drawLine(frameAccent, Offset(left, bottom - len), Offset(left, bottom), strokeWidth = stroke)
        drawLine(frameAccent, Offset(left, bottom), Offset(left + len, bottom), strokeWidth = stroke)
        drawLine(frameAccent, Offset(right - len, bottom), Offset(right, bottom), strokeWidth = stroke)
        drawLine(frameAccent, Offset(right, bottom - len), Offset(right, bottom), strokeWidth = stroke)

        // Edge glow flash in scanned santri's distinct color
        if (edgeFlashColor != null) {
            drawRect(
                color = edgeFlashColor.copy(alpha = 0.48f),
                style = Stroke(width = 18f)
            )
        }

        // Live AR Bounding Boxes for EVERY detected barcode in frame
        boxes.forEach { box ->
            val r = box.rect
            val bLeft = r.left.toFloat().coerceIn(8f, size.width - 24f)
            val bTop = r.top.toFloat().coerceIn(8f, size.height - 24f)
            val bW = r.width().toFloat().coerceAtLeast(36f)
            val bH = r.height().toFloat().coerceAtLeast(36f)

            drawRoundRect(
                color = box.accentColor.copy(alpha = 0.18f),
                topLeft = Offset(bLeft, bTop),
                size = Size(bW, bH),
                cornerRadius = CornerRadius(14f, 14f)
            )
            drawRoundRect(
                color = box.accentColor,
                topLeft = Offset(bLeft, bTop),
                size = Size(bW, bH),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = 5.5f)
            )

            // Floating distinct label pill above each card
            val padH = 14f
            val pillW = textPaint.measureText(box.label) + padH * 2f
            val pillH = 44f
            val pillLeft = bLeft.coerceIn(10f, (size.width - pillW - 10f).coerceAtLeast(10f))
            val pillTop = (bTop - pillH - 8f).coerceAtLeast(10f)
            pillBgPaint.color = box.accentColor.toArgb()

            drawContext.canvas.nativeCanvas.drawRoundRect(
                pillLeft,
                pillTop,
                pillLeft + pillW,
                pillTop + pillH,
                14f,
                14f,
                pillBgPaint
            )
            drawContext.canvas.nativeCanvas.drawText(
                box.label,
                pillLeft + padH,
                pillTop + 31f,
                textPaint
            )
        }
    }
}

@Composable
fun StudentBarcodeCardDialog(
    student: StudentItem,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val accentColor = remember(student.id) { Color(QrAttendanceManager.distinctAccentColorInt(student.id)) }
    val qrBitmap = remember(student.id, student.name, student.classId) {
        QrAttendanceManager.generateQrBitmap(QrAttendanceManager.encodeStudentQr(student), 440)
    }
    val compactCode = remember(student.id) { QrAttendanceManager.encodeStudentCompactCode(student) }
    val barBitmap = remember(compactCode) {
        QrAttendanceManager.generateCode128Bitmap(compactCode, 460, 110)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            border = BorderStroke(2.dp, accentColor)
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
                        Icon(Icons.Default.QrCode2, contentDescription = null, tint = accentColor)
                        Text("Kartu Barcode Santri", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "QR Santri ${student.name}",
                            modifier = Modifier.size(180.dp)
                        )
                        Image(
                            bitmap = barBitmap.asImageBitmap(),
                            contentDescription = "Barcode Code128 ${student.name}",
                            modifier = Modifier.fillMaxWidth(0.86f).height(54.dp)
                        )
                        Text(
                            compactCode,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                    }
                }

                Text(student.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                Surface(color = accentColor.copy(alpha = 0.16f), shape = RoundedCornerShape(10.dp)) {
                    Text(
                        "Kelas ${student.classId} • ${student.gender}",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Tutup")
                    }
                    Button(
                        onClick = {
                            runCatching {
                                val file = QrAttendanceManager.createShareableStudentQrCardPng(context, student)
                                QrAttendanceManager.shareStudentQrCardPng(context, file, student)
                            }.onFailure {
                                Toast.makeText(context, "Gagal membagikan QR santri.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("student_qr_share_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bagikan QR")
                    }
                }
            }
        }
    }
}
