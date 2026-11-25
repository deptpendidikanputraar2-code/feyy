package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "students")
data class StudentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val classId: String,
    val type: String,
    val gender: String
)

@Entity(tableName = "exam_records")
data class ExamRecordEntity(
    @PrimaryKey val key: String, // "${phase}_${studentId}"
    val studentId: String,
    val phase: String, // "pra" or "utama"
    val score: String = "",
    val bayan: String = "",
    val checksJson: String = "{}",
    val updatedAt: Long = System.currentTimeMillis(),
    val dirtySync: Boolean = false
)

@Entity(tableName = "feed_posts")
data class FeedPostEntity(
    @PrimaryKey val id: String,
    val authorName: String,
    val authorRole: String,
    val timeLabel: String,
    val text: String,
    val imageUrl: String?,
    val likesJson: String = "[]",
    val commentsJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_accounts")
data class UserAccountEntity(
    @PrimaryKey val accountKey: String, // e.g., role name or username
    val displayName: String,
    val role: String,
    val encryptedPassword: String,
    val biometricEnabled: Boolean = false,
    val isRegisteredLocally: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "letter_templates")
data class LetterTemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val localPdfPath: String,
    val thumbnailPath: String,
    val pageCount: Int,
    val headerTitle: String,
    val numberPrefix: String,
    val bodyPattern: String,
    val defaultReminderHours: Int = 24,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "letter_archive")
data class LetterArchiveEntity(
    @PrimaryKey val id: String,
    val letterNumber: String,
    val title: String,
    val category: String, // Surat Tugas, Undangan Ujian, Pemberitahuan Wali, Surat Masuk, Surat Keluar
    val direction: String, // "KELUAR" or "MASUK"
    val templateId: String?,
    val sender: String,
    val recipientsSummary: String,
    val bodyContent: String,
    val attachmentPdfPath: String?,
    val generatedPdfPath: String?,
    val status: String, // "Terkirim", "Menunggu Konfirmasi", "Selesai", "Arsip"
    val dueDateMillis: Long?,
    val reminderIntervalHours: Int = 24,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recipient_reminders")
data class RecipientReminderEntity(
    @PrimaryKey val id: String,
    val letterId: String,
    val letterNumber: String,
    val letterTitle: String,
    val recipientName: String,
    val recipientRoleOrClass: String,
    val recipientContact: String,
    val acknowledged: Boolean = false,
    val acknowledgedAt: Long? = null,
    val nextReminderAt: Long,
    val reminderCount: Int = 0,
    val dueDateMillis: Long? = null
)

@Entity(tableName = "pending_sync")
data class PendingSyncEntity(
    @PrimaryKey val id: String,
    val action: String,
    val payloadJson: String,
    val description: String,
    val createdAt: Long = System.currentTimeMillis(),
    val retryCount: Int = 0,
    val lastError: String? = null
)

@Entity(tableName = "app_notifications")
data class AppNotificationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val category: String, // "SYNC", "REMINDER", "SURAT", "FEED"
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)
