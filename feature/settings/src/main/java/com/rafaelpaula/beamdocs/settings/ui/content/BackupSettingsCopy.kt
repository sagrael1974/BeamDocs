package com.rafaelpaula.beamdocs.settings.ui.content

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.settings.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.settings.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.ui.R
import java.text.DateFormat
import java.util.Date

/**
 * Every subtitle the Backup screen shows for the stored preferences.
 *
 * They are localized resources rather than concatenations, so each locale keeps its own word order
 * and the screen never has to branch on the outcome state itself.
 */
@Composable
internal fun autoBackupSubtitle(settings: BackupSettings): String =
    when (autoCopiesStatus(settings)) {
        AutoCopiesStatus.NoFolder -> stringResource(R.string.backup_auto_choose_folder_first)
        AutoCopiesStatus.AccessLostWhileOn -> stringResource(R.string.backup_auto_access_lost_enabled_desc)
        AutoCopiesStatus.AccessLostWhileOff -> stringResource(R.string.backup_auto_access_lost_desc)
        AutoCopiesStatus.InitialCopyPending -> stringResource(R.string.backup_auto_initial_full_pending)
        AutoCopiesStatus.On -> stringResource(
            R.string.backup_auto_enabled_folder_desc,
            backupFolderDisplayName(settings)
        )
        AutoCopiesStatus.Off -> stringResource(
            R.string.backup_auto_disabled_folder_desc,
            backupFolderDisplayName(settings)
        )
    }

@Composable
internal fun backupFolderSubtitle(settings: BackupSettings): String =
    when {
        settings.treeUri == null -> stringResource(R.string.backup_choose_folder_first)
        settings.folderAccessState == BackupFolderAccessState.ACCESS_LOST ->
            stringResource(R.string.backup_folder_access_lost)
        else -> backupFolderDisplayName(settings)
    }

@Composable
internal fun backupChangeFolderLabel(settings: BackupSettings): String =
    when {
        settings.treeUri == null -> stringResource(R.string.backup_choose_folder_action)
        settings.folderAccessState == BackupFolderAccessState.ACCESS_LOST ->
            stringResource(R.string.backup_choose_folder_again)
        else -> stringResource(R.string.backup_change_folder)
    }

@Composable
internal fun backupFolderDisplayName(settings: BackupSettings): String =
    settings.folderDisplayName?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.backup_folder_display_fallback)

/**
 * The last PDF save, as "date · text" when its time is stored and as the text alone when it is not.
 * A run in progress is never shown through this line, so it is never dated.
 */
@Composable
internal fun backupLastOutcomeText(settings: BackupSettings): String {
    val text = backupLastOutcomeBody(settings)
    val at = pdfLastOutcomeTimestamp(settings) ?: return text
    return stringResource(R.string.backup_last_dated, formatBackupTimestamp(at), text)
}

/** The stored time of a finished PDF save; never one for a save that has not run. */
internal fun pdfLastOutcomeTimestamp(settings: BackupSettings): Long? =
    settings.lastOutcomeAt?.takeIf { settings.lastOutcome != BackupLastOutcomeState.NEVER_RUN }

@Composable
private fun backupLastOutcomeBody(settings: BackupSettings): String =
    when (settings.lastOutcome) {
        BackupLastOutcomeState.NEVER_RUN -> stringResource(R.string.backup_last_never)
        BackupLastOutcomeState.COMPLETED -> pluralStringResource(
            R.plurals.backup_last_completed,
            settings.lastExportedCount,
            settings.lastExportedCount
        )
        BackupLastOutcomeState.COMPLETED_WITH_ISSUES -> stringResource(
            R.string.backup_last_completed_with_issues,
            settings.lastExportedCount,
            settings.lastSkippedCount,
            settings.lastFailedCount
        )
        BackupLastOutcomeState.FAILED -> stringResource(R.string.backup_last_failed)
    }

/**
 * A skipped saved signature (BK2c) is a sentence of its own after the line, never folded into the
 * skipped-PDF count: a run can skip the signature and no PDF at all.
 */
@Composable
internal fun encryptedBackupLastRunText(settings: BackupSettings): String {
    val line = encryptedBackupLastRunLine(settings)
    val signatureSkipped = settings.encryptedLastSignatureSkipped &&
        settings.encryptedLastOutcome == BackupLastOutcomeState.COMPLETED_WITH_ISSUES &&
        settings.encryptedLastOutcomeAt != null
    return if (signatureSkipped) "$line ${stringResource(R.string.encrypted_backup_last_signature_skipped)}" else line
}

@Composable
private fun encryptedBackupLastRunLine(settings: BackupSettings): String {
    val at = settings.encryptedLastOutcomeAt
    return when {
        settings.encryptedLastOutcome == BackupLastOutcomeState.NEVER_RUN || at == null ->
            stringResource(R.string.encrypted_backup_last_never)
        settings.encryptedLastOutcome == BackupLastOutcomeState.FAILED -> stringResource(
            R.string.encrypted_backup_last_failed,
            formatBackupTimestamp(at)
        )
        settings.encryptedLastOutcome == BackupLastOutcomeState.COMPLETED_WITH_ISSUES &&
            settings.encryptedLastSkippedCount > 0 -> pluralStringResource(
            R.plurals.encrypted_backup_last_completed_with_issues,
            settings.encryptedLastExportedCount,
            formatBackupTimestamp(at),
            settings.encryptedLastExportedCount,
            settings.encryptedLastSkippedCount
        )
        else -> pluralStringResource(
            R.plurals.encrypted_backup_last_completed,
            settings.encryptedLastExportedCount,
            formatBackupTimestamp(at),
            settings.encryptedLastExportedCount
        )
    }
}

internal fun formatBackupTimestamp(timestampMillis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(timestampMillis))
