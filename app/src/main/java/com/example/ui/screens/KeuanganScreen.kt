package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ActiveUserSession
import com.example.domain.FinanceAnalyticsEngine
import com.example.domain.FinanceSummary
import com.example.domain.FinanceTransaction
import com.example.ui.components.InAppPdfViewerDialog
import com.example.ui.components.PumpaktabCard
import com.example.ui.theme.LocalPumpaktabColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CHART_COLORS = listOf(
    Color(0xFF38BDF8),
    Color(0xFF10B981),
    Color(0xFFF59E0B),
    Color(0xFFC084FC),
    Color(0xFFFB7185),
    Color(0xFF2DD4BF)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeuanganScreen(
    session: ActiveUserSession,
    transactions: List<FinanceTransaction>,
    summary: FinanceSummary,
    onSaveTransaction: (FinanceTransaction) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onExportPdf: (filterLabel: String, filteredList: List<FinanceTransaction>, onReady: (File) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalPumpaktabColors.current
    val canManage = session.role in listOf("Admin", "Panitia")

    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("SEMUA") } // SEMUA, PEMASUKAN, PENGELUARAN
    var statusFilter by remember { mutableStateOf("SEMUA") } // SEMUA, Lunas, Tertunda
    var chartMode by remember { mutableStateOf("PENGELUARAN") }

    var editingItem by remember { mutableStateOf<FinanceTransaction?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }

    var viewerPayload by remember { mutableStateOf<Triple<String, File, String>?>(null) }

    val filteredList = remember(transactions, searchQuery, typeFilter, statusFilter) {
        transactions.filter { item ->
            val typeOk = typeFilter == "SEMUA" || item.type.equals(typeFilter, ignoreCase = true)
            val statusOk = statusFilter == "SEMUA" || item.status.equals(statusFilter, ignoreCase = true)
            val queryOk = searchQuery.isBlank() ||
                item.title.contains(searchQuery, true) ||
                item.category.contains(searchQuery, true) ||
                item.personInCharge.contains(searchQuery, true) ||
                item.receiptRef.contains(searchQuery, true) ||
                item.notes.contains(searchQuery, true)
            typeOk && statusOk && queryOk
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Modern Cash Balance Hero Card
            item {
                PumpaktabCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column {
                                Text("Keuangan PUMPAKTAB", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${summary.transactionCount} transaksi tercatat",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = (if (summary.balance >= 0) semantic.success else semantic.danger).copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (summary.balance >= 0) "Surplus" else "Defisit",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (summary.balance >= 0) semantic.success else semantic.danger
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("SALDO KAS BERSIH (LUNAS)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = FinanceAnalyticsEngine.formatRupiah(summary.balance),
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            color = semantic.success.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, semantic.success.copy(alpha = 0.3f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, tint = semantic.success, modifier = Modifier.size(16.dp))
                                    Text("Pemasukan", style = MaterialTheme.typography.labelSmall, color = semantic.success)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    FinanceAnalyticsEngine.formatRupiah(summary.totalIncome),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            color = semantic.danger.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.3f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.AutoMirrored.Filled.TrendingDown, contentDescription = null, tint = semantic.danger, modifier = Modifier.size(16.dp))
                                    Text("Pengeluaran", style = MaterialTheme.typography.labelSmall, color = semantic.danger)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    FinanceAnalyticsEngine.formatRupiah(summary.totalExpense),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Cashflow ratio progress bar
                    val totalVolume = (summary.totalIncome + summary.totalExpense).coerceAtLeast(1L)
                    val incomeRatio = (summary.totalIncome.toFloat() / totalVolume).coerceIn(0f, 1f)
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(semantic.danger.copy(alpha = 0.55f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(incomeRatio)
                                .height(10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(semantic.success, MaterialTheme.colorScheme.primary)
                                    )
                                )
                        )
                    }

                    if (summary.pendingIncome > 0L || summary.pendingExpense > 0L) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = semantic.warning.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Tertunda: Masuk ${FinanceAnalyticsEngine.formatRupiah(summary.pendingIncome)} • Keluar ${FinanceAnalyticsEngine.formatRupiah(summary.pendingExpense)}",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.warning
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (canManage) {
                            Button(
                                onClick = {
                                    editingItem = null
                                    showFormDialog = true
                                },
                                modifier = Modifier.height(44.dp).testTag("finance_add_btn"),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Catat Transaksi", maxLines = 1, softWrap = false)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val filterLabel = "Jenis: $typeFilter • Status: $statusFilter"
                                onExportPdf(filterLabel, filteredList) { file ->
                                    viewerPayload = Triple("Laporan Keuangan PUMPAKTAB", file, file.name)
                                }
                            },
                            modifier = Modifier.height(44.dp).testTag("finance_pdf_btn"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export PDF", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = {
                                val reportText = buildString {
                                    appendLine("*LAPORAN KAS PUMPAKTAB*")
                                    appendLine("Pemasukan: ${FinanceAnalyticsEngine.formatRupiah(summary.totalIncome)}")
                                    appendLine("Pengeluaran: ${FinanceAnalyticsEngine.formatRupiah(summary.totalExpense)}")
                                    appendLine("Saldo Bersih: ${FinanceAnalyticsEngine.formatRupiah(summary.balance)}")
                                    if (filteredList.isNotEmpty()) {
                                        appendLine("\nTransaksi Terbaru:")
                                        filteredList.take(8).forEach { t ->
                                            val sign = if (t.type == "PEMASUKAN") "+" else "-"
                                            appendLine("• ${t.dateText} | ${t.title}: $sign${FinanceAnalyticsEngine.formatRupiah(t.amount)}")
                                        }
                                    }
                                }
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cb.setPrimaryClip(ClipData.newPlainText("Laporan Keuangan", reportText))
                                Toast.makeText(context, "Ringkasan kas disalin ke Clipboard!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.height(44.dp).testTag("finance_copy_wa_btn"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Salin WA", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            // 2. Interactive Category Breakdown Donut Card
            item {
                val breakdownList = if (chartMode == "PENGELUARAN") summary.expenseByCategory else summary.incomeByCategory
                val chartTotal = if (chartMode == "PENGELUARAN") summary.totalExpense else summary.totalIncome
                PumpaktabCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Distribusi Kategori", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = chartMode == "PENGELUARAN",
                                onClick = { chartMode = "PENGELUARAN" },
                                label = { Text("Keluar", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = chartMode == "PEMASUKAN",
                                onClick = { chartMode = "PEMASUKAN" },
                                label = { Text("Masuk", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (breakdownList.isEmpty()) {
                        Text(
                            "Belum ada transaksi berstatus Lunas untuk kategori ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(116.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeW = 18.dp.toPx()
                                    val inset = strokeW / 2f
                                    val arcSize = Size(size.width - strokeW, size.height - strokeW)
                                    var startAngle = -90f
                                    val safeTotal = chartTotal.coerceAtLeast(1L).toFloat()
                                    breakdownList.forEachIndexed { idx, item ->
                                        val sweep = (item.amount.toFloat() / safeTotal) * 360f
                                        drawArc(
                                            color = CHART_COLORS[idx % CHART_COLORS.size],
                                            startAngle = startAngle,
                                            sweepAngle = (sweep - 2.5f).coerceAtLeast(3f),
                                            useCenter = false,
                                            topLeft = Offset(inset, inset),
                                            size = arcSize,
                                            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                                        )
                                        startAngle += sweep
                                    }
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (chartMode == "PENGELUARAN") "Keluar" else "Masuk",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${breakdownList.size} kat.",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                breakdownList.take(5).forEachIndexed { idx, b ->
                                    val dotColor = CHART_COLORS[idx % CHART_COLORS.size]
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(dotColor))
                                            Text(
                                                b.category,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            "${b.percent}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = dotColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Filter & Search Card
            item {
                PumpaktabCard {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        placeholder = { Text("Cari transaksi, kategori, kwitansi, atau PJ...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("finance_search_input"),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("SEMUA", "PEMASUKAN", "PENGELUARAN").forEach { t ->
                            FilterChip(
                                selected = typeFilter == t,
                                onClick = { typeFilter = t },
                                label = { Text(t, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            )
                        }
                        listOf("SEMUA" to "Semua Status", "Lunas" to "Lunas", "Tertunda" to "Tertunda").forEach { (st, lbl) ->
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = st },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            )
                        }
                    }
                }
            }

            // 4. Transaction List
            if (filteredList.isEmpty()) {
                item {
                    PumpaktabCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Belum Ada Catatan Keuangan", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    if (canManage) "Ketuk '+ Catat Transaksi' untuk mencatat pemasukan atau pengeluaran kas panitia."
                                    else "Belum ada transaksi yang tercatat.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                items(filteredList, key = { it.id }) { tx ->
                    val isIncome = tx.type.equals("PEMASUKAN", ignoreCase = true)
                    val isPending = tx.status.equals("Tertunda", ignoreCase = true)
                    val accent = if (isIncome) semantic.success else semantic.danger

                    PumpaktabCard(accentBorderColor = accent.copy(alpha = 0.28f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = accent.copy(alpha = 0.16f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isIncome) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                                        contentDescription = tx.type,
                                        tint = accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        tx.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = (if (isIncome) "+" else "-") + FinanceAnalyticsEngine.formatRupiah(tx.amount),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accent
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            tx.category,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Surface(
                                        color = (if (isPending) semantic.warning else semantic.success).copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            tx.status,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isPending) semantic.warning else semantic.success
                                        )
                                    }
                                }

                                Text(
                                    text = buildString {
                                        append(tx.dateText.ifBlank { "-" })
                                        if (tx.personInCharge.isNotBlank()) append(" • PJ: ${tx.personInCharge}")
                                        if (tx.receiptRef.isNotBlank()) append(" • Ref: ${tx.receiptRef}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (tx.notes.isNotBlank()) {
                                    Text(
                                        tx.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                if (canManage) {
                                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                        IconButton(
                                            onClick = {
                                                editingItem = tx
                                                showFormDialog = true
                                            },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit Transaksi", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { onDeleteTransaction(tx.id) },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Hapus Transaksi", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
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

    if (showFormDialog) {
        FinanceTransactionDialog(
            initial = editingItem,
            defaultPic = session.displayName,
            onSave = { tx ->
                onSaveTransaction(tx)
                showFormDialog = false
                editingItem = null
            },
            onDismiss = {
                showFormDialog = false
                editingItem = null
            }
        )
    }

    viewerPayload?.let { (docTitle, file, suggestedName) ->
        InAppPdfViewerDialog(
            title = docTitle,
            file = file,
            downloadFileName = suggestedName,
            onDismiss = { viewerPayload = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FinanceTransactionDialog(
    initial: FinanceTransaction?,
    defaultPic: String,
    onSave: (FinanceTransaction) -> Unit,
    onDismiss: () -> Unit
) {
    val todayFormatted = remember { SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).format(Date()) }
    var type by remember { mutableStateOf(initial?.type ?: "PENGELUARAN") }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var amountRaw by remember { mutableStateOf(initial?.amount?.takeIf { it > 0L }?.toString() ?: "") }
    val categories = if (type == "PEMASUKAN") FinanceAnalyticsEngine.INCOME_CATEGORIES else FinanceAnalyticsEngine.EXPENSE_CATEGORIES
    var category by remember(type) {
        mutableStateOf(
            if (initial != null && categories.contains(initial.category)) initial.category
            else categories.first()
        )
    }
    var dateText by remember { mutableStateOf(initial?.dateText?.ifBlank { todayFormatted } ?: todayFormatted) }
    var showDatePicker by remember { mutableStateOf(false) }
    var pic by remember { mutableStateOf(initial?.personInCharge ?: defaultPic) }
    var receiptRef by remember { mutableStateOf(initial?.receiptRef ?: "") }
    var status by remember { mutableStateOf(initial?.status ?: "Lunas") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    val amountNum = amountRaw.toLongOrNull() ?: 0L

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (initial == null) "Catat Transaksi Keuangan" else "Edit Transaksi",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == "PEMASUKAN",
                        onClick = { type = "PEMASUKAN" },
                        label = { Text("Pemasukan (+)", maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = type == "PENGELUARAN",
                        onClick = { type = "PENGELUARAN" },
                        label = { Text("Pengeluaran (-)", maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Uraian / Nama Transaksi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("finance_title_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = amountRaw,
                    onValueChange = { amountRaw = it.filter { c -> c.isDigit() } },
                    label = { Text("Nominal (Rp)") },
                    supportingText = {
                        if (amountNum > 0L) {
                            Text(FinanceAnalyticsEngine.formatRupiah(amountNum), fontWeight = FontWeight.Bold)
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("finance_amount_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                Text("Kategori", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { c ->
                        FilterChip(
                            selected = category == c,
                            onClick = { category = c },
                            label = { Text(c, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("Tanggal") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { showDatePicker = true }) {
                                Icon(Icons.Default.CalendarToday, contentDescription = "Pilih Tanggal")
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = pic,
                        onValueChange = { pic = it },
                        label = { Text("Penanggung Jawab") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = receiptRef,
                        onValueChange = { receiptRef = it },
                        label = { Text("No. Kwitansi / Bukti") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("Lunas", "Tertunda").forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Tambahan (Opsional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Button(
                    onClick = {
                        val item = FinanceTransaction(
                            id = initial?.id ?: "keu_${System.currentTimeMillis()}",
                            title = title.trim(),
                            type = type,
                            category = category,
                            amount = amountNum,
                            dateText = dateText.trim(),
                            personInCharge = pic.trim(),
                            notes = notes.trim(),
                            status = status,
                            receiptRef = receiptRef.trim(),
                            recordedBy = initial?.recordedBy ?: defaultPic,
                            updatedAt = System.currentTimeMillis()
                        )
                        onSave(item)
                    },
                    enabled = title.isNotBlank() && amountNum > 0L,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("finance_save_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (initial == null) "Simpan Transaksi" else "Perbarui Transaksi", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { ms ->
                            dateText = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).format(Date(ms))
                        }
                        showDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Batal") } }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
