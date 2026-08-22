package com.rafaelpaula.beamdocs.backup.data

import android.content.Context
import androidx.work.Data
import androidx.work.ForegroundUpdater
import androidx.work.ListenableWorker
import androidx.work.ProgressUpdater
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.rafaelpaula.beamdocs.backup.data.usecase.RunEncryptedBackupUseCase
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import androidx.work.impl.utils.taskexecutor.SerialExecutor
import androidx.work.impl.utils.taskexecutor.TaskExecutor
import java.util.Collections
import java.util.concurrent.Executor
import java.util.UUID

class EncryptedBackupWorkerTest {
    @Test
    fun missingProcessLocalPassword_failsWithoutRetrying() = runTest {
        val workId = UUID.randomUUID()
        val serialExecutor = mock<SerialExecutor>()
        val taskExecutor = mock<TaskExecutor> {
            on { serialTaskExecutor }.thenReturn(serialExecutor)
        }
        val parameters = WorkerParameters(
            workId,
            Data.EMPTY,
            emptySet(),
            WorkerParameters.RuntimeExtras(),
            1,
            0,
            Executor { it.run() },
            taskExecutor,
            mock<WorkerFactory>(),
            mock<ProgressUpdater>(),
            mock<ForegroundUpdater>()
        )
        val worker = EncryptedBackupWorker(
            context = mock<Context>(),
            params = parameters,
            runEncryptedBackup = mock<RunEncryptedBackupUseCase>(),
            requestRegistry = EncryptedBackupRequestRegistry(),
            privacyLogger = mock<PrivacyLogger>()
        )

        val result = worker.doWork()

        assertTrue(result is ListenableWorker.Result.Failure)
        assertFalse(result is ListenableWorker.Result.Retry)
        assertEquals(
            EncryptedBackupError.CREATE_FAILED.name,
            result.outputData.getString(EncryptedBackupWorker.KEY_ERROR)
        )
    }
}
