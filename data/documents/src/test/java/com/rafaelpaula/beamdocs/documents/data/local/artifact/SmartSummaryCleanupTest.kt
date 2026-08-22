package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class SmartSummaryCleanupTest {

    @Test
    fun `removes journal entry only after deleting its blob`() = runTest {
        val records = FakeStore(PendingSmartSummaryCleanup(7L, "/redacted.bdtxt"))
        val store: SecureDocumentStore = mock()

        val result = cleanup(records, store, testScheduler).runBatch()

        assertEquals(SmartSummaryCleanupResult(deleted = 1, failed = 0), result)
        verify(store).deleteTextArtifact("/redacted.bdtxt")
        assertTrue(records.removed)
    }

    @Test
    fun `failed deletion leaves journal entry for a later retry`() = runTest {
        val record = PendingSmartSummaryCleanup(7L, "/redacted.bdtxt")
        val records = FakeStore(record)
        val store: SecureDocumentStore = mock()
        doThrow(IllegalStateException()).`when`(store).deleteTextArtifact(record.locator)

        val result = cleanup(records, store, testScheduler).runBatch()

        assertEquals(SmartSummaryCleanupResult(deleted = 0, failed = 1), result)
        assertTrue(!records.removed)
    }

    @Test(expected = CancellationException::class)
    fun `cancellation propagates without removing journal entry`() = runTest {
        val record = PendingSmartSummaryCleanup(7L, "/redacted.bdtxt")
        val records = FakeStore(record)
        val store: SecureDocumentStore = mock()
        doThrow(CancellationException()).`when`(store).deleteTextArtifact(record.locator)

        cleanup(records, store, testScheduler).runBatch()
    }

    private fun cleanup(
        records: FakeStore,
        store: SecureDocumentStore,
        scheduler: TestCoroutineScheduler
    ): SmartSummaryCleanup {
        val dispatcher = StandardTestDispatcher(scheduler)
        return SmartSummaryCleanup(
            records = records,
            documentStore = store,
            dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
        )
    }

    private class FakeStore(private vararg val queued: PendingSmartSummaryCleanup) : SmartSummaryCleanupStore {
        var removed = false

        override suspend fun pending(limit: Int): List<PendingSmartSummaryCleanup> = queued.take(limit)

        override suspend fun removeIfUnchanged(record: PendingSmartSummaryCleanup): Boolean {
            removed = true
            return true
        }
    }
}
