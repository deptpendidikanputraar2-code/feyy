package com.example.domain

enum class ExamKind(
    val key: String,
    val label: String,
    val phase: String,
    val isMuhafadzoh: Boolean,
    val isRemidi: Boolean = false
) {
    PRA_MUHAFADZOH("pra_muhafadzoh", "Pra Muhafadzoh", "pra", true, false),
    PRA_TAFTISY("pra_taftisy", "Pra Taftisy", "pra", false, false),
    UTAMA_MUHAFADZOH("utama_muhafadzoh", "Muhafadzoh Utama", "utama", true, false),
    UTAMA_TAFTISY("utama_taftisy", "Taftisy Utama", "utama", false, false),
    REMIDI_MUHAFADZOH("remidi_muhafadzoh", "Remidi Muhafadzoh", "remidi", true, true),
    REMIDI_TAFTISY("remidi_taftisy", "Remidi Taftisy", "remidi", false, true)
}

enum class RemidiDashboardFilter(val key: String, val label: String) {
    SESI_DIPILIH("selected", "Semua Santri"),
    KHUSUS_REMIDI("remidi_only", "Peserta Remidi"),
    GABUNGAN_AKHIR("combined", "Utama + Remidi")
}

data class StudentItem(
    val id: String,
    val name: String,
    val classId: String,
    val type: String,
    val gender: String
)

data class ExamScoreValue(
    val score: String = "",
    val bayan: String = ""
)

data class ProblematicStudent(
    val student: StudentItem,
    val status: String
)

data class ClassRecapItem(
    val classId: String,
    val angkatan: String,
    val genderLabel: String,
    val totalStudents: Int,
    val avgPoints: Double,
    val totalPoints: Int,
    val successRate: Int,
    val jayyid: Int = 0,
    val mutawasit: Int = 0,
    val rodi: Int = 0,
    val tam: Int = 0,
    val naqish: Int = 0,
    val ghoib: Int = 0,
    val bestGenderLabel: String = genderLabel,
    val worstGenderLabel: String = genderLabel
)

data class AngkatanRankingItem(
    val angkatan: String,
    val totalStudents: Int,
    val avgPoints: Double,
    val totalPoints: Int,
    val successRate: Int,
    val bestClass: ClassRecapItem?,
    val worstClass: ClassRecapItem?,
    val genderLabel: String = "",
    val bestGenderLabel: String = genderLabel,
    val worstGenderLabel: String = genderLabel
)

data class RemidiEvaluationSummary(
    val totalStudents: Int,
    val passedUtamaCount: Int,
    val needRemidiCount: Int,
    val passedViaRemidiCount: Int,
    val stillFailingAfterRemidiCount: Int,
    val finalSuccessRate: Int
)

data class DashboardAnalytics(
    val examKind: ExamKind,
    val remidiFilter: RemidiDashboardFilter,
    val totalStudents: Int,
    val successRate: Int,
    val jayyid: Int,
    val mutawasit: Int,
    val rodi: Int,
    val tam: Int,
    val naqish: Int,
    val ghoib: Int,
    val problematic: List<ProblematicStudent>,
    val classRecaps: List<ClassRecapItem>,
    val overallBestClass: ClassRecapItem?,
    val secondBestClass: ClassRecapItem?,
    val overallWorstClass: ClassRecapItem?,
    val angkatanRankings: List<AngkatanRankingItem>,
    val overallBestAngkatan: AngkatanRankingItem?,
    val overallWorstAngkatan: AngkatanRankingItem?,
    val remidiEvaluation: RemidiEvaluationSummary
) {
    fun pct(value: Int): Int = if (totalStudents > 0) ((value * 100f) / totalStudents).toInt() else 0
}

object DashboardAnalyticsEngine {

    fun isMuhafadzohPassed(bayan: String?): Boolean {
        val b = bayan?.trim()?.uppercase().orEmpty()
        return b == "J" || b == "M"
    }

    fun isMuhafadzohRemidiParticipant(bayan: String?): Boolean {
        return bayan?.trim()?.equals("R", ignoreCase = true) == true
    }

    fun isTaftisyPassed(
        student: StudentItem,
        checks: Map<String, Boolean>,
        taftisyCurriculum: Map<String, List<String>> = CurriculumData.CURRICULUM
    ): Boolean {
        val curr = taftisyCurriculum[student.type].orEmpty()
        if (curr.isEmpty() || checks.isEmpty()) return false
        return curr.all { checks[it] == true }
    }

