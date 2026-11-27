package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.SecurityManager
import com.example.domain.CurriculumData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "pumpaktab_prefs")

data class UserPrefsState(
    val themePresetId: String = "midnight_neon",
    val loadingText: String = "MEMUAT PUMPAKTAB...",
    val menuAccessJson: String = "",
    val lastSyncMillis: Long = 0L,
    val biometricEnabled: Boolean = false,
    val lastSignedInAccountKey: String = "",
    val encryptedActiveSession: String = "",
    val sheetId: String = CurriculumData.GOOGLE_SHEET_ID,
    val appLogoPath: String = "",
    val blangkoLogoPath: String = "",
    val profilePhotoPath: String = "",
    val userProfilePhotosJson: String = "{}",
    val appBackgroundPath: String = "",
    val customMuhafadzohLimitsJson: String = "",
    val customTaftisyCurriculumJson: String = "",
    val examSchedulesJson: String = "[]",
    val examinerAssignmentsJson: String = "[]",
    val officerAttendanceJson: String = "[]",
    val studentAttendanceJson: String = "[]",
    val attendanceTimePolicyJson: String = "",
    val juknisDocumentsJson: String = "[]",
    val templateConfigsJson: String = "{}",
    val financeTransactionsJson: String = "[]"
)

class SettingsPreferences(private val context: Context) {
    private object Keys {
        val THEME_PRESET = stringPreferencesKey("theme_preset_id")
        val LOADING_TEXT = stringPreferencesKey("loading_text")
        val MENU_ACCESS_JSON = stringPreferencesKey("menu_access_json")
        val LAST_SYNC_MILLIS = longPreferencesKey("last_sync_millis")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val LAST_SIGNED_IN_KEY = stringPreferencesKey("last_signed_in_key")
        val ENCRYPTED_SESSION = stringPreferencesKey("encrypted_active_session")
        val APP_LOGO_PATH = stringPreferencesKey("app_logo_path")
        val BLANGKO_LOGO_PATH = stringPreferencesKey("blangko_logo_path")
        val PROFILE_PHOTO_PATH = stringPreferencesKey("profile_photo_path")
        val USER_PROFILE_PHOTOS_JSON = stringPreferencesKey("user_profile_photos_json")
        val APP_BACKGROUND_PATH = stringPreferencesKey("app_background_path")
        val CUSTOM_MUHAFADZOH_LIMITS_JSON = stringPreferencesKey("custom_muhafadzoh_limits_json")
        val CUSTOM_TAFTISY_CURRICULUM_JSON = stringPreferencesKey("custom_taftisy_curriculum_json")
        val EXAM_SCHEDULES_JSON = stringPreferencesKey("exam_schedules_json")
        val EXAMINER_ASSIGNMENTS_JSON = stringPreferencesKey("examiner_assignments_json")
        val OFFICER_ATTENDANCE_JSON = stringPreferencesKey("officer_attendance_json")
        val STUDENT_ATTENDANCE_JSON = stringPreferencesKey("student_attendance_json")
        val ATTENDANCE_TIME_POLICY_JSON = stringPreferencesKey("attendance_time_policy_json")
        val JUKNIS_DOCUMENTS_JSON = stringPreferencesKey("juknis_documents_json")
        val TEMPLATE_CONFIGS_JSON = stringPreferencesKey("template_configs_json")
        val FINANCE_TRANSACTIONS_JSON = stringPreferencesKey("finance_transactions_json")
    }

    val prefsFlow: Flow<UserPrefsState> = context.dataStore.data.map { prefs ->
        UserPrefsState(
            themePresetId = prefs[Keys.THEME_PRESET] ?: "midnight_neon",
            loadingText = prefs[Keys.LOADING_TEXT] ?: "MEMUAT PUMPAKTAB...",
            menuAccessJson = prefs[Keys.MENU_ACCESS_JSON] ?: "",
            lastSyncMillis = prefs[Keys.LAST_SYNC_MILLIS] ?: 0L,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            lastSignedInAccountKey = prefs[Keys.LAST_SIGNED_IN_KEY] ?: "",
            encryptedActiveSession = prefs[Keys.ENCRYPTED_SESSION]?.let { SecurityManager.decrypt(it) } ?: "",
            appLogoPath = prefs[Keys.APP_LOGO_PATH] ?: "",
            blangkoLogoPath = prefs[Keys.BLANGKO_LOGO_PATH] ?: "",
            profilePhotoPath = prefs[Keys.PROFILE_PHOTO_PATH] ?: "",
            userProfilePhotosJson = prefs[Keys.USER_PROFILE_PHOTOS_JSON] ?: "{}",
            appBackgroundPath = prefs[Keys.APP_BACKGROUND_PATH] ?: "",
            customMuhafadzohLimitsJson = prefs[Keys.CUSTOM_MUHAFADZOH_LIMITS_JSON] ?: "",
            customTaftisyCurriculumJson = prefs[Keys.CUSTOM_TAFTISY_CURRICULUM_JSON] ?: "",
            examSchedulesJson = prefs[Keys.EXAM_SCHEDULES_JSON] ?: "[]",
            examinerAssignmentsJson = prefs[Keys.EXAMINER_ASSIGNMENTS_JSON] ?: "[]",
            officerAttendanceJson = prefs[Keys.OFFICER_ATTENDANCE_JSON] ?: "[]",
            studentAttendanceJson = prefs[Keys.STUDENT_ATTENDANCE_JSON] ?: "[]",
            attendanceTimePolicyJson = prefs[Keys.ATTENDANCE_TIME_POLICY_JSON] ?: "",
            juknisDocumentsJson = prefs[Keys.JUKNIS_DOCUMENTS_JSON] ?: "[]",
            templateConfigsJson = prefs[Keys.TEMPLATE_CONFIGS_JSON] ?: "{}",
            financeTransactionsJson = prefs[Keys.FINANCE_TRANSACTIONS_JSON] ?: "[]"
        )
    }

