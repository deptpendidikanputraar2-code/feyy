package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PumpaktabApp
import com.example.core.DataSantriPdfRow
import com.example.core.PdfService
import com.example.core.SecurityManager
import com.example.core.VisualAssetManager
import com.example.data.ActiveUserSession
import com.example.data.local.AppNotificationEntity
import com.example.data.local.FeedPostEntity
import com.example.data.local.LetterArchiveEntity
import com.example.data.local.LetterTemplateEntity
import com.example.data.local.PendingSyncEntity
import com.example.data.local.RecipientReminderEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.UserPrefsState
import com.example.domain.AttendanceTimePolicy
import com.example.domain.CurriculumData
import com.example.domain.ExamScheduleItem
import com.example.domain.ExamScoreValue
import com.example.domain.ExaminerAssignment
import com.example.domain.FinanceAnalyticsEngine
import com.example.domain.FinanceSummary
import com.example.domain.FinanceTransaction
import com.example.domain.JuknisDocument
import com.example.domain.LetterFormatConfig
import com.example.domain.OfficerAttendanceRecap
import com.example.domain.OfficerAttendanceRecord
import com.example.domain.OperationalAnalyticsEngine
import com.example.domain.StudentAttendanceRecord
import com.example.domain.StudentItem
import com.example.domain.TemplateLayoutConfig
import com.example.ui.theme.AppThemePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as PumpaktabApp).repository
    private val appContext = application.applicationContext

    val prefsState: StateFlow<UserPrefsState> = repo.prefs.prefsFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        UserPrefsState()
    )

    val themePreset: StateFlow<AppThemePreset> = prefsState
        .map { AppThemePreset.fromId(it.themePresetId) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppThemePreset.MIDNIGHT_NEON)

    val isOnline: StateFlow<Boolean> = repo.networkMonitor.isOnline
    val isSyncing: StateFlow<Boolean> = repo.isSyncing
    val sheetReachable: StateFlow<Boolean> = repo.sheetReachable

    val students: StateFlow<List<StudentItem>> = repo.studentsFlow
        .map { list -> list.map { StudentItem(it.id, it.name, it.classId, it.type, it.gender) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Mutable draft overlays for instant scoring UX before bulk cloud/offline save
    private val _draftScores = MutableStateFlow<Map<String, Map<String, ExamScoreValue>>>(emptyMap())
    private val _draftChecks = MutableStateFlow<Map<String, Map<String, Map<String, Boolean>>>>(emptyMap())

    val scoresMap: StateFlow<Map<String, Map<String, ExamScoreValue>>> = combine(
        repo.examRecordsFlow,
        _draftScores
    ) { records, drafts ->
        val base = mutableMapOf<String, MutableMap<String, ExamScoreValue>>()
        base["pra"] = mutableMapOf()
        base["utama"] = mutableMapOf()
        base["remidi"] = mutableMapOf()
        records.forEach { rec ->
            if (rec.score.isNotEmpty() || rec.bayan.isNotEmpty()) {
                base.getOrPut(rec.phase) { mutableMapOf() }[rec.studentId] =
                    ExamScoreValue(rec.score, rec.bayan)
            }
        }
        drafts.forEach { (phase, stuMap) ->
            val target = base.getOrPut(phase) { mutableMapOf() }
            stuMap.forEach { (stuId, valObj) -> target[stuId] = valObj }
        }
        base
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val checksMap: StateFlow<Map<String, Map<String, Map<String, Boolean>>>> = combine(
        repo.examRecordsFlow,
        _draftChecks
    ) { records, drafts ->
        val base = mutableMapOf<String, MutableMap<String, MutableMap<String, Boolean>>>()
        base["pra"] = mutableMapOf()
        base["utama"] = mutableMapOf()
        base["remidi"] = mutableMapOf()
        records.forEach { rec ->
            val parsed = parseChecksJson(rec.checksJson)
            if (parsed.isNotEmpty()) {
                base.getOrPut(rec.phase) { mutableMapOf() }[rec.studentId] = parsed.toMutableMap()
            }
        }
        drafts.forEach { (phase, stuMap) ->
            val phaseTarget = base.getOrPut(phase) { mutableMapOf() }
            stuMap.forEach { (stuId, subMap) ->
                val stuTarget = phaseTarget.getOrPut(stuId) { mutableMapOf() }
                subMap.forEach { (sub, checked) -> stuTarget[sub] = checked }
            }
        }
        base
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val feedPosts: StateFlow<List<FeedPostEntity>> = repo.feedPostsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val userAccounts: StateFlow<List<UserAccountEntity>> = repo.userAccountsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val letterTemplates: StateFlow<List<LetterTemplateEntity>> = repo.letterTemplatesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val letterArchives: StateFlow<List<LetterArchiveEntity>> = repo.letterArchivesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recipientReminders: StateFlow<List<RecipientReminderEntity>> = repo.recipientRemindersFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val pendingSyncList: StateFlow<List<PendingSyncEntity>> = repo.pendingSyncFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val notifications: StateFlow<List<AppNotificationEntity>> = repo.notificationsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val unreadNotificationCount: StateFlow<Int> = notifications
        .map { list -> list.count { !it.isRead } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val menuAccess: StateFlow<Map<String, List<String>>> = prefsState
        .map { parseMenuAccess(it.menuAccessJson) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, CurriculumData.DEFAULT_MENU_ACCESS)

    val muhafadzohLimits: StateFlow<Map<String, Map<String, CurriculumData.MemorizationLimit>>> =
        repo.muhafadzohLimitsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, CurriculumData.MEMORIZATION_LIMITS)

    val taftisyCurriculum: StateFlow<Map<String, List<String>>> =
        repo.taftisyCurriculumFlow.stateIn(viewModelScope, SharingStarted.Eagerly, CurriculumData.CURRICULUM)

    val examSchedules: StateFlow<List<ExamScheduleItem>> =
        repo.examSchedulesFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val examinerAssignments: StateFlow<List<ExaminerAssignment>> =
        repo.examinerAssignmentsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val officerAttendance: StateFlow<List<OfficerAttendanceRecord>> =
        repo.officerAttendanceFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val studentAttendance: StateFlow<List<StudentAttendanceRecord>> =
        repo.studentAttendanceFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val attendanceTimePolicy: StateFlow<AttendanceTimePolicy> =
        repo.attendanceTimePolicyFlow.stateIn(viewModelScope, SharingStarted.Eagerly, AttendanceTimePolicy())

    val attendanceRecaps: StateFlow<List<OfficerAttendanceRecap>> = combine(
        examinerAssignments,
        officerAttendance
    ) { assignments, records ->
        OperationalAnalyticsEngine.computeAttendanceRecaps(assignments, records)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val juknisDocuments: StateFlow<List<JuknisDocument>> =
        repo.juknisDocumentsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val templateConfigs: StateFlow<Map<String, TemplateLayoutConfig>> =
        repo.templateConfigsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val financeTransactions: StateFlow<List<FinanceTransaction>> =
        repo.financeTransactionsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val financeSummary: StateFlow<FinanceSummary> = financeTransactions
        .map { FinanceAnalyticsEngine.computeSummary(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, FinanceAnalyticsEngine.computeSummary(emptyList()))

    private val _activeSession = MutableStateFlow<ActiveUserSession?>(null)
    val activeSession: StateFlow<ActiveUserSession?> = _activeSession.asStateFlow()

    val currentUserPhotoPath: StateFlow<String> = combine(activeSession, prefsState) { session, prefs ->
        resolvePhotoPath(session?.accountKey, prefs)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val userPhotosMap: StateFlow<Map<String, String>> = combine(prefsState, userAccounts) { prefs, accounts ->
        val result = mutableMapOf<String, String>()
        val rawMap = runCatching { JSONObject(prefs.userProfilePhotosJson) }.getOrNull()
        if (rawMap != null) {
            rawMap.keys().forEach { key ->
                val path = rawMap.optString(key, "")
                if (path.isNotBlank() && (path.startsWith("http") || File(path).exists())) {
                    result[key] = path
                    accounts.firstOrNull { it.accountKey == key }?.let { acc ->
                        result[acc.displayName] = path
                    }
                }
            }
        }
        result
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _isAuthBusy = MutableStateFlow(false)
    val isAuthBusy: StateFlow<Boolean> = _isAuthBusy.asStateFlow()

    private val _uiMessage = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val uiMessage: SharedFlow<String> = _uiMessage.asSharedFlow()

    init {
        viewModelScope.launch {
            // Restore encrypted session if user previously stayed logged in
            prefsState.collect { prefs ->
                if (_activeSession.value == null && prefs.encryptedActiveSession.isNotBlank()) {
                    runCatching {
                        val obj = JSONObject(prefs.encryptedActiveSession)
                        _activeSession.value = ActiveUserSession(
                            accountKey = obj.optString("accountKey"),
                            displayName = obj.optString("displayName"),
                            role = obj.optString("role"),
                            biometricEnabled = obj.optBoolean("biometricEnabled", false)
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            userAccounts.collect { accounts ->
                val cur = _activeSession.value ?: return@collect
                val updated = accounts.firstOrNull { it.accountKey == cur.accountKey } ?: return@collect
                if (updated.displayName != cur.displayName || updated.role != cur.role) {
                    _activeSession.value = cur.copy(
                        displayName = updated.displayName,
                        role = updated.role
                    )
                }
            }
        }
        syncNow(showToast = false)
    }

    fun syncNow(showToast: Boolean = true) {
        viewModelScope.launch {
            val report = repo.syncWithCloud(triggerNotification = !showToast)
            if (showToast) {
                _uiMessage.emit(report.message)
            }
            repo.checkAndDispatchDueReminders()
        }
    }

    fun syncIfStale(minIntervalMs: Long = 15_000L) {
        val elapsed = System.currentTimeMillis() - prefsState.value.lastSyncMillis
        if (isOnline.value && !isSyncing.value && elapsed >= minIntervalMs) {
            syncNow(showToast = false)
        }
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun signIn(accountOrRole: String, password: String, enableBiometric: Boolean? = null) {
        viewModelScope.launch {
            _isAuthBusy.value = true
            _authError.value = null
            val res = repo.authenticateUser(accountOrRole, password, enableBiometric)
            _isAuthBusy.value = false
            res.onSuccess { session ->
                _activeSession.value = session
                _uiMessage.emit("Selamat datang, ${session.displayName} (${session.role})")
            }.onFailure { err ->
                _authError.value = err.message ?: "Login gagal"
            }
        }
    }

    fun registerAccount(displayName: String, role: String, password: String, enableBiometric: Boolean) {
        viewModelScope.launch {
            _isAuthBusy.value = true
            _authError.value = null
            val res = repo.registerAccount(displayName, role, password, enableBiometric)
            _isAuthBusy.value = false
            res.onSuccess { session ->
                _activeSession.value = session
                _uiMessage.emit("Akun ${session.displayName} berhasil didaftarkan!")
            }.onFailure { err ->
                _authError.value = err.message ?: "Pendaftaran gagal"
            }
        }
    }

    fun signInWithBiometricSuccess() {
        viewModelScope.launch {
            val res = repo.unlockWithBiometric(prefsState.value.lastSignedInAccountKey)
            res.onSuccess { session ->
                _activeSession.value = session
                _uiMessage.emit("Login Biometrik berhasil (${session.displayName})")
            }.onFailure { err ->
                _authError.value = err.message
                _uiMessage.emit(err.message ?: "Belum ada akun tersimpan untuk biometrik.")
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repo.prefs.clearActiveSession()
            _activeSession.value = null
        }
    }

    fun toggleBiometric(enabled: Boolean) {
        viewModelScope.launch {
            val key = _activeSession.value?.accountKey ?: prefsState.value.lastSignedInAccountKey
            repo.setBiometricForUser(key, enabled)
            _activeSession.value = _activeSession.value?.copy(biometricEnabled = enabled)
            _uiMessage.emit(
                if (enabled) "Login Biometrik diaktifkan untuk sesi berikutnya."
                else "Login Biometrik dinonaktifkan."
            )
        }
    }

    fun selectTheme(preset: AppThemePreset) {
        viewModelScope.launch {
            repo.prefs.setThemePreset(preset.id)
        }
    }

    fun updateProfileName(newName: String) {
        val session = _activeSession.value ?: return
        viewModelScope.launch {
            val res = repo.updateUserProfile(session = session, newDisplayName = newName)
            res.onSuccess { updated ->
                _activeSession.value = updated
                _uiMessage.emit("Nama profil berhasil diubah menjadi ${updated.displayName}!")
            }.onFailure { err ->
                _uiMessage.emit(err.message ?: "Gagal memperbarui nama profil.")
            }
        }
    }

    fun updateCustomVisual(kind: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val maxDim = if (kind == "appBackground") 1600 else 720
                val session = _activeSession.value
                val safeKey = (session?.accountKey ?: "default").replace(Regex("[^A-Za-z0-9_]"), "_")
                val baseName = if (kind == "profilePhoto") "profilePhoto_$safeKey" else kind
                val path = VisualAssetManager.savePickedImage(appContext, uri, baseName, maxDim)
                when (kind) {
                    "appLogo" -> {
                        repo.prefs.setAppLogoPath(path)
                        _uiMessage.emit("Logo Aplikasi berhasil diperbarui!")
                    }
                    "blangkoLogo" -> {
                        repo.prefs.setBlangkoLogoPath(path)
                        _uiMessage.emit("Logo Blangko / Kertas Ujian berhasil diperbarui!")
                    }
                    "profilePhoto" -> {
                        if (session != null) {
                            repo.updateUserProfilePhoto(session, path, resetPhoto = false)
                        } else {
                            repo.prefs.setProfilePhotoPath(path)
                        }
                        _uiMessage.emit("Foto Profil berhasil diperbarui!")
                    }
                    "appBackground" -> {
                        repo.prefs.setAppBackgroundPath(path)
                        _uiMessage.emit("Background Aplikasi berhasil diperbarui!")
                    }
                }
            }.onFailure {
                _uiMessage.emit("Gagal menyimpan gambar: ${it.message}")
            }
        }
    }

    fun resetCustomVisual(kind: String) {
        viewModelScope.launch(Dispatchers.IO) {
            when (kind) {
                "appLogo" -> {
                    VisualAssetManager.deleteAsset(prefsState.value.appLogoPath)
                    repo.prefs.setAppLogoPath("")
                    _uiMessage.emit("Logo Aplikasi dikembalikan ke default.")
                }
                "blangkoLogo" -> {
                    VisualAssetManager.deleteAsset(prefsState.value.blangkoLogoPath)
                    repo.prefs.setBlangkoLogoPath("")
                    _uiMessage.emit("Logo Blangko dikembalikan ke default.")
                }
                "profilePhoto" -> {
                    val session = _activeSession.value
                    val currentPath = currentUserPhotoPath.value
                    VisualAssetManager.deleteAsset(currentPath)
                    if (session != null) {
                        repo.updateUserProfilePhoto(session, "", resetPhoto = true)
                    } else {
                        repo.prefs.setProfilePhotoPath("")
                    }
                    _uiMessage.emit("Foto Profil dikembalikan ke default.")
                }
                "appBackground" -> {
                    VisualAssetManager.deleteAsset(prefsState.value.appBackgroundPath)
                    repo.prefs.setAppBackgroundPath("")
                    _uiMessage.emit("Background Aplikasi dikembalikan ke gradien tema.")
                }
            }
        }
    }

    fun updateDraftScore(phase: String, studentId: String, score: String, bayan: String) {
        val current = _draftScores.value.toMutableMap()
        val phaseMap = current[phase]?.toMutableMap() ?: mutableMapOf()
        phaseMap[studentId] = ExamScoreValue(score, bayan)
        current[phase] = phaseMap
        _draftScores.value = current
    }

    fun updateDraftCheck(phase: String, studentId: String, subject: String, checked: Boolean) {
        val current = _draftChecks.value.toMutableMap()
        val phaseMap = current[phase]?.toMutableMap() ?: mutableMapOf()
        val stuMap = (checksMap.value[phase]?.get(studentId) ?: emptyMap()).toMutableMap()
        stuMap[subject] = checked
        phaseMap[studentId] = stuMap
        current[phase] = phaseMap
        _draftChecks.value = current
    }

    fun markAllChecksTam(phase: String, student: StudentItem) {
        val subjects = taftisyCurriculum.value[student.type].orEmpty()
        val current = _draftChecks.value.toMutableMap()
        val phaseMap = current[phase]?.toMutableMap() ?: mutableMapOf()
        val stuMap = (checksMap.value[phase]?.get(student.id) ?: emptyMap()).toMutableMap()
        subjects.forEach { stuMap[it] = true }
        phaseMap[student.id] = stuMap
        current[phase] = phaseMap
        _draftChecks.value = current
    }

    fun savePenilaianBulk(phase: String, isTaftisy: Boolean, displayStudents: List<StudentItem>) {
        viewModelScope.launch {
            val savedIds = displayStudents.map { it.id }.toSet()
            val msg = if (isTaftisy) {
                val res = repo.saveTaftisyBulk(phase, displayStudents, checksMap.value[phase].orEmpty())
                val nextDrafts = _draftChecks.value.toMutableMap()
                val phaseMap = nextDrafts[phase]?.toMutableMap()
                if (phaseMap != null) {
                    savedIds.forEach { phaseMap.remove(it) }
                    if (phaseMap.isEmpty()) nextDrafts.remove(phase) else nextDrafts[phase] = phaseMap
                    _draftChecks.value = nextDrafts
                }
                res
            } else {
                val res = repo.saveMuhafadzohBulk(phase, displayStudents, scoresMap.value[phase].orEmpty())
                val nextDrafts = _draftScores.value.toMutableMap()
                val phaseMap = nextDrafts[phase]?.toMutableMap()
                if (phaseMap != null) {
                    savedIds.forEach { phaseMap.remove(it) }
                    if (phaseMap.isEmpty()) nextDrafts.remove(phase) else nextDrafts[phase] = phaseMap
                    _draftScores.value = nextDrafts
                }
                res
            }
            _uiMessage.emit(msg)
        }
    }

    fun postFeed(text: String, imageUri: String?) {
        val session = _activeSession.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val persistedImage = if (!imageUri.isNullOrBlank()) {
                runCatching {
                    val parsed = Uri.parse(imageUri)
                    if (parsed.scheme == "content" || parsed.scheme == "file") {
                        VisualAssetManager.savePickedImage(
                            appContext,
                            parsed,
                            "feed_${System.currentTimeMillis()}",
                            1280
                        )
                    } else {
                        imageUri
                    }
                }.getOrDefault(imageUri)
            } else {
                null
            }
            val msg = repo.postFeed(session.displayName, session.role, text, persistedImage)
            _uiMessage.emit(msg)
        }
    }

    fun toggleLike(post: FeedPostEntity) {
        val userName = _activeSession.value?.displayName ?: "Pengguna"
        viewModelScope.launch {
            repo.toggleLikeFeed(post, userName)
        }
    }

    fun addComment(post: FeedPostEntity, comment: String) {
        val userName = _activeSession.value?.displayName ?: "Pengguna"
        viewModelScope.launch {
            repo.addCommentFeed(post, userName, comment)
        }
    }

    fun importPdfTemplate(
        uri: Uri,
        name: String,
        category: String,
        numberPrefix: String,
        bodyPattern: String,
        reminderHours: Int,
        renderMode: String = com.example.domain.TemplateRenderMode.KOP_DAN_TTD_PDF
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val imported = PdfService.importPdfTemplate(appContext, uri, name)
                val id = "tpl_${System.currentTimeMillis()}"
                val entity = LetterTemplateEntity(
                    id = id,
                    name = imported.displayName,
                    category = category,
                    localPdfPath = imported.localPdfPath,
                    thumbnailPath = imported.thumbnailPath,
                    pageCount = imported.pageCount,
                    headerTitle = "Madrasah Diniyyah Al-Rifa'ie 2",
                    numberPrefix = numberPrefix.ifBlank { "01/PUMPAKTAB/MD-AR2" },
                    bodyPattern = bodyPattern.ifBlank {
                        "Assalamu'alaikum Wr. Wb.\n\nDengan hormat, kami sampaikan kepada {{nama_penerima}} perihal {{perihal}} pada tanggal {{tanggal}}.\n\nMohon segera ditindaklanjuti sesuai jadwal panitia PUMPAKTAB."
                    },
                    defaultReminderHours = reminderHours.coerceIn(1, 168)
                )
                val (autoHeaderFrac, autoFooterFrac) = PdfService.detectTemplateCropFractions(imported.localPdfPath)
                val layoutCfg = TemplateLayoutConfig(
                    templateId = id,
                    renderMode = renderMode,
                    headerHeightFraction = autoHeaderFrac,
                    footerHeightFraction = autoFooterFrac
                )
                repo.saveLetterTemplate(entity, layoutCfg)
                _uiMessage.emit(
                    "Template '${entity.name}' diunggah! Kop ${(autoHeaderFrac * 100).toInt()}% & TTD ${(autoFooterFrac * 100).toInt()}% otomatis disesuaikan."
                )
            }.onFailure {
                _uiMessage.emit(it.message ?: "Gagal mengimpor PDF template.")
            }
        }
    }

    fun updateLetterTemplate(template: LetterTemplateEntity, layoutConfig: TemplateLayoutConfig) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.saveLetterTemplate(template, layoutConfig.copy(templateId = template.id))
            _uiMessage.emit("Patokan template '${template.name}' berhasil diperbarui!")
        }
    }

    fun deleteTemplate(id: String) {
        viewModelScope.launch {
            repo.deleteLetterTemplate(id)
            _uiMessage.emit("Template surat dihapus.")
        }
    }

    fun createAndArchiveLetter(
        letterNumber: String,
        title: String,
        category: String,
        direction: String,
        template: LetterTemplateEntity?,
        recipientsInput: List<Triple<String, String, String>>, // name, role/class, contact
        bodyContent: String,
        dueInDays: Int,
        reminderIntervalHours: Int,
        formatConfig: LetterFormatConfig = LetterFormatConfig(),
        onPdfReady: (String, File) -> Unit = { _, _ -> }
    ) {
        val sender = _activeSession.value?.displayName ?: "Panitia PUMPAKTAB"
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val dueMillis = now + (dueInDays.coerceAtLeast(1) * 24L * 3600_000L)
            val letterId = "srt_${UUID.randomUUID().toString().take(8)}"
            val recipientNames = recipientsInput.map { it.first }
            val layoutCfg = template?.id?.let { templateConfigs.value[it] }

            val generatedFile = runCatching {
                PdfService.generateOfficialLetterPdf(
                    context = appContext,
                    letterNumber = letterNumber,
                    title = title,
                    category = category,
                    sender = sender,
                    recipients = recipientNames,
                    bodyContent = bodyContent,
                    dueDateMillis = dueMillis,
                    templatePdfPath = template?.localPdfPath,
                    blangkoLogoPath = prefsState.value.blangkoLogoPath,
                    layoutConfig = layoutCfg,
                    formatConfig = formatConfig
                )
            }.getOrNull()

            val archive = LetterArchiveEntity(
                id = letterId,
                letterNumber = letterNumber,
                title = title,
                category = category,
                direction = direction,
                templateId = template?.id,
                sender = sender,
                recipientsSummary = recipientNames.joinToString(", "),
                bodyContent = bodyContent,
                attachmentPdfPath = template?.localPdfPath,
                generatedPdfPath = generatedFile?.absolutePath,
                status = if (recipientsInput.isEmpty()) "Arsip" else "Menunggu Konfirmasi",
                dueDateMillis = dueMillis,
                reminderIntervalHours = reminderIntervalHours
            )

            val firstReminderAt = now + (reminderIntervalHours.coerceAtLeast(1) * 3600_000L)
            val reminders = recipientsInput.map { (name, roleOrClass, contact) ->
                RecipientReminderEntity(
                    id = "rem_${UUID.randomUUID().toString().take(8)}",
                    letterId = letterId,
                    letterNumber = letterNumber,
                    letterTitle = title,
                    recipientName = name,
                    recipientRoleOrClass = roleOrClass,
                    recipientContact = contact,
                    acknowledged = false,
                    nextReminderAt = firstReminderAt,
                    dueDateMillis = dueMillis
                )
            }
            repo.saveLetterWithReminders(archive, reminders)
            if (generatedFile != null && generatedFile.exists()) {
                launch(Dispatchers.Main) {
                    onPdfReady(title, generatedFile)
                }
            }
            _uiMessage.emit("Surat '$letterNumber' diarsipkan & PDF otomatis dibuat!")
        }
    }

    fun acknowledgeRecipient(reminder: RecipientReminderEntity) {
        viewModelScope.launch {
            repo.acknowledgeRecipient(reminder)
            _uiMessage.emit("${reminder.recipientName} ditandai sudah menerima & mengonfirmasi.")
        }
    }

    fun sendManualReminder(reminder: RecipientReminderEntity) {
        viewModelScope.launch {
            repo.triggerManualReminder(reminder)
            _uiMessage.emit("Pengingat dikirim untuk ${reminder.recipientName}.")
        }
    }

    fun markNotificationsRead() {
        viewModelScope.launch {
            repo.markAllNotificationsRead()
        }
    }

    fun toggleMenuAccess(role: String, menuId: String) {
        viewModelScope.launch {
            val currentMap = menuAccess.value.toMutableMap()
            val roleMenus = currentMap[role]?.toMutableList() ?: mutableListOf()
            if (roleMenus.contains(menuId)) {
                if (roleMenus.size > 1) roleMenus.remove(menuId)
            } else {
                roleMenus.add(menuId)
            }
            currentMap[role] = roleMenus
            val obj = JSONObject()
            currentMap.forEach { (r, list) ->
                obj.put(r, JSONArray(list))
            }
            repo.updateRoleMenuAccess(obj.toString())
        }
    }

    fun updateLoadingText(text: String) {
        viewModelScope.launch {
            repo.updateLoadingText(text)
            _uiMessage.emit("Teks loading diperbarui.")
        }
    }

    fun resetRolePassword(role: String, newPwd: String) {
        viewModelScope.launch {
            val msg = repo.resetRolePassword(role, newPwd)
            _uiMessage.emit(msg)
        }
    }

    fun exportBlangkoPdf(
        title: String,
        subtitle: String,
        studentsList: List<StudentItem>,
        isTaftisy: Boolean,
        phase: String,
        onReady: (File) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val file = PdfService.generateBlangkoPdf(
                    context = appContext,
                    title = title,
                    subtitle = subtitle,
                    students = studentsList,
                    isTaftisy = isTaftisy,
                    phase = phase,
                    scoresMap = scoresMap.value,
                    checksMap = checksMap.value,
                    blangkoLogoPath = prefsState.value.blangkoLogoPath,
                    taftisyCurriculum = taftisyCurriculum.value
                )
                launch(Dispatchers.Main) {
                    onReady(file)
                }
                _uiMessage.emit("PDF Blangko berhasil dibuat: ${file.name}")
            }.onFailure {
                _uiMessage.emit("Gagal membuat PDF: ${it.message}")
            }
        }
    }

    fun exportDataSantriPdf(
        phaseLabel: String,
        gender: String,
        classFilter: String,
        rows: List<DataSantriPdfRow>,
        onReady: (File) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val file = PdfService.generateDataSantriPdf(
                    context = appContext,
                    phaseLabel = phaseLabel,
                    gender = gender,
                    classFilter = classFilter,
                    rows = rows,
                    blangkoLogoPath = prefsState.value.blangkoLogoPath
                )
                launch(Dispatchers.Main) { onReady(file) }
            }.onFailure {
                _uiMessage.emit("Gagal membuat PDF Data: ${it.message}")
            }
        }
    }

    fun exportKartuPdf(targetStudents: List<StudentItem>, onReady: (File) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val file = PdfService.generateKartuPumpaktabPdf(
                    context = appContext,
                    students = targetStudents,
                    scoresMap = scoresMap.value,
                    checksMap = checksMap.value,
                    blangkoLogoPath = prefsState.value.blangkoLogoPath,
                    taftisyCurriculum = taftisyCurriculum.value
                )
                launch(Dispatchers.Main) { onReady(file) }
            }.onFailure {
                _uiMessage.emit("Gagal mencetak Kartu PDF: ${it.message}")
            }
        }
    }

    // --- Operasional: Batasan, Jadwal, Petugas, Absensi, Juknis ---

    fun saveMuhafadzohLimit(
        tingkatan: String,
        semester: String,
        nadhom: String,
        r: String,
        m: String,
        j: String
    ) {
        viewModelScope.launch {
            val sent = repo.saveMuhafadzohLimit(
                tingkatan = tingkatan,
                semester = semester,
                limit = CurriculumData.MemorizationLimit(
                    nadhom = nadhom.trim(),
                    r = r.trim(),
                    m = m.trim(),
                    j = j.trim()
                )
            )
            _uiMessage.emit(
                if (sent) "Batasan Muhafadzoh $tingkatan (Smt $semester) disimpan & disinkronkan!"
                else "Batasan Muhafadzoh disimpan offline, siap dikirim saat online."
            )
        }
    }

    fun deleteMuhafadzohLimit(tingkatan: String, semester: String) {
        viewModelScope.launch {
            repo.deleteMuhafadzohLimit(tingkatan, semester)
            _uiMessage.emit("Batasan Muhafadzoh $tingkatan (Smt $semester) dihapus.")
        }
    }

    fun resetMuhafadzohLimits() {
        viewModelScope.launch {
            repo.resetMuhafadzohLimits()
            _uiMessage.emit("Batasan Muhafadzoh dikembalikan ke standar awal.")
        }
    }

    fun saveTaftisyCurriculum(angkatan: String, books: List<String>) {
        viewModelScope.launch {
            val sent = repo.saveTaftisyCurriculum(angkatan, books)
            _uiMessage.emit(
                if (sent) "Batasan Taftisy Angkatan $angkatan disimpan & disinkronkan!"
                else "Batasan Taftisy disimpan offline, siap dikirim saat online."
            )
        }
    }

    fun deleteTaftisyCurriculum(angkatan: String) {
        viewModelScope.launch {
            repo.deleteTaftisyCurriculum(angkatan)
            _uiMessage.emit("Batasan Taftisy Angkatan $angkatan dihapus.")
        }
    }

    fun resetTaftisyCurriculum() {
        viewModelScope.launch {
            repo.resetTaftisyCurriculum()
            _uiMessage.emit("Batasan Taftisy dikembalikan ke standar awal.")
        }
    }

    fun saveExamSchedule(item: ExamScheduleItem) {
        viewModelScope.launch {
            val sent = repo.saveExamSchedule(item.copy(updatedAt = System.currentTimeMillis()))
            _uiMessage.emit(
                if (sent) "Jadwal '${item.title}' disimpan & disinkronkan!"
                else "Jadwal disimpan offline & masuk antrean sinkronisasi."
            )
        }
    }

    fun deleteExamSchedule(id: String) {
        viewModelScope.launch {
            repo.deleteExamSchedule(id)
            _uiMessage.emit("Jadwal ujian dihapus.")
        }
    }

    fun saveExaminerAssignment(item: ExaminerAssignment) {
        viewModelScope.launch {
            val sent = repo.saveExaminerAssignment(item.copy(updatedAt = System.currentTimeMillis()))
            _uiMessage.emit(
                if (sent) "Penugasan ${item.dutyRole} (${item.officerName}) disinkronkan!"
                else "Penugasan disimpan offline & akan disinkronkan."
            )
        }
    }

    fun deleteExaminerAssignment(id: String) {
        viewModelScope.launch {
            repo.deleteExaminerAssignment(id)
            _uiMessage.emit("Penugasan petugas dihapus.")
        }
    }

    fun saveAttendanceTimePolicy(policy: AttendanceTimePolicy) {
        val role = _activeSession.value?.role.orEmpty()
        if (!role.equals("Admin", ignoreCase = true)) {
            viewModelScope.launch {
                _uiMessage.emit("Hanya Admin yang dapat mengubah batas waktu telat.")
            }
            return
        }
        viewModelScope.launch {
            val normalized = AttendanceTimePolicy(
                autoDetectLate = policy.autoDetectLate,
                studentLateCutoff = OperationalAnalyticsEngine.normalizeCutoffTime(policy.studentLateCutoff, "07:30"),
                officerLateCutoff = OperationalAnalyticsEngine.normalizeCutoffTime(policy.officerLateCutoff, "07:15")
            )
            val sent = repo.saveAttendanceTimePolicy(normalized)
            val statusTxt = if (normalized.autoDetectLate) {
                val syncTag = if (sent) "tersinkron ke Sheets" else "disimpan offline"
                "Batas telat aktif ($syncTag): Santri ${normalized.studentLateCutoff} • Petugas ${normalized.officerLateCutoff}"
            } else {
                if (sent) "Deteksi telat otomatis dinonaktifkan & disinkronkan."
                else "Deteksi telat otomatis dinonaktifkan (offline)."
            }
            _uiMessage.emit(statusTxt)
        }
    }

    fun recordOfficerAttendance(
        assignment: ExaminerAssignment,
        sessionDate: String,
        status: String,
        substituteName: String,
        notes: String,
        scanTimeText: String = "",
        lateMinutes: Int = 0
    ) {
        val recorder = _activeSession.value?.displayName ?: "Panitia"
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val resolvedTime = scanTimeText.trim().ifBlank {
                if (status.equals("Hadir", true) || status.equals("Telat", true)) {
                    java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale("id", "ID")).format(java.util.Date(now))
                } else ""
            }
            val cleanDate = sessionDate.trim()
            val stableId = "abs_${assignment.id}_${cleanDate.replace(Regex("[^A-Za-z0-9]"), "_")}"
            val record = OfficerAttendanceRecord(
                id = stableId,
                assignmentId = assignment.id,
                officerName = assignment.officerName,
                dutyRole = assignment.dutyRole,
                phase = assignment.phase,
                classOrRegu = assignment.classOrRegu,
                sessionDate = cleanDate,
                dayName = assignment.dayName,
                timeRange = assignment.timeRange,
                status = status,
                substituteName = substituteName.trim(),
                notes = notes.trim(),
                scanTimeText = resolvedTime,
                lateMinutes = lateMinutes.coerceAtLeast(0),
                recordedBy = recorder,
                recordedAt = now
            )
            val sent = repo.saveOfficerAttendance(record)
            _uiMessage.emit(
                if (sent) "Absensi ${assignment.officerName}: $status tercatat & tersinkron!"
                else "Absensi ${assignment.officerName}: $status disimpan offline."
            )
        }
    }

    fun markAllOfficersPresent(assignments: List<ExaminerAssignment>, sessionDate: String) {
        val recorder = _activeSession.value?.displayName ?: "Panitia"
        viewModelScope.launch {
            val sent = repo.markAllOfficersPresent(assignments, sessionDate.trim(), recorder)
            _uiMessage.emit(
                if (sent) "${assignments.size} petugas ditandai Hadir & disinkronkan!"
                else "${assignments.size} petugas ditandai Hadir (offline)."
            )
        }
    }

    fun uploadJuknisPdf(
        uri: Uri,
        title: String,
        category: String,
        phase: String,
        description: String,
        originalFileName: String
    ) {
        val uploader = _activeSession.value?.displayName ?: "Panitia"
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val (localPath, sizeBytes, pageCount) = PdfService.importJuknisPdf(
                    appContext,
                    uri,
                    originalFileName
                )
                val doc = JuknisDocument(
                    id = "juk_${System.currentTimeMillis()}",
                    title = title.trim().ifBlank { originalFileName.removeSuffix(".pdf") },
                    category = category,
                    phase = phase,
                    description = description.trim(),
                    fileName = originalFileName.ifBlank { "juknis.pdf" },
                    fileSizeBytes = sizeBytes,
                    pageCount = pageCount,
                    localPdfPath = localPath,
                    driveUrl = "",
                    uploadedBy = uploader,
                    uploadedAt = System.currentTimeMillis()
                )
                val sent = repo.saveJuknisDocument(doc)
                val uploaderRole = _activeSession.value?.role ?: "Panitia"
                val feedBody = buildString {
                    append("📘 Dokumen Juknis Diunggah: ${doc.title}")
                    append("\n• Kategori: ${doc.category} • Fase: ${doc.phase.replaceFirstChar { it.uppercase() }}")
                    append("\n• Berkas: ${doc.fileName} (${doc.pageCount} halaman)")
                    if (doc.description.isNotBlank()) {
                        append("\n• Catatan: ${doc.description}")
                    }
                    append("\nBuka menu Agenda → tab Juknis untuk membaca atau mengunduh PDF.")
                }
                repo.postFeed(uploader, uploaderRole, feedBody, null)
                _uiMessage.emit(
                    if (sent) "Dokumen '${doc.title}' diunggah ke Drive & otomatis diposting ke Feed!"
                    else "Dokumen '${doc.title}' tersimpan offline & diposting ke Feed lokal."
                )
            }.onFailure {
                _uiMessage.emit("Gagal mengimpor PDF Juknis: ${it.message}")
            }
        }
    }

    fun deleteJuknisDocument(doc: JuknisDocument) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteJuknisDocument(doc)
            _uiMessage.emit("Dokumen '${doc.title}' dihapus.")
        }
    }

    fun openOrDownloadJuknis(doc: JuknisDocument, onFileReady: (File) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiMessage.emit("Menyiapkan dokumen '${doc.title}'...")
            val res = repo.ensureJuknisLocalFile(doc)
            res.onSuccess { file ->
                launch(Dispatchers.Main) { onFileReady(file) }
            }.onFailure { err ->
                _uiMessage.emit(err.message ?: "Gagal membuka dokumen PDF.")
            }
        }
    }

    fun exportAttendanceRecapPdf(phaseFilter: String, roleFilter: String, onReady: (File) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val filteredRecaps = OperationalAnalyticsEngine.computeAttendanceRecaps(
                    assignments = examinerAssignments.value,
                    records = officerAttendance.value,
                    phaseFilter = phaseFilter,
                    roleFilter = roleFilter
                )
                val policy = attendanceTimePolicy.value
                val file = PdfService.generateAttendanceRecapPdf(
                    context = appContext,
                    title = "Rekap Kehadiran Penyimak, Korektor & Badal",
                    subtitle = "Fase: $phaseFilter • Peran: $roleFilter • Batas Telat: ${policy.officerLateCutoff}",
                    recaps = filteredRecaps,
                    records = officerAttendance.value,
                    blangkoLogoPath = prefsState.value.blangkoLogoPath
                )
                launch(Dispatchers.Main) { onReady(file) }
                _uiMessage.emit("PDF Rekap Kehadiran siap: ${file.name}")
            }.onFailure {
                _uiMessage.emit("Gagal membuat PDF Rekap: ${it.message}")
            }
        }
    }

    fun exportOfficerQrCardsPdf(assignments: List<ExaminerAssignment>, onReady: (File) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val file = PdfService.generateOfficerQrCardsPdf(
                    context = appContext,
                    assignments = assignments,
                    blangkoLogoPath = prefsState.value.blangkoLogoPath
                )
                launch(Dispatchers.Main) { onReady(file) }
                _uiMessage.emit("PDF Kartu QR Petugas siap (${assignments.size} kartu)")
            }.onFailure {
                _uiMessage.emit("Gagal membuat PDF Kartu QR: ${it.message}")
            }
        }
    }

    fun recordStudentAttendance(
        student: StudentItem,
        sessionDate: String,
        phase: String,
        status: String,
        notes: String = "",
        scanTimeText: String = "",
        lateMinutes: Int = 0
    ) {
        recordStudentAttendanceBatch(
            targetStudents = listOf(student),
            sessionDate = sessionDate,
            phase = phase,
            status = status,
            notes = notes,
            scanTimeText = scanTimeText,
            lateMinutes = lateMinutes,
            emitToast = true
        )
    }

    fun recordStudentAttendanceBatch(
        targetStudents: List<StudentItem>,
        sessionDate: String,
        phase: String,
        status: String,
        notes: String = "",
        scanTimeText: String = "",
        lateMinutes: Int = 0,
        emitToast: Boolean = false
    ) {
        if (targetStudents.isEmpty()) return
        val recorder = _activeSession.value?.displayName ?: "Panitia"
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val resolvedTime = scanTimeText.trim().ifBlank {
                if (status.equals("Hadir", true) || status.equals("Telat", true)) {
                    java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale("id", "ID")).format(java.util.Date(now))
                } else ""
            }
            val cleanDate = sessionDate.trim()
            val cleanPhase = phase.trim()
            val dateSlug = cleanDate.replace(Regex("[^A-Za-z0-9]"), "_")
            val records = targetStudents.map { st ->
                StudentAttendanceRecord(
                    id = "abs_s_${st.id}_${cleanPhase}_$dateSlug",
                    studentId = st.id,
                    studentName = st.name,
                    classId = st.classId,
                    gender = st.gender,
                    sessionDate = cleanDate,
                    phase = cleanPhase,
                    status = status,
                    notes = notes.trim(),
                    scanTimeText = resolvedTime,
                    lateMinutes = lateMinutes.coerceAtLeast(0),
                    recordedBy = recorder,
                    recordedAt = now
                )
            }
            val sent = repo.saveStudentAttendanceBatch(records)
            if (emitToast) {
                val syncTag = if (sent) "tersinkron" else "offline"
                val label = if (targetStudents.size == 1) {
                    "Absensi ${targetStudents.first().name}: $status tercatat ($syncTag)!"
                } else {
                    "${targetStudents.size} santri tercatat $status ($syncTag)!"
                }
                _uiMessage.emit(label)
            }
        }
    }

    fun markAllStudentsPresent(targetStudents: List<StudentItem>, sessionDate: String, phase: String) {
        val recorder = _activeSession.value?.displayName ?: "Panitia"
        viewModelScope.launch {
            val sent = repo.markAllStudentsPresent(targetStudents, sessionDate, phase, recorder)
            _uiMessage.emit(
                if (sent) "${targetStudents.size} santri ditandai Hadir & disinkronkan!"
                else "${targetStudents.size} santri ditandai Hadir (offline)."
            )
        }
    }

    fun exportStudentBarcodeCardsPdf(targetStudents: List<StudentItem>, onReady: (File) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val file = PdfService.generateStudentBarcodeCardsPdf(
                    context = appContext,
                    students = targetStudents,
                    blangkoLogoPath = prefsState.value.blangkoLogoPath
                )
                launch(Dispatchers.Main) { onReady(file) }
                _uiMessage.emit("PDF Kartu Barcode Santri siap (${targetStudents.size} kartu)")
            }.onFailure {
                _uiMessage.emit("Gagal membuat PDF Kartu Barcode Santri: ${it.message}")
            }
        }
    }

    fun exportStudentAttendanceRecapPdf(
        phaseFilter: String,
        classFilter: String,
        genderFilter: String,
        onReady: (File) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val recaps = OperationalAnalyticsEngine.computeStudentAttendanceRecaps(
                    students = students.value,
                    records = studentAttendance.value,
                    phaseFilter = phaseFilter,
                    classFilter = classFilter,
                    genderFilter = genderFilter
                )
                val policy = attendanceTimePolicy.value
                val file = PdfService.generateStudentAttendanceRecapPdf(
                    context = appContext,
                    title = "Rekap Kehadiran Santri PUMPAKTAB",
                    subtitle = "Fase: $phaseFilter • Kelas: $classFilter • Gender: $genderFilter • Batas Telat: ${policy.studentLateCutoff}",
                    recaps = recaps,
                    blangkoLogoPath = prefsState.value.blangkoLogoPath
                )
                launch(Dispatchers.Main) { onReady(file) }
                _uiMessage.emit("PDF Rekap Absensi Santri siap: ${file.name}")
            }.onFailure {
                _uiMessage.emit("Gagal membuat PDF Rekap Santri: ${it.message}")
            }
        }
    }

    // --- Keuangan PUMPAKTAB ---

    fun saveFinanceTransaction(item: FinanceTransaction) {
        val recorder = _activeSession.value?.displayName ?: "Panitia"
        viewModelScope.launch {
            val clean = item.copy(
                title = item.title.trim(),
                personInCharge = item.personInCharge.trim(),
                notes = item.notes.trim(),
                receiptRef = item.receiptRef.trim(),
                recordedBy = item.recordedBy.ifBlank { recorder },
                updatedAt = System.currentTimeMillis()
            )
            val sent = repo.saveFinanceTransaction(clean)
            _uiMessage.emit(
                if (sent) "Transaksi '${clean.title}' dicatat & disinkronkan!"
                else "Transaksi '${clean.title}' disimpan offline & siap disinkronkan."
            )
        }
    }

    fun deleteFinanceTransaction(id: String) {
        viewModelScope.launch {
            repo.deleteFinanceTransaction(id)
            _uiMessage.emit("Transaksi keuangan dihapus.")
        }
    }

    fun exportFinanceReportPdf(
        filterLabel: String,
        transactions: List<FinanceTransaction>,
        onReady: (File) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val summary = FinanceAnalyticsEngine.computeSummary(transactions)
                val file = PdfService.generateFinanceReportPdf(
                    context = appContext,
                    title = "Laporan Keuangan Panitia PUMPAKTAB",
                    filterLabel = filterLabel,
                    summary = summary,
                    transactions = transactions,
                    blangkoLogoPath = prefsState.value.blangkoLogoPath
                )
                launch(Dispatchers.Main) { onReady(file) }
                _uiMessage.emit("Laporan Keuangan PDF siap: ${file.name}")
            }.onFailure {
                _uiMessage.emit("Gagal membuat PDF Keuangan: ${it.message}")
            }
        }
    }

    fun isKeystoreEncryptionActive(): Boolean = SecurityManager.isKeystoreBacked()

    private fun parseChecksJson(json: String): Map<String, Boolean> {
        if (json.isBlank() || json == "{}") return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            val result = mutableMapOf<String, Boolean>()
            obj.keys().forEach { k -> result[k] = obj.optBoolean(k, false) }
            result
        }.getOrDefault(emptyMap())
    }

    private fun parseMenuAccess(json: String): Map<String, List<String>> {
        if (json.isBlank()) return CurriculumData.DEFAULT_MENU_ACCESS
        return runCatching {
            val obj = JSONObject(json)
            val mapOld = mapOf(
                "dashboard" to "dash",
                "penilaian" to "nilai",
                "berita" to "feed",
                "settings" to "set",
                "data" to "data"
            )
            val hasAgendaKey = json.contains("\"agenda\"")
            val hasKeuanganKey = json.contains("\"keuangan\"")
            val result = mutableMapOf<String, List<String>>()
            obj.keys().forEach { role ->
                val arr = obj.optJSONArray(role) ?: return@forEach
                val list = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i)
                    list.add(mapOld[item] ?: item)
                }
                if (!list.contains("surat") && (role == "Admin" || role == "Panitia" || role == "Wali Kelas")) {
                    list.add("surat")
                }
                if (!hasAgendaKey && !list.contains("agenda")) {
                    list.add("agenda")
                }
                if (!hasKeuanganKey && !list.contains("keuangan") && (role == "Admin" || role == "Panitia")) {
                    list.add("keuangan")
                }
                result[role] = list.distinct()
            }
            if (result.isEmpty()) CurriculumData.DEFAULT_MENU_ACCESS else result
        }.getOrDefault(CurriculumData.DEFAULT_MENU_ACCESS)
    }

    private fun resolvePhotoPath(accountKey: String?, prefs: UserPrefsState): String {
        if (!accountKey.isNullOrBlank()) {
            val mapPath = runCatching {
                JSONObject(prefs.userProfilePhotosJson).optString(accountKey, "")
            }.getOrDefault("")
            if (mapPath.isNotBlank() && (mapPath.startsWith("http") || File(mapPath).exists())) {
                return mapPath
            }
        }
        return prefs.profilePhotoPath.takeIf { it.isNotBlank() && (it.startsWith("http") || File(it).exists()) } ?: ""
    }
}
