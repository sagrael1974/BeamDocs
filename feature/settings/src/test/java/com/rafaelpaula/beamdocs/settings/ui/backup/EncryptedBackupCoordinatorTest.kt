package com.rafaelpaula.beamdocs.settings.ui.backup

import android.net.Uri
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreSignatureOutcome
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.platform.backup.BackupRepository
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PersistedSafPermissionToken
import com.rafaelpaula.beamdocs.settings.ui.BackupSettingsEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify

/**
 * The coordinator owns the typed characters until it hands a [WipeablePassword] to the repository,
 * and nothing after that: the repository and the worker close it. A cancelled operation reports
 * nothing and stops showing progress.
 */
class EncryptedBackupCoordinatorTest {

    private val backupRepository = mock<BackupRepository>()
    private val settings = mock<SettingsRepository>()
    private val events = mutableListOf<BackupSettingsEvent>()

    @Test
    fun `the typed password is wiped even when the backup never starts`() = runTest {
        val passwordChars = "password123".toCharArray()
        val deadScope = CoroutineScope(Job().apply { cancel() } + StandardTestDispatcher(testScheduler))

        coordinator(deadScope).create(AVAILABLE, passwordChars, includeSavedSignature = false)
        runCurrent()

        assertTrue(passwordChars.all { it == Char(0) })
    }

    @Test
    fun `the typed restore password is wiped even when the restore never starts`() = runTest {
        val passwordChars = "password123".toCharArray()
        val deadScope = CoroutineScope(Job().apply { cancel() } + StandardTestDispatcher(testScheduler))

        coordinator(deadScope).restore(OperationalUri.from(mock<Uri>()), passwordChars)
        runCurrent()

        assertTrue(passwordChars.all { it == Char(0) })
    }

    /** Resolving the stored folder needs `Uri.parse`, which fails here, so nothing is handed over. */
    @Test
    fun `a backup that fails before the hand-off wipes the typed password and records the failure`() = runTest {
        val passwordChars = "password123".toCharArray()

        coordinator(this).create(AVAILABLE, passwordChars, includeSavedSignature = false)
        advanceUntilIdle()

        assertTrue(passwordChars.all { it == Char(0) })
        verify(settings).updateEncryptedBackupOutcome(
            outcome = BackupLastOutcomeState.FAILED,
            exportedCount = 0,
            skippedCount = 0,
            signatureSkipped = false,
            errorType = "CREATE_FAILED"
        )
    }

    /** Leaving Settings stops the waiting, not the backup: the worker still needs the password. */
    @Test
    fun `leaving Settings after the hand-off neither wipes the password nor reports`() = runTest {
        mockStatic(Uri::class.java).use { uri ->
            uri.`when`<Uri> { Uri.parse(any()) }.thenReturn(mock<Uri>())
            var handedOver: WipeablePassword? = null
            backupRepository.stub {
                onBlocking { createEncryptedBackup(any(), any(), any(), any()) } doSuspendableAnswer {
                    handedOver = it.getArgument(1)
                    currentCoroutineContext().job.cancel()
                    awaitCancellation()
                }
            }
            val coordinator = coordinator(this)

            coordinator.create(AVAILABLE, "password123".toCharArray(), includeSavedSignature = false)
            advanceUntilIdle()

            assertFalse(checkNotNull(handedOver).isWiped())
            assertEquals(emptyList<BackupSettingsEvent>(), events)
            verify(settings, never()).updateEncryptedBackupOutcome(any(), any(), any(), any(), anyOrNull())
            assertFalse(coordinator.state.value.isCreating)
        }
    }

