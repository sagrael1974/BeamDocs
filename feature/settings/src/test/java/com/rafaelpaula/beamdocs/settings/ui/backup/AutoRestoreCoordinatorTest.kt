package com.rafaelpaula.beamdocs.settings.ui.backup

import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreErrorType
import com.rafaelpaula.beamdocs.backup.domain.AutoRestorePreview
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.domain.RestoreBackupSourceType
import com.rafaelpaula.beamdocs.core.platform.backup.BackupRepository
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.settings.ui.AutoRestoreUiState
import com.rafaelpaula.beamdocs.settings.ui.BackupSettingsEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import org.mockito.kotlin.whenever

/**
 * The auto-restore run as Settings reports it. Documents may already be committed when a run ends,
 * so the coordinator must never invent an outcome the use case did not return.
 */
class AutoRestoreCoordinatorTest {

    private val backupRepository = mock<BackupRepository>()
    private val events = mutableListOf<BackupSettingsEvent>()

    @Test
    fun `a cancelled restore reports nothing and stops running`() = runTest {
        whenever(backupRepository.runAutoRestore(any()))
            .thenThrow(CancellationException("restore cancelled"))
        val coordinator = coordinator(this)
        coordinator.select(selectedRef(entryCount = 3))

        coordinator.run()
        testScheduler.advanceUntilIdle()

        assertEquals(emptyList<BackupSettingsEvent>(), events)
        assertNull(coordinator.state.value.lastResult)
        assertFalse(coordinator.state.value.isRunning)
    }

    @Test
    fun `a restore that throws before any commit reports that nothing changed`() = runTest {
        whenever(backupRepository.runAutoRestore(any()))
            .thenThrow(IllegalStateException("folder unreadable"))

        val coordinator = runWith(entryCount = 3)

        assertEquals(listOf(message(R.string.restore_auto_failed)), events)
        assertEquals(
            AutoRestoreResult(0, 3, 0, AutoRestoreErrorType.IO_FAILURE),
            coordinator.state.value.lastResult
        )
        assertFalse(coordinator.state.value.isRunning)
    }

    @Test
    fun `a restore whose only problem came after the commits says so`() = runTest {
        val result = AutoRestoreResult(restored = 3, skipped = 0, failed = 0, followUpFailed = 1)
        whenever(backupRepository.runAutoRestore(any())).thenReturn(result)

        val coordinator = runWith(entryCount = 3)

        assertEquals(listOf(message(R.string.restore_auto_follow_up_issues)), events)
        assertEquals(result, coordinator.state.value.lastResult)
        assertFalse(coordinator.state.value.isRunning)
    }

    @Test
    fun `a mixed restore keeps the skipped-or-failed message and the follow-up count`() = runTest {
        val result = AutoRestoreResult(restored = 2, skipped = 0, failed = 1, followUpFailed = 1)
        whenever(backupRepository.runAutoRestore(any())).thenReturn(result)

        val coordinator = runWith(entryCount = 3)

        assertEquals(listOf(message(R.string.restore_auto_finished_with_issues)), events)
        assertEquals(1, coordinator.state.value.lastResult?.followUpFailed)
    }

    @Test
    fun `a complete restore reports success`() = runTest {
        whenever(backupRepository.runAutoRestore(any())).thenReturn(AutoRestoreResult(3, 0, 0))

        runWith(entryCount = 3)

        assertEquals(listOf(message(R.string.restore_auto_finished)), events)
    }

    /** The older run's reset must not land after the newer run has started. */
    @Test
    fun `an older restore still reporting leaves a newer restore running`() = runTest {
        var calls = 0
        backupRepository.stub {
            onBlocking { runAutoRestore(any()) } doSuspendableAnswer {
                calls++
                if (calls == 1) AutoRestoreResult(3, 0, 0) else awaitCancellation()
            }
        }
        val reporting = CompletableDeferred<Unit>()
        val coordinator = AutoRestoreCoordinator(
            scope = backgroundScope,
            repository = mock(),
            backupRepository = backupRepository,
            emitEvent = { reporting.await() }
        )
        coordinator.select(selectedRef(entryCount = 3))

        coordinator.run()
        testScheduler.runCurrent()
        coordinator.run()
        testScheduler.runCurrent()
        reporting.complete(Unit)
        testScheduler.runCurrent()

        assertTrue(coordinator.state.value.isRunning)
    }

    @Test
    fun `a cancelled preview shows nothing and stops loading`() = runTest {
        backupRepository.stub {
            onBlocking { previewAutoRestore(any()) } doSuspendableAnswer {
                currentCoroutineContext().job.cancel()
                throw IllegalStateException("folder unreadable")
            }
        }
        val coordinator = coordinator(this)

        coordinator.preview(URI, flags = 0)
        testScheduler.advanceUntilIdle()

        assertEquals(emptyList<BackupSettingsEvent>(), events)
        assertEquals(AutoRestoreUiState(), coordinator.state.value)
    }

