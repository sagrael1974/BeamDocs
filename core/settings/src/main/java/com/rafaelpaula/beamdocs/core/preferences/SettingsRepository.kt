package com.rafaelpaula.beamdocs.core.preferences

import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PersistedSafPermissionToken
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import kotlinx.coroutines.flow.Flow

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

data class BackupSettings(
    val treeUri: PersistedSafPermissionToken? = null,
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
    val initialFullBackupCompleted: Boolean = false,
    // Backup BeamDocs (.bdbak) keeps its own status: it is a separate operation from the PDF folder
    // copies above, and the two must never overwrite each other's last-run line.
    val encryptedLastOutcome: BackupLastOutcomeState = BackupLastOutcomeState.NEVER_RUN,
    val encryptedLastOutcomeAt: Long? = null,
    val encryptedLastExportedCount: Int = 0,
    val encryptedLastSkippedCount: Int = 0,
    val encryptedLastErrorType: String? = null,
    // The user opted in to the saved signature and it could not be included (BK2c). Its own flag,
    // because the run can have this issue with zero skipped PDFs.
    val encryptedLastSignatureSkipped: Boolean = false
)

interface SettingsRepository {
    val languageFlow: Flow<String>
    val isProUnlockedFlow: Flow<Boolean>
    val themeModeFlow: Flow<ThemeMode>
    val documentNamingModeFlow: Flow<DocumentNamingMode>
    val appLockEnabledFlow: Flow<Boolean>
    val screenshotsAllowedFlow: Flow<Boolean>
    val hasSeenWelcomeValueFlow: Flow<Boolean>
    val backupSettingsFlow: Flow<BackupSettings>
    val analyticsEnabledFlow: Flow<Boolean>

    /**
     * True once the POST_NOTIFICATIONS prompt has been shown at least once. It is the only way
     * to tell "never asked" from "asked and denied": the platform reports both as not granted.
     */
    val reminderPermissionPromptedFlow: Flow<Boolean>

    suspend fun setLanguage(language: String)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDocumentNamingMode(mode: DocumentNamingMode)
    suspend fun setAppLockEnabled(enabled: Boolean)
    suspend fun setScreenshotsAllowed(enabled: Boolean)
    suspend fun markWelcomeValueSeen()
    suspend fun saveBackupFolder(
        uri: OperationalUri,
        persistableFlags: Int,
        folderDisplayName: String? = null,
        releasePreviousPermission: Boolean = false
    )
    suspend fun setAutoBackupEnabled(enabled: Boolean)
    suspend fun updateBackupFolderAccessState(state: BackupFolderAccessState)
    suspend fun updateBackupOutcome(
        outcome: BackupLastOutcomeState,
        exportedCount: Int,
        skippedCount: Int,
        failedCount: Int,
        errorType: String? = null,
        initialFullBackupCompleted: Boolean = false
    )
    suspend fun updateEncryptedBackupOutcome(
        outcome: BackupLastOutcomeState,
        exportedCount: Int,
        skippedCount: Int,
        signatureSkipped: Boolean,
        errorType: String? = null
    )
    suspend fun setAnalyticsEnabled(enabled: Boolean)

    /** Must complete before the prompt is launched, so a dismissed dialog still counts as asked. */
    suspend fun markReminderPermissionPrompted()
}
