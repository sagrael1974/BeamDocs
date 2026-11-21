package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.EnqueueAutoBackupCatchUpUseCase
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceIds
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

/**
 * The work a restore schedules *after* its transaction has committed: OCR, due reminders and an
 * auto-backup catch-up.
 *
 * All three are best effort by contract. The documents already exist and are already readable, so a
 * scheduler that refuses must never turn a completed restore into a failed one — the user would lose
 * a workspace over a queue. Cancellation is the one exception: it is not a business outcome, so it
 * propagates instead of being counted as a failure.
 *
 * This lives apart from `CommitBdbakRestoreUseCase` because the commit path had to take the artifact
 * committer as a dependency, and the use case was already at its dependency limit. Post-commit
 * scheduling is the cohesive half that does not belong to the transaction.
 */
class RestoreFollowUpScheduler @Inject constructor(
    private val enqueueDocumentOcr: EnqueueDocumentOcrUseCase,
    private val reminderScheduler: ReminderScheduler,
    private val enqueueAutoBackupCatchUp: EnqueueAutoBackupCatchUpUseCase,
    private val settingsRepository: SettingsRepository,
    private val privacyLogger: PrivacyLogger,
    private val clock: Clock
) {

    suspend fun afterRestore(workspaceIds: RestoredWorkspaceIds) {
        val documentIds = workspaceIds.documentIds
        enqueueOcr(documentIds)
        scheduleReminders(workspaceIds.reminders)
        enqueueAutoBackupCatchUpIfReady(documentIds)
    }

    private fun enqueueOcr(documentIds: List<Long>) {
        var failed = 0
        documentIds.forEach { id ->
            runCatching { enqueueDocumentOcr.withoutStatus(id) }
                .onFailure { failed++ }
        }
        if (failed > 0) {
            privacyLogger.warn(
                code = SafeErrorCode.of("restore_ocr_enqueue_failed"),
                metadata = PrivacyMetadata.of(
                    "failedCount" to PrivacySafeString.safe(failed.toString())
                )
            )
        }
    }

    /** A reminder whose due date has already passed is restored as data but never re-fired. */
    private fun scheduleReminders(reminders: List<DocumentReminder>) {
        val today = LocalDate.now(clock)
        reminders.forEach { reminder ->
            val dueDate = runCatching { LocalDate.parse(reminder.dueDate) }.getOrNull()
            if (dueDate != null && !dueDate.isBefore(today)) {
                runCatching { reminderScheduler.schedule(reminder) }
            }
        }
    }

    private suspend fun enqueueAutoBackupCatchUpIfReady(documentIds: List<Long>) {
        try {
            val settings = settingsRepository.backupSettingsFlow.first()
            if (settings.autoBackupEnabled &&
                settings.treeUri != null &&
                settings.folderAccessState == BackupFolderAccessState.AVAILABLE
            ) {
                enqueueAutoBackupCatchUp.forDocuments(documentIds)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // Auto-backup catch-up is best effort after the restore transaction commits.
        }
    }
}
