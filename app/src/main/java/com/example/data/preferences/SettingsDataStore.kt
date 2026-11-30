package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ngaoDataStore: DataStore<Preferences> by preferencesDataStore(name = "ngaoguard_settings")

data class NgaoSettings(
    val darkTheme: Boolean = false,
    val languageCode: String = "sw",
    val downloadThreads: Int = 8,
    val autoCleanEnabled: Boolean = true,
    val backgroundGuardEnabled: Boolean = true,
    val autoCleanIntervalHours: Int = 6,
    val overheatThresholdC: Float = 42.0f,
    val autoThermalDataThrottle: Boolean = true,
    val biometricAppLockEnabled: Boolean = false,
    val adBlockerEnabled: Boolean = false,
    val appFirewallEnabled: Boolean = false,
    val totalBytesCleaned: Long = 0L,
    val totalAdsBlocked: Long = 0L,
    val lastSecurityScanAt: Long = 0L,
    val lastCleanupAt: Long = 0L,
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val DOWNLOAD_THREADS = intPreferencesKey("download_threads")
        val AUTO_CLEAN_ENABLED = booleanPreferencesKey("auto_clean_enabled")
        val BACKGROUND_GUARD_ENABLED = booleanPreferencesKey("background_guard_enabled")
        val AUTO_CLEAN_INTERVAL_HOURS = intPreferencesKey("auto_clean_interval_hours")
        val OVERHEAT_THRESHOLD_C = floatPreferencesKey("overheat_threshold_c")
        val AUTO_THERMAL_DATA_THROTTLE = booleanPreferencesKey("auto_thermal_data_throttle")
        val BIOMETRIC_APP_LOCK_ENABLED = booleanPreferencesKey("biometric_app_lock_enabled")
        val AD_BLOCKER_ENABLED = booleanPreferencesKey("ad_blocker_enabled")
        val APP_FIREWALL_ENABLED = booleanPreferencesKey("app_firewall_enabled")
        val TOTAL_BYTES_CLEANED = longPreferencesKey("total_bytes_cleaned")
        val TOTAL_ADS_BLOCKED = longPreferencesKey("total_ads_blocked")
        val LAST_SECURITY_SCAN_AT = longPreferencesKey("last_security_scan_at")
        val LAST_CLEANUP_AT = longPreferencesKey("last_cleanup_at")
    }

    val settingsFlow: Flow<NgaoSettings> = context.ngaoDataStore.data.map { prefs ->
        NgaoSettings(
            darkTheme = prefs[Keys.DARK_THEME] ?: false,
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "sw",
            downloadThreads = prefs[Keys.DOWNLOAD_THREADS] ?: 8,
            autoCleanEnabled = prefs[Keys.AUTO_CLEAN_ENABLED] ?: true,
            backgroundGuardEnabled = prefs[Keys.BACKGROUND_GUARD_ENABLED] ?: true,
            autoCleanIntervalHours = prefs[Keys.AUTO_CLEAN_INTERVAL_HOURS] ?: 6,
            overheatThresholdC = prefs[Keys.OVERHEAT_THRESHOLD_C] ?: 42.0f,
            autoThermalDataThrottle = prefs[Keys.AUTO_THERMAL_DATA_THROTTLE] ?: true,
            biometricAppLockEnabled = prefs[Keys.BIOMETRIC_APP_LOCK_ENABLED] ?: false,
            adBlockerEnabled = prefs[Keys.AD_BLOCKER_ENABLED] ?: false,
            appFirewallEnabled = prefs[Keys.APP_FIREWALL_ENABLED] ?: false,
            totalBytesCleaned = prefs[Keys.TOTAL_BYTES_CLEANED] ?: 0L,
            totalAdsBlocked = prefs[Keys.TOTAL_ADS_BLOCKED] ?: 0L,
            lastSecurityScanAt = prefs[Keys.LAST_SECURITY_SCAN_AT] ?: 0L,
            lastCleanupAt = prefs[Keys.LAST_CLEANUP_AT] ?: 0L,
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.ngaoDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setLanguageCode(code: String) {
        context.ngaoDataStore.edit { it[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun setDownloadThreads(threads: Int) {
        context.ngaoDataStore.edit { it[Keys.DOWNLOAD_THREADS] = threads.coerceIn(2, 16) }
    }

    suspend fun setAutoClean(enabled: Boolean, intervalHours: Int? = null) {
        context.ngaoDataStore.edit {
            it[Keys.AUTO_CLEAN_ENABLED] = enabled
            if (intervalHours != null) it[Keys.AUTO_CLEAN_INTERVAL_HOURS] = intervalHours
        }
    }

    suspend fun setBackgroundGuardEnabled(enabled: Boolean) {
        context.ngaoDataStore.edit {
            it[Keys.BACKGROUND_GUARD_ENABLED] = enabled
        }
    }

    suspend fun setOverheatThreshold(tempC: Float) {
        context.ngaoDataStore.edit { it[Keys.OVERHEAT_THRESHOLD_C] = tempC }
    }

    suspend fun setAutoThermalDataThrottle(enabled: Boolean) {
        context.ngaoDataStore.edit { it[Keys.AUTO_THERMAL_DATA_THROTTLE] = enabled }
    }

    suspend fun setBiometricAppLock(enabled: Boolean) {
        context.ngaoDataStore.edit { it[Keys.BIOMETRIC_APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setVpnFlags(adBlocker: Boolean, appFirewall: Boolean) {
        context.ngaoDataStore.edit {
            it[Keys.AD_BLOCKER_ENABLED] = adBlocker
            it[Keys.APP_FIREWALL_ENABLED] = appFirewall
        }
    }

    suspend fun addCleanedBytes(bytes: Long) {
        context.ngaoDataStore.edit {
            it[Keys.TOTAL_BYTES_CLEANED] = (it[Keys.TOTAL_BYTES_CLEANED] ?: 0L) + bytes
            it[Keys.LAST_CLEANUP_AT] = System.currentTimeMillis()
        }
    }

    suspend fun incrementAdsBlocked(delta: Long = 1L) {
        context.ngaoDataStore.edit {
            it[Keys.TOTAL_ADS_BLOCKED] = (it[Keys.TOTAL_ADS_BLOCKED] ?: 0L) + delta
        }
    }

    suspend fun recordSecurityScanTimestamp() {
        context.ngaoDataStore.edit {
            it[Keys.LAST_SECURITY_SCAN_AT] = System.currentTimeMillis()
        }
    }
}
