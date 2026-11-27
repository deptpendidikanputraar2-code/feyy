package com.example.data.remote

import com.example.domain.CurriculumData
import com.example.domain.ExamScheduleItem
import com.example.domain.ExaminerAssignment
import com.example.domain.FinanceTransaction
import com.example.domain.JuknisDocument
import com.example.domain.OfficerAttendanceRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class RemoteAppData(
    val students: List<RemoteStudent>,
    val scores: Map<String, Map<String, Pair<String, String>>>, // phase -> studentId -> (score, bayan)
    val checks: Map<String, Map<String, Map<String, Boolean>>>, // phase -> studentId -> subject -> bool
    val users: Map<String, String>, // role -> password
    val feedPosts: List<RemoteFeedPost>,
    val settings: Map<String, String>,
    val userProfiles: List<RemoteUserProfile> = emptyList(),
    val suratList: List<RemoteSurat> = emptyList(),
    val reminders: List<RemoteSuratReminder> = emptyList(),
    val jadwalUjian: List<ExamScheduleItem> = emptyList(),
    val petugasUjian: List<ExaminerAssignment> = emptyList(),
    val absensiPetugas: List<OfficerAttendanceRecord> = emptyList(),
    val juknisList: List<JuknisDocument> = emptyList(),
    val keuanganList: List<FinanceTransaction> = emptyList()
)

data class RemoteStudent(
    val id: String,
    val name: String,
    val classId: String,
    val type: String,
    val gender: String
)

data class RemoteFeedPost(
    val id: String,
    val authorName: String,
    val authorRole: String,
    val time: String,
    val text: String,
    val imageUrl: String?,
    val likesJson: String,
    val commentsJson: String
)

data class RemoteUserProfile(
    val accountKey: String,
    val displayName: String,
    val role: String,
    val photoUrl: String,
    val updatedAt: Long
)

data class RemoteSurat(
    val id: String,
    val letterNumber: String,
    val title: String,
    val category: String,
    val direction: String,
    val sender: String,
    val recipients: String,
    val bodyContent: String,
    val status: String,
    val dueDateMillis: Long,
    val reminderIntervalHours: Int,
    val createdAt: Long
)

data class RemoteSuratReminder(
    val id: String,
    val letterId: String,
    val letterNumber: String,
    val letterTitle: String,
    val recipientName: String,
    val recipientRoleOrClass: String,
    val recipientContact: String,
    val acknowledged: Boolean,
    val acknowledgedAt: Long?,
    val nextReminderAt: Long,
    val reminderCount: Int,
    val dueDateMillis: Long?
)

