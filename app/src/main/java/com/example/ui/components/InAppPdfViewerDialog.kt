package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.PdfService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun InAppPdfViewerDialog(
    title: String,
    file: File,
    downloadFileName: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var pageCount by remember(file.absolutePath) { mutableIntStateOf(0) }
    var loadError by remember(file.absolutePath) { mutableStateOf<String?>(null) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    val renderMutex = remember(file.absolutePath) { Any() }

    val safCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    file.inputStream().use { inp -> inp.copyTo(out) }
                } ?: error("Gagal menulis berkas.")
                Toast.makeText(context, "PDF berhasil disimpan!", Toast.LENGTH_LONG).show()
            }.onFailure {
                Toast.makeText(context, "Gagal menyimpan PDF: ${it.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    var pfdHolder by remember(file.absolutePath) { mutableStateOf<ParcelFileDescriptor?>(null) }
    var rendererHolder by remember(file.absolutePath) { mutableStateOf<PdfRenderer?>(null) }

    DisposableEffect(file.absolutePath) {
        val opened = runCatching {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            pfdHolder = pfd
            rendererHolder = renderer
            pageCount = renderer.pageCount
            loadError = null
        }
        opened.onFailure {
            loadError = it.message ?: "Berkas PDF tidak valid atau rusak."
        }
        onDispose {
            runCatching { rendererHolder?.close() }
            runCatching { pfdHolder?.close() }
            rendererHolder = null
            pfdHolder = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (pageCount > 0) "$pageCount Halaman • Zoom ${(zoomScale * 100).toInt()}%" else "Memuat PDF...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { zoomScale = (zoomScale - 0.5f).coerceAtLeast(1f) },
                                enabled = zoomScale > 1f
                            ) {
                                Icon(Icons.Default.ZoomOut, contentDescription = "Perkecil")
                            }
                            IconButton(
                                onClick = { zoomScale = (zoomScale + 0.5f).coerceAtMost(2.5f) },
                                enabled = zoomScale < 2.5f
                            ) {
                                Icon(Icons.Default.ZoomIn, contentDescription = "Perbesar")
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("pdf_viewer_close")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Tutup Viewer")
                            }
                        }
                    }
                }

                // Body (Scrollable PDF Pages)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.85f))
                ) {
                    val containerWidthPx = constraints.maxWidth.coerceAtLeast(480)
                    val hScrollState = rememberScrollState()

                    if (loadError != null) {
                        Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = loadError ?: "Gagal membuka PDF",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    } else if (pageCount == 0 || rendererHolder == null) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        val renderer = rendererHolder!!
                        val density = LocalDensity.current
                        val scaledWidthDp = with(density) { (containerWidthPx * zoomScale).toDp() }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (zoomScale > 1f) Modifier.horizontalScroll(hScrollState)
                                    else Modifier
                                )
                        ) {
                            LazyColumn(
                                modifier = if (zoomScale > 1f) {
                                    Modifier.width(scaledWidthDp).fillMaxSize()
                                } else {
                                    Modifier.fillMaxSize()
                                },
                                contentPadding = PaddingValues(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(pageCount) { pageIndex ->
                                    PdfPageCard(
                                        renderer = renderer,
                                        renderMutex = renderMutex,
                                        pageIndex = pageIndex,
                                        pageCount = pageCount,
                                        targetWidthPx = (containerWidthPx * zoomScale).toInt().coerceAtMost(2400)
                                    )
                                }
                            }
                        }
                    }
                }

                // Footer Actions: Download & Share
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val res = PdfService.savePdfToDownloads(context, file, downloadFileName)
                                res.onSuccess { msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }.onFailure { err ->
                                    if (err is UnsupportedOperationException) {
                                        val safeName = if (downloadFileName.endsWith(".pdf", true)) downloadFileName else "$downloadFileName.pdf"
                                        safCreateLauncher.launch(safeName)
                                    } else {
                                        Toast.makeText(context, err.message ?: "Gagal mengunduh PDF", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("pdf_viewer_download"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Download PDF", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = { PdfService.sharePdfFile(context, file, "Bagikan $title") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pdf_viewer_share"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Bagikan", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageCard(
    renderer: PdfRenderer,
    renderMutex: Any,
    pageIndex: Int,
    pageCount: Int,
    targetWidthPx: Int
) {
    var bitmap by remember(renderer, pageIndex, targetWidthPx) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(renderer, pageIndex, targetWidthPx) {
        val rendered = withContext(Dispatchers.IO) {
            runCatching {
                synchronized(renderMutex) {
                    renderer.openPage(pageIndex).use { page ->
                        val w = targetWidthPx.coerceAtLeast(360)
                        val h = ((w.toFloat() / page.width.coerceAtLeast(1)) * page.height).toInt().coerceAtLeast(300)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(AndroidColor.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }.getOrNull()
        }
        bitmap = rendered
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        shadowElevation = 2.dp
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Halaman ${pageIndex + 1} dari $pageCount",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            }
            Text(
                text = "Halaman ${pageIndex + 1} / $pageCount",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        }
    }
}