    /** The older run's reset must not land after the newer run has started showing progress. */
    @Test
    fun `an older backup still recording its result leaves a newer backup showing progress`() = runTest {
        mockStatic(Uri::class.java).use { uri ->
            uri.`when`<Uri> { Uri.parse(any()) }.thenReturn(mock<Uri>())
            var calls = 0
            backupRepository.stub {
                onBlocking { createEncryptedBackup(any(), any(), any(), any()) } doSuspendableAnswer {
                    calls++
                    if (calls == 1) EncryptedBackupResult(exported = 1, skipped = 0, error = null) else awaitCancellation()
                }
            }
            val recording = CompletableDeferred<Unit>()
            settings.stub {
                onBlocking { updateEncryptedBackupOutcome(any(), any(), any(), any(), anyOrNull()) } doSuspendableAnswer {
                    recording.await()
                }
            }
            val coordinator = coordinator(backgroundScope)

            coordinator.create(AVAILABLE, "first".toCharArray(), includeSavedSignature = false)
            runCurrent()
            coordinator.create(AVAILABLE, "second".toCharArray(), includeSavedSignature = false)
            runCurrent()
            recording.complete(Unit)
            runCurrent()

            assertTrue(coordinator.state.value.isCreating)
        }
    }

    @Test
    fun `an older restore still reporting leaves a newer restore running`() = runTest {
        var calls = 0
        backupRepository.stub {
            onBlocking { restoreEncryptedBackup(any(), any()) } doSuspendableAnswer {
                calls++
                if (calls == 1) EncryptedRestoreResult(restored = 1, failed = 0, error = null) else awaitCancellation()
            }
        }
        val reporting = CompletableDeferred<Unit>()
        val coordinator = EncryptedBackupCoordinator(
            scope = backgroundScope,
            repository = settings,
            backupRepository = backupRepository,
            emitEvent = { reporting.await() }
        )

        coordinator.restore(OperationalUri.from(mock<Uri>()), "first".toCharArray())
        runCurrent()
        coordinator.restore(OperationalUri.from(mock<Uri>()), "second".toCharArray())
        runCurrent()
        reporting.complete(Unit)
        runCurrent()

        assertTrue(coordinator.state.value.isRestoring)
    }

    @Test
    fun `a cancelled restore reports nothing and stops restoring`() = runTest {
        backupRepository.stub {
            onBlocking { restoreEncryptedBackup(any(), any()) } doSuspendableAnswer {
                currentCoroutineContext().job.cancel()
                throw IllegalStateException("archive unreadable")
            }
        }
        val coordinator = coordinator(this)

        coordinator.restore(OperationalUri.from(mock<Uri>()), "password123".toCharArray())
        advanceUntilIdle()

        assertEquals(emptyList<BackupSettingsEvent>(), events)
        assertFalse(coordinator.state.value.isRestoring)
    }

    /** BK2c: the skipped signature travels to the stored last run and to its own message. */
    @Test
    fun `a skipped saved signature is recorded and named even with no skipped PDF`() = runTest {
        val message = backupMessageFor(EncryptedBackupResult(exported = 2, skipped = 0, error = null, signatureSkipped = true))

        assertEquals(R.string.encrypted_backup_finished_signature_skipped, message)
        verify(settings).updateEncryptedBackupOutcome(
            outcome = BackupLastOutcomeState.COMPLETED_WITH_ISSUES,
            exportedCount = 2,
            skippedCount = 0,
            signatureSkipped = true,
            errorType = null
        )
    }

    @Test
    fun `skipped PDFs and a skipped signature get their own message`() = runTest {
        val message = backupMessageFor(EncryptedBackupResult(exported = 2, skipped = 1, error = null, signatureSkipped = true))

        assertEquals(R.string.encrypted_backup_finished_pdfs_and_signature_skipped, message)
    }

    @Test
    fun `skipped PDFs alone keep the existing message and record no skipped signature`() = runTest {
        val message = backupMessageFor(EncryptedBackupResult(exported = 2, skipped = 1, error = null))

        assertEquals(R.string.encrypted_backup_finished_with_issues, message)
        verify(settings).updateEncryptedBackupOutcome(
            outcome = BackupLastOutcomeState.COMPLETED_WITH_ISSUES,
            exportedCount = 2,
            skippedCount = 1,
            signatureSkipped = false,
            errorType = null
        )
    }

