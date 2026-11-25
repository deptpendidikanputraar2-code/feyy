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
import com.example.domain.CurriculumData
import com.example.domain.ExamScoreValue
import com.example.domain.StudentItem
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

    private val _activeSession = MutableStateFlow<ActiveUserSession?>(null)
    val activeSession: StateFlow<ActiveUserSession?> = _activeSession.asStateFlow()

    val currentUserPhotoPath: StateFlow<String> = combine(activeSession, prefsState) { session, prefs ->
        resolvePhotoPath(session?.accountKey, prefs)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, "")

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

    fun clearAuthError() {
        _authError.value = null
    }

    fun signIn(accountOrRole: String, password: String) {
        viewModelScope.launch {
            _isAuthBusy.value = true
            _authError.value = null
            val res = repo.authenticateUser(accountOrRole, password)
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
                            repo.prefs.setUserProfilePhoto(session.accountKey, path)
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
                        repo.prefs.setUserProfilePhoto(session.accountKey, "")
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
        val subjects = CurriculumData.CURRICULUM[student.type].orEmpty()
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
            val msg = if (isTaftisy) {
                repo.saveTaftisyBulk(phase, displayStudents, checksMap.value[phase].orEmpty())
            } else {
                repo.saveMuhafadzohBulk(phase, displayStudents, scoresMap.value[phase].orEmpty())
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
        reminderHours: Int
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val imported = PdfService.importPdfTemplate(appContext, uri, name)
                val entity = LetterTemplateEntity(
                    id = "tpl_${System.currentTimeMillis()}",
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
                repo.saveLetterTemplate(entity)
                _uiMessage.emit("Template PDF '${entity.name}' berhasil diunggah & dijadikan patokan!")
            }.onFailure {
                _uiMessage.emit(it.message ?: "Gagal mengimpor PDF template.")
            }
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
        reminderIntervalHours: Int
    ) {
        val sender = _activeSession.value?.displayName ?: "Panitia PUMPAKTAB"
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val dueMillis = now + (dueInDays.coerceAtLeast(1) * 24L * 3600_000L)
            val letterId = "srt_${UUID.randomUUID().toString().take(8)}"
            val recipientNames = recipientsInput.map { it.first }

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
                    blangkoLogoPath = prefsState.value.blangkoLogoPath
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
                    blangkoLogoPath = prefsState.value.blangkoLogoPath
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
                    blangkoLogoPath = prefsState.value.blangkoLogoPath
                )
                launch(Dispatchers.Main) { onReady(file) }
            }.onFailure {
                _uiMessage.emit("Gagal mencetak Kartu PDF: ${it.message}")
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
            if (mapPath.isNotBlank() && File(mapPath).exists()) {
                return mapPath
            }
        }
        return prefs.profilePhotoPath.takeIf { it.isNotBlank() && File(it).exists() } ?: ""
    }
}
