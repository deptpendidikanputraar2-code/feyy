package com.example

import com.example.core.SecurityManager
import com.example.domain.CurriculumData
import com.example.domain.DashboardAnalyticsEngine
import com.example.domain.ExamKind
import com.example.domain.ExamScoreValue
import com.example.domain.RemidiDashboardFilter
import com.example.domain.StudentItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
        assertEquals("Angkatan 3", result.overallBestAngkatan?.angkatan)
        assertEquals("Angkatan 1", result.overallWorstAngkatan?.angkatan)

        val angkatan1 = result.angkatanRankings.first { it.angkatan == "Angkatan 1" }
        assertEquals("1A", angkatan1.bestClass?.classId)
        assertEquals("1B", angkatan1.worstClass?.classId)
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
}
