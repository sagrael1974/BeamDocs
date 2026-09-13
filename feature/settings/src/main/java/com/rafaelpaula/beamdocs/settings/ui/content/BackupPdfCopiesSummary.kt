package com.rafaelpaula.beamdocs.settings.ui.content

import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings

/**
 * What the automatic PDF copies are doing, checked in this order: a folder that is missing or no
 * longer reachable outranks the switch, and a switched-on mirror whose first full copy has not run
 * yet is never reported as plainly on.
 *
 * A lost folder is two states, because they need different words: switched off, choosing the
 * folder again is how to enable copies; switched on, copies are silently not being made and the
 * user has to know that.
 */
internal enum class AutoCopiesStatus {
    NoFolder,
    AccessLostWhileOn,
    AccessLostWhileOff,
    InitialCopyPending,
    On,
    Off
}

internal fun autoCopiesStatus(settings: BackupSettings): AutoCopiesStatus =
    when {
        settings.treeUri == null -> AutoCopiesStatus.NoFolder
        settings.folderAccessState == BackupFolderAccessState.ACCESS_LOST && settings.autoBackupEnabled ->
            AutoCopiesStatus.AccessLostWhileOn
        settings.folderAccessState == BackupFolderAccessState.ACCESS_LOST -> AutoCopiesStatus.AccessLostWhileOff
        settings.autoBackupEnabled && !settings.initialFullBackupCompleted ->
            AutoCopiesStatus.InitialCopyPending
        settings.autoBackupEnabled -> AutoCopiesStatus.On
        else -> AutoCopiesStatus.Off
    }

/** A PDF copy run the collapsed section must still show. */
internal enum class LastPdfCopyAttention {
    Running,
    Failed,
    CompletedWithIssues
}

/**
 * Whether the collapsed PDF-copies section shows its last-copy line, and as what.
 *
 * A running copy wins over the previous outcome, because it is about to replace it. A clean or
 * never-run copy needs nothing from the user and is left to the expanded section. The automatic
 * copies status is not decided here: the collapsed section always shows it, whatever it is.
 */
internal fun pdfCopiesLastCopyAttention(
    settings: BackupSettings,
    isBackupRunning: Boolean
): LastPdfCopyAttention? =
    when {
        isBackupRunning -> LastPdfCopyAttention.Running
        settings.lastOutcome == BackupLastOutcomeState.FAILED -> LastPdfCopyAttention.Failed
        settings.lastOutcome == BackupLastOutcomeState.COMPLETED_WITH_ISSUES ->
            LastPdfCopyAttention.CompletedWithIssues
        else -> null
    }