    fun isTaftisyRemidiParticipant(
        student: StudentItem,
        checks: Map<String, Boolean>,
        taftisyCurriculum: Map<String, List<String>> = CurriculumData.CURRICULUM
    ): Boolean {
        val curr = taftisyCurriculum[student.type].orEmpty()
        if (curr.isEmpty() || checks.isEmpty()) return false
        return curr.count { checks[it] == true } < curr.size
    }

    fun needsUtamaRemidi(
        student: StudentItem,
        isMuhafadzoh: Boolean,
        scoresMap: Map<String, Map<String, ExamScoreValue>>,
        checksMap: Map<String, Map<String, Map<String, Boolean>>>,
        taftisyCurriculum: Map<String, List<String>> = CurriculumData.CURRICULUM
    ): Boolean {
        return if (isMuhafadzoh) {
            isMuhafadzohRemidiParticipant(scoresMap["utama"]?.get(student.id)?.bayan)
        } else {
            isTaftisyRemidiParticipant(student, checksMap["utama"]?.get(student.id).orEmpty(), taftisyCurriculum)
        }
    }

    private fun resolveEffectiveScores(
        scoresMap: Map<String, Map<String, ExamScoreValue>>,
        examKind: ExamKind,
        remidiFilter: RemidiDashboardFilter
    ): Map<String, ExamScoreValue> {
        return when (remidiFilter) {
            RemidiDashboardFilter.SESI_DIPILIH -> scoresMap[examKind.phase].orEmpty()
            RemidiDashboardFilter.KHUSUS_REMIDI -> scoresMap["remidi"].orEmpty()
            RemidiDashboardFilter.GABUNGAN_AKHIR -> {
                if (examKind.phase == "pra") {
                    scoresMap["pra"].orEmpty()
                } else {
                    val utama = scoresMap["utama"].orEmpty()
                    val remidi = scoresMap["remidi"].orEmpty()
                    val merged = mutableMapOf<String, ExamScoreValue>()
                    (utama.keys + remidi.keys).forEach { sid ->
                        val u = utama[sid]
                        val r = remidi[sid]
                        merged[sid] = when {
                            isMuhafadzohPassed(u?.bayan) -> u!!
                            isMuhafadzohRemidiParticipant(u?.bayan) &&
                                r != null && (r.bayan.isNotBlank() || r.score.isNotBlank()) -> r
                            u != null -> u
                            else -> ExamScoreValue()
                        }
                    }
                    merged
                }
            }
        }
    }

    private fun resolveEffectiveChecks(
        students: List<StudentItem>,
        checksMap: Map<String, Map<String, Map<String, Boolean>>>,
        examKind: ExamKind,
        remidiFilter: RemidiDashboardFilter,
        taftisyCurriculum: Map<String, List<String>> = CurriculumData.CURRICULUM
    ): Map<String, Map<String, Boolean>> {
        return when (remidiFilter) {
            RemidiDashboardFilter.SESI_DIPILIH -> checksMap[examKind.phase].orEmpty()
            RemidiDashboardFilter.KHUSUS_REMIDI -> checksMap["remidi"].orEmpty()
            RemidiDashboardFilter.GABUNGAN_AKHIR -> {
                if (examKind.phase == "pra") {
                    checksMap["pra"].orEmpty()
                } else {
                    val utama = checksMap["utama"].orEmpty()
                    val remidi = checksMap["remidi"].orEmpty()
                    val merged = mutableMapOf<String, Map<String, Boolean>>()
                    students.forEach { s ->
                        val uChecks = utama[s.id].orEmpty()
                        val rChecks = remidi[s.id].orEmpty()
                        merged[s.id] = when {
                            isTaftisyPassed(s, uChecks, taftisyCurriculum) -> uChecks
                            isTaftisyRemidiParticipant(s, uChecks, taftisyCurriculum) && rChecks.isNotEmpty() -> {
                                // Combine utama passed subjects + remidi checked subjects
                                val combined = uChecks.toMutableMap()
                                rChecks.forEach { (k, v) -> if (v) combined[k] = true }
                                combined
                            }
                            else -> uChecks
                        }
                    }
                    merged
                }
            }
        }
    }

