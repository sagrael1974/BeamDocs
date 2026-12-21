package com.rafaelpaula.beamdocs.settings.ui.backup

import android.net.Uri
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreSignatureOutcome
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.platform.backup.BackupRepository
import com.rafaelpaula.beamdocs.core.settings.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.settings.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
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
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.clearInvocations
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

        coordinator(deadScope).pickAndRestore(passwordChars)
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

        coordinator.pickAndRestore("first".toCharArray())
        runCurrent()
        coordinator.pickAndRestore("second".toCharArray())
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

        coordinator.pickAndRestore("password123".toCharArray())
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
            EncryptedRestoreResult(0, 0, EncryptedRestoreError.DAMAGED_ARCHIVE) to R.string.encrypted_restore_damaged_archive
        )
        cases.forEach { (result, expected) ->
            events.clear()
            backupRepository.stub { onBlocking { restoreEncryptedBackup(any(), any()) } doSuspendableAnswer { result } }

            coordinator(this).pickAndRestore("password123".toCharArray())
            advanceUntilIdle()

            assertEquals(result.toString(), listOf(BackupSettingsEvent.ShowMessage(expected)), events)
        }
    }

    /** B3-AC1: the dialog stays, busy, while the repository works; a second confirm starts nothing. */
    @Test
    fun `while creating the dialog stays shown and busy and a second create starts nothing`() = runTest {
        val running = CompletableDeferred<EncryptedBackupResult>()
        var calls = 0
        backupRepository.stub {
            onBlocking { createEncryptedBackup(any(), any(), any(), any()) } doSuspendableAnswer {
                calls++
                running.await()
            }
        }
        val coordinator = coordinator(this)
        coordinator.requestPasswordFor(PICKED)

        coordinator.create(AVAILABLE, "Synthetic-Marker-0001".toCharArray(), includeSavedSignature = false)
        runCurrent()

        assertTrue(coordinator.state.value.isPasswordRequested)
        assertTrue(coordinator.state.value.isCreating)
        val second = "Synthetic-Marker-0002".toCharArray()
        coordinator.create(AVAILABLE, second, includeSavedSignature = false)
        runCurrent()
        assertTrue(second.all { it == Char(0) })
        assertEquals(1, calls)
        assertTrue(coordinator.state.value.isPasswordRequested)
        assertTrue(coordinator.state.value.isCreating)

        running.complete(EncryptedBackupResult(exported = 1, skipped = 0, error = null))
        advanceUntilIdle()
        assertFalse(coordinator.state.value.isPasswordRequested)
        assertFalse(coordinator.state.value.isCreating)
    }

    @Test
    fun `a dismiss while creating leaves the dialog shown and busy until the result`() = runTest {
        val running = CompletableDeferred<EncryptedBackupResult>()
        backupRepository.stub {
            onBlocking { createEncryptedBackup(any(), any(), any(), any()) } doSuspendableAnswer {
                running.await()
            }
        }
        val coordinator = coordinator(this)
        coordinator.requestPasswordFor(PICKED)
        coordinator.create(AVAILABLE, "Synthetic-Marker-0001".toCharArray(), includeSavedSignature = false)
        runCurrent()

        coordinator.dismissPassword()
        runCurrent()
        assertTrue(coordinator.state.value.isPasswordRequested)
        assertTrue(coordinator.state.value.isCreating)

        running.complete(EncryptedBackupResult(exported = 1, skipped = 0, error = null))
        advanceUntilIdle()
        assertFalse(coordinator.state.value.isPasswordRequested)
        assertFalse(coordinator.state.value.isCreating)
    }

    /**
     * B3-AC1 on a non-immediate dispatcher: a second confirm that lands before the first launch
     * ran is refused, so the repository never sees a second (in the app: empty) password.
     */
    @Test
    fun `two creates before the first launch runs reach the repository once with the first password`() = runTest {
        val handed = mutableListOf<String>()
        backupRepository.stub {
            onBlocking { createEncryptedBackup(any(), any(), any(), any()) } doSuspendableAnswer {
                handed += String(it.getArgument<WipeablePassword>(1).useCopy())
                EncryptedBackupResult(exported = 1, skipped = 0, error = null)
            }
        }
        val coordinator = coordinator(this)
        coordinator.requestPasswordFor(PICKED)
        val second = "Synthetic-Marker-0002".toCharArray()

        coordinator.create(AVAILABLE, "Synthetic-Marker-0001".toCharArray(), includeSavedSignature = false)
        coordinator.create(AVAILABLE, second, includeSavedSignature = false)

        assertTrue(second.all { it == Char(0) })
        advanceUntilIdle()
        assertEquals(listOf("Synthetic-Marker-0001"), handed)
        assertFalse(coordinator.state.value.isCreating)
    }

    @Test
    fun `a create whose launch never runs leaves nothing busy for a later operation`() = runTest {
        val passwordChars = "Synthetic-Marker-0001".toCharArray()
        val deadScope = CoroutineScope(Job().apply { cancel() } + StandardTestDispatcher(testScheduler))
        val coordinator = coordinator(deadScope)
        coordinator.requestPasswordFor(PICKED)

        coordinator.create(AVAILABLE, passwordChars, includeSavedSignature = false)
        runCurrent()

        assertTrue(passwordChars.all { it == Char(0) })
        assertFalse(coordinator.state.value.isCreating)
    }

    /** B3-AC2: every result closes the dialog, then today's message and today's stored outcome. */
    @Test
    fun `every create result closes the dialog and reports and stores what it did before`() = runTest {
        data class Case(
            val result: EncryptedBackupResult?,
            val message: Int,
            val outcome: BackupLastOutcomeState,
            val skipped: Int = 0,
            val signatureSkipped: Boolean = false,
            val errorType: String? = null
        )
        val exported = 2
        val cases = listOf(
            Case(EncryptedBackupResult(exported, 0, null), R.string.encrypted_backup_finished, BackupLastOutcomeState.COMPLETED),
            Case(
                EncryptedBackupResult(exported, 1, null),
                R.string.encrypted_backup_finished_with_issues,
                BackupLastOutcomeState.COMPLETED_WITH_ISSUES,
                skipped = 1
            ),
            Case(
                EncryptedBackupResult(exported, 0, null, signatureSkipped = true),
                R.string.encrypted_backup_finished_signature_skipped,
                BackupLastOutcomeState.COMPLETED_WITH_ISSUES,
                signatureSkipped = true
            ),
            Case(
                EncryptedBackupResult(exported, 1, null, signatureSkipped = true),
                R.string.encrypted_backup_finished_pdfs_and_signature_skipped,
                BackupLastOutcomeState.COMPLETED_WITH_ISSUES,
                skipped = 1,
                signatureSkipped = true
            )
        ) + EncryptedBackupError.entries.map { error ->
            Case(EncryptedBackupResult(exported, 0, error), error.expectedMessage(), BackupLastOutcomeState.FAILED, errorType = error.name)
        } + Case(null, R.string.encrypted_backup_failed, BackupLastOutcomeState.FAILED, errorType = "CREATE_FAILED")

        cases.forEach { case ->
            events.clear()
            clearInvocations(settings)
            backupRepository.stub {
                onBlocking { createEncryptedBackup(any(), any(), any(), any()) } doSuspendableAnswer {
                    case.result ?: throw IllegalStateException("synthetic create failure")
                }
            }
            val coordinator = coordinator(this)
            coordinator.requestPasswordFor(PICKED)

            coordinator.create(AVAILABLE, "Synthetic-Marker-0001".toCharArray(), includeSavedSignature = true)
            advanceUntilIdle()

            val label = case.toString()
            assertFalse(label, coordinator.state.value.isPasswordRequested)
            assertFalse(label, coordinator.state.value.isCreating)
            assertEquals(label, listOf(BackupSettingsEvent.ShowMessage(case.message)), events)
            verify(settings).updateEncryptedBackupOutcome(
                outcome = case.outcome,
                exportedCount = if (case.result == null) 0 else exported,
                skippedCount = case.skipped,
                signatureSkipped = case.signatureSkipped,
                errorType = case.errorType
            )
            if (case.result?.error == EncryptedBackupError.FOLDER_UNAVAILABLE) {
                verify(settings).updateBackupFolderAccessState(BackupFolderAccessState.ACCESS_LOST)
            } else {
                verify(settings, never()).updateBackupFolderAccessState(any())
            }
        }
    }

    /** B3-AC3: Cancel before the confirm closes the dialog and hands nothing on. */
    @Test
    fun `cancel before confirm closes the dialog and starts nothing`() = runTest {
        val coordinator = coordinator(this)
        coordinator.requestPasswordFor(PICKED)

        coordinator.dismissPassword()
        advanceUntilIdle()

        assertFalse(coordinator.state.value.isPasswordRequested)
        assertFalse(coordinator.state.value.isCreating)
        verify(backupRepository, never()).createEncryptedBackup(any(), any(), any(), any())
        assertEquals(emptyList<BackupSettingsEvent>(), events)
    }

    /** B2 (c): a create refused while busy changes nothing, so the next confirm still uses the pick. */
    @Test
    fun `a create refused while busy keeps the picked folder and the open dialog`() = runTest {
        val restoring = CompletableDeferred<EncryptedRestoreResult>()
        var destination: OperationalUri? = null
        backupRepository.stub {
            onBlocking { restoreEncryptedBackup(any(), any()) } doSuspendableAnswer { restoring.await() }
            onBlocking { createEncryptedBackup(any(), any(), any(), any()) } doSuspendableAnswer {
                destination = it.getArgument(0)
                EncryptedBackupResult(exported = 1, skipped = 0, error = null)
            }
        }
        val coordinator = coordinator(this)
        coordinator.pickAndRestore("Synthetic-Marker-0003".toCharArray())
        runCurrent()
        coordinator.requestPasswordFor(PICKED)
        val refused = "Synthetic-Marker-0001".toCharArray()

        coordinator.create(AVAILABLE, refused, includeSavedSignature = false)
        runCurrent()

        assertTrue(refused.all { it == Char(0) })
        assertTrue(coordinator.state.value.isPasswordRequested)
        assertFalse(coordinator.state.value.isCreating)
        restoring.complete(EncryptedRestoreResult(restored = 1, failed = 0, error = null))
        advanceUntilIdle()
        coordinator.create(AVAILABLE, "Synthetic-Marker-0002".toCharArray(), includeSavedSignature = false)
        advanceUntilIdle()
        assertSame(PICKED, destination)
    }

    /** B4-AC1: the dialog stays, busy, while the repository works; a second restore starts nothing. */
    @Test
    fun `while restoring the dialog stays shown and busy and a second restore starts nothing`() = runTest {
        val running = CompletableDeferred<EncryptedRestoreResult>()
        val sources = stubRestore { running.await() }
        val coordinator = coordinator(this)

        coordinator.pickAndRestore("Synthetic-Marker-0001".toCharArray())
        runCurrent()

        assertRestore(coordinator, shown = true, restoring = true, wrong = false)
        val second = "Synthetic-Marker-0002".toCharArray()
        coordinator.restore(second)
        runCurrent()
        assertTrue(second.all { it == Char(0) })
        assertEquals(1, sources.size)
        assertRestore(coordinator, shown = true, restoring = true, wrong = false)

        running.complete(SUCCESS)
        advanceUntilIdle()
        assertRestore(coordinator, shown = false, restoring = false, wrong = false)
    }

    /** B4-AC2: a wrong password keeps the dialog and the file, shows the error, reports nothing. */
    @Test
    fun `a wrong password keeps the dialog and the picked file and reports nothing`() = runTest {
        val sources = stubRestore { call -> if (call == 1) WRONG else SUCCESS }
        val coordinator = coordinator(this)

        coordinator.pickAndRestore("Synthetic-Marker-0001".toCharArray())
        advanceUntilIdle()

        assertRestore(coordinator, shown = true, restoring = false, wrong = true)
        assertEquals(emptyList<BackupSettingsEvent>(), events)

        coordinator.restore("Synthetic-Marker-0002".toCharArray())
        // The next confirm clears the error at once and is busy from the call.
        assertRestore(coordinator, shown = true, restoring = true, wrong = false)
        advanceUntilIdle()

        assertEquals(2, sources.size)
        sources.forEach { assertSame(PICKED, it) }
        assertEquals(listOf(BackupSettingsEvent.ShowMessage(R.string.encrypted_restore_finished)), events)
        assertRestore(coordinator, shown = false, restoring = false, wrong = false)
    }

    /** B4-AC3: every other result closes the dialog, forgets the file and reports today's message. */
    @Test
    fun `every other restore result closes the dialog forgets the file and reports today's message`() = runTest {
        val cases: List<Pair<EncryptedRestoreResult?, Int>> = listOf(
            failure(EncryptedRestoreError.DAMAGED_ARCHIVE) to R.string.encrypted_restore_damaged_archive,
            failure(EncryptedRestoreError.INVALID_ARCHIVE) to R.string.encrypted_restore_failed,
            failure(EncryptedRestoreError.EMPTY_ARCHIVE) to R.string.encrypted_restore_empty_archive,
            failure(EncryptedRestoreError.READ_FAILED) to R.string.encrypted_restore_failed,
            failure(EncryptedRestoreError.ARCHIVE_TOO_LARGE) to R.string.encrypted_restore_failed,
            failure(EncryptedRestoreError.COMMIT_FAILED) to R.string.encrypted_restore_failed,
            failure(EncryptedRestoreError.RESTORE_FAILED) to R.string.encrypted_restore_failed,
            null to R.string.encrypted_restore_failed,
            EncryptedRestoreResult(1, 0, null, EncryptedRestoreSignatureOutcome.RESTORED) to R.string.encrypted_restore_finished,
            EncryptedRestoreResult(1, 0, null, EncryptedRestoreSignatureOutcome.NOT_IN_ARCHIVE) to R.string.encrypted_restore_finished,
            EncryptedRestoreResult(1, 0, null, EncryptedRestoreSignatureOutcome.KEPT_LOCAL) to
                R.string.encrypted_restore_signature_kept_local,
            EncryptedRestoreResult(1, 0, null, EncryptedRestoreSignatureOutcome.FAILED) to R.string.encrypted_restore_signature_failed,
            EncryptedRestoreResult(0, 2, null, EncryptedRestoreSignatureOutcome.FAILED) to
                R.string.encrypted_restore_finished_with_issues
        )
        cases.forEach { (result, expected) ->
            events.clear()
            val sources = stubRestore { result }
            val coordinator = coordinator(this)

            coordinator.pickAndRestore("Synthetic-Marker-0001".toCharArray())
            advanceUntilIdle()

            val label = result.toString()
            assertRestore(coordinator, shown = false, restoring = false, wrong = false, label = label)
            assertEquals(label, listOf(BackupSettingsEvent.ShowMessage(expected)), events)
            assertRestoreNeedsNewPick(coordinator, sources, label)
        }
    }

    @Test
    fun `a wrong password then a lost file closes with today's message and forgets the file`() = runTest {
        val sources = stubRestore { call -> if (call == 1) WRONG else failure(EncryptedRestoreError.READ_FAILED) }
        val coordinator = coordinator(this)

        coordinator.pickAndRestore("Synthetic-Marker-0001".toCharArray())
        advanceUntilIdle()
        coordinator.restore("Synthetic-Marker-0002".toCharArray())
        advanceUntilIdle()

        assertRestore(coordinator, shown = false, restoring = false, wrong = false)
        assertEquals(listOf(BackupSettingsEvent.ShowMessage(R.string.encrypted_restore_failed)), events)
        assertRestoreNeedsNewPick(coordinator, sources, "after the lost file")
    }

    /** B4-AC4: the attempt's lifetime. */
    @Test
    fun `a dismiss after a wrong password clears the error and the file`() = runTest {
        val sources = stubRestore { WRONG }
        val coordinator = coordinator(this)
        coordinator.pickAndRestore("Synthetic-Marker-0001".toCharArray())
        advanceUntilIdle()

        coordinator.dismissRestore()

        assertRestore(coordinator, shown = false, restoring = false, wrong = false)
        assertRestoreNeedsNewPick(coordinator, sources, "after the dismiss")
        assertEquals(emptyList<BackupSettingsEvent>(), events)
    }

    @Test
    fun `a new pick after a wrong password starts clean with the new file`() = runTest {
        val sources = stubRestore { WRONG }
        val coordinator = coordinator(this)
        coordinator.pickAndRestore("Synthetic-Marker-0001".toCharArray())
        advanceUntilIdle()

        coordinator.pickRestoreSource(OTHER)

        assertRestore(coordinator, shown = true, restoring = false, wrong = false)
        coordinator.restore("Synthetic-Marker-0002".toCharArray())
        advanceUntilIdle()
        assertSame(OTHER, sources.last())
    }

    @Test
    fun `a dismiss or a pick while restoring changes nothing`() = runTest {
        val running = CompletableDeferred<EncryptedRestoreResult>()
        val sources = stubRestore { call -> if (call == 1) running.await() else SUCCESS }
        val coordinator = coordinator(this)
        coordinator.pickAndRestore("Synthetic-Marker-0001".toCharArray())
        runCurrent()

        coordinator.dismissRestore()
        coordinator.pickRestoreSource(OTHER)
        runCurrent()

        assertRestore(coordinator, shown = true, restoring = true, wrong = false)
        running.complete(WRONG)
        advanceUntilIdle()
        assertRestore(coordinator, shown = true, restoring = false, wrong = true)
        coordinator.restore("Synthetic-Marker-0002".toCharArray())
        advanceUntilIdle()
        assertSame(PICKED, sources.last())
    }

    /** A second confirm that lands before the first launch ran is refused: one restore, the first password. */
    @Test
    fun `two restores before the first launch runs reach the repository once with the first password`() = runTest {
        val handed = mutableListOf<String>()
        backupRepository.stub {
            onBlocking { restoreEncryptedBackup(any(), any()) } doSuspendableAnswer {
                handed += String(it.getArgument<WipeablePassword>(1).useCopy())
                SUCCESS
            }
        }
        val coordinator = coordinator(this)
        val second = "Synthetic-Marker-0002".toCharArray()

        coordinator.pickAndRestore("Synthetic-Marker-0001".toCharArray())
        coordinator.restore(second)

        assertTrue(second.all { it == Char(0) })
        advanceUntilIdle()
        assertEquals(listOf("Synthetic-Marker-0001"), handed)
        assertRestore(coordinator, shown = false, restoring = false, wrong = false)
    }

    @Test
    fun `a restore whose launch never runs leaves nothing busy`() = runTest {
        val passwordChars = "Synthetic-Marker-0001".toCharArray()
        val deadScope = CoroutineScope(Job().apply { cancel() } + StandardTestDispatcher(testScheduler))
        val coordinator = coordinator(deadScope)

        coordinator.pickAndRestore(passwordChars)
        runCurrent()

        assertTrue(passwordChars.all { it == Char(0) })
        assertRestore(coordinator, shown = false, restoring = false, wrong = false)
    }

    private fun EncryptedBackupCoordinator.pickAndRestore(passwordChars: CharArray) {
        pickRestoreSource(PICKED)
        restore(passwordChars)
    }

    /** Answers the n-th restore call (from 1) with [answer], null as a thrown failure; returns the sources seen. */
    private fun stubRestore(answer: suspend (call: Int) -> EncryptedRestoreResult?): List<OperationalUri> {
        val sources = mutableListOf<OperationalUri>()
        backupRepository.stub {
            onBlocking { restoreEncryptedBackup(any(), any()) } doSuspendableAnswer {
                sources += it.getArgument<OperationalUri>(0)
                answer(sources.size) ?: throw IllegalStateException("synthetic restore failure")
            }
        }
        return sources
    }

    private fun assertRestore(
        coordinator: EncryptedBackupCoordinator,
        shown: Boolean,
        restoring: Boolean,
        wrong: Boolean,
        label: String = ""
    ) {
        val state = coordinator.state.value
        assertEquals("$label shown", shown, state.isRestoreDialogShown)
        assertEquals("$label restoring", restoring, state.isRestoring)
        assertEquals("$label wrong password", wrong, state.isRestorePasswordWrong)
    }

    /** The picked file is forgotten: a restore without a new pick starts nothing and wipes its characters. */
    private fun TestScope.assertRestoreNeedsNewPick(
        coordinator: EncryptedBackupCoordinator,
        sources: List<OperationalUri>,
        label: String
    ) {
        val calls = sources.size
        val eventCount = events.size
        val later = "Synthetic-Marker-0009".toCharArray()
        coordinator.restore(later)
        advanceUntilIdle()
        assertTrue(label, later.all { it == Char(0) })
        assertEquals(label, calls, sources.size)
        assertEquals(label, eventCount, events.size)
        assertRestore(coordinator, shown = false, restoring = false, wrong = false, label = label)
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

        /** The folder of the pick that opened the dialog: no `Uri.parse` needed to reach it. */
        val PICKED: OperationalUri = OperationalUri.from(mock<Uri>())

        /** A second, different file picked for restoring. */
        val OTHER: OperationalUri = OperationalUri.from(mock<Uri>())

        val SUCCESS = EncryptedRestoreResult(restored = 1, failed = 0, error = null)
        val WRONG = failure(EncryptedRestoreError.WRONG_PASSWORD)

        fun failure(error: EncryptedRestoreError) = EncryptedRestoreResult(restored = 0, failed = 0, error = error)

        /** Today's message per create error, written out so a changed mapping turns this red. */
        fun EncryptedBackupError.expectedMessage(): Int = when (this) {
            EncryptedBackupError.EMPTY_LIBRARY -> R.string.encrypted_backup_no_documents
            EncryptedBackupError.TOO_MANY_DOCUMENTS -> R.string.encrypted_backup_too_many_documents
            EncryptedBackupError.DOCUMENT_TOO_LARGE -> R.string.encrypted_backup_document_too_large
            EncryptedBackupError.LIBRARY_TOO_LARGE -> R.string.encrypted_backup_library_too_large
            EncryptedBackupError.NOT_ENOUGH_SPACE -> R.string.encrypted_backup_not_enough_space
            EncryptedBackupError.FOLDER_UNAVAILABLE -> R.string.encrypted_backup_folder_unavailable
            EncryptedBackupError.CREATE_FAILED,
            EncryptedBackupError.WRITE_FAILED -> R.string.encrypted_backup_failed
        }
    }
}
