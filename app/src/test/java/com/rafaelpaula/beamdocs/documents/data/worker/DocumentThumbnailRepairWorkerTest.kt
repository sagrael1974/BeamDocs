package com.rafaelpaula.beamdocs.documents.data.worker

import android.content.Context
import androidx.work.Data
import androidx.work.ForegroundUpdater
import androidx.work.ListenableWorker
import androidx.work.ProgressUpdater
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.impl.utils.taskexecutor.SerialExecutor
import androidx.work.impl.utils.taskexecutor.TaskExecutor
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.usecase.DocumentThumbnailRepairer
import com.rafaelpaula.beamdocs.documents.domain.usecase.RepairDocumentThumbnailsUseCase
import java.util.UUID
import java.util.concurrent.Executor
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock

class DocumentThumbnailRepairWorkerTest {

    @Test
    fun aStoppedWorkerHandsItsCancellationOnInsteadOfAskingForARetry() = runTest {
        val worker = worker(repair = {
            currentCoroutineContext().job.cancel()
            throw IllegalStateException("thumbnail store closed")
        })
        var result: ListenableWorker.Result? = null
        var escaped: Throwable? = null

        launch {
            try {
                result = worker.doWork()
            } catch (cancellation: CancellationException) {
                escaped = cancellation
                throw cancellation
            }
        }.join()

        assertNull(result)
        assertTrue(escaped is CancellationException)
    }

    @Test
    fun aFailedRepairAsksForARetry() = runTest {
        val worker = worker(repair = { throw IllegalStateException("thumbnail store closed") })

        assertEquals(ListenableWorker.Result.retry(), worker.doWork())
    }

    @Test
    fun aCancellationThatIsNotTheWorkersAsksForARetry() = runTest {
        val worker = worker(repair = { throw CancellationException("repair job cancelled elsewhere") })

        assertEquals(ListenableWorker.Result.retry(), worker.doWork())
        assertTrue(currentCoroutineContext().isActive)
    }

    private fun worker(repair: suspend () -> Int): DocumentThumbnailRepairWorker {
        val repairer = object : DocumentThumbnailRepairer {
            override suspend fun repairAll(): Int = repair()
        }
        val serialExecutor = mock<SerialExecutor>()
        val taskExecutor = mock<TaskExecutor> {
            on { serialTaskExecutor }.thenReturn(serialExecutor)
        }
        val parameters = WorkerParameters(
            UUID.randomUUID(),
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
        return DocumentThumbnailRepairWorker(
            context = mock<Context>(),
            params = parameters,
            repairDocumentThumbnails = RepairDocumentThumbnailsUseCase(repairer),
            privacyLogger = mock<PrivacyLogger>()
        )
    }
}
