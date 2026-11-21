package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeleter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever
import kotlin.coroutines.CoroutineContext

/**
 * The deletion role moved out of `DocumentsRepositoryImpl` in B3b with its bodies unchanged; these
 * are its tests, moved with it. What each artifact is, and in which order it is removed, belongs to
 * `DocumentDeletionCoordinator` (see `DocumentDeletionCoordinatorTest`); this class only delegates.
 */
class DocumentDeletionImplTest {

    private val documentDeleter: DocumentDeleter = mock()

    @Test
    fun `deleteDocument delegates once to the deleter`() = runTest {
        deletion().deleteDocument(1L)

        verify(documentDeleter).delete(1L)
        verifyNoMoreInteractions(documentDeleter)
    }

    @Test
    fun `a multi-select is one deleter call, not a loop`() = runTest {
        deletion().deleteDocuments(listOf(1L, 2L, 3L))

        verify(documentDeleter).delete(listOf(1L, 2L, 3L))
        verifyNoMoreInteractions(documentDeleter)
    }

    @Test
    fun `deleteDocument runs on the io dispatcher`() = runTest {
        val ioDispatcher = RecordingDispatcher()

        deletion(io = ioDispatcher).deleteDocument(1L)

        assertEquals(1, ioDispatcher.dispatchCount)
    }

    @Test
    fun `an expired draft is deleted conditionally, never through the unconditional delete`() = runTest {
        whenever(documentDeleter.deleteExpiredDraft(10L, 1_000L)).thenReturn(false)

        val deleted = deletion().deleteExpiredPendingDraft(10L, 1_000L)

        assertFalse(deleted)
        verify(documentDeleter).deleteExpiredDraft(10L, 1_000L)
        verify(documentDeleter, never()).delete(any<Long>())
    }

    private fun deletion(io: CoroutineDispatcher = Dispatchers.Unconfined) = DocumentDeletionImpl(
        documentDeleter = documentDeleter,
        dispatchers = CoroutineDispatchers(main = Dispatchers.Unconfined, io = io, default = Dispatchers.Unconfined)
    )

    private class RecordingDispatcher : CoroutineDispatcher() {
        var dispatchCount: Int = 0
            private set

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatchCount += 1
            block.run()
        }
    }
}
