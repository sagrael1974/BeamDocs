package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRevisionSnapshot
import com.rafaelpaula.beamdocs.documents.domain.repository.SelectedDocumentPdf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import java.io.File
import java.util.concurrent.Executors

/** B2: the revision renderer's file work runs on the injected IO dispatcher, not a hard-coded one. */
class PdfRevisionRendererDispatcherTest {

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
    fun `the source thumbnail is read and generated on the injected io`() = runBlocking {
        val store = mock<SecureDocumentStore> {
            on { generateThumbnail(any()) } doAnswer { record(); "thumbnail" }
        }

        val thumbnail = renderer(store).sourceThumbnail(DOCUMENT_ID)

        assertEquals("thumbnail", thumbnail)
        assertEquals(listOf(IO_THREAD, IO_THREAD), threads)
    }

    @Test
    fun `discarded paths are deleted on the injected io`() = runBlocking {
        val store = mock<SecureDocumentStore> {
            on { deleteArtifact(any()) } doAnswer { record(); Unit }
        }

        renderer(store).discard(listOf("a", "b"))

        assertEquals(listOf(IO_THREAD, IO_THREAD), threads)
    }

    private fun renderer(store: SecureDocumentStore) =
        PdfRevisionRenderer(RecordingPdfAccess(), mock<SourcePdfStamper>(), store, PrivacyLogger(), dispatchers)

    private fun record() {
        // Coroutine debug mode appends " @coroutine#n" to the thread name.
        synchronized(threads) { threads += Thread.currentThread().name.substringBefore(" @") }
    }

    private inner class RecordingPdfAccess : DocumentPdfAccess {
        override suspend fun <T> withPdf(
            documentId: Long,
            purpose: DocumentPdfPurpose,
            block: suspend (File) -> T
        ): DocumentPdfReadResult<T> {
            record()
            return DocumentPdfReadResult.Read(block(File("source.pdf")))
        }

        override suspend fun select(documentId: Long, purpose: DocumentPdfPurpose): SelectedDocumentPdf? = unsupported()
        override suspend fun revisionSnapshot(documentId: Long): DocumentRevisionSnapshot? = unsupported()
        override suspend fun pdfPath(documentId: Long, purpose: DocumentPdfPurpose): String? = unsupported()
    }

    private fun unsupported(): Nothing = throw UnsupportedOperationException()

    private companion object {
        const val DOCUMENT_ID = 7L
        const val IO_THREAD = "b2-injected-io"
    }
}
