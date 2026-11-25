package com.example.data.remote

import com.example.domain.CurriculumData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class RemoteAppData(
    val students: List<RemoteStudent>,
    val scores: Map<String, Map<String, Pair<String, String>>>, // phase -> studentId -> (score, bayan)
    val checks: Map<String, Map<String, Map<String, Boolean>>>, // phase -> studentId -> subject -> bool
    val users: Map<String, String>, // role -> password
    val feedPosts: List<RemoteFeedPost>,
    val settings: Map<String, String>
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

object AppsScriptClient {
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(35, TimeUnit.SECONDS)
        .build()

    suspend fun fetchAppData(): Result<RemoteAppData> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("${CurriculumData.APPS_SCRIPT_URL}?action=getData&sheetId=${CurriculumData.GOOGLE_SHEET_ID}")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}: Gagal menghubungi Google Apps Script.")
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
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}: Gagal mengirim aksi $action")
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

    private fun parseRemoteAppData(root: JSONObject): RemoteAppData {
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

        // Exam Data
        val scoresMap = mutableMapOf<String, MutableMap<String, Pair<String, String>>>()
        val checksMap = mutableMapOf<String, MutableMap<String, Map<String, Boolean>>>()
        val examObj = dataObj.optJSONObject("examData")
        listOf("pra", "utama", "remidi").forEach { phase ->
            val pScores = mutableMapOf<String, Pair<String, String>>()
            val pChecks = mutableMapOf<String, Map<String, Boolean>>()
            val phaseObj = examObj?.optJSONObject(phase)
            val scoresObj = phaseObj?.optJSONObject("scores")
            scoresObj?.keys()?.forEach { studentId ->
                val scObj = scoresObj.optJSONObject(studentId)
                if (scObj != null) {
                    val sc = scObj.optString("score", "")
                    val bay = scObj.optString("bayan", "")
                    pScores[studentId] = sc to bay
                }
            }
            val checksObj = phaseObj?.optJSONObject("checks")
            checksObj?.keys()?.forEach { studentId ->
                val stuChecksObj = checksObj.optJSONObject(studentId)
                if (stuChecksObj != null) {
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

        return RemoteAppData(
            students = studentsList,
            scores = scoresMap,
            checks = checksMap,
            users = usersMap,
            feedPosts = feedList,
            settings = settingsMap
        )
    }
}
