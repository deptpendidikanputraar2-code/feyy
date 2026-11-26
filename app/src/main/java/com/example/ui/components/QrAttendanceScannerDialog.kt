package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.QrAttendanceManager
import com.example.core.QrResolveResult
import com.example.domain.ExaminerAssignment
import com.example.domain.OfficerAttendanceRecord
import com.example.ui.theme.LocalPumpaktabColors
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class QrScanBannerState(
    val isSuccess: Boolean,
    val isDuplicate: Boolean = false,
    val title: String,
    val subtitle: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Composable
fun QrAttendanceScannerDialog(
    sessionDate: String,
    assignments: List<ExaminerAssignment>,
    existingRecords: List<OfficerAttendanceRecord>,
    activePhaseFilter: String,
    activeRoleFilter: String,
    onAttendanceScanned: (assignment: ExaminerAssignment, qrNote: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val semantic = LocalPumpaktabColors.current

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
    var continuousMode by remember { mutableStateOf(true) }
    var lastBanner by remember { mutableStateOf<QrScanBannerState?>(null) }
    var ambiguousMatches by remember { mutableStateOf<QrResolveResult.MultipleMatches?>(null) }
    val scannedInSession = remember { mutableStateListOf<ExaminerAssignment>() }

    var lastRawValue by remember { mutableStateOf("") }
    var lastRawTimeMs by remember { mutableLongStateOf(0L) }

    val latestAssignments by rememberUpdatedState(assignments)
    val latestRecords by rememberUpdatedState(existingRecords)
    val latestPhase by rememberUpdatedState(activePhaseFilter)
    val latestRole by rememberUpdatedState(activeRoleFilter)
    val latestSessionDate by rememberUpdatedState(sessionDate)
    val latestContinuous by rememberUpdatedState(continuousMode)

    fun processMatchedAssignment(matched: ExaminerAssignment) {
        val alreadyHadir = latestRecords.any {
            it.assignmentId == matched.id &&
                it.sessionDate.equals(latestSessionDate.trim(), ignoreCase = true) &&
                it.status.equals("Hadir", ignoreCase = true)
        } || scannedInSession.any { it.id == matched.id }

        val timeText = SimpleDateFormat("HH:mm", Locale("id", "ID")).format(Date())
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
            tone.startTone(ToneGenerator.TONE_PROP_ACK, 160)
        }

        if (alreadyHadir) {
            lastBanner = QrScanBannerState(
                isSuccess = true,
                isDuplicate = true,
                title = "${matched.officerName} sudah tercatat HADIR",
                subtitle = "${matched.dutyRole} • ${matched.classOrRegu} • ${matched.phase.uppercase()}"
            )
            return
        }

        onAttendanceScanned(matched, "Scan QR pukul $timeText")
        scannedInSession.add(0, matched)
        lastBanner = QrScanBannerState(
            isSuccess = true,
            isDuplicate = false,
            title = "${matched.officerName} tercatat HADIR!",
            subtitle = "${matched.dutyRole} • ${matched.classOrRegu} • Pukul $timeText"
        )
        if (!latestContinuous) {
            onDismiss()
        }
    }

    fun handleRawQr(raw: String) {
        val nowElapsed = SystemClock.elapsedRealtime()
        if (raw == lastRawValue && (nowElapsed - lastRawTimeMs) < 2400L) {
            return
        }
        lastRawValue = raw
        lastRawTimeMs = nowElapsed

        when (val result = QrAttendanceManager.resolveScannedQr(
            rawText = raw,
            assignments = latestAssignments,
            activePhaseFilter = latestPhase,
            activeRoleFilter = latestRole
        )) {
            is QrResolveResult.Matched -> {
                ambiguousMatches = null
                processMatchedAssignment(result.assignment)
            }
            is QrResolveResult.MultipleMatches -> {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                ambiguousMatches = result
                lastBanner = QrScanBannerState(
                    isSuccess = false,
                    title = "Pilih tugas untuk ${result.officerName}",
                    subtitle = "Ditemukan ${result.candidates.size} jadwal tugas yang cocok"
                )
            }
            is QrResolveResult.NotFound -> {
                lastBanner = QrScanBannerState(
                    isSuccess = false,
                    title = "QR Tidak Cocok",
                    subtitle = result.reason
                )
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
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF090D16)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (hasCameraPermission) {
                    CameraQrPreview(
                        torchEnabled = torchEnabled,
                        onQrDetected = ::handleRawQr,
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
                                    "Scan QR Absensi",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    "Sesi: $sessionDate • Hadir QR: ${scannedInSession.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (hasCameraPermission) {
                            Surface(
                                color = if (torchEnabled) Color(0xFFF59E0B) else Color.Black.copy(alpha = 0.62f),
                                shape = CircleShape
                            ) {
                                IconButton(
                                    onClick = { torchEnabled = !torchEnabled },
                                    modifier = Modifier.testTag("qr_scanner_torch_btn")
                                ) {
                                    Icon(
                                        if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                        contentDescription = "Lampu Flash",
                                        tint = if (torchEnabled) Color.Black else Color.White
                                    )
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
                        val bgColor = when {
                            banner.isSuccess && !banner.isDuplicate -> Color(0xFF064E3B).copy(alpha = 0.94f)
                            banner.isDuplicate -> Color(0xFF1E3A8A).copy(alpha = 0.94f)
                            else -> Color(0xFF7F1D1D).copy(alpha = 0.94f)
                        }
                        val accent = when {
                            banner.isSuccess && !banner.isDuplicate -> Color(0xFF34D399)
                            banner.isDuplicate -> Color(0xFF93C5FD)
                            else -> Color(0xFFFCA5A5)
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = bgColor,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        banner.isDuplicate -> Icons.Default.Info
                                        banner.isSuccess -> Icons.Default.CheckCircle
                                        else -> Icons.Default.ErrorOutline
                                    },
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(28.dp)
                                )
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
                            }
                        }
                    }

                    if (scannedInSession.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(scannedInSession, key = { it.id }) { item ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF065F46).copy(alpha = 0.88f),
                                    border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF6EE7B7),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            "${item.officerName} (${item.dutyRole})",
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
private fun CameraQrPreview(
    torchEnabled: Boolean,
    onQrDetected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnQrDetected by rememberUpdatedState(onQrDetected)

    val cameraController = remember(context) {
        LifecycleCameraController(context).apply {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        }
    }

    LaunchedEffect(torchEnabled) {
        runCatching { cameraController.enableTorch(torchEnabled) }
    }

    DisposableEffect(lifecycleOwner, cameraController) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        val scanner = BarcodeScanning.getClient(options)

        val analyzer = MlKitAnalyzer(
            listOf(scanner),
            CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED,
            mainExecutor
        ) { result ->
            val barcodes = result.getValue(scanner)
            val value = barcodes?.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
            if (!value.isNullOrBlank()) {
                currentOnQrDetected(value)
            }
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
