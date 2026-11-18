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
import androidx.work.OneTimeWorkRequest
import androidx.work.Operation
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.whenever
import androidx.work.impl.utils.taskexecutor.SerialExecutor
import androidx.work.impl.utils.taskexecutor.TaskExecutor
import java.util.Collections
import java.util.concurrent.Executor
import kotlin.coroutines.EmptyCoroutineContext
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

    /**
     * BK3: the skip count crosses the whole chain - the repository registers the request and
     * enqueues the work, the real worker takes it and writes `outputData`, and the repository's own
     * read of the finished `WorkInfo` hands `skipped = 2` to the caller.
     */
    @Test
    fun theSkipCountReachesTheCallerThroughTheWorkOutput() = runTest {
        val registry = EncryptedBackupRequestRegistry()
        val useCase = mock<RunEncryptedBackupUseCase>()
        useCase.stub {
            onBlocking { invoke(any(), any(), any(), any()) } doSuspendableAnswer {
                EncryptedBackupResult(exported = 3, skipped = 2, error = null)
            }
        }
        val workManager = mock<WorkManager>()
        whenever(workManager.getWorkInfosForUniqueWorkFlow(EncryptedBackupWorker.UNIQUE_WORK_NAME)).thenReturn(flowOf(emptyList()))
        var workId: UUID? = null
        val operation = mock<Operation> { on { result } doReturn mock<ListenableFuture<Operation.State.SUCCESS>>() }
        whenever(workManager.enqueueUniqueWork(any<String>(), any(), any<OneTimeWorkRequest>())).thenAnswer {
            workId = it.getArgument<OneTimeWorkRequest>(2).id
            operation
        }
        whenever(workManager.getWorkInfoByIdFlow(any())).thenAnswer {
            val id = checkNotNull(workId)
            flow {
                val worker = EncryptedBackupWorker(mock<Context>(), parameters(id), useCase, registry, mock<PrivacyLogger>())
                val ran = worker.doWork()
                assertTrue(ran is ListenableWorker.Result.Success)
                emit(WorkInfo(id, WorkInfo.State.SUCCEEDED, emptySet(), ran.outputData))
            }
        }
        val repository = DataBackupRepository(
            writer = mock(), runManualBackup = mock(), previewAutoRestore = mock(), runAutoRestore = mock(),
            runEncryptedRestore = mock(), requestRegistry = registry, folderAccess = mock(), workManager = workManager
        )

        val result = repository.createEncryptedBackup(
            OperationalUri.from(mock<Uri>()), WipeablePassword.from("password123".toCharArray()), includeSavedSignature = false
        ) { _, _ -> }

        assertEquals(EncryptedBackupResult(exported = 3, skipped = 2, error = null), result)
    }

    private fun parameters(workId: UUID): WorkerParameters {
        val taskExecutor = mock<TaskExecutor> { on { serialTaskExecutor }.thenReturn(mock<SerialExecutor>()) }
        return WorkerParameters(
            workId, Data.EMPTY, emptySet(), WorkerParameters.RuntimeExtras(), 1, 0, Executor { it.run() }, EmptyCoroutineContext,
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
            EmptyCoroutineContext,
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