    fun compute(
        students: List<StudentItem>,
        scoresMap: Map<String, Map<String, ExamScoreValue>>,
        checksMap: Map<String, Map<String, Map<String, Boolean>>>,
        examKind: ExamKind,
        genderFilter: String,
        classFilter: String,
        remidiFilter: RemidiDashboardFilter = RemidiDashboardFilter.SESI_DIPILIH,
        taftisyCurriculum: Map<String, List<String>> = CurriculumData.CURRICULUM
    ): DashboardAnalytics {
        val genderFiltered = when (genderFilter) {
            "Putra" -> students.filter { it.gender.equals("Putra", ignoreCase = true) }
            "Putri" -> students.filter { it.gender.equals("Putri", ignoreCase = true) }
            else -> students
        }

        val isMuh = examKind.isMuhafadzoh

        val baseForScope = if (remidiFilter == RemidiDashboardFilter.KHUSUS_REMIDI) {
            genderFiltered.filter { needsUtamaRemidi(it, isMuh, scoresMap, checksMap, taftisyCurriculum) }
        } else {
            genderFiltered
        }

        val effectiveScores = resolveEffectiveScores(scoresMap, examKind, remidiFilter)
        val effectiveChecks = resolveEffectiveChecks(baseForScope, checksMap, examKind, remidiFilter, taftisyCurriculum)

        // Group by class within genderFilter & remidiFilter for full class & angkatan rankings
        val byClass = baseForScope.groupBy { it.classId }
        val allClassRecaps = byClass.entries.map { (cls, list) ->
            buildClassRecap(cls, list, effectiveScores, effectiveChecks, isMuh, taftisyCurriculum)
        }.sortedBy { it.classId }

        val rankedClasses = allClassRecaps.sortedWith(
            compareByDescending<ClassRecapItem> { it.avgPoints }
                .thenByDescending { it.successRate }
                .thenByDescending { it.totalPoints }
        )

        val overallBestClass = rankedClasses.firstOrNull()
        val secondBestClass = rankedClasses.getOrNull(1)
        val overallWorstClass = rankedClasses.lastOrNull()

        // Group by angkatan
        val studentsByAngkatan = baseForScope.groupBy {
            CurriculumData.extractAngkatan(it.classId, it.type)
        }
        val angkatanRankings = allClassRecaps
            .groupBy { it.angkatan }
            .entries
            .sortedBy { it.key }
            .map { (angkatan, clsList) ->
                val sortedInGrade = clsList.sortedWith(
                    compareByDescending<ClassRecapItem> { it.avgPoints }
                        .thenByDescending { it.successRate }
                )
                val totalStu = clsList.sumOf { it.totalStudents }
                val totalPts = clsList.sumOf { it.totalPoints }
                val passedCount = if (isMuh) {
                    clsList.sumOf { it.jayyid + it.mutawasit }
                } else {
                    clsList.sumOf { it.tam }
                }
                val avg = if (totalStu > 0) totalPts.toDouble() / totalStu else 0.0
                val rate = if (totalStu > 0) ((passedCount * 100.0) / totalStu).toInt() else 0
                val distinctClassGenders = clsList.map { it.genderLabel }.distinct()
                val gradeGenderLabel = when {
                    genderFilter == "Putra" -> "Putra"
                    genderFilter == "Putri" -> "Putri"
                    distinctClassGenders.size == 1 -> distinctClassGenders.first()
                    distinctClassGenders.isEmpty() -> "-"
                    else -> "Putra/Putri"
                }
                val (gradeBestGender, gradeWorstGender) = when (genderFilter) {
                    "Putra" -> "Putra" to "Putra"
                    "Putri" -> "Putri" to "Putri"
                    else -> resolveBestWorstGenderLabels(
                        students = studentsByAngkatan[angkatan].orEmpty(),
                        phaseScores = effectiveScores,
                        phaseChecks = effectiveChecks,
                        isMuh = isMuh,
                        taftisyCurriculum = taftisyCurriculum
                    )
                }
                AngkatanRankingItem(
                    angkatan = angkatan,
                    totalStudents = totalStu,
                    avgPoints = avg,
                    totalPoints = totalPts,
                    successRate = rate,
                    bestClass = sortedInGrade.firstOrNull(),
                    worstClass = sortedInGrade.lastOrNull(),
                    genderLabel = gradeGenderLabel,
                    bestGenderLabel = gradeBestGender,
                    worstGenderLabel = gradeWorstGender
                )
            }

        val sortedAngkatan = angkatanRankings.sortedWith(
            compareByDescending<AngkatanRankingItem> { it.avgPoints }
                .thenByDescending { it.successRate }
        )
        val overallBestAngkatan = sortedAngkatan.firstOrNull()
        val overallWorstAngkatan = sortedAngkatan.lastOrNull()

        // Apply classFilter for headline metrics, breakdown & detailed cards
        val targetStudents = if (classFilter == "Semua Kelas") {
            baseForScope
        } else {
            baseForScope.filter { it.classId == classFilter }
        }

        val visibleRecaps = if (classFilter == "Semua Kelas") {
            allClassRecaps
        } else {
            allClassRecaps.filter { it.classId == classFilter }
        }

        var r = 0
        var m = 0
        var j = 0
        var tam = 0
        var naqish = 0
        var ghoib = 0
        val problematic = mutableListOf<ProblematicStudent>()

        for (student in targetStudents) {
            if (isMuh) {
                val bayan = effectiveScores[student.id]?.bayan?.uppercase().orEmpty()
                when (bayan) {
                    "J" -> j++
                    "M" -> m++
                    "R" -> {
                        r++
                        problematic.add(ProblematicStudent(student, "Rodi'"))
                    }
                    else -> {
                        ghoib++
                        problematic.add(ProblematicStudent(student, "Ghoib"))
                    }
                }
            } else {
                val curriculum = taftisyCurriculum[student.type].orEmpty()
                val checks = effectiveChecks[student.id].orEmpty()
                if (checks.isEmpty()) {
                    ghoib++
                    problematic.add(ProblematicStudent(student, "Ghoib"))
                } else {
                    val checkedCount = curriculum.count { checks[it] == true }
                    if (curriculum.isNotEmpty() && checkedCount == curriculum.size) {
                        tam++
                    } else {
                        naqish++
                        problematic.add(ProblematicStudent(student, "Naqish"))
                    }
                }
            }
        }

        val total = targetStudents.size
        val passed = if (isMuh) (j + m) else tam
        val successRate = if (total > 0) ((passed * 100.0) / total).toInt() else 0

        // Compute Remidi vs Utama evaluation summary on full classFilter cohort (not narrowed by remidiOnly)
        val evalCohort = if (classFilter == "Semua Kelas") {
            genderFiltered
        } else {
            genderFiltered.filter { it.classId == classFilter }
        }
        var passedUtamaCount = 0
        var needRemidiCount = 0
        var passedViaRemidiCount = 0
        for (s in evalCohort) {
            val passedUtama = if (isMuh) {
                isMuhafadzohPassed(scoresMap["utama"]?.get(s.id)?.bayan)
            } else {
                isTaftisyPassed(s, checksMap["utama"]?.get(s.id).orEmpty(), taftisyCurriculum)
            }
            if (passedUtama) {
                passedUtamaCount++
            } else if (needsUtamaRemidi(s, isMuh, scoresMap, checksMap, taftisyCurriculum)) {
                needRemidiCount++
                val passedRemidi = if (isMuh) {
                    isMuhafadzohPassed(scoresMap["remidi"]?.get(s.id)?.bayan)
                } else {
                    val mergedChecks = checksMap["utama"]?.get(s.id).orEmpty().toMutableMap()
                    checksMap["remidi"]?.get(s.id).orEmpty().forEach { (k, v) -> if (v) mergedChecks[k] = true }
                    isTaftisyPassed(s, mergedChecks, taftisyCurriculum)
                }
                if (passedRemidi) passedViaRemidiCount++
            }
        }
        val stillFailing = (needRemidiCount - passedViaRemidiCount).coerceAtLeast(0)
        val evalTotal = evalCohort.size
        val finalRate = if (evalTotal > 0) (((passedUtamaCount + passedViaRemidiCount) * 100.0) / evalTotal).toInt() else 0

        return DashboardAnalytics(
            examKind = examKind,
            remidiFilter = remidiFilter,
            totalStudents = total,
            successRate = successRate,
            jayyid = j,
            mutawasit = m,
            rodi = r,
            tam = tam,
            naqish = naqish,
            ghoib = ghoib,
            problematic = problematic,
            classRecaps = visibleRecaps,
            overallBestClass = overallBestClass,
            secondBestClass = secondBestClass,
            overallWorstClass = overallWorstClass,
            angkatanRankings = angkatanRankings,
            overallBestAngkatan = overallBestAngkatan,
            overallWorstAngkatan = overallWorstAngkatan,
            remidiEvaluation = RemidiEvaluationSummary(
                totalStudents = evalTotal,
                passedUtamaCount = passedUtamaCount,
                needRemidiCount = needRemidiCount,
                passedViaRemidiCount = passedViaRemidiCount,
                stillFailingAfterRemidiCount = stillFailing,
                finalSuccessRate = finalRate
            )
        )
    }

