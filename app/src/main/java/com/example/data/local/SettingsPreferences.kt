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
    val appBackgroundPath: String = ""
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
            appBackgroundPath = prefs[Keys.APP_BACKGROUND_PATH] ?: ""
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
}
