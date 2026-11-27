package com.example.data

import android.content.Context
import com.example.core.AppNotificationManager
import com.example.core.FeedTimeFormatter
import com.example.core.PdfService
import com.example.core.SecurityManager
import com.example.core.VisualAssetManager
import com.example.data.local.AppDao
import com.example.data.local.AppDatabase
import com.example.data.local.AppNotificationEntity
import com.example.data.local.ExamRecordEntity
import com.example.data.local.FeedPostEntity
import com.example.data.local.LetterArchiveEntity
import com.example.data.local.LetterTemplateEntity
import com.example.data.local.PendingSyncEntity
import com.example.data.local.RecipientReminderEntity
import com.example.data.local.SettingsPreferences
import com.example.data.local.StudentEntity
import com.example.data.local.UserAccountEntity
import com.example.data.remote.AppsScriptClient
import com.example.data.remote.NetworkMonitor
import com.example.domain.AttendanceTimePolicy
import com.example.domain.CurriculumData
import com.example.domain.ExamScheduleItem
import com.example.domain.ExamScoreValue
import com.example.domain.ExaminerAssignment
import com.example.domain.FinanceAnalyticsEngine
import com.example.domain.FinanceTransaction
import com.example.domain.JuknisDocument
import com.example.domain.OfficerAttendanceRecord
import com.example.domain.OperationalAnalyticsEngine
import com.example.domain.StudentAttendanceRecord
import com.example.domain.StudentItem
import com.example.domain.TemplateConfigCodec
import com.example.domain.TemplateLayoutConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class ActiveUserSession(
    val accountKey: String,
    val displayName: String,
    val role: String,
    val biometricEnabled: Boolean
)

data class SyncReport(
    val success: Boolean,
    val message: String,
    val flushedCount: Int = 0,
    val hasRemoteChanges: Boolean = false
)

object BiometricSessionPolicy {
    fun findEnrolledAccount(
        lastSignedInAccountKey: String,
        accounts: List<UserAccountEntity>
    ): UserAccountEntity? {
        if (lastSignedInAccountKey.isBlank()) return null
        val matched = accounts.firstOrNull {
            it.accountKey.equals(lastSignedInAccountKey, ignoreCase = true)
        } ?: return null
        return if (matched.biometricEnabled) matched else null
    }
}

class PumpaktabRepository(private val context: Context) {
    private val appContext = context.applicationContext
    private val db = AppDatabase.getInstance(appContext)
    private val dao: AppDao = db.appDao()
    val prefs = SettingsPreferences(appContext)
    val networkMonitor = NetworkMonitor(appContext)

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _sheetReachable = MutableStateFlow(false)
    val sheetReachable: StateFlow<Boolean> = _sheetReachable.asStateFlow()

    init {
        networkMonitor.setOnNetworkRestored {
            repoScope.launch {
                val report = syncWithCloud(triggerNotification = true)
                if (report.flushedCount > 0) {
                    notifyEvent(
                        title = "Sinkronisasi Otomatis Berhasil",
                        body = "${report.flushedCount} perubahan offline telah dikirim ke Google Sheet.",
                        category = "SYNC"
                    )
                }
            }
        }
        repoScope.launch {
            ensureDefaultSeedIfEmpty()
        }
    }

    val studentsFlow: Flow<List<StudentEntity>> = dao.observeStudents()
    val examRecordsFlow: Flow<List<ExamRecordEntity>> = dao.observeExamRecords()
    val feedPostsFlow: Flow<List<FeedPostEntity>> = dao.observeFeedPosts()
    val userAccountsFlow: Flow<List<UserAccountEntity>> = dao.observeUserAccounts()
    val letterTemplatesFlow: Flow<List<LetterTemplateEntity>> = dao.observeLetterTemplates()
    val letterArchivesFlow: Flow<List<LetterArchiveEntity>> = dao.observeLetterArchives()
    val recipientRemindersFlow: Flow<List<RecipientReminderEntity>> = dao.observeRecipientReminders()
    val pendingSyncFlow: Flow<List<PendingSyncEntity>> = dao.observePendingSync()
    val notificationsFlow: Flow<List<AppNotificationEntity>> = dao.observeNotifications()

    val muhafadzohLimitsFlow: Flow<Map<String, Map<String, CurriculumData.MemorizationLimit>>> =
        prefs.prefsFlow.map { CurriculumData.mergeMuhafadzohLimits(it.customMuhafadzohLimitsJson) }

    val taftisyCurriculumFlow: Flow<Map<String, List<String>>> =
        prefs.prefsFlow.map { CurriculumData.mergeTaftisyCurriculum(it.customTaftisyCurriculumJson) }

    val examSchedulesFlow: Flow<List<ExamScheduleItem>> =
        prefs.prefsFlow.map { OperationalAnalyticsEngine.parseSchedules(it.examSchedulesJson) }

    val examinerAssignmentsFlow: Flow<List<ExaminerAssignment>> =
        prefs.prefsFlow.map { OperationalAnalyticsEngine.parseAssignments(it.examinerAssignmentsJson) }

    val officerAttendanceFlow: Flow<List<OfficerAttendanceRecord>> =
        prefs.prefsFlow.map { OperationalAnalyticsEngine.parseAttendanceRecords(it.officerAttendanceJson) }

    val studentAttendanceFlow: Flow<List<StudentAttendanceRecord>> =
        prefs.prefsFlow.map { OperationalAnalyticsEngine.parseStudentAttendanceRecords(it.studentAttendanceJson) }

    val attendanceTimePolicyFlow: Flow<AttendanceTimePolicy> =
        prefs.prefsFlow.map { OperationalAnalyticsEngine.parseAttendanceTimePolicy(it.attendanceTimePolicyJson) }

    val juknisDocumentsFlow: Flow<List<JuknisDocument>> =
        prefs.prefsFlow.map { OperationalAnalyticsEngine.parseJuknisDocuments(it.juknisDocumentsJson) }

    val templateConfigsFlow: Flow<Map<String, TemplateLayoutConfig>> =
        prefs.prefsFlow.map { TemplateConfigCodec.parseMap(it.templateConfigsJson) }

    val financeTransactionsFlow: Flow<List<FinanceTransaction>> =
        prefs.prefsFlow.map { FinanceAnalyticsEngine.parseTransactions(it.financeTransactionsJson) }

    suspend fun ensureDefaultSeedIfEmpty() {
        // Seed default role placeholders only if completely empty offline so first-time offline boot works gracefully
        // Once online sync runs, actual passwords and students from Google Sheet replace/update these.
        if (dao.getAllUserAccountsOnce().isEmpty()) {
            val now = System.currentTimeMillis()
            val defaults = CurriculumData.ROLES.map { role ->
                UserAccountEntity(
                    accountKey = role,
                    displayName = role,
                    role = role,
                    encryptedPassword = "",
                    biometricEnabled = false,
                    isRegisteredLocally = false,
                    updatedAt = now
                )
            }
            dao.upsertUserAccounts(defaults)
        }
    }

