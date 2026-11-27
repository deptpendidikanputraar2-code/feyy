package com.example.domain

import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

data class FinanceTransaction(
    val id: String,
    val title: String,
    val type: String, // "PEMASUKAN" or "PENGELUARAN"
    val category: String,
    val amount: Long,
    val dateText: String,
    val personInCharge: String,
    val notes: String = "",
    val status: String = "Lunas", // "Lunas" or "Tertunda"
    val receiptRef: String = "",
    val recordedBy: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class FinanceCategoryBreakdown(
    val category: String,
    val amount: Long,
    val percent: Int
)

data class FinanceSummary(
    val totalIncome: Long,
    val totalExpense: Long,
    val balance: Long,
    val pendingIncome: Long,
    val pendingExpense: Long,
    val transactionCount: Int,
    val expenseByCategory: List<FinanceCategoryBreakdown>,
    val incomeByCategory: List<FinanceCategoryBreakdown>
)

object FinanceAnalyticsEngine {

    val INCOME_CATEGORIES = listOf(
        "Pendaftaran Ujian",
        "Kas Madrasah",
        "Infaq / Donasi",
        "Bantuan Yayasan",
        "Lainnya"
    )

    val EXPENSE_CATEGORIES = listOf(
        "Konsumsi Panitia",
        "Bisyaroh Penguji",
        "Percetakan & ATK",
        "Perlengkapan Ujian",
        "Operasional",
        "Lainnya"
    )

    fun formatRupiah(amount: Long): String {
        val formatter = NumberFormat.getIntegerInstance(Locale("id", "ID"))
        val prefix = if (amount < 0L) "-Rp " else "Rp "
        return prefix + formatter.format(abs(amount))
    }

    fun computeSummary(transactions: List<FinanceTransaction>): FinanceSummary {
        val settled = transactions.filter { !it.status.equals("Tertunda", ignoreCase = true) }
        val pending = transactions.filter { it.status.equals("Tertunda", ignoreCase = true) }

        val totalIncome = settled.filter { it.type.equals("PEMASUKAN", ignoreCase = true) }.sumOf { it.amount }
        val totalExpense = settled.filter { it.type.equals("PENGELUARAN", ignoreCase = true) }.sumOf { it.amount }
        val pendingIncome = pending.filter { it.type.equals("PEMASUKAN", ignoreCase = true) }.sumOf { it.amount }
        val pendingExpense = pending.filter { it.type.equals("PENGELUARAN", ignoreCase = true) }.sumOf { it.amount }

        val expenseTotalAll = totalExpense.coerceAtLeast(1L)
        val expenseBreakdown = settled
            .filter { it.type.equals("PENGELUARAN", ignoreCase = true) }
            .groupBy { it.category.ifBlank { "Lainnya" } }
            .map { (cat, list) ->
                val amt = list.sumOf { it.amount }
                FinanceCategoryBreakdown(
                    category = cat,
                    amount = amt,
                    percent = ((amt * 100.0) / expenseTotalAll).toInt().coerceIn(0, 100)
                )
            }
            .sortedByDescending { it.amount }

        val incomeTotalAll = totalIncome.coerceAtLeast(1L)
        val incomeBreakdown = settled
            .filter { it.type.equals("PEMASUKAN", ignoreCase = true) }
            .groupBy { it.category.ifBlank { "Lainnya" } }
            .map { (cat, list) ->
                val amt = list.sumOf { it.amount }
                FinanceCategoryBreakdown(
                    category = cat,
                    amount = amt,
                    percent = ((amt * 100.0) / incomeTotalAll).toInt().coerceIn(0, 100)
                )
            }
            .sortedByDescending { it.amount }

        return FinanceSummary(
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            balance = totalIncome - totalExpense,
            pendingIncome = pendingIncome,
            pendingExpense = pendingExpense,
            transactionCount = transactions.size,
            expenseByCategory = expenseBreakdown,
            incomeByCategory = incomeBreakdown
        )
    }

    fun parseTransactions(json: String): List<FinanceTransaction> {
        if (json.isBlank() || json == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val id = obj.optString("id").ifBlank { return@mapNotNull null }
                FinanceTransaction(
                    id = id,
                    title = obj.optString("title", ""),
                    type = obj.optString("type", "PENGELUARAN"),
                    category = obj.optString("category", "Operasional"),
                    amount = obj.optLong("amount", 0L),
                    dateText = obj.optString("dateText", ""),
                    personInCharge = obj.optString("personInCharge", ""),
                    notes = obj.optString("notes", ""),
                    status = obj.optString("status", "Lunas"),
                    receiptRef = obj.optString("receiptRef", ""),
                    recordedBy = obj.optString("recordedBy", ""),
                    updatedAt = obj.optLong("updatedAt", 0L)
                )
            }.sortedByDescending { it.updatedAt }
        }.getOrDefault(emptyList())
    }

    fun encodeTransactions(list: List<FinanceTransaction>): String {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("type", t.type)
                    put("category", t.category)
                    put("amount", t.amount)
                    put("dateText", t.dateText)
                    put("personInCharge", t.personInCharge)
                    put("notes", t.notes)
                    put("status", t.status)
                    put("receiptRef", t.receiptRef)
                    put("recordedBy", t.recordedBy)
                    put("updatedAt", t.updatedAt)
                }
            )
        }
        return arr.toString()
    }
}
