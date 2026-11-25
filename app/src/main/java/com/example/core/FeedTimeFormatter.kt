package com.example.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FeedTimeFormatter {
    private val idLocale = Locale("id", "ID")

    fun formatExact(millis: Long): String {
        val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm:ss", idLocale)
        return fmt.format(Date(millis))
    }

    fun formatClockOnly(millis: Long): String {
        val fmt = SimpleDateFormat("HH:mm", idLocale)
        return fmt.format(Date(millis))
    }

    fun formatClockWithSeconds(millis: Long): String {
        val fmt = SimpleDateFormat("HH:mm:ss", idLocale)
        return fmt.format(Date(millis))
    }

    fun formatRelativeRealtime(
        createdAt: Long,
        nowMillis: Long,
        fallbackLabel: String = ""
    ): String {
        if (createdAt <= 0L) {
            return fallbackLabel.ifBlank { "-" }
        }
        val diffMs = (nowMillis - createdAt).coerceAtLeast(0L)
        val seconds = diffMs / 1000L
        val minutes = seconds / 60L
        val hours = minutes / 60L
        val days = hours / 24L

        return when {
            seconds < 5L -> "Baru saja • ${formatClockWithSeconds(createdAt)}"
            seconds < 60L -> "$seconds detik lalu • ${formatClockWithSeconds(createdAt)}"
            minutes < 60L -> "$minutes menit lalu • ${formatClockOnly(createdAt)}"
            hours < 24L -> "$hours jam lalu • ${formatClockOnly(createdAt)}"
            days < 7L -> "$days hari lalu • ${SimpleDateFormat("dd MMM, HH:mm", idLocale).format(Date(createdAt))}"
            else -> SimpleDateFormat("dd MMM yyyy, HH:mm", idLocale).format(Date(createdAt))
        }
    }

    fun parseRemoteTimestamp(raw: String?): Long? {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty() || clean.equals("Baru saja", ignoreCase = true)) return null
        clean.toLongOrNull()?.let { num ->
            return if (num > 1_000_000_000_000L) num else if (num > 1_000_000_000L) num * 1000L else null
        }
        val patterns = listOf(
            "dd MMM yyyy, HH:mm:ss",
            "dd MMM yyyy, HH:mm",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "dd/MM/yyyy HH:mm:ss",
            "dd/MM/yyyy HH:mm"
        )
        for (p in patterns) {
            val locales = listOf(idLocale, Locale.US)
            for (loc in locales) {
                val parsed = runCatching {
                    SimpleDateFormat(p, loc).apply { isLenient = true }.parse(clean)?.time
                }.getOrNull()
                if (parsed != null && parsed > 0L) return parsed
            }
        }
        return null
    }
}
