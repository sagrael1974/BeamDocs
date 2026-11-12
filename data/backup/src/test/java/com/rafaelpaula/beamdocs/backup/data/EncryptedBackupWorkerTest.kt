package com.rafaelpaula.beamdocs.backup.data

import android.content.Context
import android.net.Uri
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.stub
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
    /** BK2c: the skipped saved signature travels as a flag in the output Data, never the signature. */
    @Test
    fun aSkippedSavedSignatureReachesTheOutputData() = runTest {
        val workId = UUID.randomUUID()
        val registry = EncryptedBackupRequestRegistry()
        registry.register(
            workId,
            EncryptedBackupRequest(OperationalUri.from(mock<Uri>()), WipeablePassword.from("password123".toCharArray()), includeSavedSignature = true)
        )
        val useCase = mock<RunEncryptedBackupUseCase>()
        var included: Boolean? = null
        useCase.stub {
            onBlocking { invoke(any(), any(), any(), any()) } doSuspendableAnswer {
                included = it.getArgument(2)
                EncryptedBackupResult(exported = 3, skipped = 0, error = null, signatureSkipped = true)
            }
        }
        val worker = EncryptedBackupWorker(
            context = mock<Context>(),
            params = parameters(workId),
            runEncryptedBackup = useCase,
            requestRegistry = registry,
            privacyLogger = mock<PrivacyLogger>()
        )

        val result = worker.doWork()

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(true, included)
        assertEquals(true, result.outputData.getBoolean(EncryptedBackupWorker.KEY_SIGNATURE_SKIPPED, false))
        assertEquals(0, result.outputData.getInt(EncryptedBackupWorker.KEY_SKIPPED, -1))
        assertTrue(result.outputData.keyValueMap.values.none { it is ByteArray || it is Array<*> })
    }

    private fun parameters(workId: UUID): WorkerParameters {
        val taskExecutor = mock<TaskExecutor> { on { serialTaskExecutor }.thenReturn(mock<SerialExecutor>()) }
        return WorkerParameters(
            workId, Data.EMPTY, emptySet(), WorkerParameters.RuntimeExtras(), 1, 0, Executor { it.run() },
            taskExecutor, mock<WorkerFactory>(), mock<ProgressUpdater>(), mock<ForegroundUpdater>()
        )
    }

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
