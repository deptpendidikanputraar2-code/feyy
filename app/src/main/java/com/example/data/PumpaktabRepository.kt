package com.example.data

import android.content.Context
import com.example.core.AppNotificationManager
import com.example.core.FeedTimeFormatter
import com.example.core.SecurityManager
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
import com.example.domain.CurriculumData
import com.example.domain.ExamScoreValue
import com.example.domain.StudentItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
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
            // 1. Flush outgoing offline queue first
            var flushed = 0
            val pending = dao.getPendingSyncOnce()
            for (item in pending) {
                val res = AppsScriptClient.postAction(item.action, item.payloadJson)
                if (res.isSuccess) {
                    dao.deletePendingSync(item.id)
                    flushed++
                } else {
                    dao.markPendingSyncError(item.id, res.exceptionOrNull()?.message ?: "Gagal kirim")
                }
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
            val prevStudentsCount = dao.getAllStudentsOnce().size
            val existingFeedMap = dao.getAllFeedPostsOnce().associateBy { it.id }
            val prevExamMap = dao.getAllExamRecordsOnce().associateBy { it.key }

            // Upsert students
            if (remote.students.isNotEmpty()) {
                val entities = remote.students.map {
                    StudentEntity(it.id, it.name, it.classId, it.type, it.gender)
                }
                dao.upsertStudents(entities)
            }

            // Upsert exam records (respect dirty local edits until flushed)
            val newExamEntities = mutableListOf<ExamRecordEntity>()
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
                    if (existing?.dirtySync == true) return@forEach

                    val sc = pScores[stuId]
                    val chk = pChecks[stuId]
                    if (sc != null || chk != null) {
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

            // Upsert remote role passwords encrypted locally via Android Keystore
            val existingUsers = dao.getAllUserAccountsOnce().associateBy { it.accountKey }
            val updatedUsers = mutableListOf<UserAccountEntity>()
            remote.users.forEach { (roleOrUser, plainPwd) ->
                val existing = existingUsers[roleOrUser]
                updatedUsers.add(
                    UserAccountEntity(
                        accountKey = roleOrUser,
                        displayName = existing?.displayName ?: roleOrUser,
                        role = existing?.role ?: roleOrUser,
                        encryptedPassword = SecurityManager.encrypt(plainPwd),
                        biometricEnabled = existing?.biometricEnabled ?: false,
                        isRegisteredLocally = existing?.isRegisteredLocally ?: false
                    )
                )
            }
            if (updatedUsers.isNotEmpty()) {
                dao.upsertUserAccounts(updatedUsers)
            }

            // Upsert feed posts (preserve existing timestamps and local photos)
            var newFeedCount = 0
            if (remote.feedPosts.isNotEmpty()) {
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
                    FeedPostEntity(
                        id = p.id,
                        authorName = p.authorName,
                        authorRole = p.authorRole,
                        timeLabel = resolvedTimeLabel,
                        text = p.text,
                        imageUrl = p.imageUrl ?: existing?.imageUrl,
                        likesJson = p.likesJson,
                        commentsJson = p.commentsJson,
                        createdAt = resolvedCreatedAt
                    )
                }
                dao.upsertFeedPosts(entities)
            }

            // Update settings
            remote.settings["loadingText"]?.let { prefs.setLoadingText(it) }
            remote.settings["menuAccess"]?.let { prefs.setMenuAccessJson(it) }
            prefs.setLastSyncMillis(System.currentTimeMillis())

            val hasRemoteChanges = (remote.students.size != prevStudentsCount && prevStudentsCount > 0) ||
                scoreChangesCount > 0 || newFeedCount > 0

            if (triggerNotification && hasRemoteChanges) {
                val summaryParts = mutableListOf<String>()
                if (scoreChangesCount > 0) summaryParts.add("$scoreChangesCount nilai diperbarui")
                if (newFeedCount > 0) summaryParts.add("$newFeedCount informasi baru di Feed")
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

    suspend fun authenticateUser(accountOrRole: String, passwordInput: String): Result<ActiveUserSession> {
        val accounts = dao.getAllUserAccountsOnce()
        val matched = accounts.firstOrNull {
            it.accountKey.equals(accountOrRole.trim(), ignoreCase = true) ||
                it.displayName.equals(accountOrRole.trim(), ignoreCase = true)
        } ?: return Result.failure(IllegalArgumentException("Akun atau Role '$accountOrRole' tidak ditemukan."))

        val decrypted = SecurityManager.decrypt(matched.encryptedPassword)
        if (decrypted.isEmpty()) {
            return Result.failure(IllegalStateException("Data password belum tersinkron dari server. Hubungkan internet lalu Segarkan."))
        }
        if (decrypted != passwordInput) {
            return Result.failure(IllegalArgumentException("Password yang dimasukkan salah!"))
        }

        val session = ActiveUserSession(
            accountKey = matched.accountKey,
            displayName = matched.displayName,
            role = matched.role,
            biometricEnabled = matched.biometricEnabled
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
        val matched = accounts.firstOrNull { it.accountKey == lastAccountKey }
            ?: accounts.firstOrNull { it.biometricEnabled }
            ?: accounts.firstOrNull { it.encryptedPassword.isNotEmpty() }
            ?: return Result.failure(IllegalStateException("Belum ada sesi akun tersimpan untuk login biometrik."))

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
        }.toString()
        enqueueOrSend("updateProfile", payload, "Pembaruan profil $cleanName")
        notifyEvent("Profil Diperbarui", "$cleanName (${session.role})", "SYNC")
        return Result.success(updatedSession)
    }

    suspend fun saveMuhafadzohBulk(
        phase: String,
        students: List<StudentItem>,
        scores: Map<String, ExamScoreValue>
    ): String {
        val payloadArr = JSONArray()
        val entities = mutableListOf<ExamRecordEntity>()
        val online = networkMonitor.checkCurrentConnectivity()

        students.forEach { s ->
            val sc = scores[s.id] ?: ExamScoreValue()
            val key = "${phase}_${s.id}"
            val existing = dao.getAllExamRecordsOnce().firstOrNull { it.key == key }
            entities.add(
                ExamRecordEntity(
                    key = key,
                    studentId = s.id,
                    phase = phase,
                    score = sc.score,
                    bayan = sc.bayan,
                    checksJson = existing?.checksJson ?: "{}",
                    updatedAt = System.currentTimeMillis(),
                    dirtySync = !online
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
        val online = networkMonitor.checkCurrentConnectivity()

        students.forEach { s ->
            val stuChecks = checksMap[s.id].orEmpty()
            val checksObj = JSONObject().apply {
                stuChecks.forEach { (k, v) -> put(k, v) }
            }
            val key = "${phase}_${s.id}"
            val existing = dao.getAllExamRecordsOnce().firstOrNull { it.key == key }
            entities.add(
                ExamRecordEntity(
                    key = key,
                    studentId = s.id,
                    phase = phase,
                    score = existing?.score ?: "",
                    bayan = existing?.bayan ?: "",
                    checksJson = checksObj.toString(),
                    updatedAt = System.currentTimeMillis(),
                    dirtySync = !online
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
            put("imageUrl", localImageUri ?: JSONObject.NULL)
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

    suspend fun saveLetterTemplate(template: LetterTemplateEntity) {
        dao.upsertLetterTemplate(template)
        notifyEvent(
            title = "Template Surat PDF Disimpan",
            body = "Template '${template.name}' (${template.pageCount} hal) siap dijadikan patokan otomatis.",
            category = "SURAT"
        )
    }

    suspend fun deleteLetterTemplate(id: String) {
        dao.deleteLetterTemplate(id)
    }

    suspend fun saveLetterWithReminders(
        letter: LetterArchiveEntity,
        recipients: List<RecipientReminderEntity>
    ) {
        dao.upsertLetterArchive(letter)
        if (recipients.isNotEmpty()) {
            dao.upsertRecipientReminders(recipients)
        }
        val payload = JSONObject().apply {
            put("id", letter.id)
            put("letterNumber", letter.letterNumber)
            put("title", letter.title)
            put("category", letter.category)
            put("direction", letter.direction)
            put("recipients", letter.recipientsSummary)
            put("status", letter.status)
        }.toString()
        enqueueOrSend("saveSurat", payload, "Arsip Surat ${letter.letterNumber}")

        notifyEvent(
            title = "Surat Diarsipkan & Pengingat Aktif",
            body = "${letter.letterNumber} — ${letter.title} (${recipients.size} penerima terjadwal).",
            category = "SURAT"
        )
    }

    suspend fun acknowledgeRecipient(reminder: RecipientReminderEntity) {
        dao.acknowledgeRecipient(reminder.id, System.currentTimeMillis())
        val remaining = dao.countUnacknowledgedForLetter(reminder.letterId)
        if (remaining == 0) {
            dao.updateLetterStatus(reminder.letterId, "Selesai")
        }
        notifyEvent(
            title = "Konfirmasi Penerima Surat",
            body = "${reminder.recipientName} telah mengonfirmasi surat ${reminder.letterNumber}.",
            category = "SURAT"
        )
    }

    suspend fun triggerManualReminder(reminder: RecipientReminderEntity) {
        val nextAt = System.currentTimeMillis() + (12 * 3600_000L)
        dao.upsertRecipientReminder(
            reminder.copy(
                reminderCount = reminder.reminderCount + 1,
                nextReminderAt = nextAt
            )
        )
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
            dao.upsertRecipientReminder(
                reminder.copy(
                    reminderCount = reminder.reminderCount + 1,
                    nextReminderAt = nextAt
                )
            )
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

    private suspend fun enqueueOrSend(action: String, payloadJson: String, description: String): Boolean {
        if (networkMonitor.checkCurrentConnectivity()) {
            val res = AppsScriptClient.postAction(action, payloadJson)
            if (res.isSuccess) return true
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
