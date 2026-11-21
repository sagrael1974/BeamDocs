package com.rafaelpaula.beamdocs.backup.data

import android.net.Uri
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import java.util.concurrent.Executors

/** B2: the SAF access check runs on the injected IO dispatcher, not a hard-coded one. */
class ExternalPdfBackupWriterDispatcherTest {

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
    fun `the access check queries the document tree on the injected io`() = runBlocking {
        val root = mock<Uri>()
        val tree = mock<BackupDocumentTree> {
            on { hasPersistedWritePermission(any()) } doAnswer { record(); true }
            on { rootDocumentUri(any()) } doAnswer { record(); root }
        }
        val writer = ExternalPdfBackupWriter(
            pdfAccess = mock(),
            privacyLogger = PrivacyLogger(),
            documentTree = tree,
            autoManifestReader = mock(),
            autoManifestWriter = mock(),
            dispatchers = dispatchers,
            clock = SystemDefaultZoneClock
        )

        assertTrue(writer.validateAccess(mock<Uri>()))
        assertEquals(listOf(IO_THREAD, IO_THREAD), threads)
    }

    private fun record() {
        // Coroutine debug mode appends " @coroutine#n" to the thread name.
        synchronized(threads) { threads += Thread.currentThread().name.substringBefore(" @") }
    }

    private companion object {
        const val IO_THREAD = "b2-injected-io"
    }
}
