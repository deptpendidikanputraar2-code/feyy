package com.example

import com.example.core.FeedTimeFormatter
import com.example.core.SecurityManager
import com.example.domain.CurriculumData
import com.example.domain.DashboardAnalyticsEngine
import com.example.domain.ExamKind
import com.example.domain.ExamScoreValue
import com.example.domain.RemidiDashboardFilter
import com.example.domain.StudentItem
import org.junit.Assert.assertEquals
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
}
