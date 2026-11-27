package com.example

import com.example.core.FeedTimeFormatter
import com.example.core.QrAttendanceManager
import com.example.core.QrResolveResult
import com.example.core.SecurityManager
import com.example.data.BiometricSessionPolicy
import com.example.data.local.UserAccountEntity
import com.example.domain.CurriculumData
import com.example.domain.DashboardAnalyticsEngine
import com.example.domain.ExamKind
import com.example.domain.ExamScoreValue
import com.example.domain.ExaminerAssignment
import com.example.domain.FinanceAnalyticsEngine
import com.example.domain.FinanceTransaction
import com.example.domain.OfficerAttendanceRecord
import com.example.domain.OperationalAnalyticsEngine
import com.example.domain.RemidiDashboardFilter
import com.example.domain.StudentItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardAnalyticsTest {

    @Test
    fun `al bayan calculation maps numeric ranges accurately`() {
        val limit = CurriculumData.MEMORIZATION_LIMITS["1"]?.get("1")
        assertNotNull(limit)
        assertEquals("R", CurriculumData.calculateAlBayan("50", limit))
        assertEquals("M", CurriculumData.calculateAlBayan("80", limit))
        assertEquals("J", CurriculumData.calculateAlBayan("95", limit))
    }

    @Test
    fun `analytics computes per angkatan and overall class rankings for putra filter`() {
        val students = listOf(
            StudentItem("1", "Ahmad", "1A", "1", "Putra"),
            StudentItem("2", "Budi", "1B", "1", "Putra"),
            StudentItem("3", "Candra", "3B", "3", "Putra"),
            StudentItem("4", "Dina", "1A", "1", "Putri")
        )
        val scores = mapOf(
            "utama" to mapOf(
                "1" to ExamScoreValue("95", "J"), // 1A Putra: 3pt (100%)
                "2" to ExamScoreValue("50", "R"), // 1B Putra: 1pt (0%)
                "3" to ExamScoreValue("90", "J"), // 3B Putra: 3pt (100%)
                "4" to ExamScoreValue("", "G")    // 1A Putri: 0pt (excluded when filter=Putra)
            )
        )

        val result = DashboardAnalyticsEngine.compute(
            students = students,
            scoresMap = scores,
            checksMap = emptyMap(),
            examKind = ExamKind.UTAMA_MUHAFADZOH,
            genderFilter = "Putra",
            classFilter = "Semua Kelas"
        )

        assertEquals(3, result.totalStudents)
        assertEquals(3, result.classRecaps.size)
        assertEquals("1B", result.overallWorstClass?.classId)
        assertEquals("Putra", result.overallBestClass?.genderLabel)
        assertEquals("Putra", result.overallWorstClass?.genderLabel)
        assertEquals("Angkatan 3", result.overallBestAngkatan?.angkatan)
        assertEquals("Putra", result.overallBestAngkatan?.genderLabel)
        assertEquals("Angkatan 1", result.overallWorstAngkatan?.angkatan)
        assertEquals("Putra", result.overallWorstAngkatan?.genderLabel)

        val angkatan1 = result.angkatanRankings.first { it.angkatan == "Angkatan 1" }
        assertEquals("1A", angkatan1.bestClass?.classId)
        assertEquals("1B", angkatan1.worstClass?.classId)
        assertEquals("Putra", angkatan1.genderLabel)
    }

    @Test
    fun `remidi filter and combined evaluation include only rodi and naqish participants`() {
        val students = listOf(
            StudentItem("1", "Ahmad", "1A", "1", "Putra"),
            StudentItem("2", "Budi", "1B", "1", "Putra"),
            StudentItem("3", "Candra", "1B", "1", "Putra"),
            StudentItem("4", "Daffa", "1B", "1", "Putra")
        )
        val scores = mapOf(
            "utama" to mapOf(
                "1" to ExamScoreValue("95", "J"), // Lulus Utama
                "2" to ExamScoreValue("60", "R"), // Peserta Remidi -> Lulus
                "3" to ExamScoreValue("55", "R"), // Peserta Remidi -> Masih R
                "4" to ExamScoreValue("", "G")    // Ghoib -> Bukan peserta remidi
            ),
            "remidi" to mapOf(
                "2" to ExamScoreValue("90", "J"),
                "3" to ExamScoreValue("65", "R")
            )
        )

        val remidiOnly = DashboardAnalyticsEngine.compute(
            students = students,
            scoresMap = scores,
            checksMap = emptyMap(),
            examKind = ExamKind.REMIDI_MUHAFADZOH,
            genderFilter = "Putra",
            classFilter = "Semua Kelas",
            remidiFilter = RemidiDashboardFilter.KHUSUS_REMIDI
        )
        assertEquals(2, remidiOnly.totalStudents)
        assertEquals(1, remidiOnly.jayyid)
        assertEquals(1, remidiOnly.rodi)
        assertEquals(50, remidiOnly.successRate)

        val combined = DashboardAnalyticsEngine.compute(
            students = students,
            scoresMap = scores,
            checksMap = emptyMap(),
            examKind = ExamKind.UTAMA_MUHAFADZOH,
            genderFilter = "Putra",
            classFilter = "Semua Kelas",
            remidiFilter = RemidiDashboardFilter.GABUNGAN_AKHIR
        )
        assertEquals(4, combined.totalStudents)
        assertEquals(2, combined.jayyid)
        assertEquals(50, combined.successRate)
        assertEquals(1, combined.remidiEvaluation.passedUtamaCount)
        assertEquals(2, combined.remidiEvaluation.needRemidiCount)
        assertEquals(1, combined.remidiEvaluation.passedViaRemidiCount)
        assertEquals(1, combined.remidiEvaluation.stillFailingAfterRemidiCount)

        // Taftisy: Naqish qualifies for Remidi; Ghoib (empty checks) does NOT
        val curr1 = CurriculumData.CURRICULUM["1"].orEmpty()
        val tamChecks = curr1.associateWith { true }
        val naqishChecks = curr1.mapIndexed { idx, k -> k to (idx < curr1.size - 1) }.toMap()
        val missingBook = curr1.last()
        val taftisyChecks = mapOf(
            "utama" to mapOf(
                "1" to tamChecks,
                "2" to naqishChecks
                // "3" & "4" Ghoib (empty)
            ),
            "remidi" to mapOf(
                "2" to mapOf(missingBook to true)
            )
        )

        val taftisyRemidi = DashboardAnalyticsEngine.compute(
            students = students,
            scoresMap = emptyMap(),
            checksMap = taftisyChecks,
            examKind = ExamKind.REMIDI_TAFTISY,
            genderFilter = "Putra",
            classFilter = "Semua Kelas",
            remidiFilter = RemidiDashboardFilter.KHUSUS_REMIDI
        )
        assertEquals(1, taftisyRemidi.totalStudents)
        assertEquals(1, taftisyRemidi.remidiEvaluation.passedUtamaCount)
        assertEquals(1, taftisyRemidi.remidiEvaluation.needRemidiCount)
        assertEquals(1, taftisyRemidi.remidiEvaluation.passedViaRemidiCount)
        assertEquals(0, taftisyRemidi.remidiEvaluation.stillFailingAfterRemidiCount)
    }

    @Test
    fun `encryption round trip preserves text`() {
        val secret = "MadinAlRifaie2#2026"
        val encrypted = SecurityManager.encrypt(secret)
        val decrypted = SecurityManager.decrypt(encrypted)
        assertEquals(secret, decrypted)
    }

    @Test
    fun `feed time formatter computes real-time relative durations and parses exact time`() {
        val created = 1_760_000_000_000L
        assertTrue(FeedTimeFormatter.formatRelativeRealtime(created, created + 2_000L).startsWith("Baru saja • "))
        assertTrue(FeedTimeFormatter.formatRelativeRealtime(created, created + 25_000L).startsWith("25 detik lalu • "))
        assertTrue(FeedTimeFormatter.formatRelativeRealtime(created, created + 3 * 60_000L).startsWith("3 menit lalu • "))
        assertTrue(FeedTimeFormatter.formatRelativeRealtime(created, created + 2 * 3_600_000L).startsWith("2 jam lalu • "))
        assertTrue(FeedTimeFormatter.formatRelativeRealtime(created, created + 2 * 86_400_000L).startsWith("2 hari lalu • "))

        val exact = FeedTimeFormatter.formatExact(created)
        val parsed = FeedTimeFormatter.parseRemoteTimestamp(exact)
        assertNotNull(parsed)
        assertEquals(created / 1000L, parsed!! / 1000L)
    }

    @Test
    fun `putra putri filter picks single gender label unless percentages are equal`() {
        val students = listOf(
            // 1A: Putra 100%, Putri 0% -> best=Putra, worst=Putri
            StudentItem("1", "Ahmad", "1A", "1", "Putra"),
            StudentItem("2", "Siti", "1A", "1", "Putri"),
            // 2A: Putra 50%, Putri 50% -> tied -> Putra/Putri
            StudentItem("3", "Budi", "2A", "2", "Putra"),
            StudentItem("4", "Hasan", "2A", "2", "Putra"),
            StudentItem("5", "Aisyah", "2A", "2", "Putri"),
            StudentItem("6", "Fatimah", "2A", "2", "Putri")
        )
        val scores = mapOf(
            "utama" to mapOf(
                "1" to ExamScoreValue("95", "J"),
                "2" to ExamScoreValue("50", "R"),
                "3" to ExamScoreValue("90", "J"),
                "4" to ExamScoreValue("40", "R"),
                "5" to ExamScoreValue("92", "J"),
                "6" to ExamScoreValue("45", "R")
            )
        )

        val result = DashboardAnalyticsEngine.compute(
            students = students,
            scoresMap = scores,
            checksMap = emptyMap(),
            examKind = ExamKind.UTAMA_MUHAFADZOH,
            genderFilter = "Semua (Pa/Pi)",
            classFilter = "Semua Kelas"
        )

        val angkatan1 = result.angkatanRankings.first { it.angkatan == "Angkatan 1" }
        assertEquals("Putra", angkatan1.bestGenderLabel)
        assertEquals("Putri", angkatan1.worstGenderLabel)
        assertEquals("Putra", angkatan1.bestClass?.bestGenderLabel)
        assertEquals("Putri", angkatan1.worstClass?.worstGenderLabel)

        val angkatan2 = result.angkatanRankings.first { it.angkatan == "Angkatan 2" }
        assertEquals("Putra/Putri", angkatan2.bestGenderLabel)
        assertEquals("Putra/Putri", angkatan2.worstGenderLabel)
        assertEquals("Putra/Putri", angkatan2.bestClass?.bestGenderLabel)
        assertEquals("Putra/Putri", angkatan2.worstClass?.worstGenderLabel)
    }

    @Test
    fun `sha256 hash matches deterministically for synced user verification`() {
        val hash1 = SecurityManager.sha256("rahasia123")
        val hash2 = SecurityManager.sha256("rahasia123")
        val otherHash = SecurityManager.sha256("berbeda456")
        assertEquals(64, hash1.length)
        assertEquals(hash1, hash2)
        assertNotEquals(hash1, otherHash)
    }

    @Test
    fun `custom taftisy curriculum overrides affect dashboard graduation calculation`() {
        val customCurriculum = mapOf("7" to listOf("Alfiyah Ibnu Malik", "Fathul Mu'in"))
        val students = listOf(
            StudentItem("101", "Zaid", "7A", "7", "Putra"),
            StudentItem("102", "Umar", "7A", "7", "Putra")
        )
        val checks = mapOf(
            "utama" to mapOf(
                "101" to mapOf("Alfiyah Ibnu Malik" to true, "Fathul Mu'in" to true),
                "102" to mapOf("Alfiyah Ibnu Malik" to true, "Fathul Mu'in" to false)
            )
        )

        val result = DashboardAnalyticsEngine.compute(
            students = students,
            scoresMap = emptyMap(),
            checksMap = checks,
            examKind = ExamKind.UTAMA_TAFTISY,
            genderFilter = "Putra",
            classFilter = "Semua Kelas",
            taftisyCurriculum = customCurriculum
        )

        assertEquals(2, result.totalStudents)
        assertEquals(1, result.tam)
        assertEquals(1, result.naqish)
        assertEquals(50, result.successRate)
    }

    @Test
    fun `attendance recap aggregates hadir izin sakit alpha and badal substitutions accurately`() {
        val assignments = listOf(
            ExaminerAssignment(
                id = "a1",
                officerName = "Ustadz Amir",
                dutyRole = "Penyimak",
                phase = "utama",
                examType = "Muhafadzoh",
                classOrRegu = "Kelas 1A / Regu 1",
                gender = "Putra",
                dayName = "Senin",
                dateText = "26 Nov 2026",
                timeRange = "08:00 - 10:00",
                location = "Aula 1"
            ),
            ExaminerAssignment(
                id = "a2",
                officerName = "Ustadz Hasan",
                dutyRole = "Korektor",
                phase = "utama",
                examType = "Taftisy",
                classOrRegu = "Kelas 2A",
                gender = "Putra",
                dayName = "Selasa",
                dateText = "27 Nov 2026",
                timeRange = "08:00 - 10:00",
                location = "Ruang 2"
            )
        )
        val records = listOf(
            OfficerAttendanceRecord(
                id = "r1", assignmentId = "a1", officerName = "Ustadz Amir", dutyRole = "Penyimak",
                phase = "utama", classOrRegu = "Kelas 1A / Regu 1", sessionDate = "26 Nov 2026",
                dayName = "Senin", timeRange = "08:00 - 10:00", status = "Hadir"
            ),
            OfficerAttendanceRecord(
                id = "r2", assignmentId = "a1", officerName = "Ustadz Amir", dutyRole = "Penyimak",
                phase = "utama", classOrRegu = "Kelas 1A / Regu 1", sessionDate = "27 Nov 2026",
                dayName = "Selasa", timeRange = "08:00 - 10:00", status = "Badal",
                substituteName = "Ustadz Bilal"
            ),
            OfficerAttendanceRecord(
                id = "r3", assignmentId = "a2", officerName = "Ustadz Hasan", dutyRole = "Korektor",
                phase = "utama", classOrRegu = "Kelas 2A", sessionDate = "27 Nov 2026",
                dayName = "Selasa", timeRange = "08:00 - 10:00", status = "Izin"
            )
        )

        val recaps = OperationalAnalyticsEngine.computeAttendanceRecaps(assignments, records)
        val amir = recaps.first { it.officerName == "Ustadz Amir" }
        assertEquals(1, amir.hadirCount)
        assertEquals(1, amir.replacedByBadalCount)
        assertEquals(2, amir.totalSessions)
        assertEquals(50, amir.attendanceRatePercent)

        val hasan = recaps.first { it.officerName == "Ustadz Hasan" }
        assertEquals(0, hasan.hadirCount)
        assertEquals(1, hasan.izinCount)
        assertEquals(0, hasan.attendanceRatePercent)

        val bilal = recaps.first { it.officerName == "Ustadz Bilal" }
        assertEquals(1, bilal.servedAsBadalCount)
        assertTrue(bilal.dutyRoles.contains("Badal"))
    }

    @Test
    fun `qr attendance encodes and resolves assignment reliably including name and id fallbacks`() {
        val amir = ExaminerAssignment(
            id = "ptg_amir_1a",
            officerName = "Ustadz Amir",
            dutyRole = "Penyimak",
            phase = "utama",
            examType = "Muhafadzoh",
            classOrRegu = "Kelas 1A / Regu 1",
            gender = "Putra",
            dayName = "Senin",
            dateText = "26 Nov 2026",
            timeRange = "08:00 - 10:00",
            location = "Aula 1"
        )
        val hasan = ExaminerAssignment(
            id = "ptg_hasan_2a",
            officerName = "Ustadz Hasan",
            dutyRole = "Korektor",
            phase = "pra",
            examType = "Taftisy",
            classOrRegu = "Kelas 2A",
            gender = "Putra",
            dayName = "Selasa",
            dateText = "27 Nov 2026",
            timeRange = "08:00 - 10:00",
            location = "Ruang 2"
        )
        val list = listOf(amir, hasan)

        val qrPayload = QrAttendanceManager.encodeAssignmentQr(amir)
        val resOfficial = QrAttendanceManager.resolveScannedQr(qrPayload, list)
        assertTrue(resOfficial is QrResolveResult.Matched)
        assertEquals("ptg_amir_1a", (resOfficial as QrResolveResult.Matched).assignment.id)

        val resByName = QrAttendanceManager.resolveScannedQr("Ustadz Hasan", list)
        assertTrue(resByName is QrResolveResult.Matched)
        assertEquals("ptg_hasan_2a", (resByName as QrResolveResult.Matched).assignment.id)

        val resNotFound = QrAttendanceManager.resolveScannedQr("QR_TIDAK_DIKENAL", list)
        assertTrue(resNotFound is QrResolveResult.NotFound)
    }

    @Test
    fun `biometric quick unlock never falls back to admin when user is unenrolled or different`() {
        val adminAcc = UserAccountEntity(
            accountKey = "Admin",
            displayName = "Admin",
            role = "Admin",
            encryptedPassword = "hash",
            biometricEnabled = true
        )
        val penyimakUnenrolled = UserAccountEntity(
            accountKey = "Ustadz_Amir_Penyimak",
            displayName = "Ustadz Amir",
            role = "Penyimak",
            encryptedPassword = "hash",
            biometricEnabled = false
        )
        val korektorEnrolled = UserAccountEntity(
            accountKey = "Ustadz_Hasan_Korektor",
            displayName = "Ustadz Hasan",
            role = "Korektor",
            encryptedPassword = "hash",
            biometricEnabled = true
        )
        val accounts = listOf(adminAcc, penyimakUnenrolled, korektorEnrolled)

        // Fresh device / never logged in -> must NOT fall back to Admin
        assertEquals(null, BiometricSessionPolicy.findEnrolledAccount("", accounts))

        // Logged in as Penyimak without biometric enabled -> must NOT fall back to Admin
        assertEquals(null, BiometricSessionPolicy.findEnrolledAccount("Ustadz_Amir_Penyimak", accounts))

        // Logged in as Korektor with biometric enabled -> unlocks ONLY Korektor
        val resolved = BiometricSessionPolicy.findEnrolledAccount("Ustadz_Hasan_Korektor", accounts)
        assertNotNull(resolved)
        assertEquals("Ustadz_Hasan_Korektor", resolved!!.accountKey)
        assertEquals("Korektor", resolved.role)
    }

    @Test
    fun `finance analytics separates lunas vs tertunda and roundtrips json cleanly`() {
        val transactions = listOf(
            FinanceTransaction(
                id = "tx1",
                title = "Pendaftaran Ujian Gelombang 1",
                type = "PEMASUKAN",
                category = "Pendaftaran Ujian",
                amount = 2_500_000L,
                dateText = "20 Nov 2026",
                personInCharge = "Bendahara",
                status = "Lunas",
                updatedAt = 200L
            ),
            FinanceTransaction(
                id = "tx2",
                title = "Bisyaroh Penguji",
                type = "PENGELUARAN",
                category = "Bisyaroh Penguji",
                amount = 1_000_000L,
                dateText = "22 Nov 2026",
                personInCharge = "Panitia",
                status = "Lunas",
                updatedAt = 300L
            ),
            FinanceTransaction(
                id = "tx3",
                title = "Konsumsi Susulan",
                type = "PENGELUARAN",
                category = "Konsumsi Panitia",
                amount = 400_000L,
                dateText = "25 Nov 2026",
                personInCharge = "Panitia",
                status = "Tertunda",
                updatedAt = 400L
            ),
            FinanceTransaction(
                id = "tx4",
                title = "Donasi Alumni (Janji)",
                type = "PEMASUKAN",
                category = "Infaq / Donasi",
                amount = 500_000L,
                dateText = "26 Nov 2026",
                personInCharge = "Admin",
                status = "Tertunda",
                updatedAt = 100L
            )
        )

        val summary = FinanceAnalyticsEngine.computeSummary(transactions)
        assertEquals(2_500_000L, summary.totalIncome)
        assertEquals(1_000_000L, summary.totalExpense)
        assertEquals(1_500_000L, summary.balance)
        assertEquals(500_000L, summary.pendingIncome)
        assertEquals(400_000L, summary.pendingExpense)
        assertEquals(4, summary.transactionCount)
        assertEquals("Bisyaroh Penguji", summary.expenseByCategory.first().category)
        assertEquals(100, summary.expenseByCategory.first().percent)

        val formatted = FinanceAnalyticsEngine.formatRupiah(1_500_000L)
        assertTrue(formatted.startsWith("Rp ") && formatted.contains("1.500.000"))
    }
}
