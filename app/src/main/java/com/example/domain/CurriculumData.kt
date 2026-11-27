package com.example.domain

object CurriculumData {
    const val GOOGLE_SHEET_ID = "1ZljusFEDbm76hAPVwp0j-_ZVLsgPudaw-3KpMz59ywY"
    const val APPS_SCRIPT_URL =
        "https://script.google.com/macros/s/AKfycbxIByfpG1u_uLa5ZmLmaJJpQtV7DtF2ynNFljL7F65YOHwLiEX_v2vP-Ek8jzd9sto4SQ/exec"

    val ROLES = listOf("Admin", "Penyimak", "Korektor", "Panitia", "Wali Kelas")

    val MENU_IDS = listOf("dash", "nilai", "data", "agenda", "keuangan", "surat", "feed", "set")

    val DEFAULT_MENU_ACCESS: Map<String, List<String>> = mapOf(
        "Admin" to listOf("dash", "nilai", "data", "agenda", "keuangan", "surat", "feed", "set"),
        "Panitia" to listOf("dash", "nilai", "data", "agenda", "keuangan", "surat", "feed", "set"),
        "Penyimak" to listOf("dash", "nilai", "data", "agenda", "feed"),
        "Korektor" to listOf("dash", "nilai", "data", "agenda", "feed"),
        "Wali Kelas" to listOf("dash", "data", "agenda", "surat", "feed")
    )

    val CURRICULUM: Map<String, List<String>> = mapOf(
        "1" to listOf("Safinatun Najah", "Aqidatul 'Awam", "Hidayatus Sibyan", "Jurumiyah Jawa", "Pegon"),
        "2" to listOf("Tanwirul Hija", "Fathul Mubin Juz 1", "Taisirul Kholaq", "Tuhfatus Tsaniyah", "Tasrif Istilahi"),
        "3" to listOf("Sullamut Taufiq", "Khoridatul Bahiyyah", "At-Tahliyah", "Tuhfatus Tsaniyah", "Tasrif Lughowi"),
        "4I" to listOf("Fathul Qorib", "Pegon/Sanusiyyah", "Ta'limul Muta'allim", "Matan Jurumiyah", "Tasrif Istilahi"),
        "4N" to listOf("Fathul Qorib", "Nurul 'Uyun/Sanusiyyah", "Ta'limul Muta'allim", "Taqrirat Jurumiyah", "Qowaid Shorfiyah Juz 1"),
        "5I" to listOf("Fathul Qorib", "Kifayatul Awam", "Al-I'lal", "Fushul Al Fikriyah", "Tasrif Lughowi"),
        "5N" to listOf("Fathul Qorib", "Kifayatul Awam", "Al-I'lal", "Fushul Al Fikriyah", "Qowaid Shorfiyah Juz 2"),
        "6" to listOf("Fathul Qorib", "Al-Arba'in An-Nawawi", "Nashoihul 'Ibad", "Taqrirat Al-'Imriti", "Ibanah wal Ifadhoh")
    )

    data class MemorizationLimit(
        val nadhom: String,
        val r: String,
        val m: String,
        val j: String
    ) {
        val isArabic: Boolean
            get() = nadhom.contains("tasrif", ignoreCase = true) ||
                r.any { it in '\u0600'..'\u06FF' }
    }

    val MEMORIZATION_LIMITS: Map<String, Map<String, MemorizationLimit>> = mapOf(
        "1" to mapOf(
            "1" to MemorizationLimit("JURUMIYYAH JAWA", "1-76", "77-86", "87-100"),
            "2" to MemorizationLimit("JURUMIYYAH JAWA", "87-146", "147-165", "166-171")
        ),
        "2" to mapOf(
            "1" to MemorizationLimit("TASRIF ISTILAHI", "أبرأ - تواعد", "ناساً - أجار", "فعل - ليعض"),
            "2" to MemorizationLimit("TASRIF ISTILAHI", "افعل - اطمأن", "تفعل - احرنجم", "تفعل - تكلّم")
        ),
        "3" to mapOf(
            "1" to MemorizationLimit("TASRIF LUGHOWI", "ليقعن - ليصونن", "ليعد - ليولد", "فعل - يرضى"),
            "2" to MemorizationLimit("TASRIF LUGHOWI", "وقور - مجنون", "فاء - خان", "يفعل - مرمى")
        ),
        "4I" to mapOf(
            "1" to MemorizationLimit("TASRIF ISTILAHI", "أبرأ - تواعد", "ناساً - أجار", "فعل - ليعض"),
            "2" to MemorizationLimit("TASRIF ISTILAHI", "افعل - اطمأن", "تفعل - احرنجم", "تفعل - تكلّم")
        ),
        "4N" to mapOf(
            "1" to MemorizationLimit("QOIDAH SHORFIYYAH JUZ 1", "1-35", "36-43", "44-51"),
            "2" to MemorizationLimit("QOIDAH SHORFIYYAH JUZ 1", "45-61", "62-69", "70-80")
        ),
        "5I" to mapOf(
            "1" to MemorizationLimit("TASRIF LUGHOWI", "ليقعن - ليصونن", "ليعد - ليولد", "فعل - يرضى"),
            "2" to MemorizationLimit("TASRIF LUGHOWI", "وقور - مجنون", "فاء - خان", "يفعل - مرمى")
        ),
        "5N" to mapOf(
            "1" to MemorizationLimit("QOIDAH SHORFIYYAH JUZ 2", "1-42", "43-55", "56-62"),
            "2" to MemorizationLimit("QOIDAH SHORFIYYAH JUZ 2", "57-90", "91-100", "101-107")
        ),
        "6" to mapOf(
            "1" to MemorizationLimit("AL-IMRITHY", "1-104", "105-119", "120-132"),
            "2" to MemorizationLimit("AL-IMRITHY", "121-232", "234-247", "248-254")
        )
    )

