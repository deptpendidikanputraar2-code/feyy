package com.example.domain

import org.json.JSONArray
import org.json.JSONObject

data class ExamScheduleItem(
    val id: String,
    val phase: String, // "pra", "utama", "remidi"
    val examType: String, // "Muhafadzoh", "Taftisy", "Muhafadzoh & Taftisy"
    val title: String,
    val dayName: String,
    val dateText: String,
    val startTime: String,
    val endTime: String,
    val location: String,
    val targetGroup: String,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class ExaminerAssignment(
    val id: String,
    val officerName: String,
    val dutyRole: String, // "Penyimak", "Korektor", "Badal"
    val phase: String, // "pra", "utama", "remidi"
    val examType: String, // "Muhafadzoh", "Taftisy", "Keduanya"
    val classOrRegu: String,
    val gender: String, // "Putra", "Putri", "Putra/Putri"
    val dayName: String,
    val dateText: String,
    val timeRange: String,
    val location: String,
    val replacingOfficer: String = "",
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class AttendanceTimePolicy(
    val autoDetectLate: Boolean = true,
    val studentLateCutoff: String = "07:30",
    val officerLateCutoff: String = "07:15"
)

data class OfficerAttendanceRecord(
    val id: String,
    val assignmentId: String,
    val officerName: String,
    val dutyRole: String, // "Penyimak", "Korektor", "Badal"
    val phase: String, // "pra", "utama", "remidi"
    val classOrRegu: String,
    val sessionDate: String,
    val dayName: String,
    val timeRange: String,
    val status: String, // "Hadir", "Telat", "Izin", "Sakit", "Alpha", "Badal"
    val substituteName: String = "",
    val notes: String = "",
    val scanTimeText: String = "",
    val lateMinutes: Int = 0,
    val recordedBy: String = "",
    val recordedAt: Long = System.currentTimeMillis()
)

data class OfficerAttendanceRecap(
    val officerName: String,
    val dutyRoles: List<String>,
    val assignedClasses: List<String>,
    val hadirCount: Int,
    val telatCount: Int = 0,
    val izinCount: Int,
    val sakitCount: Int,
    val alphaCount: Int,
    val replacedByBadalCount: Int,
    val servedAsBadalCount: Int,
    val totalSessions: Int,
    val attendanceRatePercent: Int,
    val lastScanTime: String = "",
    val avgScanTime: String = "",
    val totalLateMinutes: Int = 0
)

data class StudentAttendanceRecord(
    val id: String,
    val studentId: String,
    val studentName: String,
    val classId: String,
    val gender: String,
    val sessionDate: String,
    val phase: String, // "harian", "pra", "utama", "remidi"
    val status: String, // "Hadir", "Telat", "Izin", "Sakit", "Alpha"
    val notes: String = "",
    val scanTimeText: String = "",
    val lateMinutes: Int = 0,
    val recordedBy: String = "",
    val recordedAt: Long = System.currentTimeMillis()
)

data class StudentAttendanceRecap(
    val studentId: String,
    val studentName: String,
    val classId: String,
    val gender: String,
    val hadirCount: Int,
    val telatCount: Int,
    val izinCount: Int,
    val sakitCount: Int,
    val alphaCount: Int,
    val totalSessions: Int,
    val attendanceRatePercent: Int,
    val lastScanTime: String = "",
    val avgScanTime: String = "",
    val totalLateMinutes: Int = 0
)

data class JuknisDocument(
    val id: String,
    val title: String,
    val category: String,
    val phase: String,
    val description: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val localPdfPath: String,
    val driveUrl: String,
    val uploadedBy: String,
    val uploadedAt: Long = System.currentTimeMillis()
)

object OperationalAnalyticsEngine {

    fun normalizeCutoffTime(raw: String, fallback: String = "07:30"): String {
        val parts = raw.trim().split(":")
        val h = parts.getOrNull(0)?.trim()?.toIntOrNull()
        val m = parts.getOrNull(1)?.trim()?.toIntOrNull()
        if (h == null || m == null) return fallback
        val safeH = h.coerceIn(0, 23)
        val safeM = m.coerceIn(0, 59)
        return "%02d:%02d".format(safeH, safeM)
    }

    fun parseTimeToMinutesOfDay(timeText: String): Int? {
        val clean = timeText.trim()
        if (clean.isBlank()) return null
        val match = Regex("(\\d{1,2}):(\\d{2})").find(clean) ?: return null
        val h = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun formatMinutesOfDay(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
        val h = clamped / 60
        val m = clamped % 60
        return "%02d:%02d".format(h, m)
    }

    fun shortTimeHHmm(timeText: String): String {
        val mins = parseTimeToMinutesOfDay(timeText) ?: return ""
        return formatMinutesOfDay(mins)
    }

    fun computeLateMinutes(scanTimeText: String, cutoffTime: String): Int {
        val scanMin = parseTimeToMinutesOfDay(scanTimeText) ?: return 0
        val cutoffMin = parseTimeToMinutesOfDay(cutoffTime) ?: return 0
        return (scanMin - cutoffMin).coerceAtLeast(0)
    }

    fun evaluateScanAttendanceTime(
        scanTimeText: String,
        cutoffTime: String,
        autoDetectLate: Boolean
    ): Pair<String, Int> {
        val lateMin = computeLateMinutes(scanTimeText, cutoffTime)
        return if (autoDetectLate && lateMin > 0) {
            "Telat" to lateMin
        } else {
            "Hadir" to 0
        }
    }

    fun parseAttendanceTimePolicy(json: String): AttendanceTimePolicy {
        if (json.isBlank()) return AttendanceTimePolicy()
        return runCatching {
            val obj = JSONObject(json)
            val autoDetect = when {
                obj.has("autoDetectLate") -> obj.optBoolean("autoDetectLate", true)
                obj.has("autoDetectLateOnScan") -> obj.optBoolean("autoDetectLateOnScan", true)
                else -> true
            }
            AttendanceTimePolicy(
                autoDetectLate = autoDetect,
                studentLateCutoff = normalizeCutoffTime(obj.optString("studentLateCutoff", "07:30"), "07:30"),
                officerLateCutoff = normalizeCutoffTime(obj.optString("officerLateCutoff", "07:15"), "07:15")
            )
        }.getOrDefault(AttendanceTimePolicy())
    }

    fun encodeAttendanceTimePolicy(policy: AttendanceTimePolicy): String {
        return JSONObject().apply {
            put("autoDetectLate", policy.autoDetectLate)
            put("autoDetectLateOnScan", policy.autoDetectLate)
            put("studentLateCutoff", normalizeCutoffTime(policy.studentLateCutoff, "07:30"))
            put("officerLateCutoff", normalizeCutoffTime(policy.officerLateCutoff, "07:15"))
        }.toString()
    }

    private fun extractRecordTime(scanTimeText: String, notes: String): String {
        if (scanTimeText.isNotBlank()) return scanTimeText.trim()
        val match = Regex("(\\d{2}:\\d{2}(?::\\d{2})?)").find(notes)
        return match?.groupValues?.getOrNull(1).orEmpty()
    }

    fun computeAttendanceRecaps(
        assignments: List<ExaminerAssignment>,
        records: List<OfficerAttendanceRecord>,
        phaseFilter: String = "Semua",
        roleFilter: String = "Semua"
    ): List<OfficerAttendanceRecap> {
        val filteredRecords = records.filter { rec ->
            val pMatch = phaseFilter == "Semua" || rec.phase.equals(phaseFilter, ignoreCase = true)
            val rMatch = roleFilter == "Semua" || rec.dutyRole.equals(roleFilter, ignoreCase = true)
            pMatch && rMatch
        }
        val filteredAssignments = assignments.filter { asg ->
            val pMatch = phaseFilter == "Semua" || asg.phase.equals(phaseFilter, ignoreCase = true)
            val rMatch = roleFilter == "Semua" || asg.dutyRole.equals(roleFilter, ignoreCase = true)
            pMatch && rMatch
        }

        val badalCredits = mutableMapOf<String, Int>()
        filteredRecords.forEach { rec ->
            if (rec.status.equals("Badal", ignoreCase = true) && rec.substituteName.isNotBlank()) {
                val subKey = rec.substituteName.trim()
                badalCredits[subKey] = (badalCredits[subKey] ?: 0) + 1
            } else if (rec.dutyRole.equals("Badal", ignoreCase = true) &&
                (rec.status.equals("Hadir", ignoreCase = true) || rec.status.equals("Telat", ignoreCase = true))
            ) {
                val nameKey = rec.officerName.trim()
                badalCredits[nameKey] = (badalCredits[nameKey] ?: 0) + 1
            }
        }

        val officerKeys = (filteredAssignments.map { it.officerName.trim() } +
            filteredRecords.map { it.officerName.trim() } +
            badalCredits.keys)
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }

        return officerKeys.map { name ->
            val myAssignments = filteredAssignments.filter { it.officerName.trim().equals(name, ignoreCase = true) }
            val myRecords = filteredRecords.filter { it.officerName.trim().equals(name, ignoreCase = true) }

            val hadir = myRecords.count { it.status.equals("Hadir", ignoreCase = true) }
            val telat = myRecords.count { it.status.equals("Telat", ignoreCase = true) }
            val izin = myRecords.count { it.status.equals("Izin", ignoreCase = true) }
            val sakit = myRecords.count { it.status.equals("Sakit", ignoreCase = true) }
            val alpha = myRecords.count { it.status.equals("Alpha", ignoreCase = true) }
            val badalReplaced = myRecords.count { it.status.equals("Badal", ignoreCase = true) }
            val total = myRecords.size
            val rate = if (total > 0) (((hadir + telat) * 100.0) / total).toInt() else 0

            val timedRecords = myRecords
                .sortedByDescending { it.recordedAt }
                .mapNotNull { rec ->
                    val rawT = extractRecordTime(rec.scanTimeText, rec.notes)
                    val mins = parseTimeToMinutesOfDay(rawT) ?: return@mapNotNull null
                    shortTimeHHmm(rawT) to mins
                }
            val lastScan = timedRecords.firstOrNull()?.first.orEmpty()
            val avgScan = if (timedRecords.isNotEmpty()) {
                formatMinutesOfDay((timedRecords.sumOf { it.second } / timedRecords.size))
            } else ""
            val totalLateMin = myRecords.sumOf { it.lateMinutes.coerceAtLeast(0) }

            val roles = (myAssignments.map { it.dutyRole } + myRecords.map { it.dutyRole })
                .filter { it.isNotBlank() }
                .distinct()
                .ifEmpty { if ((badalCredits[name] ?: 0) > 0) listOf("Badal") else listOf("Petugas") }
            val classes = (myAssignments.map { it.classOrRegu } + myRecords.map { it.classOrRegu })
                .filter { it.isNotBlank() }
                .distinct()

            val displayName = myAssignments.firstOrNull()?.officerName
                ?: myRecords.firstOrNull()?.officerName
                ?: name

            OfficerAttendanceRecap(
                officerName = displayName,
                dutyRoles = roles,
                assignedClasses = classes,
                hadirCount = hadir,
                telatCount = telat,
                izinCount = izin,
                sakitCount = sakit,
                alphaCount = alpha,
                replacedByBadalCount = badalReplaced,
                servedAsBadalCount = badalCredits.entries
                    .firstOrNull { it.key.equals(name, ignoreCase = true) }?.value ?: 0,
                totalSessions = total,
                attendanceRatePercent = rate,
                lastScanTime = lastScan,
                avgScanTime = avgScan,
                totalLateMinutes = totalLateMin
            )
        }.sortedWith(
            compareByDescending<OfficerAttendanceRecap> { it.hadirCount + it.telatCount }
                .thenByDescending { it.servedAsBadalCount }
                .thenBy { it.officerName }
        )
    }

    fun computeStudentAttendanceRecaps(
        students: List<StudentItem>,
        records: List<StudentAttendanceRecord>,
        phaseFilter: String = "Semua",
        classFilter: String = "Semua Kelas",
        genderFilter: String = "Semua"
    ): List<StudentAttendanceRecap> {
        val filteredRecords = records.filter { rec ->
            val pOk = phaseFilter == "Semua" || rec.phase.equals(phaseFilter, ignoreCase = true)
            val cOk = classFilter == "Semua Kelas" || rec.classId.equals(classFilter, ignoreCase = true)
            val gOk = genderFilter == "Semua" || rec.gender.equals(genderFilter, ignoreCase = true)
            pOk && cOk && gOk
        }

        val filteredStudents = students.filter { st ->
            val cOk = classFilter == "Semua Kelas" || st.classId.equals(classFilter, ignoreCase = true)
            val gOk = genderFilter == "Semua" || st.gender.equals(genderFilter, ignoreCase = true)
            cOk && gOk
        }

        val knownIds = (filteredStudents.map { it.id } + filteredRecords.map { it.studentId })
            .filter { it.isNotBlank() }
            .distinct()

        return knownIds.map { sid ->
            val st = filteredStudents.firstOrNull { it.id == sid }
            val myRecords = filteredRecords.filter { it.studentId == sid }
            val hadir = myRecords.count { it.status.equals("Hadir", ignoreCase = true) }
            val telat = myRecords.count { it.status.equals("Telat", ignoreCase = true) }
            val izin = myRecords.count { it.status.equals("Izin", ignoreCase = true) }
            val sakit = myRecords.count { it.status.equals("Sakit", ignoreCase = true) }
            val alpha = myRecords.count { it.status.equals("Alpha", ignoreCase = true) }
            val total = myRecords.size
            val rate = if (total > 0) (((hadir + telat) * 100.0) / total).toInt() else 0

            val timedRecords = myRecords
                .sortedByDescending { it.recordedAt }
                .mapNotNull { rec ->
                    val rawT = extractRecordTime(rec.scanTimeText, rec.notes)
                    val mins = parseTimeToMinutesOfDay(rawT) ?: return@mapNotNull null
                    shortTimeHHmm(rawT) to mins
                }
            val lastScan = timedRecords.firstOrNull()?.first.orEmpty()
            val avgScan = if (timedRecords.isNotEmpty()) {
                formatMinutesOfDay((timedRecords.sumOf { it.second } / timedRecords.size))
            } else ""
            val totalLateMin = myRecords.sumOf { it.lateMinutes.coerceAtLeast(0) }

            StudentAttendanceRecap(
                studentId = sid,
                studentName = st?.name ?: myRecords.firstOrNull()?.studentName ?: sid,
                classId = st?.classId ?: myRecords.firstOrNull()?.classId ?: "-",
                gender = st?.gender ?: myRecords.firstOrNull()?.gender ?: "-",
                hadirCount = hadir,
                telatCount = telat,
                izinCount = izin,
                sakitCount = sakit,
                alphaCount = alpha,
                totalSessions = total,
                attendanceRatePercent = rate,
                lastScanTime = lastScan,
                avgScanTime = avgScan,
                totalLateMinutes = totalLateMin
            )
        }.sortedWith(
            compareByDescending<StudentAttendanceRecap> { it.hadirCount + it.telatCount }
                .thenBy { it.classId }
                .thenBy { it.studentName }
        )
    }

    fun parseSchedules(json: String): List<ExamScheduleItem> {
        if (json.isBlank() || json == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val id = obj.optString("id").ifBlank { return@mapNotNull null }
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
            }
        }.getOrDefault(emptyList())
    }

    fun encodeSchedules(list: List<ExamScheduleItem>): String {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("phase", s.phase)
                put("examType", s.examType)
                put("title", s.title)
                put("dayName", s.dayName)
                put("dateText", s.dateText)
                put("startTime", s.startTime)
                put("endTime", s.endTime)
                put("location", s.location)
                put("targetGroup", s.targetGroup)
                put("notes", s.notes)
                put("updatedAt", s.updatedAt)
            })
        }
        return arr.toString()
    }

    fun parseAssignments(json: String): List<ExaminerAssignment> {
        if (json.isBlank() || json == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val id = obj.optString("id").ifBlank { return@mapNotNull null }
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
            }
        }.getOrDefault(emptyList())
    }

    fun encodeAssignments(list: List<ExaminerAssignment>): String {
        val arr = JSONArray()
        list.forEach { a ->
            arr.put(JSONObject().apply {
                put("id", a.id)
                put("officerName", a.officerName)
                put("dutyRole", a.dutyRole)
                put("phase", a.phase)
                put("examType", a.examType)
                put("classOrRegu", a.classOrRegu)
                put("gender", a.gender)
                put("dayName", a.dayName)
                put("dateText", a.dateText)
                put("timeRange", a.timeRange)
                put("location", a.location)
                put("replacingOfficer", a.replacingOfficer)
                put("notes", a.notes)
                put("updatedAt", a.updatedAt)
            })
        }
        return arr.toString()
    }

    fun parseAttendanceRecords(json: String): List<OfficerAttendanceRecord> {
        if (json.isBlank() || json == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val id = obj.optString("id").ifBlank { return@mapNotNull null }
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
                    status = obj.optString("status", "Hadir"),
                    substituteName = obj.optString("substituteName", ""),
                    notes = obj.optString("notes", ""),
                    scanTimeText = obj.optString("scanTimeText", ""),
                    lateMinutes = obj.optInt("lateMinutes", 0),
                    recordedBy = obj.optString("recordedBy", ""),
                    recordedAt = obj.optLong("recordedAt", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeAttendanceRecords(list: List<OfficerAttendanceRecord>): String {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject().apply {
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
        return arr.toString()
    }

    fun parseJuknisDocuments(json: String): List<JuknisDocument> {
        if (json.isBlank() || json == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val id = obj.optString("id").ifBlank { return@mapNotNull null }
                JuknisDocument(
                    id = id,
                    title = obj.optString("title", ""),
                    category = obj.optString("category", "Juknis Ujian"),
                    phase = obj.optString("phase", "Semua"),
                    description = obj.optString("description", ""),
                    fileName = obj.optString("fileName", "juknis.pdf"),
                    fileSizeBytes = obj.optLong("fileSizeBytes", 0L),
                    pageCount = obj.optInt("pageCount", 1),
                    localPdfPath = obj.optString("localPdfPath", ""),
                    driveUrl = obj.optString("driveUrl", ""),
                    uploadedBy = obj.optString("uploadedBy", ""),
                    uploadedAt = obj.optLong("uploadedAt", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeJuknisDocuments(list: List<JuknisDocument>): String {
        val arr = JSONArray()
        list.forEach { d ->
            arr.put(JSONObject().apply {
                put("id", d.id)
                put("title", d.title)
                put("category", d.category)
                put("phase", d.phase)
                put("description", d.description)
                put("fileName", d.fileName)
                put("fileSizeBytes", d.fileSizeBytes)
                put("pageCount", d.pageCount)
                put("localPdfPath", d.localPdfPath)
                put("driveUrl", d.driveUrl)
                put("uploadedBy", d.uploadedBy)
                put("uploadedAt", d.uploadedAt)
            })
        }
        return arr.toString()
    }

    fun parseStudentAttendanceRecords(json: String): List<StudentAttendanceRecord> {
        if (json.isBlank() || json == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val id = obj.optString("id").ifBlank { return@mapNotNull null }
                val rawScanTime = obj.optString("scanTimeText", "")
                    .ifBlank { obj.optString("scanTime", "") }
                StudentAttendanceRecord(
                    id = id,
                    studentId = obj.optString("studentId", ""),
                    studentName = obj.optString("studentName", ""),
                    classId = obj.optString("classId", ""),
                    gender = obj.optString("gender", ""),
                    sessionDate = obj.optString("sessionDate", ""),
                    phase = obj.optString("phase", "utama"),
                    status = obj.optString("status", "Hadir"),
                    notes = obj.optString("notes", ""),
                    scanTimeText = rawScanTime,
                    lateMinutes = obj.optInt("lateMinutes", 0),
                    recordedBy = obj.optString("recordedBy", ""),
                    recordedAt = obj.optLong("recordedAt", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeStudentAttendanceRecords(list: List<StudentAttendanceRecord>): String {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("studentId", r.studentId)
                put("studentName", r.studentName)
                put("classId", r.classId)
                put("gender", r.gender)
                put("sessionDate", r.sessionDate)
                put("phase", r.phase)
                put("status", r.status)
                put("notes", r.notes)
                put("scanTimeText", r.scanTimeText)
                put("scanTime", r.scanTimeText)
                put("lateMinutes", r.lateMinutes)
                put("recordedBy", r.recordedBy)
                put("recordedAt", r.recordedAt)
            })
        }
        return arr.toString()
    }
}
