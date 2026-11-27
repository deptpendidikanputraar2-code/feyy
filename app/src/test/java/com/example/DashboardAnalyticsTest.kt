package com.example

import com.example.core.FeedTimeFormatter
import com.example.core.QrAttendanceManager
import com.example.core.QrResolveResult
import com.example.core.SecurityManager
import com.example.core.StudentBarcodeResolveResult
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
import com.example.domain.StudentAttendanceRecord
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
    fun `remidi filter and combined evaluation include rodi naqish and ghoib participants`() {
        val students = listOf(
            StudentItem("1", "Ahmad", "1A", "1", "Putra"),
            StudentItem("2", "Budi", "1B", "1", "Putra"),
            StudentItem("3", "Candra", "1B", "1", "Putra"),
            StudentItem("4", "Daffa", "1B", "1", "Putra")
        )
        val scores = mapOf(
            "utama" to mapOf(
                "1" to ExamScoreValue("95", "J"), // Lulus Utama
                "2" to ExamScoreValue("60", "R"), // Rodi' -> Peserta Remidi -> Lulus
                "3" to ExamScoreValue("55", "R"), // Rodi' -> Peserta Remidi -> Masih R
                "4" to ExamScoreValue("", "G")    // Ghoib -> Peserta Remidi -> Lulus
            ),
            "remidi" to mapOf(
                "2" to ExamScoreValue("90", "J"),
                "3" to ExamScoreValue("65", "R"),
                "4" to ExamScoreValue("85", "M")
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
        assertEquals(3, remidiOnly.totalStudents)
        assertEquals(1, remidiOnly.jayyid)
        assertEquals(1, remidiOnly.mutawasit)
        assertEquals(1, remidiOnly.rodi)
        assertEquals(66, remidiOnly.successRate)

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
        assertEquals(1, combined.mutawasit)
        assertEquals(75, combined.successRate)
        assertEquals(1, combined.remidiEvaluation.passedUtamaCount)
        assertEquals(3, combined.remidiEvaluation.needRemidiCount)
        assertEquals(2, combined.remidiEvaluation.passedViaRemidiCount)
        assertEquals(1, combined.remidiEvaluation.stillFailingAfterRemidiCount)

        // Taftisy: Both Naqish AND Ghoib (empty checks) qualify for Remidi
        val curr1 = CurriculumData.CURRICULUM["1"].orEmpty()
        val tamChecks = curr1.associateWith { true }
        val naqishChecks = curr1.mapIndexed { idx, k -> k to (idx < curr1.size - 1) }.toMap()
        val missingBook = curr1.last()
        val taftisyChecks = mapOf(
            "utama" to mapOf(
                "1" to tamChecks,
                "2" to naqishChecks
                // "3" & "4" Ghoib (empty) -> also Remidi participants
            ),
            "remidi" to mapOf(
                "2" to mapOf(missingBook to true),
                "3" to tamChecks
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
        assertEquals(3, taftisyRemidi.totalStudents)
        assertEquals(1, taftisyRemidi.remidiEvaluation.passedUtamaCount)
        assertEquals(3, taftisyRemidi.remidiEvaluation.needRemidiCount)
        assertEquals(2, taftisyRemidi.remidiEvaluation.passedViaRemidiCount)
        assertEquals(1, taftisyRemidi.remidiEvaluation.stillFailingAfterRemidiCount)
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

    @Test
    fun `student barcode resolves qr code128 raw id and disambiguates duplicate names by class`() {
        val ahmad1A = StudentItem("1001", "Ahmad Fauzi", "1A", "1", "Putra")
        val ahmad2B = StudentItem("1002", "Ahmad Fauzi", "2B", "2", "Putra")
        val siti = StudentItem("1003", "Siti Aisyah", "1A", "1", "Putri")
        val students = listOf(ahmad1A, ahmad2B, siti)

        // 1. Official QR payload
        val qr = QrAttendanceManager.encodeStudentQr(ahmad1A)
        val resQr = QrAttendanceManager.resolveScannedStudentBarcode(qr, students)
        assertTrue(resQr is StudentBarcodeResolveResult.Matched)
        assertEquals("1001", (resQr as StudentBarcodeResolveResult.Matched).student.id)

        // 2. Compact 1D Code128 payload (SNT-<id>)
        val compact = QrAttendanceManager.encodeStudentCompactCode(siti)
        assertEquals("SNT-1003", compact)
        val resCompact = QrAttendanceManager.resolveScannedStudentBarcode(compact, students)
        assertTrue(resCompact is StudentBarcodeResolveResult.Matched)
        assertEquals("1003", (resCompact as StudentBarcodeResolveResult.Matched).student.id)

        // 3. Direct NIS / ID match
        val resRawId = QrAttendanceManager.resolveScannedStudentBarcode("1002", students)
        assertTrue(resRawId is StudentBarcodeResolveResult.Matched)
        assertEquals("2B", (resRawId as StudentBarcodeResolveResult.Matched).student.classId)

        // 4. Duplicate name without class filter -> MultipleMatches; with class filter -> Matched
        val resAmbiguous = QrAttendanceManager.resolveScannedStudentBarcode("Ahmad Fauzi", students, "Semua Kelas")
        assertTrue(resAmbiguous is StudentBarcodeResolveResult.MultipleMatches)
        assertEquals(2, (resAmbiguous as StudentBarcodeResolveResult.MultipleMatches).candidates.size)

        val resScoped = QrAttendanceManager.resolveScannedStudentBarcode("Ahmad Fauzi", students, "2B")
        assertTrue(resScoped is StudentBarcodeResolveResult.Matched)
        assertEquals("1002", (resScoped as StudentBarcodeResolveResult.Matched).student.id)

        // 5. Unknown code
        val resUnknown = QrAttendanceManager.resolveScannedStudentBarcode("SNT-9999", students)
        assertTrue(resUnknown is StudentBarcodeResolveResult.NotFound)

        // 6. Distinct visual identity helpers (deterministic color + initials)
        assertEquals(
            QrAttendanceManager.distinctAccentColorInt("1001"),
            QrAttendanceManager.distinctAccentColorInt("1001")
        )
        assertEquals("AF", QrAttendanceManager.personInitials("Ahmad Fauzi"))
        assertEquals("ZA", QrAttendanceManager.personInitials("Zaid"))
        assertEquals("ST", QrAttendanceManager.personInitials("   "))
    }

    @Test
    fun `student attendance recap aggregates hadir telat izin sakit alpha and filters accurately`() {
        val students = listOf(
            StudentItem("1001", "Ahmad Fauzi", "1A", "1", "Putra"),
            StudentItem("1002", "Budi Santoso", "1A", "1", "Putra"),
            StudentItem("1003", "Siti Aisyah", "1A", "1", "Putri")
        )
        val records = listOf(
            StudentAttendanceRecord("r1", "1001", "Ahmad Fauzi", "1A", "Putra", "26 Nov 2026", "utama", "Hadir"),
            StudentAttendanceRecord("r2", "1001", "Ahmad Fauzi", "1A", "Putra", "27 Nov 2026", "utama", "Telat"),
            StudentAttendanceRecord("r3", "1002", "Budi Santoso", "1A", "Putra", "26 Nov 2026", "utama", "Hadir"),
            StudentAttendanceRecord("r4", "1002", "Budi Santoso", "1A", "Putra", "27 Nov 2026", "utama", "Alpha"),
            StudentAttendanceRecord("r5", "1003", "Siti Aisyah", "1A", "Putri", "26 Nov 2026", "utama", "Sakit"),
            StudentAttendanceRecord("r6", "1001", "Ahmad Fauzi", "1A", "Putra", "25 Nov 2026", "pra", "Izin")
        )

        val putraUtama = OperationalAnalyticsEngine.computeStudentAttendanceRecaps(
            students = students,
            records = records,
            phaseFilter = "utama",
            classFilter = "1A",
            genderFilter = "Putra"
        )
        assertEquals(2, putraUtama.size)

        val ahmad = putraUtama.first { it.studentId == "1001" }
        assertEquals(1, ahmad.hadirCount)
        assertEquals(1, ahmad.telatCount)
        assertEquals(0, ahmad.izinCount) // "pra" record excluded
        assertEquals(2, ahmad.totalSessions)
        assertEquals(100, ahmad.attendanceRatePercent)

        val budi = putraUtama.first { it.studentId == "1002" }
        assertEquals(1, budi.hadirCount)
        assertEquals(1, budi.alphaCount)
        assertEquals(50, budi.attendanceRatePercent)
    }

    @Test
    fun `qr scan time evaluation applies admin cutoff and aggregates scan times into recap`() {
        assertEquals("07:05", OperationalAnalyticsEngine.normalizeCutoffTime("7:5"))
        assertEquals("07:30", OperationalAnalyticsEngine.normalizeCutoffTime("invalid", "07:30"))

        val (stOnTime, lateOnTime) = OperationalAnalyticsEngine.evaluateScanAttendanceTime("07:25:10", "07:30", true)
        assertEquals("Hadir", stOnTime)
        assertEquals(0, lateOnTime)

        val (stLate, lateMin) = OperationalAnalyticsEngine.evaluateScanAttendanceTime("07:42:55", "07:30", true)
        assertEquals("Telat", stLate)
        assertEquals(12, lateMin)

        val (stDisabled, lateDisabled) = OperationalAnalyticsEngine.evaluateScanAttendanceTime("08:00:00", "07:30", false)
        assertEquals("Hadir", stDisabled)
        assertEquals(0, lateDisabled)

        val students = listOf(StudentItem("2001", "Zaki Ahmad", "1A", "1", "Putra"))
        val records = listOf(
            StudentAttendanceRecord(
                id = "t1", studentId = "2001", studentName = "Zaki Ahmad", classId = "1A", gender = "Putra",
                sessionDate = "26 Nov 2026", phase = "utama", status = "Hadir",
                scanTimeText = "07:10:00", lateMinutes = 0, recordedAt = 100L
            ),
            StudentAttendanceRecord(
                id = "t2", studentId = "2001", studentName = "Zaki Ahmad", classId = "1A", gender = "Putra",
                sessionDate = "27 Nov 2026", phase = "utama", status = "Telat",
                scanTimeText = "07:40:15", lateMinutes = 10, recordedAt = 200L
            )
        )

        val recap = OperationalAnalyticsEngine.computeStudentAttendanceRecaps(students, records).first()
        assertEquals("07:40", recap.lastScanTime)
        assertEquals("07:25", recap.avgScanTime)
        assertEquals(10, recap.totalLateMinutes)
        assertEquals(1, recap.hadirCount)
        assertEquals(1, recap.telatCount)
    }
}