    private fun buildClassRecap(
        classId: String,
        students: List<StudentItem>,
        phaseScores: Map<String, ExamScoreValue>,
        phaseChecks: Map<String, Map<String, Boolean>>,
        isMuh: Boolean,
        taftisyCurriculum: Map<String, List<String>> = CurriculumData.CURRICULUM
    ): ClassRecapItem {
        var j = 0
        var m = 0
        var r = 0
        var tam = 0
        var naqish = 0
        var ghoib = 0
        var points = 0

        for (s in students) {
            if (isMuh) {
                when (phaseScores[s.id]?.bayan?.uppercase()) {
                    "J" -> { j++; points += 3 }
                    "M" -> { m++; points += 2 }
                    "R" -> { r++; points += 1 }
                    else -> { ghoib++ }
                }
            } else {
                val curr = taftisyCurriculum[s.type].orEmpty()
                val checks = phaseChecks[s.id].orEmpty()
                if (checks.isEmpty()) {
                    ghoib++
                } else {
                    val checkedCount = curr.count { checks[it] == true }
                    if (curr.isNotEmpty() && checkedCount == curr.size) {
                        tam++
                        points += 3
                    } else {
                        naqish++
                        points += 1
                    }
                }
            }
        }

        val total = students.size
        val passed = if (isMuh) (j + m) else tam
        val avg = if (total > 0) points.toDouble() / total else 0.0
        val rate = if (total > 0) ((passed * 100.0) / total).toInt() else 0
        val sample = students.firstOrNull()
        val angkatan = CurriculumData.extractAngkatan(classId, sample?.type.orEmpty())
        val genders = students.map { it.gender }.distinct()
        val genderLabel = when {
            genders.size == 1 -> genders.first()
            genders.isEmpty() -> "-"
            else -> "Putra/Putri"
        }

        val (bestGenderLabel, worstGenderLabel) = resolveBestWorstGenderLabels(
            students = students,
            phaseScores = phaseScores,
            phaseChecks = phaseChecks,
            isMuh = isMuh,
            taftisyCurriculum = taftisyCurriculum
        )

        return ClassRecapItem(
            classId = classId,
            angkatan = angkatan,
            genderLabel = genderLabel,
            totalStudents = total,
            avgPoints = avg,
            totalPoints = points,
            successRate = rate,
            jayyid = j,
            mutawasit = m,
            rodi = r,
            tam = tam,
            naqish = naqish,
            ghoib = ghoib,
            bestGenderLabel = bestGenderLabel,
            worstGenderLabel = worstGenderLabel
        )
    }