    suspend fun setThemePreset(presetId: String) {
        context.dataStore.edit { it[Keys.THEME_PRESET] = presetId }
    }

    suspend fun setLoadingText(text: String) {
        context.dataStore.edit { it[Keys.LOADING_TEXT] = text }
    }

    suspend fun setMenuAccessJson(json: String) {
        context.dataStore.edit { it[Keys.MENU_ACCESS_JSON] = json }
    }

    suspend fun setLastSyncMillis(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC_MILLIS] = millis }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setAppLogoPath(path: String) {
        context.dataStore.edit { it[Keys.APP_LOGO_PATH] = path }
    }

    suspend fun setBlangkoLogoPath(path: String) {
        context.dataStore.edit { it[Keys.BLANGKO_LOGO_PATH] = path }
    }

    suspend fun setProfilePhotoPath(path: String) {
        context.dataStore.edit { it[Keys.PROFILE_PHOTO_PATH] = path }
    }

    suspend fun setUserProfilePhoto(accountKey: String, path: String) {
        context.dataStore.edit { prefs ->
            val current = runCatching {
                org.json.JSONObject(prefs[Keys.USER_PROFILE_PHOTOS_JSON] ?: "{}")
            }.getOrElse { org.json.JSONObject() }
            if (path.isBlank()) {
                current.remove(accountKey)
            } else {
                current.put(accountKey, path)
            }
            prefs[Keys.USER_PROFILE_PHOTOS_JSON] = current.toString()
            prefs[Keys.PROFILE_PHOTO_PATH] = path
        }
    }

    suspend fun mergeRemoteUserPhotos(remotePhotos: Map<String, Pair<String, Boolean>>) {
        if (remotePhotos.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = runCatching {
                org.json.JSONObject(prefs[Keys.USER_PROFILE_PHOTOS_JSON] ?: "{}")
            }.getOrElse { org.json.JSONObject() }
            remotePhotos.forEach { (key, info) ->
                val (remoteUrl, isNewerRemote) = info
                val existingPath = current.optString(key, "")
                val hasValidLocalFile = existingPath.startsWith("/") && java.io.File(existingPath).exists()
                when {
                    remoteUrl.isNotBlank() && (!hasValidLocalFile || isNewerRemote) -> {
                        current.put(key, remoteUrl)
                    }
                    remoteUrl.isBlank() && isNewerRemote -> {
                        current.remove(key)
                    }
                }
            }
            prefs[Keys.USER_PROFILE_PHOTOS_JSON] = current.toString()
        }
    }

    suspend fun setAppBackgroundPath(path: String) {
        context.dataStore.edit { it[Keys.APP_BACKGROUND_PATH] = path }
    }

    suspend fun saveActiveSession(accountKey: String, sessionJson: String) {
        context.dataStore.edit {
            it[Keys.LAST_SIGNED_IN_KEY] = accountKey
            it[Keys.ENCRYPTED_SESSION] = SecurityManager.encrypt(sessionJson)
        }
    }

    suspend fun clearActiveSession() {
        context.dataStore.edit {
            it[Keys.ENCRYPTED_SESSION] = ""
        }
    }

    suspend fun setCustomMuhafadzohLimitsJson(json: String) {
        context.dataStore.edit { it[Keys.CUSTOM_MUHAFADZOH_LIMITS_JSON] = json }
    }

    suspend fun setCustomTaftisyCurriculumJson(json: String) {
        context.dataStore.edit { it[Keys.CUSTOM_TAFTISY_CURRICULUM_JSON] = json }
    }

    suspend fun setExamSchedulesJson(json: String) {
        context.dataStore.edit { it[Keys.EXAM_SCHEDULES_JSON] = json }
    }

    suspend fun setExaminerAssignmentsJson(json: String) {
        context.dataStore.edit { it[Keys.EXAMINER_ASSIGNMENTS_JSON] = json }
    }

    suspend fun setOfficerAttendanceJson(json: String) {
        context.dataStore.edit { it[Keys.OFFICER_ATTENDANCE_JSON] = json }
    }

    suspend fun setStudentAttendanceJson(json: String) {
        context.dataStore.edit { it[Keys.STUDENT_ATTENDANCE_JSON] = json }
    }

    suspend fun setAttendanceTimePolicyJson(json: String) {
        context.dataStore.edit { it[Keys.ATTENDANCE_TIME_POLICY_JSON] = json }
    }

    suspend fun setJuknisDocumentsJson(json: String) {
        context.dataStore.edit { it[Keys.JUKNIS_DOCUMENTS_JSON] = json }
    }

    suspend fun setTemplateConfigsJson(json: String) {
        context.dataStore.edit { it[Keys.TEMPLATE_CONFIGS_JSON] = json }
    }

    suspend fun setFinanceTransactionsJson(json: String) {
        context.dataStore.edit { it[Keys.FINANCE_TRANSACTIONS_JSON] = json }
    }
}
