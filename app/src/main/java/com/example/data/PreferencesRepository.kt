package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.exnessDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "exness_terminal_preferences",
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val KEEP_SCREEN_AWAKE = booleanPreferencesKey("keep_screen_awake")
        val DESKTOP_MODE = booleanPreferencesKey("desktop_mode")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val AUTO_LOCK_GRACE_SECONDS = intPreferencesKey("auto_lock_grace_seconds")
        val TOOLBAR_HANDLE_BIAS = floatPreferencesKey("toolbar_handle_bias")
    }

    val userPreferencesFlow: Flow<UserPreferences> = context.exnessDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserPreferences(
                keepScreenAwake = prefs[Keys.KEEP_SCREEN_AWAKE] ?: true,
                desktopModeEnabled = prefs[Keys.DESKTOP_MODE] ?: false,
                appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
                biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: true,
                pinHash = prefs[Keys.PIN_HASH] ?: "",
                pinSalt = prefs[Keys.PIN_SALT] ?: "",
                autoLockGraceSeconds = prefs[Keys.AUTO_LOCK_GRACE_SECONDS] ?: 30,
                toolbarHandleBias = (prefs[Keys.TOOLBAR_HANDLE_BIAS] ?: 0.78f).coerceIn(0.12f, 0.88f),
            )
        }

    suspend fun setKeepScreenAwake(enabled: Boolean) {
        context.exnessDataStore.edit { it[Keys.KEEP_SCREEN_AWAKE] = enabled }
    }

    suspend fun setDesktopMode(enabled: Boolean) {
        context.exnessDataStore.edit { it[Keys.DESKTOP_MODE] = enabled }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.exnessDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setAutoLockGraceSeconds(seconds: Int) {
        context.exnessDataStore.edit { it[Keys.AUTO_LOCK_GRACE_SECONDS] = seconds }
    }

    suspend fun setToolbarHandleBias(bias: Float) {
        context.exnessDataStore.edit {
            it[Keys.TOOLBAR_HANDLE_BIAS] = bias.coerceIn(0.12f, 0.88f)
        }
    }

    suspend fun savePinAndEnableLock(pinHash: String, pinSalt: String) {
        context.exnessDataStore.edit { prefs ->
            prefs[Keys.PIN_HASH] = pinHash
            prefs[Keys.PIN_SALT] = pinSalt
            prefs[Keys.APP_LOCK_ENABLED] = true
        }
    }

    suspend fun disableAppLock() {
        context.exnessDataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = false
            prefs.remove(Keys.PIN_HASH)
            prefs.remove(Keys.PIN_SALT)
        }
    }
}