    suspend fun syncWithCloud(triggerNotification: Boolean = false): SyncReport {
        if (!networkMonitor.checkCurrentConnectivity()) {
            return SyncReport(false, "Mode Offline aktif. Perubahan disimpan aman di perangkat.")
        }
        if (_isSyncing.value) {
            return SyncReport(true, "Sinkronisasi sedang berlangsung.")
        }
        _isSyncing.value = true
        return try {
            // 1. Flush outgoing offline queue first (including pending media uploads)
            var flushed = 0
            val pending = dao.getPendingSyncOnce()
            for (item in pending) {
                val res = sendActionWithMedia(item.action, item.payloadJson)
                if (res.isSuccess) {
                    dao.deletePendingSync(item.id)
                    flushed++
                } else {
                    dao.markPendingSyncError(item.id, res.exceptionOrNull()?.message ?: "Gagal kirim")
                }
            }

            // Inspect any remaining unsent queue items before applying remote snapshot
            val remainingPending = dao.getPendingSyncOnce()
            val pendingActions = remainingPending.map { it.action }.toSet()
            val pendingSettingKeys = remainingPending
                .filter { it.action == "saveSetting" }
                .mapNotNull { runCatching { JSONObject(it.payloadJson).optString("key") }.getOrNull() }
                .filter { it.isNotBlank() }
                .toSet()

            // Clear dirtySync flags once all outgoing exam score/check batches have been flushed
            val hasPendingExamSync = pendingActions.contains("saveBulkMuhafadzoh") ||
                pendingActions.contains("saveBulkTaftisy")
            if (!hasPendingExamSync) {
                dao.clearAllExamDirtyFlags()
            }

            // 2. Fetch fresh snapshot from Google Sheet / Apps Script
            val sheetPing = AppsScriptClient.pingGoogleSheet()
            _sheetReachable.value = sheetPing
            val remoteRes = AppsScriptClient.fetchAppData()
            if (remoteRes.isFailure) {
                return SyncReport(
                    success = false,
                    message = remoteRes.exceptionOrNull()?.message ?: "Gagal sinkronisasi ke Google Sheet",
                    flushedCount = flushed
                )
            }

            val remote = remoteRes.getOrThrow()
            val hasValidRemoteSnapshot = remote.students.isNotEmpty() || remote.users.isNotEmpty()
            val existingStudents = dao.getAllStudentsOnce()
            val prevStudentsCount = existingStudents.size
            val existingFeedMap = dao.getAllFeedPostsOnce().associateBy { it.id }
            val prevExamMap = dao.getAllExamRecordsOnce().associateBy { it.key }

            // Upsert students and remove students deleted from Google Sheet
            if (remote.students.isNotEmpty()) {
                val remoteStudentIds = remote.students.map { it.id }.toSet()
                val entities = remote.students.map {
                    StudentEntity(it.id, it.name, it.classId, it.type, it.gender)
                }
                dao.upsertStudents(entities)
                existingStudents.forEach { localStu ->
                    if (localStu.id !in remoteStudentIds) {
                        dao.deleteStudentById(localStu.id)
                    }
                }
            }

            // Upsert exam records (respect dirty local edits until flushed) and prune deleted records
            val newExamEntities = mutableListOf<ExamRecordEntity>()
            val remoteActiveExamKeys = mutableSetOf<String>()
            var scoreChangesCount = 0
            val studentIds = remote.students.map { it.id }.toSet() +
                remote.scores.values.flatMap { it.keys } +
                remote.checks.values.flatMap { it.keys }

            listOf("pra", "utama", "remidi").forEach { phase ->
                val pScores = remote.scores[phase].orEmpty()
                val pChecks = remote.checks[phase].orEmpty()
                studentIds.forEach { stuId ->
                    val key = "${phase}_$stuId"
                    val existing = prevExamMap[key]

                    val sc = pScores[stuId]
                    val chk = pChecks[stuId]
                    if (sc != null || chk != null) {
                        remoteActiveExamKeys.add(key)
                        if (existing?.dirtySync == true) return@forEach
                        val checksJson = JSONObject().apply {
                            chk?.forEach { (sub, v) -> put(sub, v) }
                        }.toString()
                        val scoreStr = sc?.first.orEmpty()
                        val bayanStr = sc?.second.orEmpty()
                        if (existing == null || existing.score != scoreStr || existing.bayan != bayanStr || existing.checksJson != checksJson) {
                            if (existing != null) scoreChangesCount++
                            newExamEntities.add(
                                ExamRecordEntity(
                                    key = key,
                                    studentId = stuId,
                                    phase = phase,
                                    score = scoreStr,
                                    bayan = bayanStr,
                                    checksJson = checksJson,
                                    dirtySync = false
                                )
                            )
                        }
                    }
                }
            }
            if (newExamEntities.isNotEmpty()) {
                dao.upsertExamRecords(newExamEntities)
            }
            if (hasValidRemoteSnapshot && !hasPendingExamSync) {
                prevExamMap.forEach { (key, existing) ->
                    if (!existing.dirtySync && key !in remoteActiveExamKeys) {
                        dao.deleteExamRecordByKey(key)
                        scoreChangesCount++
                    }
                }
            }

            // Upsert remote role/user credentials & profiles encrypted locally via Android Keystore
            val existingUsers = dao.getAllUserAccountsOnce().associateBy { it.accountKey }
            val remoteProfilesMap = remote.userProfiles.associateBy { it.accountKey }
            val allRemoteAccountKeys = (remote.users.keys + remoteProfilesMap.keys).distinct()
            val updatedUsers = mutableListOf<UserAccountEntity>()
            val remotePhotosToMerge = mutableMapOf<String, Pair<String, Boolean>>()

            allRemoteAccountKeys.forEach { accountKey ->
                val existing = existingUsers[accountKey]
                val pwdFromSheet = remote.users[accountKey]
                val prof = remoteProfilesMap[accountKey]
                val isCustomAccount = !CurriculumData.ROLES.contains(accountKey)

                val resolvedEncryptedPwd = if (!pwdFromSheet.isNullOrBlank()) {
                    val existingDecrypted = existing?.encryptedPassword?.let { SecurityManager.decrypt(it) }.orEmpty()
                    if (existingDecrypted.isNotBlank() && SecurityManager.sha256(existingDecrypted) == pwdFromSheet) {
                        existing!!.encryptedPassword
                    } else {
                        SecurityManager.encrypt(pwdFromSheet)
                    }
                } else {
                    existing?.encryptedPassword.orEmpty()
                }

                val useRemoteProfile = prof != null && (existing == null || prof.updatedAt >= existing.updatedAt)
                val resolvedName = if (useRemoteProfile && prof!!.displayName.isNotBlank()) {
                    prof.displayName
                } else {
                    existing?.displayName ?: accountKey
                }
                val resolvedRole = if (useRemoteProfile && prof!!.role.isNotBlank()) {
                    prof.role
                } else {
                    existing?.role ?: if (CurriculumData.ROLES.contains(accountKey)) accountKey else "Panitia"
                }
                val resolvedUpdatedAt = maxOf(existing?.updatedAt ?: 0L, prof?.updatedAt ?: 0L)

                updatedUsers.add(
                    UserAccountEntity(
                        accountKey = accountKey,
                        displayName = resolvedName,
                        role = resolvedRole,
                        encryptedPassword = resolvedEncryptedPwd,
                        biometricEnabled = existing?.biometricEnabled ?: false,
                        isRegisteredLocally = existing?.isRegisteredLocally ?: isCustomAccount,
                        updatedAt = resolvedUpdatedAt
                    )
                )

                if (prof != null) {
                    val isNewerRemote = existing == null || prof.updatedAt > existing.updatedAt
                    remotePhotosToMerge[accountKey] = prof.photoUrl to isNewerRemote
                }
            }
            if (updatedUsers.isNotEmpty()) {
                dao.upsertUserAccounts(updatedUsers)
            }
            if (remotePhotosToMerge.isNotEmpty()) {
                prefs.mergeRemoteUserPhotos(remotePhotosToMerge)
            }

            // Upsert feed posts (preserve existing timestamps and local photos) & prune deleted
            val hasPendingFeedSync = pendingActions.contains("saveFeedPost") ||
                pendingActions.contains("toggleLikePost") ||
                pendingActions.contains("addCommentPost")
            var newFeedCount = 0
            if (remote.feedPosts.isNotEmpty() && !hasPendingFeedSync) {
                val baseTime = System.currentTimeMillis()
                val entities = remote.feedPosts.mapIndexed { idx, p ->
                    val existing = existingFeedMap[p.id]
                    if (existing == null) newFeedCount++
                    val resolvedCreatedAt = existing?.createdAt
                        ?: FeedTimeFormatter.parseRemoteTimestamp(p.time)
                        ?: (baseTime - (idx * 1000L))
                    val resolvedTimeLabel = existing?.timeLabel?.takeIf {
                        it.isNotBlank() && !it.equals("Baru saja", ignoreCase = true)
                    } ?: p.time.takeIf { it.isNotBlank() } ?: FeedTimeFormatter.formatExact(resolvedCreatedAt)
                    val resolvedImage = when {
                        !existing?.imageUrl.isNullOrBlank() &&
                            existing!!.imageUrl!!.startsWith("/") &&
                            File(existing.imageUrl!!).exists() -> existing.imageUrl
                        else -> p.imageUrl ?: existing?.imageUrl
                    }
                    FeedPostEntity(
                        id = p.id,
                        authorName = p.authorName,
                        authorRole = p.authorRole,
                        timeLabel = resolvedTimeLabel,
                        text = p.text,
                        imageUrl = resolvedImage,
                        likesJson = p.likesJson,
                        commentsJson = p.commentsJson,
                        createdAt = resolvedCreatedAt
                    )
                }
                dao.upsertFeedPosts(entities)
            }
            if (hasValidRemoteSnapshot && !hasPendingFeedSync) {
                val remoteFeedIds = remote.feedPosts.map { it.id }.toSet()
                existingFeedMap.keys.forEach { localId ->
                    if (localId !in remoteFeedIds) {
                        dao.deleteFeedPostById(localId)
                    }
                }
            }

            // Upsert Surat Archive & Reminders & prune deleted items
            val hasPendingSuratSync = pendingActions.contains("saveSurat") ||
                pendingActions.contains("acknowledgeSuratReminder") ||
                pendingActions.contains("updateSuratReminderCount")
            var newSuratCount = 0
            val existingSuratMap = dao.getAllLetterArchivesOnce().associateBy { it.id }
            if (remote.suratList.isNotEmpty() && !hasPendingSuratSync) {
                val suratEntities = remote.suratList.map { s ->
                    val existing = existingSuratMap[s.id]
                    if (existing == null) newSuratCount++
                    LetterArchiveEntity(
                        id = s.id,
                        letterNumber = s.letterNumber,
                        title = s.title,
                        category = s.category,
                        direction = s.direction,
                        templateId = existing?.templateId,
                        sender = s.sender,
                        recipientsSummary = s.recipients,
                        bodyContent = s.bodyContent,
                        attachmentPdfPath = existing?.attachmentPdfPath,
                        generatedPdfPath = existing?.generatedPdfPath,
                        status = s.status,
                        dueDateMillis = s.dueDateMillis,
                        reminderIntervalHours = s.reminderIntervalHours,
                        createdAt = s.createdAt
                    )
                }
                dao.upsertLetterArchives(suratEntities)
            }
            if (hasValidRemoteSnapshot && !hasPendingSuratSync) {
                val remoteSuratIds = remote.suratList.map { it.id }.toSet()
                existingSuratMap.keys.forEach { localId ->
                    if (localId !in remoteSuratIds) {
                        dao.deleteLetterArchiveById(localId)
                    }
                }
            }

            val existingRemMap = dao.getAllRecipientRemindersOnce().associateBy { it.id }
            if (remote.reminders.isNotEmpty() && !hasPendingSuratSync) {
                val remEntities = remote.reminders.map { r ->
                    val existing = existingRemMap[r.id]
                    val isAcked = r.acknowledged || (existing?.acknowledged == true)
                    val ackedAt = r.acknowledgedAt ?: existing?.acknowledgedAt
                    val remCount = maxOf(r.reminderCount, existing?.reminderCount ?: 0)
                    val nextRemAt = if (remCount > r.reminderCount && existing != null) {
                        existing.nextReminderAt
                    } else {
                        r.nextReminderAt
                    }
                    RecipientReminderEntity(
                        id = r.id,
                        letterId = r.letterId,
                        letterNumber = r.letterNumber,
                        letterTitle = r.letterTitle,
                        recipientName = r.recipientName,
                        recipientRoleOrClass = r.recipientRoleOrClass,
                        recipientContact = r.recipientContact,
                        acknowledged = isAcked,
                        acknowledgedAt = ackedAt,
                        nextReminderAt = nextRemAt,
                        reminderCount = remCount,
                        dueDateMillis = r.dueDateMillis
                    )
                }
                dao.upsertRecipientReminders(remEntities)
            }
            if (hasValidRemoteSnapshot && !hasPendingSuratSync) {
                val remoteRemIds = remote.reminders.map { it.id }.toSet()
                existingRemMap.keys.forEach { localId ->
                    if (localId !in remoteRemIds) {
                        dao.deleteRecipientReminderById(localId)
                    }
                }
            }

            // Update settings, custom limits, attendance time policy & student attendance
            val currentPrefs = prefs.prefsFlow.first()
            if ("loadingText" !in pendingSettingKeys) {
                remote.settings["loadingText"]?.let { prefs.setLoadingText(it) }
            }
            if ("menuAccess" !in pendingSettingKeys) {
                remote.settings["menuAccess"]?.let { prefs.setMenuAccessJson(it) }
            }
            if ("customMuhafadzohLimits" !in pendingSettingKeys) {
                remote.settings["customMuhafadzohLimits"]?.let { prefs.setCustomMuhafadzohLimitsJson(it) }
            }
            if ("customTaftisyCurriculum" !in pendingSettingKeys) {
                remote.settings["customTaftisyCurriculum"]?.let { prefs.setCustomTaftisyCurriculumJson(it) }
            }
            if ("attendance_time_policy_json" !in pendingSettingKeys) {
                remote.settings["attendance_time_policy_json"]?.takeIf { it.isNotBlank() }?.let { rawPolicy ->
                    val parsed = OperationalAnalyticsEngine.parseAttendanceTimePolicy(rawPolicy)
                    prefs.setAttendanceTimePolicyJson(OperationalAnalyticsEngine.encodeAttendanceTimePolicy(parsed))
                }
            }
            if ("student_attendance_json" !in pendingSettingKeys) {
                val remoteRawStudentAtt = remote.settings["student_attendance_json"]
                if (remoteRawStudentAtt != null) {
                    val remoteRecords = OperationalAnalyticsEngine.parseStudentAttendanceRecords(remoteRawStudentAtt)
                    prefs.setStudentAttendanceJson(
                        OperationalAnalyticsEngine.encodeStudentAttendanceRecords(
                            remoteRecords.sortedByDescending { it.recordedAt }
                        )
                    )
                } else {
                    val localRecords = OperationalAnalyticsEngine.parseStudentAttendanceRecords(currentPrefs.studentAttendanceJson)
                    if (localRecords.isNotEmpty()) {
                        val encodedLocal = OperationalAnalyticsEngine.encodeStudentAttendanceRecords(localRecords)
                        val payload = JSONObject().apply {
                            put("key", "student_attendance_json")
                            put("value", encodedLocal)
                        }.toString()
                        enqueueOrSend("saveSetting", payload, "Migrasi Absensi Santri (${localRecords.size} data)")
                    }
                }
            }

            // Synchronize operational schedules, examiner assignments, attendance, juknis PDFs & keuangan
            if (hasValidRemoteSnapshot && !pendingActions.any { it.contains("JadwalUjian") }) {
                prefs.setExamSchedulesJson(OperationalAnalyticsEngine.encodeSchedules(remote.jadwalUjian))
            }
            if (hasValidRemoteSnapshot && !pendingActions.any { it.contains("PetugasUjian") }) {
                prefs.setExaminerAssignmentsJson(OperationalAnalyticsEngine.encodeAssignments(remote.petugasUjian))
            }
            if (hasValidRemoteSnapshot && !pendingActions.any { it.contains("AbsensiPetugas") }) {
                prefs.setOfficerAttendanceJson(OperationalAnalyticsEngine.encodeAttendanceRecords(remote.absensiPetugas))
            }
            if (hasValidRemoteSnapshot && !pendingActions.any { it.contains("JuknisDokumen") }) {
                val localJuknisMap = OperationalAnalyticsEngine.parseJuknisDocuments(currentPrefs.juknisDocumentsJson)
                    .associateBy { it.id }
                val mergedJuknis = remote.juknisList.map { remoteDoc ->
                    val existingLocal = localJuknisMap[remoteDoc.id]
                    val validLocalPath = existingLocal?.localPdfPath?.takeIf {
                        it.isNotBlank() && File(it).exists()
                    }.orEmpty()
                    remoteDoc.copy(localPdfPath = validLocalPath)
                }
                prefs.setJuknisDocumentsJson(OperationalAnalyticsEngine.encodeJuknisDocuments(mergedJuknis))
            }
            if (hasValidRemoteSnapshot && !pendingActions.any { it.contains("Keuangan") }) {
                prefs.setFinanceTransactionsJson(FinanceAnalyticsEngine.encodeTransactions(remote.keuanganList))
            }
            if ("templateConfigs" !in pendingSettingKeys) {
                remote.settings["templateConfigs"]?.let { remoteTplJson ->
                    if (remoteTplJson.isNotBlank() && remoteTplJson != "{}") {
                        val localMap = TemplateConfigCodec.parseMap(currentPrefs.templateConfigsJson).toMutableMap()
                        val remoteMap = TemplateConfigCodec.parseMap(remoteTplJson)
                        remoteMap.forEach { (k, v) -> localMap[k] = v }
                        prefs.setTemplateConfigsJson(TemplateConfigCodec.encodeMap(localMap))
                    }
                }
            }

            prefs.setLastSyncMillis(System.currentTimeMillis())

            val hasRemoteChanges = (remote.students.size != prevStudentsCount && prevStudentsCount > 0) ||
                scoreChangesCount > 0 || newFeedCount > 0 || newSuratCount > 0

            if (triggerNotification && hasRemoteChanges) {
                val summaryParts = mutableListOf<String>()
                if (scoreChangesCount > 0) summaryParts.add("$scoreChangesCount nilai diperbarui")
                if (newFeedCount > 0) summaryParts.add("$newFeedCount informasi baru di Feed")
                if (newSuratCount > 0) summaryParts.add("$newSuratCount arsip surat baru")
                if (remote.students.size != prevStudentsCount && prevStudentsCount > 0) {
                    summaryParts.add("data santri (${remote.students.size}) disinkronkan")
                }
                notifyEvent(
                    title = "Pembaruan Database Google Sheet",
                    body = summaryParts.joinToString(", ").replaceFirstChar { it.uppercase() },
                    category = "SYNC"
                )
            }

            SyncReport(
                success = true,
                message = if (flushed > 0) "Sinkronisasi selesai ($flushed data offline terkirim)" else "Data tersinkronisasi dengan Google Sheet",
                flushedCount = flushed,
                hasRemoteChanges = hasRemoteChanges
            )
        } catch (e: Exception) {
            SyncReport(false, e.message ?: "Kesalahan sinkronisasi")
        } finally {
            _isSyncing.value = false
        }
    }