    @Test
    fun `the opt-in reaches the repository unchanged`() = runTest {
        mockStatic(Uri::class.java).use { uri ->
            uri.`when`<Uri> { Uri.parse(any()) }.thenReturn(mock<Uri>())
            var included: Boolean? = null
            backupRepository.stub {
                onBlocking { createEncryptedBackup(any(), any(), any(), any()) } doSuspendableAnswer {
                    included = it.getArgument(2)
                    EncryptedBackupResult(exported = 1, skipped = 0, error = null)
                }
            }

            coordinator(this).create(AVAILABLE, "password123".toCharArray(), includeSavedSignature = true)
            advanceUntilIdle()

            assertEquals(true, included)
        }
    }

    /** Message priority: error, then failed documents, then the saved signature, then success. */
    @Test
    fun `restore messages name the saved signature only below errors and failed documents`() = runTest {
        val cases = listOf(
            EncryptedRestoreResult(1, 0, null, EncryptedRestoreSignatureOutcome.RESTORED) to R.string.encrypted_restore_finished,
            EncryptedRestoreResult(1, 0, null, EncryptedRestoreSignatureOutcome.NOT_IN_ARCHIVE) to R.string.encrypted_restore_finished,
            EncryptedRestoreResult(1, 0, null, EncryptedRestoreSignatureOutcome.KEPT_LOCAL) to
                R.string.encrypted_restore_signature_kept_local,
            EncryptedRestoreResult(1, 0, null, EncryptedRestoreSignatureOutcome.FAILED) to R.string.encrypted_restore_signature_failed,
            EncryptedRestoreResult(0, 2, null, EncryptedRestoreSignatureOutcome.FAILED) to
                R.string.encrypted_restore_finished_with_issues,
            EncryptedRestoreResult(0, 0, EncryptedRestoreError.INVALID_ARCHIVE, EncryptedRestoreSignatureOutcome.KEPT_LOCAL) to
                R.string.encrypted_restore_failed,
            EncryptedRestoreResult(0, 0, EncryptedRestoreError.WRONG_PASSWORD) to R.string.encrypted_restore_wrong_password,
            EncryptedRestoreResult(0, 0, EncryptedRestoreError.DAMAGED_ARCHIVE) to R.string.encrypted_restore_damaged_archive
        )
        cases.forEach { (result, expected) ->
            events.clear()
            backupRepository.stub { onBlocking { restoreEncryptedBackup(any(), any()) } doSuspendableAnswer { result } }

            coordinator(this).restore(OperationalUri.from(mock<Uri>()), "password123".toCharArray())
            advanceUntilIdle()

            assertEquals(result.toString(), listOf(BackupSettingsEvent.ShowMessage(expected)), events)
        }
    }

    private suspend fun TestScope.backupMessageFor(result: EncryptedBackupResult): Int {
        mockStatic(Uri::class.java).use { uri ->
            uri.`when`<Uri> { Uri.parse(any()) }.thenReturn(mock<Uri>())
            backupRepository.stub {
                onBlocking { createEncryptedBackup(any(), any(), any(), any()) } doSuspendableAnswer { result }
            }
            coordinator(this).create(AVAILABLE, "password123".toCharArray(), includeSavedSignature = true)
            advanceUntilIdle()
        }
        return (events.single() as BackupSettingsEvent.ShowMessage).messageRes
    }

    private fun TestScope.coordinator(scope: CoroutineScope = this) = EncryptedBackupCoordinator(
        scope = scope,
        repository = settings,
        backupRepository = backupRepository,
        emitEvent = { events += it }
    )

    private companion object {
        val AVAILABLE = BackupSettings(
            treeUri = PersistedSafPermissionToken.fromRawToken("content://backup"),
            folderDisplayName = "BeamDocs",
            folderAccessState = BackupFolderAccessState.AVAILABLE
        )
    }
}