object AppsScriptClient {
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    suspend fun fetchAppData(): Result<RemoteAppData> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("${CurriculumData.APPS_SCRIPT_URL}?action=getData&sheetId=${CurriculumData.GOOGLE_SHEET_ID}&t=${System.currentTimeMillis()}")
                .header("Cache-Control", "no-cache")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty().trim()
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}: Gagal menghubungi Google Apps Script.")
                }
                if (!body.startsWith("{")) {
                    error("Respons server bukan JSON valid (pastikan Web App Apps Script dapat diakses 'Anyone').")
                }
                val root = JSONObject(body)
                parseRemoteAppData(root)
            }
        }
    }

    suspend fun pingGoogleSheet(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://docs.google.com/spreadsheets/d/${CurriculumData.GOOGLE_SHEET_ID}/gviz/tq?tqx=out:json"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun uploadImageToDrive(base64DataUri: String, filename: String): Result<String> {
        val payload = JSONObject().apply {
            put("base64", base64DataUri)
            put("filename", filename)
        }.toString()
        return postAction("uploadImageToDrive", payload).mapCatching { rawUrl ->
            val clean = rawUrl.trim().trim('"')
            if (clean.isBlank() || clean.startsWith("Error:", ignoreCase = true)) {
                error(clean.ifBlank { "Upload foto ke Drive gagal" })
            }
            clean
        }
    }

    suspend fun uploadFileToDrive(base64DataUri: String, filename: String): Result<String> {
        val payload = JSONObject().apply {
            put("base64", base64DataUri)
            put("filename", filename)
        }.toString()
        return postAction("uploadFileToDrive", payload).mapCatching { rawUrl ->
            val clean = rawUrl.trim().trim('"')
            if (clean.isBlank() || clean.startsWith("Error:", ignoreCase = true)) {
                error(clean.ifBlank { "Upload berkas PDF ke Drive gagal" })
            }
            clean
        }
    }

    suspend fun downloadFileToPath(url: String, destFile: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}: Gagal mengunduh dokumen PDF.")
                val body = response.body ?: error("Respons unduhan kosong.")
                destFile.parentFile?.mkdirs()
                body.byteStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                    }
                }
            }
            if (!destFile.exists() || destFile.length() == 0L) {
                error("File PDF hasil unduhan kosong.")
            }
            destFile
        }
    }

    suspend fun postAction(action: String, payloadJson: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payloadElement: Any = when {
                payloadJson.trim().startsWith("[") -> JSONArray(payloadJson)
                payloadJson.trim().startsWith("{") -> JSONObject(payloadJson)
                else -> payloadJson
            }
            val envelope = JSONObject().apply {
                put("action", action)
                put("sheetId", CurriculumData.GOOGLE_SHEET_ID)
                put("payload", payloadElement)
            }
            val request = Request.Builder()
                .url(CurriculumData.APPS_SCRIPT_URL)
                .post(envelope.toString().toRequestBody(JSON_MEDIA))
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty().trim()
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}: Gagal mengirim aksi $action")
                }
                if (!raw.startsWith("{")) {
                    error("Server Apps Script mengembalikan halaman non-JSON untuk aksi $action.")
                }
                val parsed = JSONObject(raw)
                if (!parsed.optBoolean("success", false)) {
                    val errMsg = parsed.optString("error", "Aksi $action ditolak server.")
                    error(errMsg)
                }
                parsed.opt("data")?.toString().orEmpty()
            }
        }
    }

    internal fun parseRemoteAppData(root: JSONObject): RemoteAppData {
        val dataObj = if (root.has("data") && root.optJSONObject("data") != null && !root.has("students")) {
            root.optJSONObject("data") ?: root
        } else {
            root
        }

        // Students
        val studentsList = mutableListOf<RemoteStudent>()
        val studentsArr = dataObj.optJSONArray("students")
        if (studentsArr != null) {
            for (i in 0 until studentsArr.length()) {
                val obj = studentsArr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { continue }
                studentsList.add(
                    RemoteStudent(
                        id = id,
                        name = obj.optString("name", "-"),
                        classId = obj.optString("classId", "-"),
                        type = obj.optString("type", "1"),
                        gender = obj.optString("gender", "Putra")
                    )
                )
            }
        }

        // Exam Data (case-insensitive phase keys for robustness with manual sheet edits)
        val scoresMap = mutableMapOf<String, MutableMap<String, Pair<String, String>>>()
        val checksMap = mutableMapOf<String, MutableMap<String, Map<String, Boolean>>>()
        val examObj = dataObj.optJSONObject("examData")
        val examKeyLookup = mutableMapOf<String, String>()
        examObj?.keys()?.forEach { rawKey ->
            examKeyLookup[rawKey.trim().lowercase()] = rawKey
        }
        listOf("pra", "utama", "remidi").forEach { phase ->
            val pScores = mutableMapOf<String, Pair<String, String>>()
            val pChecks = mutableMapOf<String, Map<String, Boolean>>()
            val resolvedKey = examKeyLookup[phase] ?: phase
            val phaseObj = examObj?.optJSONObject(resolvedKey)
            val scoresObj = phaseObj?.optJSONObject("scores")
            scoresObj?.keys()?.forEach { rawStudentId ->
                val studentId = rawStudentId.trim()
                val scObj = scoresObj.optJSONObject(rawStudentId)
                if (scObj != null && studentId.isNotBlank()) {
                    val sc = scObj.optString("score", "").trim()
                    val bay = scObj.optString("bayan", "").trim()
                    pScores[studentId] = sc to bay
                }
            }
            val checksObj = phaseObj?.optJSONObject("checks")
            checksObj?.keys()?.forEach { rawStudentId ->
                val studentId = rawStudentId.trim()
                val stuChecksObj = checksObj.optJSONObject(rawStudentId)
                if (stuChecksObj != null && studentId.isNotBlank()) {
                    val m = mutableMapOf<String, Boolean>()
                    stuChecksObj.keys().forEach { sub ->
                        m[sub] = stuChecksObj.optBoolean(sub, false)
                    }
                    pChecks[studentId] = m
                }
            }
            scoresMap[phase] = pScores
            checksMap[phase] = pChecks
        }

        // Users
        val usersMap = mutableMapOf<String, String>()
        val usersObj = dataObj.optJSONObject("users")
        usersObj?.keys()?.forEach { key ->
            val pwd = usersObj.optString(key, "")
            if (pwd.isNotBlank()) usersMap[key] = pwd
        }

        // Feed
        val feedList = mutableListOf<RemoteFeedPost>()
        val feedArr = dataObj.optJSONArray("feedData")
        if (feedArr != null) {
            for (i in 0 until feedArr.length()) {
                val postObj = feedArr.optJSONObject(i) ?: continue
                val id = postObj.optString("id").ifBlank { "feed_$i" }
                val rawImg = postObj.optString("imageUrl", "")
                feedList.add(
                    RemoteFeedPost(
                        id = id,
                        authorName = postObj.optString("authorName", postObj.optString("authorRole", "Panitia")),
                        authorRole = postObj.optString("authorRole", "Panitia"),
                        time = postObj.optString("time", "Baru saja"),
                        text = postObj.optString("text", ""),
                        imageUrl = rawImg.takeIf { it.isNotBlank() && it != "null" },
                        likesJson = postObj.optJSONArray("likes")?.toString() ?: "[]",
                        commentsJson = postObj.optJSONArray("comments")?.toString() ?: "[]"
                    )
                )
            }
        }

        // Settings
        val settingsMap = mutableMapOf<String, String>()
        val settingsObj = dataObj.optJSONObject("settings")
        settingsObj?.keys()?.forEach { key ->
            val v = settingsObj.optString(key, "")
            if (v.isNotBlank() && v != "null") settingsMap[key] = v
        }

        // User Profiles (optional)
        val profilesList = mutableListOf<RemoteUserProfile>()
        val profArr = dataObj.optJSONArray("userProfiles")
        if (profArr != null) {
            for (i in 0 until profArr.length()) {
                val obj = profArr.optJSONObject(i) ?: continue
                val key = obj.optString("accountKey").ifBlank { continue }
                profilesList.add(
                    RemoteUserProfile(
                        accountKey = key,
                        displayName = obj.optString("displayName", key),
                        role = obj.optString("role", key),
                        photoUrl = obj.optString("photoUrl", "").takeIf { it != "null" }.orEmpty(),
                        updatedAt = obj.optLong("updatedAt", 0L)
                    )
                )
            }
        }

        // Surat Archive (optional)
        val suratList = mutableListOf<RemoteSurat>()
        val suratArr = dataObj.optJSONArray("suratData")
        if (suratArr != null) {
            for (i in 0 until suratArr.length()) {
                val obj = suratArr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { continue }
                suratList.add(
                    RemoteSurat(
                        id = id,
                        letterNumber = obj.optString("letterNumber", ""),
                        title = obj.optString("title", ""),
                        category = obj.optString("category", ""),
                        direction = obj.optString("direction", "KELUAR"),
                        sender = obj.optString("sender", ""),
                        recipients = obj.optString("recipients", ""),
                        bodyContent = obj.optString("bodyContent", ""),
                        status = obj.optString("status", "Arsip"),
                        dueDateMillis = obj.optLong("dueDateMillis", 0L),
                        reminderIntervalHours = obj.optInt("reminderIntervalHours", 24),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }

        // Surat Reminders (optional)
        val remindersList = mutableListOf<RemoteSuratReminder>()
        val remArr = dataObj.optJSONArray("pengingatSuratData")
        if (remArr != null) {
            for (i in 0 until remArr.length()) {
                val obj = remArr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { continue }
                val ackAt = obj.optLong("acknowledgedAt", 0L)
                val dueMs = obj.optLong("dueDateMillis", 0L)
                remindersList.add(
                    RemoteSuratReminder(
                        id = id,
                        letterId = obj.optString("letterId", ""),
                        letterNumber = obj.optString("letterNumber", ""),
                        letterTitle = obj.optString("letterTitle", ""),
                        recipientName = obj.optString("recipientName", ""),
                        recipientRoleOrClass = obj.optString("recipientRoleOrClass", ""),
                        recipientContact = obj.optString("recipientContact", ""),
                        acknowledged = obj.optBoolean("acknowledged", false),
                        acknowledgedAt = ackAt.takeIf { it > 0L },
                        nextReminderAt = obj.optLong("nextReminderAt", System.currentTimeMillis()),
                        reminderCount = obj.optInt("reminderCount", 0),
                        dueDateMillis = dueMs.takeIf { it > 0L }
                    )
                )
            }
        }

        // Jadwal Ujian (optional)
        val jadwalList = mutableListOf<ExamScheduleItem>()
        val jadwalArr = dataObj.optJSONArray("jadwalUjianData")
        if (jadwalArr != null) {
            for (i in 0 until jadwalArr.length()) {
                val obj = jadwalArr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { continue }
                jadwalList.add(
                    ExamScheduleItem(
                        id = id,
                        phase = obj.optString("phase", "utama"),
                        examType = obj.optString("examType", "Muhafadzoh"),
                        title = obj.optString("title", ""),
                        dayName = obj.optString("dayName", ""),
                        dateText = obj.optString("dateText", ""),
                        startTime = obj.optString("startTime", ""),
                        endTime = obj.optString("endTime", ""),
                        location = obj.optString("location", ""),
                        targetGroup = obj.optString("targetGroup", ""),
                        notes = obj.optString("notes", ""),
                        updatedAt = obj.optLong("updatedAt", 0L)
                    )
                )
            }
        }

        // Petugas Ujian (optional)
        val petugasList = mutableListOf<ExaminerAssignment>()
        val petugasArr = dataObj.optJSONArray("petugasUjianData")
        if (petugasArr != null) {
            for (i in 0 until petugasArr.length()) {
                val obj = petugasArr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { continue }
                petugasList.add(
                    ExaminerAssignment(
                        id = id,
                        officerName = obj.optString("officerName", ""),
                        dutyRole = obj.optString("dutyRole", "Penyimak"),
                        phase = obj.optString("phase", "utama"),
                        examType = obj.optString("examType", "Muhafadzoh"),
                        classOrRegu = obj.optString("classOrRegu", ""),
                        gender = obj.optString("gender", "Putra"),
                        dayName = obj.optString("dayName", ""),
                        dateText = obj.optString("dateText", ""),
                        timeRange = obj.optString("timeRange", ""),
                        location = obj.optString("location", ""),
                        replacingOfficer = obj.optString("replacingOfficer", ""),
                        notes = obj.optString("notes", ""),
                        updatedAt = obj.optLong("updatedAt", 0L)
                    )
                )
            }
        }

        // Absensi Petugas (optional)
        val remotePolicy = com.example.domain.OperationalAnalyticsEngine.parseAttendanceTimePolicy(
            settingsMap["attendance_time_policy_json"].orEmpty()
        )
        val absensiList = mutableListOf<OfficerAttendanceRecord>()
        val absensiArr = dataObj.optJSONArray("absensiPetugasData")
        if (absensiArr != null) {
            for (i in 0 until absensiArr.length()) {
                val obj = absensiArr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { continue }
                val status = obj.optString("status", "Hadir")
                val notes = obj.optString("notes", "")
                val recordedAt = obj.optLong("recordedAt", 0L)
                val extractedTime = obj.optString("scanTimeText", "")
                    .ifBlank { obj.optString("scanTime", "") }
                    .ifBlank {
                        Regex("(\\d{2}:\\d{2}(?::\\d{2})?)").find(notes)?.groupValues?.getOrNull(1).orEmpty()
                    }
                    .ifBlank {
                        if (recordedAt > 0L && (status.equals("Hadir", true) || status.equals("Telat", true))) {
                            java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale("id", "ID")).format(java.util.Date(recordedAt))
                        } else ""
                    }
                val computedLate = obj.optInt("lateMinutes", 0).let { rawLate ->
                    if (rawLate > 0) rawLate
                    else if (status.equals("Telat", true) && extractedTime.isNotBlank()) {
                        com.example.domain.OperationalAnalyticsEngine.computeLateMinutes(
                            extractedTime,
                            remotePolicy.officerLateCutoff
                        )
                    } else 0
                }
                absensiList.add(
                    OfficerAttendanceRecord(
                        id = id,
                        assignmentId = obj.optString("assignmentId", ""),
                        officerName = obj.optString("officerName", ""),
                        dutyRole = obj.optString("dutyRole", "Penyimak"),
                        phase = obj.optString("phase", "utama"),
                        classOrRegu = obj.optString("classOrRegu", ""),
                        sessionDate = obj.optString("sessionDate", ""),
                        dayName = obj.optString("dayName", ""),
                        timeRange = obj.optString("timeRange", ""),
                        status = status,
                        substituteName = obj.optString("substituteName", ""),
                        notes = notes,
                        scanTimeText = extractedTime,
                        lateMinutes = computedLate,
                        recordedBy = obj.optString("recordedBy", ""),
                        recordedAt = recordedAt
                    )
                )
            }
        }

        // Juknis Dokumen (optional)
        val juknisList = mutableListOf<JuknisDocument>()
        val juknisArr = dataObj.optJSONArray("juknisData")
        if (juknisArr != null) {
            for (i in 0 until juknisArr.length()) {
                val obj = juknisArr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { continue }
                juknisList.add(
                    JuknisDocument(
                        id = id,
                        title = obj.optString("title", ""),
                        category = obj.optString("category", "Juknis Ujian"),
                        phase = obj.optString("phase", "Semua"),
                        description = obj.optString("description", ""),
                        fileName = obj.optString("fileName", "juknis.pdf"),
                        fileSizeBytes = obj.optLong("fileSizeBytes", 0L),
                        pageCount = obj.optInt("pageCount", 1),
                        localPdfPath = "",
                        driveUrl = obj.optString("driveUrl", "").takeIf { it != "null" }.orEmpty(),
                        uploadedBy = obj.optString("uploadedBy", ""),
                        uploadedAt = obj.optLong("uploadedAt", 0L)
                    )
                )
            }
        }

        // Keuangan (optional)
        val keuanganList = mutableListOf<FinanceTransaction>()
        val keuanganArr = dataObj.optJSONArray("keuanganData")
        if (keuanganArr != null) {
            for (i in 0 until keuanganArr.length()) {
                val obj = keuanganArr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { continue }
                keuanganList.add(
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
                )
            }
        }

        return RemoteAppData(
            students = studentsList,
            scores = scoresMap,
            checks = checksMap,
            users = usersMap,
            feedPosts = feedList,
            settings = settingsMap,
            userProfiles = profilesList,
            suratList = suratList,
            reminders = remindersList,
            jadwalUjian = jadwalList,
            petugasUjian = petugasList,
            absensiPetugas = absensiList,
            juknisList = juknisList,
            keuanganList = keuanganList
        )
    }
}