    suspend fun authenticateUser(
        accountOrRole: String,
        passwordInput: String,
        enableBiometric: Boolean? = null
    ): Result<ActiveUserSession> {
        var accounts = dao.getAllUserAccountsOnce()
        var matched = accounts.firstOrNull {
            it.accountKey.equals(accountOrRole.trim(), ignoreCase = true) ||
                it.displayName.equals(accountOrRole.trim(), ignoreCase = true)
        }
        var decrypted = matched?.let { SecurityManager.decrypt(it.encryptedPassword) }.orEmpty()
        if ((matched == null || decrypted.isEmpty()) && networkMonitor.checkCurrentConnectivity()) {
            syncWithCloud(triggerNotification = false)
            accounts = dao.getAllUserAccountsOnce()
            matched = accounts.firstOrNull {
                it.accountKey.equals(accountOrRole.trim(), ignoreCase = true) ||
                    it.displayName.equals(accountOrRole.trim(), ignoreCase = true)
            }
            decrypted = matched?.let { SecurityManager.decrypt(it.encryptedPassword) }.orEmpty()
        }
        if (matched == null) {
            return Result.failure(IllegalArgumentException("Akun atau Role '$accountOrRole' tidak ditemukan."))
        }
        if (decrypted.isEmpty()) {
            return Result.failure(IllegalStateException("Data password belum tersinkron dari server. Hubungkan internet lalu Segarkan."))
        }
        val matches = decrypted == passwordInput || decrypted == SecurityManager.sha256(passwordInput)
        if (!matches) {
            return Result.failure(IllegalArgumentException("Password yang dimasukkan salah!"))
        }

        val effectiveBiometric = enableBiometric ?: matched.biometricEnabled
        if (effectiveBiometric != matched.biometricEnabled) {
            dao.upsertUserAccount(matched.copy(biometricEnabled = effectiveBiometric))
        }
        prefs.setBiometricEnabled(effectiveBiometric)

        val session = ActiveUserSession(
            accountKey = matched.accountKey,
            displayName = matched.displayName,
            role = matched.role,
            biometricEnabled = effectiveBiometric
        )
        persistActiveSession(session)
        return Result.success(session)
    }

