package com.rafaelpaula.beamdocs.core.preferences

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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

enum class BackupFolderAccessState {
    NOT_SET,
    AVAILABLE,
    ACCESS_LOST
}

enum class BackupLastOutcomeState {
    NEVER_RUN,
    COMPLETED,
    COMPLETED_WITH_ISSUES,
    FAILED
}

enum class FolderViewMode {
    LIST,
    GRID
}

data class BackupSettings(
    val treeUri: String? = null,
    val folderDisplayName: String? = null,
    val persistedPermissionFlags: Int = 0,
    val autoBackupEnabled: Boolean = false,
    val folderAccessState: BackupFolderAccessState = BackupFolderAccessState.NOT_SET,
    val lastOutcome: BackupLastOutcomeState = BackupLastOutcomeState.NEVER_RUN,
    val lastOutcomeAt: Long? = null,
    val lastExportedCount: Int = 0,
    val lastSkippedCount: Int = 0,
    val lastFailedCount: Int = 0,
    val lastErrorType: String? = null,
    val initialFullBackupCompleted: Boolean = false
)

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
    private val BACKUP_TREE_URI_KEY = stringPreferencesKey("backup_tree_uri")
    private val BACKUP_FOLDER_DISPLAY_NAME_KEY = stringPreferencesKey("backup_folder_display_name")
    private val BACKUP_PERMISSION_FLAGS_KEY = intPreferencesKey("backup_persisted_permission_flags")
    private val BACKUP_ENABLED_KEY = booleanPreferencesKey("backup_enabled")
    private val BACKUP_FOLDER_ACCESS_STATE_KEY = stringPreferencesKey("backup_folder_access_state")
    private val BACKUP_LAST_OUTCOME_KEY = stringPreferencesKey("backup_last_outcome")
    private val BACKUP_LAST_OUTCOME_AT_KEY = longPreferencesKey("backup_last_outcome_at")
    private val BACKUP_LAST_EXPORTED_COUNT_KEY = intPreferencesKey("backup_last_exported_count")
    private val BACKUP_LAST_SKIPPED_COUNT_KEY = intPreferencesKey("backup_last_skipped_count")
    private val BACKUP_LAST_FAILED_COUNT_KEY = intPreferencesKey("backup_last_failed_count")
    private val BACKUP_LAST_ERROR_TYPE_KEY = stringPreferencesKey("backup_last_error_type")
    private val BACKUP_INITIAL_FULL_COMPLETED_KEY = booleanPreferencesKey("backup_initial_full_completed")
    private val FOLDER_VIEW_MODE_KEY = stringPreferencesKey("folder_view_mode")
    private val FOLDER_VIEW_MODE_USER_CHANGED_KEY = booleanPreferencesKey("folder_view_mode_user_changed")
    private val APP_LOCK_ENABLED_KEY = booleanPreferencesKey("app_lock_enabled")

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

    val folderViewModeFlow: Flow<FolderViewMode> = context.dataStore.data.map { preferences ->
        preferences[FOLDER_VIEW_MODE_KEY]
            ?.let { value -> enumValueOrNull<FolderViewMode>(value) }
            ?: FolderViewMode.LIST
    }

    val folderViewModeUserChangedFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[FOLDER_VIEW_MODE_USER_CHANGED_KEY] ?: false
    }

    suspend fun setFolderViewMode(mode: FolderViewMode) {
        context.dataStore.edit { preferences ->
            preferences[FOLDER_VIEW_MODE_KEY] = mode.name
            preferences[FOLDER_VIEW_MODE_USER_CHANGED_KEY] = true
        }
    }

    val appLockEnabledFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[APP_LOCK_ENABLED_KEY] ?: false
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[APP_LOCK_ENABLED_KEY] = enabled
        }
    }

    val backupSettingsFlow: Flow<BackupSettings> = context.dataStore.data.map { preferences ->
        BackupSettings(
            treeUri = preferences[BACKUP_TREE_URI_KEY],
            folderDisplayName = preferences[BACKUP_FOLDER_DISPLAY_NAME_KEY],
            persistedPermissionFlags = preferences[BACKUP_PERMISSION_FLAGS_KEY] ?: 0,
            autoBackupEnabled = preferences[BACKUP_ENABLED_KEY] ?: false,
            folderAccessState = preferences[BACKUP_FOLDER_ACCESS_STATE_KEY]
                ?.let { value -> enumValueOrNull<BackupFolderAccessState>(value) }
                ?: BackupFolderAccessState.NOT_SET,
            lastOutcome = preferences[BACKUP_LAST_OUTCOME_KEY]
                ?.let { value -> enumValueOrNull<BackupLastOutcomeState>(value) }
                ?: BackupLastOutcomeState.NEVER_RUN,
            lastOutcomeAt = preferences[BACKUP_LAST_OUTCOME_AT_KEY],
            lastExportedCount = preferences[BACKUP_LAST_EXPORTED_COUNT_KEY] ?: 0,
            lastSkippedCount = preferences[BACKUP_LAST_SKIPPED_COUNT_KEY] ?: 0,
            lastFailedCount = preferences[BACKUP_LAST_FAILED_COUNT_KEY] ?: 0,
            lastErrorType = preferences[BACKUP_LAST_ERROR_TYPE_KEY],
            initialFullBackupCompleted = preferences[BACKUP_INITIAL_FULL_COMPLETED_KEY] ?: false
        )
    }

    suspend fun saveBackupFolder(
        uri: Uri,
        persistableFlags: Int,
        folderDisplayName: String? = null,
        releasePreviousPermission: Boolean = false
    ) {
        saveBackupFolder(
            uri = OperationalUri.from(uri),
            persistableFlags = persistableFlags,
            folderDisplayName = folderDisplayName,
            releasePreviousPermission = releasePreviousPermission
        )
    }

    suspend fun saveBackupFolder(
        uri: OperationalUri,
        persistableFlags: Int,
        folderDisplayName: String? = null,
        releasePreviousPermission: Boolean = false
    ) {
        val previousUri = backupSettingsFlow.first().treeUri
        val safPermissionToken = uri.rawPersistablePermissionTokenForSafGrant()
        context.dataStore.edit { preferences ->
            // Required to restore persisted SAF folder access across process restarts.
            preferences[BACKUP_TREE_URI_KEY] = safPermissionToken
            if (folderDisplayName.isNullOrBlank()) {
                preferences.remove(BACKUP_FOLDER_DISPLAY_NAME_KEY)
            } else {
                preferences[BACKUP_FOLDER_DISPLAY_NAME_KEY] = folderDisplayName
            }
            preferences[BACKUP_PERMISSION_FLAGS_KEY] = persistableFlags
            preferences[BACKUP_FOLDER_ACCESS_STATE_KEY] = BackupFolderAccessState.AVAILABLE.name
        }
        if (releasePreviousPermission && previousUri != null && previousUri != safPermissionToken) {
            releasePersistedPermission(previousUri)
        }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            val hasFolder = preferences[BACKUP_TREE_URI_KEY]?.isNotBlank() == true
            preferences[BACKUP_ENABLED_KEY] = enabled && hasFolder
        }
    }

    suspend fun updateBackupFolderAccessState(state: BackupFolderAccessState) {
        context.dataStore.edit { preferences ->
            preferences[BACKUP_FOLDER_ACCESS_STATE_KEY] = state.name
        }
    }

    suspend fun updateBackupOutcome(
        outcome: BackupLastOutcomeState,
        exportedCount: Int,
        skippedCount: Int,
        failedCount: Int,
        errorType: String? = null,
        initialFullBackupCompleted: Boolean = false
    ) {
        context.dataStore.edit { preferences ->
            preferences[BACKUP_LAST_OUTCOME_KEY] = outcome.name
            preferences[BACKUP_LAST_OUTCOME_AT_KEY] = System.currentTimeMillis()
            preferences[BACKUP_LAST_EXPORTED_COUNT_KEY] = exportedCount
            preferences[BACKUP_LAST_SKIPPED_COUNT_KEY] = skippedCount
            preferences[BACKUP_LAST_FAILED_COUNT_KEY] = failedCount
            if (errorType == null) {
                preferences.remove(BACKUP_LAST_ERROR_TYPE_KEY)
            } else {
                preferences[BACKUP_LAST_ERROR_TYPE_KEY] = errorType
            }
            if (initialFullBackupCompleted) {
                preferences[BACKUP_INITIAL_FULL_COMPLETED_KEY] = true
            }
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

    private fun releasePersistedPermission(uriString: String) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        val permission = context.contentResolver.persistedUriPermissions
            .firstOrNull { permission -> permission.uri == uri }
            ?: return
        val flags = buildList {
            if (permission.isReadPermission) add(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (permission.isWritePermission) add(android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }.fold(0) { acc, flag -> acc or flag }
        if (flags != 0) {
            runCatching {
                context.contentResolver.releasePersistableUriPermission(uri, flags)
            }
        }
    }

    private inline fun <reified T : Enum<T>> enumValueOrNull(value: String): T? =
        runCatching { enumValueOf<T>(value) }.getOrNull()
}
