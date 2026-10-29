package com.rafaelpaula.beamdocs.settings.ui.backup

import android.net.Uri
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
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

        coordinator(deadScope).create(AVAILABLE, passwordChars)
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

        coordinator(this).create(AVAILABLE, passwordChars)
        advanceUntilIdle()

        assertTrue(passwordChars.all { it == Char(0) })
        verify(settings).updateEncryptedBackupOutcome(
            outcome = BackupLastOutcomeState.FAILED,
            exportedCount = 0,
            skippedCount = 0,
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
                onBlocking { createEncryptedBackup(any(), any(), any()) } doSuspendableAnswer {
                    handedOver = it.getArgument(1)
                    currentCoroutineContext().job.cancel()
                    awaitCancellation()
                }
            }
            val coordinator = coordinator(this)

            coordinator.create(AVAILABLE, "password123".toCharArray())
            advanceUntilIdle()

            assertFalse(checkNotNull(handedOver).isWiped())
            assertEquals(emptyList<BackupSettingsEvent>(), events)
            verify(settings, never()).updateEncryptedBackupOutcome(any(), any(), any(), anyOrNull())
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
                onBlocking { createEncryptedBackup(any(), any(), any()) } doSuspendableAnswer {
                    calls++
                    if (calls == 1) EncryptedBackupResult(exported = 1, skipped = 0, error = null) else awaitCancellation()
                }
            }
            val recording = CompletableDeferred<Unit>()
            settings.stub {
                onBlocking { updateEncryptedBackupOutcome(any(), any(), any(), anyOrNull()) } doSuspendableAnswer {
                    recording.await()
                }
            }
            val coordinator = coordinator(backgroundScope)

            coordinator.create(AVAILABLE, "first".toCharArray())
            runCurrent()
            coordinator.create(AVAILABLE, "second".toCharArray())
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