    suspend fun registerAccount(
        displayName: String,
        role: String,
        password: String,
        enableBiometric: Boolean
    ): Result<ActiveUserSession> {
        val cleanName = displayName.trim()
        if (cleanName.length < 3) {
            return Result.failure(IllegalArgumentException("Nama pengguna minimal 3 karakter."))
        }
        if (password.length < 4) {
            return Result.failure(IllegalArgumentException("Password minimal 4 karakter."))
        }
        val key = "${cleanName}_${role}".replace(" ", "_")
        val entity = UserAccountEntity(
            accountKey = key,
            displayName = cleanName,
            role = role,
            encryptedPassword = SecurityManager.encrypt(password),
            biometricEnabled = enableBiometric,
            isRegisteredLocally = true
        )
        dao.upsertUserAccount(entity)
        if (enableBiometric) prefs.setBiometricEnabled(true)

        // Queue sync to Google Sheet / Apps Script if supported
        val payload = JSONObject().apply {
            put("accountKey", key)
            put("displayName", cleanName)
            put("role", role)
            put("passwordHash", SecurityManager.sha256(password))
        }.toString()
        enqueueOrSend("registerUser", payload, "Registrasi akun $cleanName ($role)")

        val session = ActiveUserSession(
            accountKey = key,
            displayName = cleanName,
            role = role,
            biometricEnabled = enableBiometric
        )
        persistActiveSession(session)
        notifyEvent(
            title = "Akun Terdaftar Aman",
            body = "$cleanName ($role) terdaftar dengan enkripsi AES-256.",
            category = "SYNC"
        )
        return Result.success(session)
    }

    suspend fun unlockWithBiometric(lastAccountKey: String): Result<ActiveUserSession> {
        val accounts = dao.getAllUserAccountsOnce()
        val matched = BiometricSessionPolicy.findEnrolledAccount(lastAccountKey, accounts)
            ?: return Result.failure(
                IllegalStateException(
                    "Biometrik belum terhubung ke akun Anda. Silakan Daftar atau Masuk dengan password terlebih dahulu."
                )
            )

        prefs.setBiometricEnabled(true)
        val session = ActiveUserSession(
            accountKey = matched.accountKey,
            displayName = matched.displayName,
            role = matched.role,
            biometricEnabled = true
        )
        persistActiveSession(session)
        return Result.success(session)
    }

    private suspend fun persistActiveSession(session: ActiveUserSession) {
        val json = JSONObject().apply {
            put("accountKey", session.accountKey)
            put("displayName", session.displayName)
            put("role", session.role)
            put("biometricEnabled", session.biometricEnabled)
        }.toString()
        prefs.saveActiveSession(session.accountKey, json)
    }

    suspend fun setBiometricForUser(accountKey: String, enabled: Boolean) {
        if (accountKey.isBlank()) return
        prefs.setBiometricEnabled(enabled)
        dao.getUserAccount(accountKey)?.let { acc ->
            dao.upsertUserAccount(acc.copy(biometricEnabled = enabled))
        }
    }

    suspend fun updateUserProfile(
        session: ActiveUserSession,
        newDisplayName: String,
        newPhotoPath: String? = null,
        resetPhoto: Boolean = false
    ): Result<ActiveUserSession> {
        val cleanName = newDisplayName.trim()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Nama profil minimal 2 karakter."))
        }
        val existing = dao.getUserAccount(session.accountKey)
        val updatedEntity = (existing ?: UserAccountEntity(
            accountKey = session.accountKey,
            displayName = cleanName,
            role = session.role,
            encryptedPassword = "",
            biometricEnabled = session.biometricEnabled,
            isRegisteredLocally = false
        )).copy(
            displayName = cleanName,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertUserAccount(updatedEntity)

        if (resetPhoto) {
            prefs.setUserProfilePhoto(session.accountKey, "")
        } else if (newPhotoPath != null) {
            prefs.setUserProfilePhoto(session.accountKey, newPhotoPath)
        }

        val updatedSession = session.copy(displayName = cleanName)
        persistActiveSession(updatedSession)

        val payload = JSONObject().apply {
            put("accountKey", session.accountKey)
            put("displayName", cleanName)
            put("role", session.role)
            if (resetPhoto) {
                put("photoUrl", "")
            } else if (!newPhotoPath.isNullOrBlank()) {
                if (newPhotoPath.startsWith("http")) {
                    put("photoUrl", newPhotoPath)
                } else {
                    put("localPhotoPath", newPhotoPath)
                }
            }
        }.toString()
        enqueueOrSend("updateProfile", payload, "Pembaruan profil $cleanName")
        notifyEvent("Profil Diperbarui", "$cleanName (${session.role})", "SYNC")
        return Result.success(updatedSession)
    }

    suspend fun updateUserProfilePhoto(
        session: ActiveUserSession,
        localPhotoPath: String,
        resetPhoto: Boolean = false
    ): Result<ActiveUserSession> {
        return updateUserProfile(
            session = session,
            newDisplayName = session.displayName,
            newPhotoPath = if (resetPhoto) null else localPhotoPath,
            resetPhoto = resetPhoto
        )
    }

