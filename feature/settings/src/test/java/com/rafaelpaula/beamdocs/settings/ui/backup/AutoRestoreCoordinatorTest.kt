package com.rafaelpaula.beamdocs.settings.ui.backup

import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreErrorType
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.domain.RestoreBackupSourceType
import com.rafaelpaula.beamdocs.core.platform.backup.BackupRepository
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.settings.ui.BackupSettingsEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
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

    private fun TestScope.runWith(entryCount: Int): AutoRestoreCoordinator {
        val coordinator = coordinator(this)
        coordinator.select(selectedRef(entryCount))
        coordinator.run()
        testScheduler.advanceUntilIdle()
        return coordinator
    }

    private fun message(res: Int): BackupSettingsEvent = BackupSettingsEvent.ShowMessage(res)

    private fun coordinator(scope: CoroutineScope) = AutoRestoreCoordinator(
        scope = scope,
        repository = mock(),
        backupRepository = backupRepository,
        emitEvent = { events += it }
    )

    private fun selectedRef(entryCount: Int): AutoRestoreSelectedRef = TestSelectedRef(entryCount)

    private data class TestSelectedRef(
        override val entryCount: Int,
        override val sourceLabel: String = "Manual",
        override val sourceType: RestoreBackupSourceType = RestoreBackupSourceType.MANUAL,
        override val manifestIdentity: String = "manifest",
        override val backupUpdatedAt: Long = 1L
    ) : AutoRestoreSelectedRef
}