    @Test
    fun `a preview cancelled while adopting the folder shows nothing`() = runTest {
        val found = preview()
        whenever(backupRepository.previewAutoRestore(any())).thenReturn(listOf(found))
        val settings = mock<SettingsRepository>()
        settings.stub {
            onBlocking { saveBackupFolder(any(), any(), anyOrNull(), any()) } doSuspendableAnswer {
                currentCoroutineContext().job.cancel()
                throw IllegalStateException("save failed")
            }
        }
        val coordinator = coordinator(this, settings)

        coordinator.preview(URI, flags = 3)
        testScheduler.advanceUntilIdle()

        assertEquals(emptyList<BackupSettingsEvent>(), events)
        assertEquals(AutoRestoreUiState(), coordinator.state.value)
    }

    @Test
    fun `a cancelled older preview leaves a newer one loading`() = runTest {
        backupRepository.stub {
            onBlocking { previewAutoRestore(any()) } doSuspendableAnswer { awaitCancellation() }
        }
        val coordinator = coordinator(this)
        val older = launch { coordinator.previewNow(URI, flags = 0, folderDisplayName = null) }
        testScheduler.runCurrent()
        val newer = launch { coordinator.previewNow(URI, flags = 0, folderDisplayName = null) }
        testScheduler.runCurrent()

        older.cancel()
        testScheduler.runCurrent()

        assertTrue(coordinator.state.value.isLoading)
        newer.cancel()
    }

    /*
     * B1-AC4: "nothing found" ends at restore_auto_no_manifest on every path. The reader in
     * :data:backup turns each cause (no manifest, an unreadable manifest, loose PDFs only, only a
     * .bdbak, an unreadable folder) into one empty list (observed in ExternalPdfBackupReader), so
     * the cases below pin the coordinator's answer to an empty or failed preview.
     */
    @Test
    fun `nothing found after a folder pick says where to look`() = runTest {
        whenever(backupRepository.previewAutoRestore(any())).thenReturn(emptyList())
        val coordinator = coordinator(this)

        coordinator.previewNow(URI, flags = 3, folderDisplayName = null)

        assertEquals(listOf(error(R.string.restore_auto_no_manifest)), events)
        assertEquals(AutoRestoreUiState(), coordinator.state.value)
    }

    @Test
    fun `a folder that cannot be read says the same as one with nothing in it`() = runTest {
        whenever(backupRepository.previewAutoRestore(any())).thenThrow(IllegalStateException("folder unreadable"))
        val coordinator = coordinator(this)

        coordinator.previewNow(URI, flags = 3, folderDisplayName = null)

        assertEquals(listOf(error(R.string.restore_auto_no_manifest)), events)
    }

    @Test
    fun `nothing found in the save folder without a picker says the same`() = runTest {
        whenever(backupRepository.previewAutoRestore(any())).thenReturn(emptyList())
        val coordinator = coordinator(this)

        coordinator.preview(URI, flags = 0)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(error(R.string.restore_auto_no_manifest)), events)
    }

    @Test
    fun `a restore that finds the files gone at run time says the same`() = runTest {
        whenever(backupRepository.runAutoRestore(any()))
            .thenReturn(AutoRestoreResult(0, 3, 0, AutoRestoreErrorType.NO_MANIFEST))

        runWith(entryCount = 3)

        assertEquals(listOf(message(R.string.restore_auto_no_manifest)), events)
    }

    private fun error(res: Int): BackupSettingsEvent = BackupSettingsEvent.ShowError(res)

    private fun TestScope.runWith(entryCount: Int): AutoRestoreCoordinator {
        val coordinator = coordinator(this)
        coordinator.select(selectedRef(entryCount))
        coordinator.run()
        testScheduler.advanceUntilIdle()
        return coordinator
    }

    private fun message(res: Int): BackupSettingsEvent = BackupSettingsEvent.ShowMessage(res)

    private fun coordinator(
        scope: CoroutineScope,
        repository: SettingsRepository = mock()
    ) = AutoRestoreCoordinator(
        scope = scope,
        repository = repository,
        backupRepository = backupRepository,
        emitEvent = { events += it }
    )

    private fun selectedRef(entryCount: Int): AutoRestoreSelectedRef = TestSelectedRef(entryCount)

    private fun preview(): AutoRestorePreview = mock { on { selectedRef } doReturn selectedRef(entryCount = 1) }

    private companion object {
        val URI: OperationalUri = OperationalUri.from(mock<android.net.Uri>())
    }

    private data class TestSelectedRef(
        override val entryCount: Int,
        override val sourceLabel: String = "Manual",
        override val sourceType: RestoreBackupSourceType = RestoreBackupSourceType.MANUAL,
        override val manifestIdentity: String = "manifest",
        override val backupUpdatedAt: Long = 1L
    ) : AutoRestoreSelectedRef
}