    suspend fun saveMuhafadzohBulk(
        phase: String,
        students: List<StudentItem>,
        scores: Map<String, ExamScoreValue>
    ): String {
        val payloadArr = JSONArray()
        val entities = mutableListOf<ExamRecordEntity>()
        val existingMap = dao.getAllExamRecordsOnce().associateBy { it.key }

        students.forEach { s ->
            val sc = scores[s.id] ?: ExamScoreValue()
            val key = "${phase}_${s.id}"
            val existing = existingMap[key]
            entities.add(
                ExamRecordEntity(
                    key = key,
                    studentId = s.id,
                    phase = phase,
                    score = sc.score,
                    bayan = sc.bayan,
                    checksJson = existing?.checksJson ?: "{}",
                    updatedAt = System.currentTimeMillis(),
                    dirtySync = true
                )
            )
            payloadArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("classId", s.classId)
                    put("phase", phase)
                    put("score", sc.score)
                    put("bayan", sc.bayan)
                }
            )
        }
        dao.upsertExamRecords(entities)

        val sent = enqueueOrSend(
            action = "saveBulkMuhafadzoh",
            payloadJson = payloadArr.toString(),
            description = "Nilai Muhafadzoh $phase (${students.size} santri)"
        )
        if (sent) {
            entities.forEach { dao.clearExamDirtyFlag(it.key) }
        }
        return if (sent) {
            notifyEvent("Nilai Muhafadzoh Tersinkron", "${students.size} data berhasil dikirim ke Google Sheet.", "SYNC")
            "Berhasil disimpan & disinkronkan ke Google Sheet!"
        } else {
            "Tersimpan Offline (${students.size} santri). Akan otomatis terkirim saat online."
        }
    }

    suspend fun saveTaftisyBulk(
        phase: String,
        students: List<StudentItem>,
        checksMap: Map<String, Map<String, Boolean>>
    ): String {
        val payloadArr = JSONArray()
        val entities = mutableListOf<ExamRecordEntity>()
        val existingMap = dao.getAllExamRecordsOnce().associateBy { it.key }

        students.forEach { s ->
            val stuChecks = checksMap[s.id].orEmpty()
            val checksObj = JSONObject().apply {
                stuChecks.forEach { (k, v) -> put(k, v) }
            }
            val key = "${phase}_${s.id}"
            val existing = existingMap[key]
            entities.add(
                ExamRecordEntity(
                    key = key,
                    studentId = s.id,
                    phase = phase,
                    score = existing?.score ?: "",
                    bayan = existing?.bayan ?: "",
                    checksJson = checksObj.toString(),
                    updatedAt = System.currentTimeMillis(),
                    dirtySync = true
                )
            )
            payloadArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("classId", s.classId)
                    put("phase", phase)
                    put("checks", checksObj)
                }
            )
        }
        dao.upsertExamRecords(entities)

        val sent = enqueueOrSend(
            action = "saveBulkTaftisy",
            payloadJson = payloadArr.toString(),
            description = "Nilai Taftisy $phase (${students.size} santri)"
        )
        if (sent) {
            entities.forEach { dao.clearExamDirtyFlag(it.key) }
        }
        return if (sent) {
            notifyEvent("Nilai Taftisy Tersinkron", "${students.size} data berhasil dikirim ke Google Sheet.", "SYNC")
            "Berhasil disimpan & disinkronkan ke Google Sheet!"
        } else {
            "Tersimpan Offline (${students.size} santri). Akan otomatis terkirim saat online."
        }
    }

    suspend fun postFeed(authorName: String, authorRole: String, text: String, localImageUri: String?): String {
        val now = System.currentTimeMillis()
        val exactTime = FeedTimeFormatter.formatExact(now)
        val id = "post_$now"
        val entity = FeedPostEntity(
            id = id,
            authorName = authorName,
            authorRole = authorRole,
            timeLabel = exactTime,
            text = text,
            imageUrl = localImageUri,
            likesJson = "[]",
            commentsJson = "[]",
            createdAt = now
        )
        dao.upsertFeedPost(entity)
        val payload = JSONObject().apply {
            put("id", id)
            put("authorName", authorName)
            put("authorRole", authorRole)
            put("time", exactTime)
            put("text", text)
            if (!localImageUri.isNullOrBlank()) {
                if (localImageUri.startsWith("http")) {
                    put("imageUrl", localImageUri)
                } else {
                    put("imageUrl", JSONObject.NULL)
                    put("localImagePath", localImageUri)
                }
            } else {
                put("imageUrl", JSONObject.NULL)
            }
            put("likes", JSONArray())
            put("comments", JSONArray())
        }.toString()
        val sent = enqueueOrSend("saveFeedPost", payload, "Postingan Berita: ${text.take(30)}")
        notifyEvent("Feed Baru Dipublikasikan", "$authorName: ${text.take(60)}", "FEED")
        return if (sent) "Postingan terkirim ke server!" else "Postingan disimpan offline & akan disinkronkan."
    }

    suspend fun toggleLikeFeed(post: FeedPostEntity, userName: String) {
        val arr = runCatching { JSONArray(post.likesJson) }.getOrElse { JSONArray() }
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) list.add(arr.optString(i))
        if (list.contains(userName)) list.remove(userName) else list.add(userName)
        val nextArr = JSONArray(list)
        dao.upsertFeedPost(post.copy(likesJson = nextArr.toString()))

        val payload = JSONObject().apply {
            put("postId", post.id)
            put("userName", userName)
        }.toString()
        enqueueOrSend("toggleLikePost", payload, "Suka postingan ${post.id}")
    }

    suspend fun addCommentFeed(post: FeedPostEntity, author: String, commentText: String) {
        val arr = runCatching { JSONArray(post.commentsJson) }.getOrElse { JSONArray() }
        val newObj = JSONObject().apply {
            put("author", author)
            put("text", commentText)
        }
        arr.put(newObj)
        dao.upsertFeedPost(post.copy(commentsJson = arr.toString()))

        val payload = JSONObject().apply {
            put("postId", post.id)
            put("commentObj", newObj)
        }.toString()
        enqueueOrSend("addCommentPost", payload, "Komentar pada ${post.id}")
    }

    suspend fun saveLetterTemplate(template: LetterTemplateEntity, layoutConfig: TemplateLayoutConfig? = null) {
        dao.upsertLetterTemplate(template)
        if (layoutConfig != null) {
            saveTemplateLayoutConfig(layoutConfig)
        }
        notifyEvent(
            title = "Template Surat PDF Disimpan",
            body = "Template '${template.name}' (${template.pageCount} hal) siap dijadikan patokan otomatis.",
            category = "SURAT"
        )
    }

    suspend fun saveTemplateLayoutConfig(config: TemplateLayoutConfig) {
        val current = TemplateConfigCodec.parseMap(prefs.prefsFlow.first().templateConfigsJson).toMutableMap()
        current[config.templateId] = config
        val encoded = TemplateConfigCodec.encodeMap(current)
        prefs.setTemplateConfigsJson(encoded)
        val payload = JSONObject().apply {
            put("key", "templateConfigs")
            put("value", encoded)
        }.toString()
        enqueueOrSend("saveSetting", payload, "Patokan Tata Letak Surat ${config.templateId}")
    }

    suspend fun deleteLetterTemplate(id: String) {
        dao.deleteLetterTemplate(id)
        val current = TemplateConfigCodec.parseMap(prefs.prefsFlow.first().templateConfigsJson).toMutableMap()
        if (current.remove(id) != null) {
            prefs.setTemplateConfigsJson(TemplateConfigCodec.encodeMap(current))
        }
    }

    suspend fun saveLetterWithReminders(
        letter: LetterArchiveEntity,
        recipients: List<RecipientReminderEntity>
    ) {
        dao.upsertLetterArchive(letter)
        if (recipients.isNotEmpty()) {
            dao.upsertRecipientReminders(recipients)
        }
        val remArr = JSONArray().apply {
            recipients.forEach { r ->
                put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("recipientName", r.recipientName)
                        put("recipientRoleOrClass", r.recipientRoleOrClass)
                        put("recipientContact", r.recipientContact)
                        put("acknowledged", r.acknowledged)
                        put("acknowledgedAt", r.acknowledgedAt ?: 0L)
                        put("nextReminderAt", r.nextReminderAt)
                        put("reminderCount", r.reminderCount)
                        put("dueDateMillis", r.dueDateMillis ?: 0L)
                    }
                )
            }
        }
        val payload = JSONObject().apply {
            put("id", letter.id)
            put("letterNumber", letter.letterNumber)
            put("title", letter.title)
            put("category", letter.category)
            put("direction", letter.direction)
            put("sender", letter.sender)
            put("recipients", letter.recipientsSummary)
            put("bodyContent", letter.bodyContent)
            put("status", letter.status)
            put("dueDateMillis", letter.dueDateMillis)
            put("reminderIntervalHours", letter.reminderIntervalHours)
            put("createdAt", letter.createdAt)
            put("reminders", remArr)
        }.toString()
        enqueueOrSend("saveSurat", payload, "Arsip Surat ${letter.letterNumber}")

        notifyEvent(
            title = "Surat Diarsipkan & Pengingat Aktif",
            body = "${letter.letterNumber} — ${letter.title} (${recipients.size} penerima terjadwal).",
            category = "SURAT"
        )
    }

    suspend fun acknowledgeRecipient(reminder: RecipientReminderEntity) {
        val ackAt = System.currentTimeMillis()
        dao.acknowledgeRecipient(reminder.id, ackAt)
        val remaining = dao.countUnacknowledgedForLetter(reminder.letterId)
        if (remaining == 0) {
            dao.updateLetterStatus(reminder.letterId, "Selesai")
        }
        val payload = JSONObject().apply {
            put("reminderId", reminder.id)
            put("letterId", reminder.letterId)
            put("acknowledgedAt", ackAt)
        }.toString()
        enqueueOrSend("acknowledgeSuratReminder", payload, "Konfirmasi surat ${reminder.letterNumber}")
        notifyEvent(
            title = "Konfirmasi Penerima Surat",
            body = "${reminder.recipientName} telah mengonfirmasi surat ${reminder.letterNumber}.",
            category = "SURAT"
        )
    }

    suspend fun triggerManualReminder(reminder: RecipientReminderEntity) {
        val nextAt = System.currentTimeMillis() + (12 * 3600_000L)
        val nextCount = reminder.reminderCount + 1
        dao.upsertRecipientReminder(
            reminder.copy(
                reminderCount = nextCount,
                nextReminderAt = nextAt
            )
        )
        val payload = JSONObject().apply {
            put("reminderId", reminder.id)
            put("nextReminderAt", nextAt)
            put("reminderCount", nextCount)
        }.toString()
        enqueueOrSend("updateSuratReminderCount", payload, "Pengingat surat ${reminder.letterNumber}")
        notifyEvent(
            title = "Pengingat Surat: ${reminder.letterNumber}",
            body = "Kepada ${reminder.recipientName} (${reminder.recipientRoleOrClass}): Mohon tindak lanjuti '${reminder.letterTitle}'.",
            category = "REMINDER",
            channelId = AppNotificationManager.CHANNEL_REMINDER
        )
    }

    suspend fun checkAndDispatchDueReminders(): Int {
        val now = System.currentTimeMillis()
        val dueList = dao.getDueRecipientReminders(now)
        if (dueList.isEmpty()) return 0

        dueList.forEach { reminder ->
            val nextAt = now + (24 * 3600_000L)
            val nextCount = reminder.reminderCount + 1
            dao.upsertRecipientReminder(
                reminder.copy(
                    reminderCount = nextCount,
                    nextReminderAt = nextAt
                )
            )
            val payload = JSONObject().apply {
                put("reminderId", reminder.id)
                put("nextReminderAt", nextAt)
                put("reminderCount", nextCount)
            }.toString()
            enqueueOrSend("updateSuratReminderCount", payload, "Pengingat otomatis ${reminder.letterNumber}")
            notifyEvent(
                title = "Pengingat Otomatis Dokumen (${reminder.letterNumber})",
                body = "Penerima ${reminder.recipientName} belum mengonfirmasi surat '${reminder.letterTitle}'.",
                category = "REMINDER",
                channelId = AppNotificationManager.CHANNEL_REMINDER
            )
        }
        return dueList.size
    }

    suspend fun updateRoleMenuAccess(updatedJson: String) {
        prefs.setMenuAccessJson(updatedJson)
        val payload = JSONObject().apply {
            put("key", "menuAccess")
            put("value", updatedJson)
        }.toString()
        enqueueOrSend("saveSetting", payload, "Pembaruan Hak Akses Menu")
    }

    suspend fun updateLoadingText(text: String) {
        prefs.setLoadingText(text)
        val payload = JSONObject().apply {
            put("key", "loadingText")
            put("value", text)
        }.toString()
        enqueueOrSend("saveSetting", payload, "Pembaruan Teks Loading")
    }

    suspend fun resetRolePassword(role: String, newPassword: String): String {
        val existing = dao.getUserAccount(role)
        dao.upsertUserAccount(
            UserAccountEntity(
                accountKey = role,
                displayName = existing?.displayName ?: role,
                role = role,
                encryptedPassword = SecurityManager.encrypt(newPassword),
                biometricEnabled = existing?.biometricEnabled ?: false,
                isRegisteredLocally = false
            )
        )
        val payload = JSONObject().apply {
            put("role", role)
            put("newPassword", newPassword)
        }.toString()
        val sent = enqueueOrSend("updatePassword", payload, "Reset password $role")
        return if (sent) "Password $role berhasil diperbarui di server!" else "Password $role disimpan offline, siap dikirim saat online."
    }

    suspend fun markAllNotificationsRead() {
        dao.markAllNotificationsRead()
    }

    // --- Batasan Muhafadzoh & Taftisy ---

    suspend fun saveMuhafadzohLimit(
        tingkatan: String,
        semester: String,
        limit: CurriculumData.MemorizationLimit
    ): Boolean {
        val current = CurriculumData.mergeMuhafadzohLimits(prefs.prefsFlow.first().customMuhafadzohLimitsJson)
            .mapValues { it.value.toMutableMap() }
            .toMutableMap()
        current.getOrPut(tingkatan.trim()) { mutableMapOf() }[semester.trim()] = limit
        val encoded = CurriculumData.encodeMuhafadzohLimits(current.mapValues { it.value.toMap() })
        prefs.setCustomMuhafadzohLimitsJson(encoded)
        val payload = JSONObject().apply {
            put("key", "customMuhafadzohLimits")
            put("value", encoded)
        }.toString()
        return enqueueOrSend("saveSetting", payload, "Batasan Muhafadzoh $tingkatan Smt $semester")
    }

    suspend fun deleteMuhafadzohLimit(tingkatan: String, semester: String): Boolean {
        val current = CurriculumData.mergeMuhafadzohLimits(prefs.prefsFlow.first().customMuhafadzohLimitsJson)
            .mapValues { it.value.toMutableMap() }
            .toMutableMap()
        current[tingkatan]?.remove(semester)
        if (current[tingkatan]?.isEmpty() == true) current.remove(tingkatan)
        val encoded = CurriculumData.encodeMuhafadzohLimits(current.mapValues { it.value.toMap() })
        prefs.setCustomMuhafadzohLimitsJson(encoded)
        val payload = JSONObject().apply {
            put("key", "customMuhafadzohLimits")
            put("value", encoded)
        }.toString()
        return enqueueOrSend("saveSetting", payload, "Hapus Batasan Muhafadzoh $tingkatan Smt $semester")
    }

    suspend fun resetMuhafadzohLimits(): Boolean {
        prefs.setCustomMuhafadzohLimitsJson("")
        val payload = JSONObject().apply {
            put("key", "customMuhafadzohLimits")
            put("value", "{}")
        }.toString()
        return enqueueOrSend("saveSetting", payload, "Reset Batasan Muhafadzoh ke Default")
    }

    suspend fun saveTaftisyCurriculum(angkatan: String, books: List<String>): Boolean {
        val current = CurriculumData.mergeTaftisyCurriculum(prefs.prefsFlow.first().customTaftisyCurriculumJson)
            .toMutableMap()
        current[angkatan.trim()] = books.map { it.trim() }.filter { it.isNotEmpty() }
        val encoded = CurriculumData.encodeTaftisyCurriculum(current)
        prefs.setCustomTaftisyCurriculumJson(encoded)
        val payload = JSONObject().apply {
            put("key", "customTaftisyCurriculum")
            put("value", encoded)
        }.toString()
        return enqueueOrSend("saveSetting", payload, "Batasan Taftisy Angkatan $angkatan")
    }

    suspend fun deleteTaftisyCurriculum(angkatan: String): Boolean {
        val current = CurriculumData.mergeTaftisyCurriculum(prefs.prefsFlow.first().customTaftisyCurriculumJson)
            .toMutableMap()
        current.remove(angkatan)
        val encoded = CurriculumData.encodeTaftisyCurriculum(current)
        prefs.setCustomTaftisyCurriculumJson(encoded)
        val payload = JSONObject().apply {
            put("key", "customMuhafadzohLimits") // keep separate key below
        }.let {
            JSONObject().apply {
                put("key", "customTaftisyCurriculum")
                put("value", encoded)
            }.toString()
        }
        return enqueueOrSend("saveSetting", payload, "Hapus Batasan Taftisy $angkatan")
    }

    suspend fun resetTaftisyCurriculum(): Boolean {
        prefs.setCustomTaftisyCurriculumJson("")
        val payload = JSONObject().apply {
            put("key", "customTaftisyCurriculum")
            put("value", "{}")
        }.toString()
        return enqueueOrSend("saveSetting", payload, "Reset Batasan Taftisy ke Default")
    }

    // --- Jadwal Ujian ---

    suspend fun saveExamSchedule(item: ExamScheduleItem): Boolean {
        val current = OperationalAnalyticsEngine.parseSchedules(prefs.prefsFlow.first().examSchedulesJson)
            .filterNot { it.id == item.id } + item
        val sorted = current.sortedByDescending { it.updatedAt }
        prefs.setExamSchedulesJson(OperationalAnalyticsEngine.encodeSchedules(sorted))
        val payload = JSONObject().apply {
            put("id", item.id)
            put("phase", item.phase)
            put("examType", item.examType)
            put("title", item.title)
            put("dayName", item.dayName)
            put("dateText", item.dateText)
            put("startTime", item.startTime)
            put("endTime", item.endTime)
            put("location", item.location)
            put("targetGroup", item.targetGroup)
            put("notes", item.notes)
            put("updatedAt", item.updatedAt)
        }.toString()
        return enqueueOrSend("saveJadwalUjian", payload, "Jadwal ${item.title}")
    }

    suspend fun deleteExamSchedule(id: String): Boolean {
        val current = OperationalAnalyticsEngine.parseSchedules(prefs.prefsFlow.first().examSchedulesJson)
            .filterNot { it.id == id }
        prefs.setExamSchedulesJson(OperationalAnalyticsEngine.encodeSchedules(current))
        val payload = JSONObject().apply { put("id", id) }.toString()
        return enqueueOrSend("deleteJadwalUjian", payload, "Hapus jadwal $id")
    }

    // --- Penugasan Penyimak / Korektor / Badal ---

    suspend fun saveExaminerAssignment(item: ExaminerAssignment): Boolean {
        val current = OperationalAnalyticsEngine.parseAssignments(prefs.prefsFlow.first().examinerAssignmentsJson)
            .filterNot { it.id == item.id } + item
        val sorted = current.sortedByDescending { it.updatedAt }
        prefs.setExaminerAssignmentsJson(OperationalAnalyticsEngine.encodeAssignments(sorted))
        val payload = JSONObject().apply {
            put("id", item.id)
            put("officerName", item.officerName)
            put("dutyRole", item.dutyRole)
            put("phase", item.phase)
            put("examType", item.examType)
            put("classOrRegu", item.classOrRegu)
            put("gender", item.gender)
            put("dayName", item.dayName)
            put("dateText", item.dateText)
            put("timeRange", item.timeRange)
            put("location", item.location)
            put("replacingOfficer", item.replacingOfficer)
            put("notes", item.notes)
            put("updatedAt", item.updatedAt)
        }.toString()
        return enqueueOrSend("savePetugasUjian", payload, "Tugas ${item.dutyRole} ${item.officerName}")
    }

    suspend fun deleteExaminerAssignment(id: String): Boolean {
        val current = OperationalAnalyticsEngine.parseAssignments(prefs.prefsFlow.first().examinerAssignmentsJson)
            .filterNot { it.id == id }
        prefs.setExaminerAssignmentsJson(OperationalAnalyticsEngine.encodeAssignments(current))
        val payload = JSONObject().apply { put("id", id) }.toString()
        return enqueueOrSend("deletePetugasUjian", payload, "Hapus petugas $id")
    }

    // --- Absensi Kehadiran Petugas ---

    suspend fun saveOfficerAttendance(record: OfficerAttendanceRecord): Boolean {
        val effectiveNotes = if (record.scanTimeText.isNotBlank() && !record.notes.contains(record.scanTimeText)) {
            if (record.notes.isBlank()) "Pukul ${record.scanTimeText}" else "${record.notes} (Pukul ${record.scanTimeText})"
        } else {
            record.notes
        }
        val normalizedRecord = record.copy(notes = effectiveNotes)
        val current = OperationalAnalyticsEngine.parseAttendanceRecords(prefs.prefsFlow.first().officerAttendanceJson)
            .filterNot {
                it.id == normalizedRecord.id ||
                    (it.assignmentId.isNotBlank() && it.assignmentId == normalizedRecord.assignmentId && it.sessionDate == normalizedRecord.sessionDate)
            } + normalizedRecord
        val sorted = current.sortedByDescending { it.recordedAt }
        prefs.setOfficerAttendanceJson(OperationalAnalyticsEngine.encodeAttendanceRecords(sorted))
        val payload = JSONObject().apply {
            put("id", normalizedRecord.id)
            put("assignmentId", normalizedRecord.assignmentId)
            put("officerName", normalizedRecord.officerName)
            put("dutyRole", normalizedRecord.dutyRole)
            put("phase", normalizedRecord.phase)
            put("classOrRegu", normalizedRecord.classOrRegu)
            put("sessionDate", normalizedRecord.sessionDate)
            put("dayName", normalizedRecord.dayName)
            put("timeRange", normalizedRecord.timeRange)
            put("status", normalizedRecord.status)
            put("substituteName", normalizedRecord.substituteName)
            put("notes", normalizedRecord.notes)
            put("scanTimeText", normalizedRecord.scanTimeText)
            put("lateMinutes", normalizedRecord.lateMinutes)
            put("recordedBy", normalizedRecord.recordedBy)
            put("recordedAt", normalizedRecord.recordedAt)
        }.toString()
        return enqueueOrSend("saveAbsensiPetugas", payload, "Absensi ${normalizedRecord.officerName} (${normalizedRecord.status})")
    }

    suspend fun markAllOfficersPresent(
        assignments: List<ExaminerAssignment>,
        sessionDate: String,
        recordedBy: String
    ): Boolean {
        if (assignments.isEmpty()) return true
        val now = System.currentTimeMillis()
        val timeText = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale("id", "ID")).format(java.util.Date(now))
        val newRecords = assignments.map { a ->
            val stableId = "abs_${a.id}_${sessionDate.replace(Regex("[^A-Za-z0-9]"), "_")}"
            OfficerAttendanceRecord(
                id = stableId,
                assignmentId = a.id,
                officerName = a.officerName,
                dutyRole = a.dutyRole,
                phase = a.phase,
                classOrRegu = a.classOrRegu,
                sessionDate = sessionDate,
                dayName = a.dayName,
                timeRange = a.timeRange,
                status = "Hadir",
                substituteName = "",
                notes = "Absen massal (Pukul $timeText)",
                scanTimeText = timeText,
                lateMinutes = 0,
                recordedBy = recordedBy,
                recordedAt = now
            )
        }
        val replacedKeys = newRecords.map { "${it.assignmentId}::${it.sessionDate}" }.toSet()
        val existing = OperationalAnalyticsEngine.parseAttendanceRecords(prefs.prefsFlow.first().officerAttendanceJson)
            .filterNot { "${it.assignmentId}::${it.sessionDate}" in replacedKeys }
        val merged = (existing + newRecords).sortedByDescending { it.recordedAt }
        prefs.setOfficerAttendanceJson(OperationalAnalyticsEngine.encodeAttendanceRecords(merged))

        val payloadArr = JSONArray().apply {
            newRecords.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("assignmentId", r.assignmentId)
                    put("officerName", r.officerName)
                    put("dutyRole", r.dutyRole)
                    put("phase", r.phase)
                    put("classOrRegu", r.classOrRegu)
                    put("sessionDate", r.sessionDate)
                    put("dayName", r.dayName)
                    put("timeRange", r.timeRange)
                    put("status", r.status)
                    put("substituteName", r.substituteName)
                    put("notes", r.notes)
                    put("scanTimeText", r.scanTimeText)
                    put("lateMinutes", r.lateMinutes)
                    put("recordedBy", r.recordedBy)
                    put("recordedAt", r.recordedAt)
                })
            }
        }
        return enqueueOrSend("saveAbsensiPetugas", payloadArr.toString(), "Absensi massal ${newRecords.size} petugas")
    }

    // --- Absensi Kehadiran Santri (Barcode Cepat) ---

    suspend fun saveStudentAttendance(record: StudentAttendanceRecord): Boolean {
        return saveStudentAttendanceBatch(listOf(record))
    }

    suspend fun saveStudentAttendanceBatch(records: List<StudentAttendanceRecord>): Boolean {
        if (records.isEmpty()) return true
        val replacedKeys = records.map { "${it.studentId}::${it.sessionDate}::${it.phase}" }.toSet()
        val existing = OperationalAnalyticsEngine.parseStudentAttendanceRecords(prefs.prefsFlow.first().studentAttendanceJson)
            .filterNot { "${it.studentId}::${it.sessionDate}::${it.phase}" in replacedKeys }
        val merged = (records + existing).sortedByDescending { it.recordedAt }
        val encoded = OperationalAnalyticsEngine.encodeStudentAttendanceRecords(merged)
        prefs.setStudentAttendanceJson(encoded)
        val payload = JSONObject().apply {
            put("key", "student_attendance_json")
            put("value", encoded)
        }.toString()
        return enqueueOrSend("saveSetting", payload, "Absensi Santri (${records.size} data)")
    }

    suspend fun saveAttendanceTimePolicy(policy: AttendanceTimePolicy): Boolean {
        val normalized = AttendanceTimePolicy(
            autoDetectLate = policy.autoDetectLate,
            studentLateCutoff = OperationalAnalyticsEngine.normalizeCutoffTime(policy.studentLateCutoff, "07:30"),
            officerLateCutoff = OperationalAnalyticsEngine.normalizeCutoffTime(policy.officerLateCutoff, "07:15")
        )
        val encoded = OperationalAnalyticsEngine.encodeAttendanceTimePolicy(normalized)
        prefs.setAttendanceTimePolicyJson(encoded)
        val payload = JSONObject().apply {
            put("key", "attendance_time_policy_json")
            put("value", encoded)
        }.toString()
        return enqueueOrSend(
            action = "saveSetting",
            payloadJson = payload,
            description = "Batas Telat (${normalized.studentLateCutoff} / ${normalized.officerLateCutoff})"
        )
    }

    suspend fun markAllStudentsPresent(
        students: List<StudentItem>,
        sessionDate: String,
        phase: String,
        recordedBy: String
    ): Boolean {
        if (students.isEmpty()) return true
        val now = System.currentTimeMillis()
        val timeText = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale("id", "ID")).format(java.util.Date(now))
        val cleanDate = sessionDate.trim()
        val cleanPhase = phase.trim()
        val dateSlug = cleanDate.replace(Regex("[^A-Za-z0-9]"), "_")
        val newRecords = students.map { st ->
            StudentAttendanceRecord(
                id = "abs_s_${st.id}_${cleanPhase}_$dateSlug",
                studentId = st.id,
                studentName = st.name,
                classId = st.classId,
                gender = st.gender,
                sessionDate = cleanDate,
                phase = cleanPhase,
                status = "Hadir",
                notes = "Absen massal ($timeText)",
                scanTimeText = timeText,
                lateMinutes = 0,
                recordedBy = recordedBy,
                recordedAt = now
            )
        }
        return saveStudentAttendanceBatch(newRecords)
    }

    // --- Juknis / Teknis PDF ---

    suspend fun saveJuknisDocument(doc: JuknisDocument): Boolean {
        val current = OperationalAnalyticsEngine.parseJuknisDocuments(prefs.prefsFlow.first().juknisDocumentsJson)
            .filterNot { it.id == doc.id } + doc
        val sorted = current.sortedByDescending { it.uploadedAt }
        prefs.setJuknisDocumentsJson(OperationalAnalyticsEngine.encodeJuknisDocuments(sorted))

        val payload = JSONObject().apply {
            put("id", doc.id)
            put("title", doc.title)
            put("category", doc.category)
            put("phase", doc.phase)
            put("description", doc.description)
            put("fileName", doc.fileName)
            put("fileSizeBytes", doc.fileSizeBytes)
            put("pageCount", doc.pageCount)
            put("driveUrl", doc.driveUrl)
            if (doc.localPdfPath.isNotBlank() && doc.driveUrl.isBlank()) {
                put("localPdfPath", doc.localPdfPath)
            }
            put("uploadedBy", doc.uploadedBy)
            put("uploadedAt", doc.uploadedAt)
        }.toString()
        return enqueueOrSend("saveJuknisDokumen", payload, "Upload Juknis ${doc.title}")
    }

    suspend fun deleteJuknisDocument(doc: JuknisDocument): Boolean {
        if (doc.localPdfPath.isNotBlank()) {
            runCatching { File(doc.localPdfPath).delete() }
        }
        val current = OperationalAnalyticsEngine.parseJuknisDocuments(prefs.prefsFlow.first().juknisDocumentsJson)
            .filterNot { it.id == doc.id }
        prefs.setJuknisDocumentsJson(OperationalAnalyticsEngine.encodeJuknisDocuments(current))
        val payload = JSONObject().apply { put("id", doc.id) }.toString()
        return enqueueOrSend("deleteJuknisDokumen", payload, "Hapus Juknis ${doc.title}")
    }

    suspend fun ensureJuknisLocalFile(doc: JuknisDocument): Result<File> {
        if (doc.localPdfPath.isNotBlank() && File(doc.localPdfPath).exists()) {
            return Result.success(File(doc.localPdfPath))
        }
        if (doc.driveUrl.isBlank()) {
            return Result.failure(IllegalStateException("File PDF belum tersedia di perangkat maupun Google Drive."))
        }
        val dir = PdfService.getJuknisDir(appContext)
        val safeName = doc.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "${doc.id}.pdf" }
        val destFile = File(dir, "dl_${doc.id}_$safeName")
        val downloadRes = AppsScriptClient.downloadFileToPath(doc.driveUrl, destFile)
        downloadRes.onSuccess { file ->
            val pages = PdfService.countPdfPages(file)
            val updated = doc.copy(
                localPdfPath = file.absolutePath,
                fileSizeBytes = file.length(),
                pageCount = pages
            )
            val list = OperationalAnalyticsEngine.parseJuknisDocuments(prefs.prefsFlow.first().juknisDocumentsJson)
                .map { if (it.id == doc.id) updated else it }
            prefs.setJuknisDocumentsJson(OperationalAnalyticsEngine.encodeJuknisDocuments(list))
        }
        return downloadRes
    }

    // --- Keuangan PUMPAKTAB ---

    suspend fun saveFinanceTransaction(item: FinanceTransaction): Boolean {
        val current = FinanceAnalyticsEngine.parseTransactions(prefs.prefsFlow.first().financeTransactionsJson)
            .filterNot { it.id == item.id } + item
        val sorted = current.sortedByDescending { it.updatedAt }
        prefs.setFinanceTransactionsJson(FinanceAnalyticsEngine.encodeTransactions(sorted))
        val payload = JSONObject().apply {
            put("id", item.id)
            put("title", item.title)
            put("type", item.type)
            put("category", item.category)
            put("amount", item.amount)
            put("dateText", item.dateText)
            put("personInCharge", item.personInCharge)
            put("notes", item.notes)
            put("status", item.status)
            put("receiptRef", item.receiptRef)
            put("recordedBy", item.recordedBy)
            put("updatedAt", item.updatedAt)
        }.toString()
        return enqueueOrSend("saveKeuangan", payload, "${item.type}: ${item.title}")
    }

    suspend fun deleteFinanceTransaction(id: String): Boolean {
        val current = FinanceAnalyticsEngine.parseTransactions(prefs.prefsFlow.first().financeTransactionsJson)
            .filterNot { it.id == id }
        prefs.setFinanceTransactionsJson(FinanceAnalyticsEngine.encodeTransactions(current))
        val payload = JSONObject().apply { put("id", id) }.toString()
        return enqueueOrSend("deleteKeuangan", payload, "Hapus transaksi $id")
    }

    private suspend fun sendActionWithMedia(action: String, payloadJson: String): Result<String> {
        if (action == "saveFeedPost") {
            val obj = runCatching { JSONObject(payloadJson) }.getOrNull()
                ?: return AppsScriptClient.postAction(action, payloadJson)
            val localPath = obj.optString("localImagePath", "")
            if (localPath.isNotBlank() && File(localPath).exists()) {
                val base64 = VisualAssetManager.encodeFileToBase64DataUri(localPath, 1080)
                    ?: return Result.failure(IllegalStateException("Gagal mengonversi gambar Feed"))
                val postId = obj.optString("id", System.currentTimeMillis().toString())
                val uploadRes = AppsScriptClient.uploadImageToDrive(base64, "feed_${postId}.jpg")
                if (uploadRes.isFailure) {
                    return Result.failure(uploadRes.exceptionOrNull() ?: IllegalStateException("Upload foto Feed gagal"))
                }
                obj.put("imageUrl", uploadRes.getOrThrow())
                obj.remove("localImagePath")
                return AppsScriptClient.postAction(action, obj.toString())
            } else if (obj.has("localImagePath")) {
                obj.remove("localImagePath")
                return AppsScriptClient.postAction(action, obj.toString())
            }
        } else if (action == "updateProfile") {
            val obj = runCatching { JSONObject(payloadJson) }.getOrNull()
                ?: return AppsScriptClient.postAction(action, payloadJson)
            val localPath = obj.optString("localPhotoPath", "")
            if (localPath.isNotBlank() && File(localPath).exists()) {
                val base64 = VisualAssetManager.encodeFileToBase64DataUri(localPath, 720)
                    ?: return Result.failure(IllegalStateException("Gagal mengonversi foto profil"))
                val key = obj.optString("accountKey", "user").replace(Regex("[^A-Za-z0-9_]"), "_")
                val uploadRes = AppsScriptClient.uploadImageToDrive(base64, "profile_${key}_${System.currentTimeMillis()}.jpg")
                if (uploadRes.isFailure) {
                    return Result.failure(uploadRes.exceptionOrNull() ?: IllegalStateException("Upload foto profil gagal"))
                }
                obj.put("photoUrl", uploadRes.getOrThrow())
                obj.remove("localPhotoPath")
                return AppsScriptClient.postAction(action, obj.toString())
            } else if (obj.has("localPhotoPath")) {
                obj.remove("localPhotoPath")
                return AppsScriptClient.postAction(action, obj.toString())
            }
        } else if (action == "saveJuknisDokumen") {
            val obj = runCatching { JSONObject(payloadJson) }.getOrNull()
                ?: return AppsScriptClient.postAction(action, payloadJson)
            val localPath = obj.optString("localPdfPath", "")
            if (localPath.isNotBlank() && File(localPath).exists() && obj.optString("driveUrl", "").isBlank()) {
                val base64 = PdfService.encodePdfToBase64DataUri(localPath)
                    ?: return Result.failure(IllegalStateException("Ukuran PDF terlalu besar untuk Google Drive Apps Script (maks 10 MB)."))
                val fileName = obj.optString("fileName", "juknis_${System.currentTimeMillis()}.pdf")
                val uploadRes = AppsScriptClient.uploadFileToDrive(base64, fileName)
                if (uploadRes.isFailure) {
                    return Result.failure(uploadRes.exceptionOrNull() ?: IllegalStateException("Upload PDF Juknis gagal"))
                }
                val driveUrl = uploadRes.getOrThrow()
                obj.put("driveUrl", driveUrl)
                obj.remove("localPdfPath")
                val docId = obj.optString("id", "")
                if (docId.isNotBlank()) {
                    val curList = OperationalAnalyticsEngine.parseJuknisDocuments(prefs.prefsFlow.first().juknisDocumentsJson)
                    val updatedList = curList.map { if (it.id == docId) it.copy(driveUrl = driveUrl) else it }
                    prefs.setJuknisDocumentsJson(OperationalAnalyticsEngine.encodeJuknisDocuments(updatedList))
                }
                return AppsScriptClient.postAction(action, obj.toString())
            } else if (obj.has("localPdfPath")) {
                obj.remove("localPdfPath")
                return AppsScriptClient.postAction(action, obj.toString())
            }
        }
        return AppsScriptClient.postAction(action, payloadJson)
    }

    private suspend fun enqueueOrSend(action: String, payloadJson: String, description: String): Boolean {
        if (networkMonitor.checkCurrentConnectivity()) {
            val res = sendActionWithMedia(action, payloadJson)
            if (res.isSuccess) return true
        }
        if (action == "saveSetting") {
            val newKey = runCatching { JSONObject(payloadJson).optString("key") }.getOrNull()
            if (!newKey.isNullOrBlank()) {
                dao.getPendingSyncOnce()
                    .filter { it.action == "saveSetting" }
                    .forEach { queued ->
                        val queuedKey = runCatching { JSONObject(queued.payloadJson).optString("key") }.getOrNull()
                        if (queuedKey == newKey) {
                            dao.deletePendingSync(queued.id)
                        }
                    }
            }
        }
        dao.enqueuePendingSync(
            PendingSyncEntity(
                id = UUID.randomUUID().toString(),
                action = action,
                payloadJson = payloadJson,
                description = description
            )
        )
        return false
    }

    suspend fun notifyEvent(
        title: String,
        body: String,
        category: String,
        channelId: String = AppNotificationManager.CHANNEL_SYNC
    ) {
        val entity = AppNotificationEntity(
            id = UUID.randomUUID().toString(),
            title = title,
            body = body,
            category = category,
            timestamp = System.currentTimeMillis(),
            isRead = false
        )
        dao.insertNotification(entity)
        AppNotificationManager.showNotification(
            context = appContext,
            channelId = channelId,
            notificationId = entity.id.hashCode(),
            title = title,
            message = body
        )
    }
}
