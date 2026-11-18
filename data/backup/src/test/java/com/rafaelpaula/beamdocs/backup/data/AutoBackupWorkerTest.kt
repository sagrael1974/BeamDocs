package com.rafaelpaula.beamdocs.backup.data

import android.content.Context
import androidx.work.Data
import androidx.work.ForegroundUpdater
import androidx.work.ListenableWorker
import androidx.work.ProgressUpdater
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.impl.utils.taskexecutor.SerialExecutor
import androidx.work.impl.utils.taskexecutor.TaskExecutor
import com.rafaelpaula.beamdocs.backup.data.usecase.RunAutoBackupUseCase
import com.rafaelpaula.beamdocs.backup.domain.BackupErrorType
import com.rafaelpaula.beamdocs.backup.domain.BackupResult
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import java.util.UUID
import java.util.concurrent.Executor
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import timber.log.Timber

/**
 * Pins the retry/failure decision of [AutoBackupWorker] through `doWork`: the Result WorkManager
 * receives and the `outcome` the privacy event logs must agree, at the retry limit's edge
 * (runAttemptCount 1 still retries, 2 fails).
 */
class AutoBackupWorkerTest {
    private val logs = RecordingTree()

    @Before
    fun plantTree() {
        Timber.plant(logs)
    }

    @After
    fun uprootTree() {
        Timber.uprootAll()
    }

    @Test
    fun lostFolderAccessFailsOnTheFirstAttempt() = assertRun(
        BackupResult(exported = 0, skipped = 0, failed = 0, errorType = BackupErrorType.ACCESS_LOST),
        runAttemptCount = 0,
        expected = ListenableWorker.Result.failure(),
        outcome = "failure"
    )

    @Test
    fun anotherErrorRetriesOnAttemptOne() = assertRun(
        BackupResult(exported = 0, skipped = 0, failed = 0, errorType = BackupErrorType.IO_FAILURE),
        runAttemptCount = 1,
        expected = ListenableWorker.Result.retry(),
        outcome = "retry"
    )

    @Test
    fun anotherErrorFailsOnAttemptTwo() = assertRun(
        BackupResult(exported = 0, skipped = 0, failed = 0, errorType = BackupErrorType.IO_FAILURE),
        runAttemptCount = 2,
        expected = ListenableWorker.Result.failure(),
        outcome = "failure"
    )

    @Test
    fun unwrittenManifestAfterAnExportRetriesOnAttemptOne() = assertRun(
        BackupResult(exported = 2, skipped = 0, failed = 0, manifestUpdated = false),
        runAttemptCount = 1,
        expected = ListenableWorker.Result.retry(),
        outcome = "retry"
    )

    @Test
    fun unwrittenManifestAfterAnExportFailsOnAttemptTwo() = assertRun(
        BackupResult(exported = 2, skipped = 0, failed = 0, manifestUpdated = false),
        runAttemptCount = 2,
        expected = ListenableWorker.Result.failure(),
        outcome = "failure"
    )

    @Test
    fun partialFailureRetriesOnAttemptOne() = assertRun(
        BackupResult(exported = 1, skipped = 0, failed = 1, manifestUpdated = true),
        runAttemptCount = 1,
        expected = ListenableWorker.Result.retry(),
        outcome = "retry"
    )

    @Test
    fun partialFailureFailsOnAttemptTwo() = assertRun(
        BackupResult(exported = 1, skipped = 0, failed = 1, manifestUpdated = true),
        runAttemptCount = 2,
        expected = ListenableWorker.Result.failure(),
        outcome = "failure"
    )

    @Test
    fun completedExportSucceedsEvenOnTheLastAttempt() = assertRun(
        BackupResult(exported = 1, skipped = 1, failed = 0, manifestUpdated = true),
        runAttemptCount = 2,
        expected = ListenableWorker.Result.success(),
        outcome = "success"
    )

    /** Observed contract: an unwritten manifest only retries when something was exported. */
    @Test
    fun unwrittenManifestWithNothingExportedSucceeds() = assertRun(
        BackupResult(exported = 0, skipped = 0, failed = 0, manifestUpdated = false),
        runAttemptCount = 0,
        expected = ListenableWorker.Result.success(),
        outcome = "success"
    )

    private fun assertRun(
        backup: BackupResult,
        runAttemptCount: Int,
        expected: ListenableWorker.Result,
        outcome: String
    ) = runTest {
        val useCase = mock<RunAutoBackupUseCase>()
        useCase.stub { onBlocking { invoke(any()) } doReturn backup }
        val worker = AutoBackupWorker(
            context = mock<Context>(),
            params = parameters(runAttemptCount),
            runAutoBackup = useCase,
            privacyLogger = PrivacyLogger()
        )

        val result = worker.doWork()

        assertEquals(expected, result)
        val done = logs.lines.filter { it.startsWith("privacy_event=auto_backup_worker_done ") }
        assertEquals(1, done.size)
        assertEquals(outcome, done.single().substringAfter("outcome=").substringBefore(","))
    }

    private fun parameters(runAttemptCount: Int): WorkerParameters =
        WorkerParameters(
            UUID.randomUUID(),
            Data.Builder().putLong(AutoBackupWorker.KEY_DOCUMENT_ID, DOCUMENT_ID).build(),
            emptySet(),
            WorkerParameters.RuntimeExtras(),
            runAttemptCount,
            0,
            Executor { it.run() },
            EmptyCoroutineContext,
            mock<TaskExecutor> { on { serialTaskExecutor } doReturn mock<SerialExecutor>() },
            mock<WorkerFactory>(),
            mock<ProgressUpdater>(),
            mock<ForegroundUpdater>()
        )

    private class RecordingTree : Timber.Tree() {
        val lines = mutableListOf<String>()

        override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
            lines += message
        }
    }

    private companion object {
        const val DOCUMENT_ID = 7L
    }
}