    fun parseRange(rangeStr: String): IntRange? {
        val parts = rangeStr.split("-")
        if (parts.size != 2) return null
        val min = parts[0].trim().toIntOrNull() ?: return null
        val max = parts[1].trim().toIntOrNull() ?: return null
        return min..max
    }

    fun calculateAlBayan(scoreInput: String, limit: MemorizationLimit?): String? {
        if (limit == null || limit.isArabic) return null
        val numScore = scoreInput.trim().toIntOrNull() ?: return null
        val rRange = parseRange(limit.r)
        val mRange = parseRange(limit.m)
        val jRange = parseRange(limit.j)
        if (jRange != null && numScore >= jRange.first) return "J"
        if (mRange != null && numScore in mRange) return "M"
        if (rRange != null && numScore in rRange) return "R"
        return if (numScore > 0) "R" else null
    }

    fun extractAngkatan(classId: String, type: String = ""): String {
        val digitsFromClass = classId.trim().takeWhile { it.isDigit() }
        if (digitsFromClass.isNotEmpty()) return "Angkatan $digitsFromClass"
        val digitsFromType = type.trim().takeWhile { it.isDigit() }
        if (digitsFromType.isNotEmpty()) return "Angkatan $digitsFromType"
        return "Angkatan Lainnya"
    }

    fun mergeMuhafadzohLimits(customJson: String): Map<String, Map<String, MemorizationLimit>> {
        val merged = MEMORIZATION_LIMITS.mapValues { it.value.toMutableMap() }.toMutableMap()
        if (customJson.isBlank() || customJson == "{}") return merged
        return runCatching {
            val root = org.json.JSONObject(customJson)
            val removedArr = root.optJSONArray("__removed")
            if (removedArr != null) {
                for (i in 0 until removedArr.length()) {
                    val token = removedArr.optString(i)
                    val parts = token.split("::")
                    if (parts.size == 2) {
                        merged[parts[0]]?.remove(parts[1])
                        if (merged[parts[0]]?.isEmpty() == true) merged.remove(parts[0])
                    } else if (parts.size == 1) {
                        merged.remove(parts[0])
                    }
                }
            }
            root.keys().forEach { tingkatan ->
                if (tingkatan == "__removed") return@forEach
                val semObj = root.optJSONObject(tingkatan) ?: return@forEach
                val semMap = merged.getOrPut(tingkatan) { mutableMapOf() }
                semObj.keys().forEach { semester ->
                    val limObj = semObj.optJSONObject(semester) ?: return@forEach
                    semMap[semester] = MemorizationLimit(
                        nadhom = limObj.optString("nadhom", ""),
                        r = limObj.optString("r", ""),
                        m = limObj.optString("m", ""),
                        j = limObj.optString("j", "")
                    )
                }
            }
            merged.mapValues { it.value.toMap() }
        }.getOrDefault(MEMORIZATION_LIMITS)
    }

    fun encodeMuhafadzohLimits(
        currentMap: Map<String, Map<String, MemorizationLimit>>
    ): String {
        val root = org.json.JSONObject()
        val removed = org.json.JSONArray()
        MEMORIZATION_LIMITS.forEach { (tingkatan, semMap) ->
            semMap.keys.forEach { semester ->
                if (currentMap[tingkatan]?.containsKey(semester) != true) {
                    removed.put("$tingkatan::$semester")
                }
            }
        }
        if (removed.length() > 0) root.put("__removed", removed)
        currentMap.forEach { (tingkatan, semMap) ->
            val semObj = org.json.JSONObject()
            semMap.forEach { (semester, lim) ->
                val defaultLim = MEMORIZATION_LIMITS[tingkatan]?.get(semester)
                if (defaultLim != lim) {
                    semObj.put(
                        semester,
                        org.json.JSONObject().apply {
                            put("nadhom", lim.nadhom)
                            put("r", lim.r)
                            put("m", lim.m)
                            put("j", lim.j)
                        }
                    )
                }
            }
            if (semObj.length() > 0) root.put(tingkatan, semObj)
        }
        return root.toString()
    }

    fun mergeTaftisyCurriculum(customJson: String): Map<String, List<String>> {
        val merged = CURRICULUM.toMutableMap()
        if (customJson.isBlank() || customJson == "{}") return merged
        return runCatching {
            val root = org.json.JSONObject(customJson)
            val removedArr = root.optJSONArray("__removed")
            if (removedArr != null) {
                for (i in 0 until removedArr.length()) {
                    merged.remove(removedArr.optString(i))
                }
            }
            root.keys().forEach { angkatan ->
                if (angkatan == "__removed") return@forEach
                val arr = root.optJSONArray(angkatan) ?: return@forEach
                val books = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val b = arr.optString(i).trim()
                    if (b.isNotEmpty()) books.add(b)
                }
                merged[angkatan] = books
            }
            merged.toMap()
        }.getOrDefault(CURRICULUM)
    }

    fun encodeTaftisyCurriculum(currentMap: Map<String, List<String>>): String {
        val root = org.json.JSONObject()
        val removed = org.json.JSONArray()
        CURRICULUM.keys.forEach { angkatan ->
            if (!currentMap.containsKey(angkatan)) removed.put(angkatan)
        }
        if (removed.length() > 0) root.put("__removed", removed)
        currentMap.forEach { (angkatan, books) ->
            if (CURRICULUM[angkatan] != books) {
                root.put(angkatan, org.json.JSONArray(books))
            }
        }
        return root.toString()
    }
}