    private fun computeCohortSuccessRate(
        students: List<StudentItem>,
        phaseScores: Map<String, ExamScoreValue>,
        phaseChecks: Map<String, Map<String, Boolean>>,
        isMuh: Boolean,
        taftisyCurriculum: Map<String, List<String>> = CurriculumData.CURRICULUM
    ): Int {
        if (students.isEmpty()) return 0
        var passed = 0
        for (s in students) {
            if (isMuh) {
                if (isMuhafadzohPassed(phaseScores[s.id]?.bayan)) passed++
            } else {
                if (isTaftisyPassed(s, phaseChecks[s.id].orEmpty(), taftisyCurriculum)) passed++
            }
        }
        return ((passed * 100.0) / students.size).toInt()
    }

    private fun resolveBestWorstGenderLabels(
        students: List<StudentItem>,
        phaseScores: Map<String, ExamScoreValue>,
        phaseChecks: Map<String, Map<String, Boolean>>,
        isMuh: Boolean,
        taftisyCurriculum: Map<String, List<String>> = CurriculumData.CURRICULUM
    ): Pair<String, String> {
        val putra = students.filter { it.gender.equals("Putra", ignoreCase = true) }
        val putri = students.filter { it.gender.equals("Putri", ignoreCase = true) }
        return when {
            putra.isNotEmpty() && putri.isEmpty() -> "Putra" to "Putra"
            putri.isNotEmpty() && putra.isEmpty() -> "Putri" to "Putri"
            putra.isEmpty() && putri.isEmpty() -> {
                val fallback = students.map { it.gender }.distinct()
                val label = if (fallback.size == 1) fallback.first() else "-"
                label to label
            }
            else -> {
                val putraRate = computeCohortSuccessRate(putra, phaseScores, phaseChecks, isMuh, taftisyCurriculum)
                val putriRate = computeCohortSuccessRate(putri, phaseScores, phaseChecks, isMuh, taftisyCurriculum)
                val best = when {
                    putraRate > putriRate -> "Putra"
                    putriRate > putraRate -> "Putri"
                    else -> "Putra/Putri"
                }
                val worst = when {
                    putraRate < putriRate -> "Putra"
                    putriRate < putraRate -> "Putri"
                    else -> "Putra/Putri"
                }
                best to worst
            }
        }
    }
}
