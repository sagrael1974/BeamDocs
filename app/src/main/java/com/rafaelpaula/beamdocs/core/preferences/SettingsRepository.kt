package com.rafaelpaula.beamdocs.core.preferences

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "settings")

const val FREE_MONTHLY_SCAN_PAGE_LIMIT = 20

data class ScanPageQuota(
    val usedPages: Int,
    val limitPages: Int = FREE_MONTHLY_SCAN_PAGE_LIMIT
) {
    val remainingPages: Int = (limitPages - usedPages).coerceAtLeast(0)
}

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val THEME_MODE_KEY = stringPreferencesKey("theme_mode")
    private val LANGUAGE_KEY = stringPreferencesKey("app_language")
    private val IS_PRO_KEY = androidx.datastore.preferences.core.booleanPreferencesKey("is_pro_unlocked")
    private val SCAN_COUNT_KEY = intPreferencesKey("scan_count")
    private val SCANNED_PAGES_MONTH_KEY = intPreferencesKey("scanned_pages_month")
    private val SCANNED_PAGES_MONTH_ID_KEY = stringPreferencesKey("scanned_pages_month_key")

    val languageFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[LANGUAGE_KEY] ?: "system"
    }

    suspend fun setLanguage(language: String) {
        context.dataStore.edit { preferences ->
            preferences[LANGUAGE_KEY] = language
        }
    }

    val isProUnlockedFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[IS_PRO_KEY] ?: false
    }

    suspend fun setProStatus(unlocked: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[IS_PRO_KEY] = unlocked
        }
    }

    val scanCountFlow: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[SCAN_COUNT_KEY] ?: 0
    }

    val scanPageQuotaFlow: Flow<ScanPageQuota> = context.dataStore.data.map { preferences ->
        val currentMonth = currentMonthKey()
        val storedMonth = preferences[SCANNED_PAGES_MONTH_ID_KEY]
        val used = if (storedMonth == currentMonth) {
            preferences[SCANNED_PAGES_MONTH_KEY] ?: 0
        } else {
            0
        }
        ScanPageQuota(usedPages = used)
    }

    suspend fun incrementScanCount() {
        context.dataStore.edit { preferences ->
            val current = preferences[SCAN_COUNT_KEY] ?: 0
            preferences[SCAN_COUNT_KEY] = current + 1
        }
    }

    suspend fun addScannedPages(pageCount: Int) {
        context.dataStore.edit { preferences ->
            val currentMonth = currentMonthKey()
            val storedMonth = preferences[SCANNED_PAGES_MONTH_ID_KEY]
            val current = if (storedMonth == currentMonth) {
                preferences[SCANNED_PAGES_MONTH_KEY] ?: 0
            } else {
                0
            }
            preferences[SCANNED_PAGES_MONTH_ID_KEY] = currentMonth
            preferences[SCANNED_PAGES_MONTH_KEY] = current + pageCount.coerceAtLeast(0)
        }
    }

    val themeModeFlow: Flow<ThemeMode> = context.dataStore.data.map { preferences ->
        val themeName = preferences[THEME_MODE_KEY] ?: ThemeMode.SYSTEM.name
        try {
            ThemeMode.valueOf(themeName)
        } catch (e: IllegalArgumentException) {
            ThemeMode.SYSTEM
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { preferences ->
            preferences[THEME_MODE_KEY] = mode.name
        }
    }

    private val ANALYTICS_ENABLED_KEY = androidx.datastore.preferences.core.booleanPreferencesKey("analytics_enabled")

    val analyticsEnabledFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[ANALYTICS_ENABLED_KEY] ?: false
    }

    suspend fun setAnalyticsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[ANALYTICS_ENABLED_KEY] = enabled
        }
    }

    private fun currentMonthKey(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
}
