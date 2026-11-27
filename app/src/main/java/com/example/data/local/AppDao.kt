package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // Students
    @Query("SELECT * FROM students ORDER BY classId ASC, name ASC")
    fun observeStudents(): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students")
    suspend fun getAllStudentsOnce(): List<StudentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudents(items: List<StudentEntity>)

    @Query("DELETE FROM students")
    suspend fun clearStudents()

    @Query("DELETE FROM students WHERE id = :id")
    suspend fun deleteStudentById(id: String)

    // Exam Records
    @Query("SELECT * FROM exam_records")
    fun observeExamRecords(): Flow<List<ExamRecordEntity>>

    @Query("SELECT * FROM exam_records")
    suspend fun getAllExamRecordsOnce(): List<ExamRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExamRecords(items: List<ExamRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExamRecord(item: ExamRecordEntity)

    @Query("UPDATE exam_records SET dirtySync = 0")
    suspend fun clearAllExamDirtyFlags()

    @Query("UPDATE exam_records SET dirtySync = 0 WHERE `key` = :key")
    suspend fun clearExamDirtyFlag(key: String)

    @Query("DELETE FROM exam_records WHERE `key` = :key")
    suspend fun deleteExamRecordByKey(key: String)

    // Feed
    @Query("SELECT * FROM feed_posts ORDER BY createdAt DESC")
    fun observeFeedPosts(): Flow<List<FeedPostEntity>>

    @Query("SELECT * FROM feed_posts")
    suspend fun getAllFeedPostsOnce(): List<FeedPostEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFeedPosts(items: List<FeedPostEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFeedPost(item: FeedPostEntity)

    @Query("DELETE FROM feed_posts WHERE id = :id")
    suspend fun deleteFeedPostById(id: String)

    // User Accounts (Encrypted passwords)
    @Query("SELECT * FROM user_accounts")
    fun observeUserAccounts(): Flow<List<UserAccountEntity>>

    @Query("SELECT * FROM user_accounts WHERE accountKey = :key LIMIT 1")
    suspend fun getUserAccount(key: String): UserAccountEntity?

    @Query("SELECT * FROM user_accounts")
    suspend fun getAllUserAccountsOnce(): List<UserAccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserAccounts(items: List<UserAccountEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserAccount(item: UserAccountEntity)

    // Letter Templates
    @Query("SELECT * FROM letter_templates ORDER BY createdAt DESC")
    fun observeLetterTemplates(): Flow<List<LetterTemplateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLetterTemplate(item: LetterTemplateEntity)

    @Query("DELETE FROM letter_templates WHERE id = :id")
    suspend fun deleteLetterTemplate(id: String)

    // Letter Archive
    @Query("SELECT * FROM letter_archive ORDER BY createdAt DESC")
    fun observeLetterArchives(): Flow<List<LetterArchiveEntity>>

    @Query("SELECT * FROM letter_archive")
    suspend fun getAllLetterArchivesOnce(): List<LetterArchiveEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLetterArchive(item: LetterArchiveEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLetterArchives(items: List<LetterArchiveEntity>)

    @Query("UPDATE letter_archive SET status = :status WHERE id = :id")
    suspend fun updateLetterStatus(id: String, status: String)

    @Query("DELETE FROM letter_archive WHERE id = :id")
    suspend fun deleteLetterArchiveById(id: String)

    // Recipient Reminders
    @Query("SELECT * FROM recipient_reminders ORDER BY acknowledged ASC, nextReminderAt ASC")
    fun observeRecipientReminders(): Flow<List<RecipientReminderEntity>>

    @Query("SELECT * FROM recipient_reminders")
    suspend fun getAllRecipientRemindersOnce(): List<RecipientReminderEntity>

    @Query("SELECT * FROM recipient_reminders WHERE acknowledged = 0 AND nextReminderAt <= :nowMillis")
    suspend fun getDueRecipientReminders(nowMillis: Long): List<RecipientReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecipientReminders(items: List<RecipientReminderEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecipientReminder(item: RecipientReminderEntity)

    @Query("UPDATE recipient_reminders SET acknowledged = 1, acknowledgedAt = :nowMillis WHERE id = :id")
    suspend fun acknowledgeRecipient(id: String, nowMillis: Long)

    @Query("SELECT COUNT(*) FROM recipient_reminders WHERE letterId = :letterId AND acknowledged = 0")
    suspend fun countUnacknowledgedForLetter(letterId: String): Int

    @Query("DELETE FROM recipient_reminders WHERE id = :id")
    suspend fun deleteRecipientReminderById(id: String)

    // Pending Sync Queue
    @Query("SELECT * FROM pending_sync ORDER BY createdAt ASC")
    fun observePendingSync(): Flow<List<PendingSyncEntity>>

    @Query("SELECT * FROM pending_sync ORDER BY createdAt ASC")
    suspend fun getPendingSyncOnce(): List<PendingSyncEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueuePendingSync(item: PendingSyncEntity)

    @Query("DELETE FROM pending_sync WHERE id = :id")
    suspend fun deletePendingSync(id: String)

    @Query("UPDATE pending_sync SET retryCount = retryCount + 1, lastError = :err WHERE id = :id")
    suspend fun markPendingSyncError(id: String, err: String)

    // Real-Time Notifications
    @Query("SELECT * FROM app_notifications ORDER BY timestamp DESC LIMIT 100")
    fun observeNotifications(): Flow<List<AppNotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(item: AppNotificationEntity)

    @Query("UPDATE app_notifications SET isRead = 1")
    suspend fun markAllNotificationsRead()
}
