package com.rafaelpaula.beamdocs.settings.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rafaelpaula.beamdocs.core.settings.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.settings.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PersistedSafPermissionToken
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

internal val Context.dataStore by preferencesDataStore(name = "settings")

@Singleton
class DataStoreSettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock
) : SettingsRepository, DocumentSettingsRepository, DocumentNamingSettings {
    private val THEME_MODE_KEY = stringPreferencesKey("theme_mode")
    private val DOCUMENT_NAMING_MODE_KEY = stringPreferencesKey("document_naming_mode")
    private val LANGUAGE_KEY = stringPreferencesKey("app_language")
    private val IS_PRO_KEY = androidx.datastore.preferences.core.booleanPreferencesKey("is_pro_unlocked")
    private val SCAN_COUNT_KEY = intPreferencesKey("scan_count")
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
    private val BDBAK_LAST_OUTCOME_KEY = stringPreferencesKey("bdbak_last_outcome")
    private val BDBAK_LAST_OUTCOME_AT_KEY = longPreferencesKey("bdbak_last_outcome_at")
    private val BDBAK_LAST_EXPORTED_COUNT_KEY = intPreferencesKey("bdbak_last_exported_count")
    private val BDBAK_LAST_SKIPPED_COUNT_KEY = intPreferencesKey("bdbak_last_skipped_count")
    private val BDBAK_LAST_ERROR_TYPE_KEY = stringPreferencesKey("bdbak_last_error_type")
    private val BDBAK_LAST_SIGNATURE_SKIPPED_KEY = booleanPreferencesKey("bdbak_last_signature_skipped")
    private val SMART_IGNORED_SUGGESTIONS_KEY = stringSetPreferencesKey("smart_ignored_suggestions")
    private val SMART_ACCEPTED_SUGGESTIONS_KEY = stringSetPreferencesKey("smart_accepted_suggestions")
    private val APP_LOCK_ENABLED_KEY = booleanPreferencesKey("app_lock_enabled")
    private val SCREENSHOTS_ALLOWED_KEY = booleanPreferencesKey("screenshots_allowed")
    private val HAS_SEEN_WELCOME_VALUE_KEY = booleanPreferencesKey("has_seen_welcome_value_screen")

    override val languageFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[LANGUAGE_KEY] ?: "system"
    }

    override suspend fun setLanguage(language: String) {
        context.dataStore.edit { preferences ->
            preferences[LANGUAGE_KEY] = language
        }
    }

    override val isProUnlockedFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[IS_PRO_KEY] ?: false
    }

    override val scanCountFlow: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[SCAN_COUNT_KEY] ?: 0
    }

    override suspend fun incrementScanCount() {
        context.dataStore.edit { preferences ->
            val current = preferences[SCAN_COUNT_KEY] ?: 0
            preferences[SCAN_COUNT_KEY] = current + 1
        }
    }

    override suspend fun getIgnoredSmartSuggestionKeys(documentId: Long): Set<String> =
        smartSuggestionKeysFor(documentId, SMART_IGNORED_SUGGESTIONS_KEY)

    override suspend fun getAcceptedSmartSuggestionKeys(documentId: Long): Set<String> =
        smartSuggestionKeysFor(documentId, SMART_ACCEPTED_SUGGESTIONS_KEY)

    override suspend fun recordSmartSuggestionIgnored(documentId: Long, fingerprintKey: String) {
        addSmartSuggestionEntry(SMART_IGNORED_SUGGESTIONS_KEY, documentId, fingerprintKey)
    }

    override suspend fun recordSmartSuggestionAccepted(documentId: Long, fingerprintKey: String) {
        addSmartSuggestionEntry(SMART_ACCEPTED_SUGGESTIONS_KEY, documentId, fingerprintKey)
    }

    private suspend fun smartSuggestionKeysFor(
        documentId: Long,
        preferenceKey: androidx.datastore.preferences.core.Preferences.Key<Set<String>>
    ): Set<String> {
        val prefix = smartSuggestionEntryPrefix(documentId)
        return context.dataStore.data.first()[preferenceKey]
            .orEmpty()
            .filter { entry -> entry.startsWith(prefix) }
            .map { entry -> entry.removePrefix(prefix) }
            .toSet()
    }

    private suspend fun addSmartSuggestionEntry(
        preferenceKey: androidx.datastore.preferences.core.Preferences.Key<Set<String>>,
        documentId: Long,
        fingerprintKey: String
    ) {
        if (fingerprintKey.isBlank()) return
        context.dataStore.edit { preferences ->
            preferences[preferenceKey] = preferences[preferenceKey].orEmpty() +
                (smartSuggestionEntryPrefix(documentId) + fingerprintKey)
        }
    }

    private fun smartSuggestionEntryPrefix(documentId: Long): String = "$documentId|"

    override val themeModeFlow: Flow<ThemeMode> = context.dataStore.data.map { preferences ->
        val themeName = preferences[THEME_MODE_KEY] ?: ThemeMode.SYSTEM.name
        try {
            ThemeMode.valueOf(themeName)
        } catch (e: IllegalArgumentException) {
            ThemeMode.SYSTEM
        }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { preferences ->
            preferences[THEME_MODE_KEY] = mode.name
        }
    }

    override val documentNamingModeFlow: Flow<DocumentNamingMode> = context.dataStore.data.map { preferences ->
        preferences[DOCUMENT_NAMING_MODE_KEY]
            ?.let { value -> enumValueOrNull<DocumentNamingMode>(value) }
            ?: DocumentNamingMode.PRIVATE
    }

    override suspend fun setDocumentNamingMode(mode: DocumentNamingMode) {
        context.dataStore.edit { preferences ->
            preferences[DOCUMENT_NAMING_MODE_KEY] = mode.name
        }
    }

    override val appLockEnabledFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[APP_LOCK_ENABLED_KEY] ?: false
    }

    override suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[APP_LOCK_ENABLED_KEY] = enabled
        }
    }

    override val screenshotsAllowedFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[SCREENSHOTS_ALLOWED_KEY] ?: false
    }

    override suspend fun setScreenshotsAllowed(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[SCREENSHOTS_ALLOWED_KEY] = enabled
        }
    }

    override val hasSeenWelcomeValueFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[HAS_SEEN_WELCOME_VALUE_KEY] ?: false
    }

    override suspend fun markWelcomeValueSeen() {
        context.dataStore.edit { preferences ->
            preferences[HAS_SEEN_WELCOME_VALUE_KEY] = true
        }
    }

    override val backupSettingsFlow: Flow<BackupSettings> = context.dataStore.data.map { preferences ->
        BackupSettings(
            treeUri = preferences[BACKUP_TREE_URI_KEY]?.let(PersistedSafPermissionToken::fromRawToken),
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
            initialFullBackupCompleted = preferences[BACKUP_INITIAL_FULL_COMPLETED_KEY] ?: false,
            encryptedLastOutcome = preferences[BDBAK_LAST_OUTCOME_KEY]
                ?.let { value -> enumValueOrNull<BackupLastOutcomeState>(value) }
                ?: BackupLastOutcomeState.NEVER_RUN,
            encryptedLastOutcomeAt = preferences[BDBAK_LAST_OUTCOME_AT_KEY],
            encryptedLastExportedCount = preferences[BDBAK_LAST_EXPORTED_COUNT_KEY] ?: 0,
            encryptedLastSkippedCount = preferences[BDBAK_LAST_SKIPPED_COUNT_KEY] ?: 0,
            encryptedLastErrorType = preferences[BDBAK_LAST_ERROR_TYPE_KEY],
            encryptedLastSignatureSkipped = preferences[BDBAK_LAST_SIGNATURE_SKIPPED_KEY] ?: false
        )
    }

    override suspend fun saveBackupFolder(
        uri: OperationalUri,
        persistableFlags: Int,
        folderDisplayName: String?,
        releasePreviousPermission: Boolean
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
        if (
            releasePreviousPermission &&
            previousUri != null &&
            previousUri.rawForPermissionRelease() != safPermissionToken
        ) {
            releasePersistedPermission(previousUri)
        }
    }

    override suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            val hasFolder = preferences[BACKUP_TREE_URI_KEY]?.isNotBlank() == true
            preferences[BACKUP_ENABLED_KEY] = enabled && hasFolder
        }
    }

    override suspend fun updateBackupFolderAccessState(state: BackupFolderAccessState) {
        context.dataStore.edit { preferences ->
            preferences[BACKUP_FOLDER_ACCESS_STATE_KEY] = state.name
        }
    }

    override suspend fun updateBackupOutcome(
        outcome: BackupLastOutcomeState,
        exportedCount: Int,
        skippedCount: Int,
        failedCount: Int,
        errorType: String?,
        initialFullBackupCompleted: Boolean
    ) {
        context.dataStore.edit { preferences ->
            preferences[BACKUP_LAST_OUTCOME_KEY] = outcome.name
            preferences[BACKUP_LAST_OUTCOME_AT_KEY] = clock.millis()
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

    override suspend fun updateEncryptedBackupOutcome(
        outcome: BackupLastOutcomeState,
        exportedCount: Int,
        skippedCount: Int,
        signatureSkipped: Boolean,
        errorType: String?
    ) {
        context.dataStore.edit { preferences ->
            preferences[BDBAK_LAST_OUTCOME_KEY] = outcome.name
            preferences[BDBAK_LAST_OUTCOME_AT_KEY] = clock.millis()
            preferences[BDBAK_LAST_EXPORTED_COUNT_KEY] = exportedCount
            preferences[BDBAK_LAST_SKIPPED_COUNT_KEY] = skippedCount
            preferences[BDBAK_LAST_SIGNATURE_SKIPPED_KEY] = signatureSkipped
            if (errorType == null) {
                preferences.remove(BDBAK_LAST_ERROR_TYPE_KEY)
            } else {
                preferences[BDBAK_LAST_ERROR_TYPE_KEY] = errorType
            }
        }
    }

    private val ANALYTICS_ENABLED_KEY = androidx.datastore.preferences.core.booleanPreferencesKey("analytics_enabled")

    override val analyticsEnabledFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[ANALYTICS_ENABLED_KEY] ?: false
    }

    override suspend fun setAnalyticsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[ANALYTICS_ENABLED_KEY] = enabled
        }
    }

    private val REMINDER_PERMISSION_PROMPTED_KEY =
        booleanPreferencesKey("reminder_permission_prompted")

    override val reminderPermissionPromptedFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[REMINDER_PERMISSION_PROMPTED_KEY] ?: false
    }

    override suspend fun markReminderPermissionPrompted() {
        context.dataStore.edit { preferences ->
            preferences[REMINDER_PERMISSION_PROMPTED_KEY] = true
        }
    }

    private fun releasePersistedPermission(token: PersistedSafPermissionToken) {
        val uri = token.asOperationalUri().unwrapForOperation()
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
