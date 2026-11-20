package com.rafaelpaula.beamdocs.documents.data.scan.cleanup

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import java.util.concurrent.Executors

/** B2: the scan cleanup's file work runs on the injected IO dispatcher, not a hard-coded one. */
class AndroidPdfScanEnhancerDispatcherTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val ioExecutor = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, IO_THREAD) }
    // Unconfined, not a dispatcher nobody drains: a wrong choice then runs on the test thread and fails the
    // thread assertion instead of hanging runBlocking.
    private val dispatchers = Dispatchers.Unconfined.let { other ->
        CoroutineDispatchers(main = other, io = ioExecutor.asCoroutineDispatcher(), default = other)
    }
    private val threads = mutableListOf<String>()

    @After
    fun tearDown() {
        ioExecutor.shutdownNow()
    }

    @Test
    fun `the cleaned output file is created on the injected io`() = runBlocking {
        val input = folder.newFile("scan.pdf")
        val store = mock<SecureDocumentStore> {
            on { createDocumentFile(any()) } doAnswer {
                record()
                folder.root.resolve("scan_cleaned.pdf")
            }
        }

        val result = AndroidPdfScanEnhancer(store, mock<PrivacyLogger>(), dispatchers)
            .enhanceScannedPdf(input.absolutePath)

        // The JVM has no PdfRenderer, so the cleanup ends early; only where it ran matters here.
        assertTrue(result !is ScanCleanupResult.Enhanced)
        assertEquals(listOf(IO_THREAD), threads)
    }

    private fun record() {
        // Coroutine debug mode appends " @coroutine#n" to the thread name.
        synchronized(threads) { threads += Thread.currentThread().name.substringBefore(" @") }
    }

    private companion object {
        const val IO_THREAD = "b2-injected-io"
    }
}
