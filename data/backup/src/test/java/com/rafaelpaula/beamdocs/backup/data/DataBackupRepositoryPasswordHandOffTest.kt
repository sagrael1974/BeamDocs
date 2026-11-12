package com.rafaelpaula.beamdocs.backup.data

import android.net.Uri
import androidx.work.Operation
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.google.common.util.concurrent.ListenableFuture
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import java.util.UUID
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/**
 * Who closes the backup password. From the call on it belongs to the repository, which closes it on
 * every exit before the request is registered; once registered it belongs to the worker, so a
 * caller that stops waiting must not take it away. A request the worker never took is discarded
 * when its work finishes.
 */
class DataBackupRepositoryPasswordHandOffTest {

    private val workManager = mock<WorkManager>()
    private val registry = EncryptedBackupRequestRegistry()
    private val repository = DataBackupRepository(
        writer = mock(),
        runManualBackup = mock(),
        previewAutoRestore = mock(),
        runAutoRestore = mock(),
        runEncryptedRestore = mock(),
        requestRegistry = registry,
        folderAccess = mock(),
        workManager = workManager
    )
    private val tree = OperationalUri.from(mock<Uri>())

    @Test
    fun `a caller cancelled while another backup holds the lock still wipes its password`() = runTest {
        existingWork(flow { awaitCancellation() })
        val holding = WipeablePassword.from("first".toCharArray())
        val waiting = WipeablePassword.from("second".toCharArray())
        val first = launch { repository.createEncryptedBackup(tree, holding, includeSavedSignature = false) { _, _ -> } }
        runCurrent()
        val second = launch { repository.createEncryptedBackup(tree, waiting, includeSavedSignature = false) { _, _ -> } }
        runCurrent()

        second.cancel()
        runCurrent()

        assertTrue("the waiting caller's password", waiting.isWiped())
        first.cancel()
        runCurrent()
        assertTrue("the caller cancelled while reading the running work", holding.isWiped())
    }

    @Test
    fun `a backup that is already running wipes the new password`() = runTest {
        existingWork(flowOf(listOf(WorkInfo(UUID.randomUUID(), WorkInfo.State.RUNNING, emptySet()))))
        val password = WipeablePassword.from("password123".toCharArray())

        val result = repository.createEncryptedBackup(tree, password, includeSavedSignature = false) { _, _ -> }

        assertEquals(EncryptedBackupError.CREATE_FAILED, result.error)
        assertTrue(password.isWiped())
    }

    @Test
    fun `a backup that cannot be enqueued wipes its password`() = runTest {
        existingWork(flowOf(emptyList()))
        val failed = mock<ListenableFuture<Operation.State.SUCCESS>> {
            on { get() } doThrow ExecutionException(IllegalStateException("queue full"))
        }
        val operation = mock<Operation> { on { result } doReturn failed }
        whenever(workManager.enqueueUniqueWork(any<String>(), any(), any<OneTimeWorkRequest>()))
            .thenReturn(operation)
        val password = WipeablePassword.from("password123".toCharArray())

        val result = repository.createEncryptedBackup(tree, password, includeSavedSignature = false) { _, _ -> }

        assertEquals(EncryptedBackupError.CREATE_FAILED, result.error)
        assertTrue(password.isWiped())
    }

    /** Leaving Settings stops the waiting, not the backup: the worker still needs the password. */
    @Test
    fun `a caller that stops waiting after the hand-off leaves the password to the worker`() = runTest {
        existingWork(flowOf(emptyList()))
        val workId = enqueueSucceeds()
        whenever(workManager.getWorkInfoByIdFlow(any())).thenReturn(flow { awaitCancellation() })
        val password = WipeablePassword.from("password123".toCharArray())
        val caller = launch { repository.createEncryptedBackup(tree, password, includeSavedSignature = false) { _, _ -> } }
        runCurrent()

        caller.cancel()
        runCurrent()

        assertFalse(password.isWiped())
        assertNotNull("the worker can still take its request", registry.take(workId()))
    }

    @Test
    fun `work that finished without taking its request wipes the password`() = runTest {
        existingWork(flowOf(emptyList()))
        val workId = enqueueSucceeds()
        whenever(workManager.getWorkInfoByIdFlow(any())).thenReturn(
            flowOf(WorkInfo(UUID.randomUUID(), WorkInfo.State.CANCELLED, emptySet()))
        )
        val password = WipeablePassword.from("password123".toCharArray())

        repository.createEncryptedBackup(tree, password, includeSavedSignature = false) { _, _ -> }

        assertTrue(password.isWiped())
        assertNull(registry.take(workId()))
    }

    private fun existingWork(infos: Flow<List<WorkInfo>>) {
        whenever(workManager.getWorkInfosForUniqueWorkFlow(EncryptedBackupWorker.UNIQUE_WORK_NAME))
            .thenReturn(infos)
    }

    /** Returns the id of the work the repository enqueued, once it has. */
    private fun enqueueSucceeds(): () -> UUID {
        var enqueued: OneTimeWorkRequest? = null
        val done = mock<ListenableFuture<Operation.State.SUCCESS>>()
        val operation = mock<Operation> { on { result } doReturn done }
        whenever(workManager.enqueueUniqueWork(any<String>(), any(), any<OneTimeWorkRequest>())).thenAnswer {
            enqueued = it.getArgument(2)
            operation
        }
        return { checkNotNull(enqueued).id }
    }
}
