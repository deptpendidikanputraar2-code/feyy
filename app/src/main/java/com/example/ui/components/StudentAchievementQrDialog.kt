package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Keyboard
import android.widget.Toast
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.core.PdfService
import com.example.core.QrAttendanceManager
import com.example.core.ScanFeedbackType
import com.example.core.StudentBarcodeResolveResult
import com.example.domain.CurriculumData
import com.example.domain.DashboardAnalyticsEngine
import com.example.domain.ExamScoreValue
import com.example.domain.StudentItem
import com.example.ui.theme.LocalPumpaktabColors
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode

@Composable
fun StudentAchievementQrDialog(
    students: List<StudentItem>,
    scoresMap: Map<String, Map<String, ExamScoreValue>>,
    checksMap: Map<String, Map<String, Map<String, Boolean>>>,
    taftisyCurriculum: Map<String, List<String>> = CurriculumData.CURRICULUM,
    initialStudent: StudentItem? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val feedbackEngine = remember(context) { AttendanceFeedbackEngine(context) }
    DisposableEffect(feedbackEngine) {
        onDispose { feedbackEngine.release() }
    }

    var detectedStudent by remember(initialStudent) { mutableStateOf(initialStudent) }
    var ambiguousMatches by remember { mutableStateOf<StudentBarcodeResolveResult.MultipleMatches?>(null) }
    var scanErrorMessage by remember { mutableStateOf<String?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var showManualInput by remember { mutableStateOf(false) }
    var manualQuery by remember { mutableStateOf("") }
    var lastScanAt by remember { mutableLongStateOf(0L) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    LaunchedEffect(detectedStudent) {
        if (detectedStudent == null && !hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val latestStudents by rememberUpdatedState(students)

    fun processScannedValue(raw: String, fromManual: Boolean = false) {
        val clean = raw.trim()
        if (clean.isBlank()) return
        val now = SystemClock.elapsedRealtime()
        if (!fromManual && (now - lastScanAt) < 1200L) return
        lastScanAt = now

        when (val result = QrAttendanceManager.resolveScannedStudentBarcode(clean, latestStudents)) {
            is StudentBarcodeResolveResult.Matched -> {
                scanErrorMessage = null
                ambiguousMatches = null
                detectedStudent = result.student
                feedbackEngine.trigger(
                    type = ScanFeedbackType.NEW_SINGLE,
                    personKey = result.student.id,
                    spokenText = "${result.student.name}, kelas ${result.student.classId}",
                    soundEnabled = true,
                    voiceEnabled = false
                )
            }
            is StudentBarcodeResolveResult.MultipleMatches -> {
                scanErrorMessage = null
                ambiguousMatches = result
            }
            is StudentBarcodeResolveResult.NotFound -> {
                scanErrorMessage = result.reason
                if (fromManual) {
                    feedbackEngine.trigger(
                        type = ScanFeedbackType.ERROR,
                        spokenText = "",
                        soundEnabled = true,
                        voiceEnabled = false
                    )
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        val student = detectedStudent
        if (student == null) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color(0xFF070B14)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (hasCameraPermission) {
                        AchievementQrCameraPreview(
                            torchEnabled = torchEnabled && !useFrontCamera,
                            useFrontCamera = useFrontCamera,
                            onCodeDetected = { raw -> processScannedValue(raw, fromManual = false) },
                            modifier = Modifier.fillMaxSize()
                        )
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val boxSize = size.minDimension * 0.64f
                            val left = (size.width - boxSize) / 2f
                            val top = (size.height - boxSize) / 2f
                            drawRoundRect(
                                color = Color(0xFF34D399),
                                topLeft = Offset(left, top),
                                size = Size(boxSize, boxSize),
                                cornerRadius = CornerRadius(24f, 24f),
                                style = Stroke(width = 5f)
                            )
                        }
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
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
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
                                "Aktifkan kamera untuk memindai QR Santri dan menampilkan detail perolehan Pra & Utama.",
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

                    // Top HUD
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                color = Color(0xFF090F1E).copy(alpha = 0.84f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
                                            "Deteksi Perolehan QR Santri",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "Detail nilai Pra & Utama otomatis tampil",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFCBD5E1),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = Color.Black.copy(alpha = 0.7f),
                                shape = CircleShape
                            ) {
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("achievement_qr_close")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color.White)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!useFrontCamera) {
                                Surface(
                                    onClick = { torchEnabled = !torchEnabled },
                                    color = if (torchEnabled) Color(0xFFFBBF24) else Color.Black.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                            contentDescription = "Flash",
                                            tint = if (torchEnabled) Color.Black else Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            "Flash",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (torchEnabled) Color.Black else Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Surface(
                                onClick = {
                                    useFrontCamera = !useFrontCamera
                                    if (useFrontCamera) torchEnabled = false
                                },
                                color = Color.Black.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Cameraswitch,
                                        contentDescription = "Ganti Kamera",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        if (useFrontCamera) "Kamera Depan" else "Kamera Blkg",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                            Surface(
                                onClick = { showManualInput = !showManualInput },
                                color = if (showManualInput) Color(0xFF0EA5E9) else Color.Black.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Keyboard,
                                        contentDescription = "Input Kode Manual",
                                        tint = if (showManualInput) Color.Black else Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        "Manual/USB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (showManualInput) Color.Black else Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (showManualInput) {
                            Surface(
                                color = Color(0xFF0F172A).copy(alpha = 0.94f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = manualQuery,
                                        onValueChange = { manualQuery = it },
                                        placeholder = { Text("Tempel QR / SNT-ID / Nama Santri", color = Color(0xFF94A3B8)) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(
                                            onSearch = {
                                                processScannedValue(manualQuery, fromManual = true)
                                            }
                                        ),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedBorderColor = Color(0xFF34D399),
                                            unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("achievement_qr_manual_input")
                                    )
                                    Button(
                                        onClick = { processScannedValue(manualQuery, fromManual = true) },
                                        modifier = Modifier.height(48.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Cek")
                                    }
                                }
                            }
                        }
                    }

                    // Bottom status / ambiguous candidates
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val amb = ambiguousMatches
                        if (amb != null) {
                            Surface(
                                color = Color(0xFF0F172A).copy(alpha = 0.95f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        "Pilih Santri (${amb.studentName})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFBBF24)
                                    )
                                    amb.candidates.forEach { cand ->
                                        Surface(
                                            color = Color.White.copy(alpha = 0.08f),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    ambiguousMatches = null
                                                    detectedStudent = cand
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "${cand.name} (${cand.id})",
                                                    color = Color.White,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    "Kelas ${cand.classId} • ${cand.gender}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF93C5FD)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!scanErrorMessage.isNullOrBlank()) {
                            Surface(
                                color = Color(0xFF7F1D1D).copy(alpha = 0.92f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color(0xFFEF4444))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = Color(0xFFFCA5A5))
                                    Text(
                                        scanErrorMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White
                                    )
                                }
                            }
                        } else {
                            Surface(
                                color = Color(0xFF090F1E).copy(alpha = 0.84f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                            ) {
                                Text(
                                    "Arahkan kamera ke QR Kartu Ujian / Kartu Barcode Santri untuk melihat rincian perolehan Fase Pra dan Utama.",
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE2E8F0),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        } else {
            StudentAchievementDetailSheet(
                student = student,
                scoresMap = scoresMap,
                checksMap = checksMap,
                taftisyCurriculum = taftisyCurriculum,
                onScanAnother = {
                    manualQuery = ""
                    scanErrorMessage = null
                    ambiguousMatches = null
                    detectedStudent = null
                },
                onDismiss = onDismiss
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentAchievementDetailSheet(
    student: StudentItem,
    scoresMap: Map<String, Map<String, ExamScoreValue>>,
    checksMap: Map<String, Map<String, Map<String, Boolean>>>,
    taftisyCurriculum: Map<String, List<String>>,
    onScanAnother: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalPumpaktabColors.current
    val curriculum = remember(student.type, taftisyCurriculum) {
        taftisyCurriculum[student.type].orEmpty()
    }
    val accentColor = remember(student.id) { Color(QrAttendanceManager.distinctAccentColorInt(student.id)) }

    val praScore = scoresMap["pra"]?.get(student.id)
    val praChecks = checksMap["pra"]?.get(student.id).orEmpty()
    val utamaScore = scoresMap["utama"]?.get(student.id)
    val utamaChecks = checksMap["utama"]?.get(student.id).orEmpty()
    val remidiScore = scoresMap["remidi"]?.get(student.id)
    val remidiChecks = checksMap["remidi"]?.get(student.id).orEmpty()

    val needRemidiMuh = DashboardAnalyticsEngine.isMuhafadzohRemidiParticipant(utamaScore?.bayan)
    val needRemidiTaf = DashboardAnalyticsEngine.isTaftisyRemidiParticipant(student, utamaChecks, taftisyCurriculum)
    val isRemidiParticipant = needRemidiMuh || needRemidiTaf
    val hasRemidiData = (remidiScore != null && (remidiScore.score.isNotBlank() || remidiScore.bayan.isNotBlank())) ||
        remidiChecks.isNotEmpty()

    val remidiReasons = buildList {
        if (needRemidiMuh) {
            val b = utamaScore?.bayan?.trim()?.uppercase().orEmpty()
            add("Muhafadzoh Utama (${if (b == "R") "Rodi'" else "Ghoib"})")
        }
        if (needRemidiTaf) {
            val reason = if (utamaChecks.isEmpty()) "Ghoib" else "Naqish"
            add("Taftisy Utama ($reason)")
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        tonalElevation = 4.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Identity Header
            Surface(
                color = accentColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = accentColor,
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                QrAttendanceManager.personInitials(student.name),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            student.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Kelas ${student.classId} • ${student.gender} • Tipe ${student.type} • ID ${student.id}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            runCatching {
                                val pngFile = QrAttendanceManager.createShareableStudentQrCardPng(context, student)
                                QrAttendanceManager.shareStudentQrCardPng(context, pngFile, student)
                            }.onFailure {
                                Toast.makeText(context, "Gagal membagikan QR santri.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("achievement_qr_share_qr")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Bagikan QR Santri", tint = accentColor)
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup")
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Status Kelulusan & Remidi Utama
                val statusColor = if (isRemidiParticipant) semantic.warning else semantic.success
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = statusColor.copy(alpha = 0.13f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            if (isRemidiParticipant) Icons.Default.WarningAmber else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isRemidiParticipant) "Peserta Remidi Ujian Utama" else "Tuntas Ujian Utama",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                            Text(
                                text = if (isRemidiParticipant) {
                                    "Wajib remidi: ${remidiReasons.joinToString(" & ")}"
                                } else {
                                    "Muhafadzoh Utama & Taftisy Utama sudah memenuhi syarat lulus."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Detail Fase PRA
                PhaseAchievementDetailCard(
                    phaseTitle = "FASE PRA (Pra Muhafadzoh & Pra Taftisy)",
                    accentColor = semantic.info,
                    scoreValue = praScore,
                    checks = praChecks,
                    curriculum = curriculum,
                    treatEmptyAsGhoib = false
                )

                // Detail Fase UTAMA
                PhaseAchievementDetailCard(
                    phaseTitle = "FASE UTAMA (Muhafadzoh & Taftisy Utama)",
                    accentColor = MaterialTheme.colorScheme.primary,
                    scoreValue = utamaScore,
                    checks = utamaChecks,
                    curriculum = curriculum,
                    treatEmptyAsGhoib = true
                )

                // Ringkasan Remidi jika relevan
                if (isRemidiParticipant || hasRemidiData) {
                    val mergedRemidiChecks = remember(utamaChecks, remidiChecks) {
                        val merged = utamaChecks.toMutableMap()
                        remidiChecks.forEach { (k, v) -> if (v) merged[k] = true }
                        merged
                    }
                    PhaseAchievementDetailCard(
                        phaseTitle = "HASIL REMIDI (Perbaikan Ujian Utama)",
                        accentColor = semantic.warning,
                        scoreValue = remidiScore,
                        checks = if (remidiChecks.isEmpty()) emptyMap() else mergedRemidiChecks,
                        curriculum = curriculum,
                        treatEmptyAsGhoib = false,
                        emptySubtitle = "Belum ada catatan nilai remidi"
                    )
                }
            }

            HorizontalDivider(color = semantic.cardBorder)

            // Bottom Action Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        runCatching {
                            val pdfFile = PdfService.generateStudentAchievementDetailPdf(
                                context = context,
                                student = student,
                                scoresMap = scoresMap,
                                checksMap = checksMap,
                                taftisyCurriculum = taftisyCurriculum
                            )
                            val saved = PdfService.savePdfToDownloads(context, pdfFile, pdfFile.name)
                            if (saved.isSuccess) {
                                Toast.makeText(context, saved.getOrNull() ?: "PDF tersimpan di Downloads/PUMPAKTAB", Toast.LENGTH_LONG).show()
                            }
                            PdfService.sharePdfFile(context, pdfFile, "Unduh / Bagikan Rapor ${student.name}")
                        }.onFailure {
                            Toast.makeText(context, "Gagal membuat PDF: ${it.message}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("achievement_qr_download_pdf"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Unduh PDF Perolehan")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Tutup")
                    }
                    OutlinedButton(
                        onClick = onScanAnother,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("achievement_qr_scan_another"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Scan QR Lain")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhaseAchievementDetailCard(
    phaseTitle: String,
    accentColor: Color,
    scoreValue: ExamScoreValue?,
    checks: Map<String, Boolean>,
    curriculum: List<String>,
    treatEmptyAsGhoib: Boolean,
    emptySubtitle: String = "Belum dinilai"
) {
    val semantic = LocalPumpaktabColors.current
    val bayanRaw = scoreValue?.bayan?.trim()?.uppercase().orEmpty()
    val scoreRaw = scoreValue?.score?.trim().orEmpty()
    val bayanFullLabel = when (bayanRaw) {
        "J" -> "Jayyid (J)"
        "M" -> "Mutawasit (M)"
        "R" -> "Rodi' (R)"
        "G" -> "Ghoib (G)"
        else -> if (treatEmptyAsGhoib) "Ghoib (Belum Ujian)" else emptySubtitle
    }
    val muhColor = when (bayanRaw) {
        "J" -> semantic.success
        "M" -> semantic.info
        "R" -> MaterialTheme.colorScheme.secondary
        "G" -> semantic.danger
        else -> if (treatEmptyAsGhoib) semantic.danger else MaterialTheme.colorScheme.onSurfaceVariant
    }

    val checkedCount = curriculum.count { checks[it] == true }
    val missingBooks = curriculum.filter { checks[it] != true }
    val tafStatus = when {
        checks.isEmpty() -> if (treatEmptyAsGhoib) "Ghoib" else emptySubtitle
        curriculum.isNotEmpty() && checkedCount == curriculum.size -> "Tam"
        else -> "Naqish ($checkedCount/${curriculum.size})"
    }
    val tafColor = when {
        tafStatus == "Tam" -> semantic.success
        tafStatus.startsWith("Naqish") -> semantic.warning
        tafStatus == "Ghoib" -> semantic.danger
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.School, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                Text(
                    phaseTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor
                )
            }

            // Muhafadzoh Block
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "Muhafadzoh",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (bayanRaw == "G" || scoreRaw.isBlank()) "Hafalan: -" else "Hafalan: $scoreRaw",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        color = muhColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = bayanFullLabel,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = muhColor
                        )
                    }
                }
            }

            // Taftisy Block + Kitab Breakdown
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "Taftisy Kitab ($checkedCount/${curriculum.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            color = tafColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = tafStatus,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = tafColor
                            )
                        }
                    }

                    if (curriculum.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            curriculum.forEach { book ->
                                val passed = checks[book] == true
                                val chipColor = if (passed) semantic.success else semantic.danger
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = chipColor.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, chipColor.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (passed) Icons.Default.CheckCircle else Icons.Default.Cancel,
                                            contentDescription = null,
                                            tint = chipColor,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = book,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = chipColor
                                        )
                                    }
                                }
                            }
                        }
                        if (checks.isNotEmpty() && missingBooks.isNotEmpty()) {
                            Text(
                                text = "Kitab kurang: ${missingBooks.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.danger
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AchievementQrCameraPreview(
    torchEnabled: Boolean,
    useFrontCamera: Boolean,
    onCodeDetected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentCallback by rememberUpdatedState(onCodeDetected)

    val barcodeScanner = remember {
        val opts = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_ITF
            )
            .build()
        BarcodeScanning.getClient(opts)
    }

    val cameraController = remember(context) {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        }
    }

    LaunchedEffect(cameraController, barcodeScanner) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        cameraController.setImageAnalysisAnalyzer(
            mainExecutor,
            MlKitAnalyzer(
                listOf(barcodeScanner),
                CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED,
                mainExecutor
            ) { result ->
                val raw = result.getValue(barcodeScanner)
                    ?.firstOrNull { !it.rawValue.isNullOrBlank() }
                    ?.rawValue
                if (!raw.isNullOrBlank()) {
                    currentCallback(raw)
                }
            }
        )
    }

    LaunchedEffect(cameraController, useFrontCamera) {
        cameraController.cameraSelector = if (useFrontCamera) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
    }

    LaunchedEffect(cameraController, torchEnabled) {
        runCatching { cameraController.enableTorch(torchEnabled) }
    }

    DisposableEffect(lifecycleOwner, cameraController, barcodeScanner) {
        cameraController.bindToLifecycle(lifecycleOwner)
        onDispose {
            runCatching { cameraController.enableTorch(false) }
            runCatching { cameraController.unbind() }
            runCatching { barcodeScanner.close() }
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
        update = { it.controller = cameraController },
        modifier = modifier
    )
}
