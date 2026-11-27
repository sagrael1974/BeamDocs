package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.EditingBaseStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentEditingBaseAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRevisionSnapshot
import com.rafaelpaula.beamdocs.documents.domain.repository.SelectedDocumentPdf
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Page tools R3a: the derived editing base (`BeamDocs_Security_Privacy_Architecture.md` -> Derived
 * editing base). The writer here is controllable; the real one is proven on a device by
 * `DerivedEditingBaseInstrumentedTest` (AC2).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DerivedEditingBaseProviderTest {

    private val root = Files.createTempDirectory("beamdocs-editing-base").toFile()
    private val source = File(root, "source.pdf").apply { writeText("raw source") }
    private val baseDirectory = File(root, "cache/${EditingBaseStore.DIRECTORY}")
    private val store = EditingBaseStore { baseDirectory }
    private val access = SourceAccess()
    private val writer = ControllableWriter()
    private var committed: CommittedLayout = CommittedLayout.Applied(1, MOVED)

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    /** AC1: the source layout and a revision without a payload read the raw EDITOR source; nothing is built. */
    @Test
    fun `the source layout reads the raw editor source and builds nothing`() = runTest {
        val provider = provider(testScheduler)
        committed = CommittedLayout.Source

        assertEquals(source.absolutePath, provider.pdfPath(DOCUMENT_ID))
        assertEquals(DocumentPdfReadResult.Read("raw source"), provider.withPdf(DOCUMENT_ID) { it.readText() })
        assertNull(provider.committedLayout(DOCUMENT_ID))

        assertEquals(0, writer.writes)
        assertEquals(listOf(DocumentPdfPurpose.EDITOR, DocumentPdfPurpose.EDITOR), access.purposes)
        assertTrue(baseFiles().isEmpty())
    }

    @Test
    fun `a payload that does not decode has no base and reads nothing`() = runTest {
        val provider = provider(testScheduler)
        committed = CommittedLayout.Unreadable

        assertNull(provider.pdfPath(DOCUMENT_ID))
        assertEquals(DocumentPdfReadResult.Unavailable, provider.withPdf(DOCUMENT_ID) { it.readText() })
        assertEquals(0, writer.writes)
        assertTrue(access.purposes.isEmpty())
    }

    /** AC13 (routing): a reordered revision reads the built base, inside the private directory. */
    @Test
    fun `a reordered revision reads a base built from the raw source with the committed layout`() = runTest {
        val provider = provider(testScheduler)

        val read = provider.withPdf(DOCUMENT_ID) { file -> file.parentFile!!.canonicalFile to file.readText() }

        val (directory, text) = (read as DocumentPdfReadResult.Read).value
        assertEquals(baseDirectory.canonicalFile, directory)
        assertEquals("base of raw source with $MOVED", text)
        assertEquals(listOf(MOVED), writer.layouts)
        assertEquals(listOf(DocumentPdfPurpose.EDITOR), access.purposes)
        assertEquals(MOVED, provider.committedLayout(DOCUMENT_ID))
    }

    /** AC3: one build for concurrent requests; a new revision builds anew and removes the old base. */
    @Test
    fun `concurrent requests build once and a new revision replaces the old base`() = runTest {
        val provider = provider(testScheduler)
        writer.gate = CompletableDeferred()

        val first = async { provider.pdfPath(DOCUMENT_ID) }
        val second = async { provider.pdfPath(DOCUMENT_ID) }
        runCurrent()
        writer.gate!!.complete(Unit)
        val firstPath = first.await()
        assertEquals(firstPath, second.await())
        assertEquals(1, writer.writes)

        writer.gate = null
        committed = CommittedLayout.Applied(2, TURNED)
        val newPath = provider.pdfPath(DOCUMENT_ID)

        assertEquals(2, writer.writes)
        assertNotEquals(firstPath, newPath)
        assertFalse("the old revision's base is gone", File(firstPath!!).exists())
        assertEquals(listOf(File(newPath!!).name), baseFiles())
    }

    /** AC4: a base whose file is gone is built again, never handed out as a dead path. */
    @Test
    fun `a deleted base is built again on the next request`() = runTest {
        val provider = provider(testScheduler)
        val path = requireNotNull(provider.pdfPath(DOCUMENT_ID))
        assertTrue(File(path).delete())

        val again = requireNotNull(provider.pdfPath(DOCUMENT_ID))

        assertEquals(2, writer.writes)
        assertTrue(File(again).isFile)
    }

    /** AC5: release deletes the base; the next request builds a fresh one. */
    @Test
    fun `release deletes the base and the next request builds again`() = runTest {
        val provider = provider(testScheduler)
        val path = requireNotNull(provider.pdfPath(DOCUMENT_ID))

        provider.release(DOCUMENT_ID)
        advanceUntilIdle()

        assertFalse(File(path).exists())
        assertTrue(baseFiles().isEmpty())
        assertNotNull(provider.pdfPath(DOCUMENT_ID))
        assertEquals(2, writer.writes)
    }

    @Test
    fun `a release during the build keeps the finished base from being published`() = runTest {
        val provider = provider(testScheduler)
        writer.gate = CompletableDeferred()

        val request = async { provider.pdfPath(DOCUMENT_ID) }
        runCurrent()
        provider.release(DOCUMENT_ID)
        writer.gate!!.complete(Unit)

        assertNull(request.await())
        advanceUntilIdle()
        assertTrue(baseFiles().isEmpty())
    }

    /**
     * AC8: the App Lock wipe ([EditingBaseStore.wipe], called by the cache cleaner) refuses every
     * request made before it, the one building and the one waiting on the build lock: no plaintext
     * base exists after the wipe until a request made after it builds one.
     */
    @Test
    fun `a wipe refuses the building and the waiting request and only a later request builds`() = runTest {
        val provider = provider(testScheduler)
        writer.gate = CompletableDeferred()

        val building = async { provider.pdfPath(DOCUMENT_ID) }
        val waiting = async { provider.pdfPath(DOCUMENT_ID) }
        runCurrent()
        assertEquals(1, writer.writes)
        store.wipe()
        writer.gate!!.complete(Unit)

        assertNull("the build the wipe overtook is not published", building.await())
        assertNull("a request queued before the wipe is refused", waiting.await())
        assertEquals("the waiting request never writes", 1, writer.writes)
        assertTrue("no plaintext base after the wipe", baseFiles().isEmpty())

        writer.gate = null
        val fresh = requireNotNull(provider.pdfPath(DOCUMENT_ID))
        assertTrue(File(fresh).isFile)
        assertEquals(2, writer.writes)
    }

    @Test
    fun `a base built before a wipe is not handed out after it`() = runTest {
        val provider = provider(testScheduler)
        val before = requireNotNull(provider.pdfPath(DOCUMENT_ID))
        store.wipe()

        val after = requireNotNull(provider.pdfPath(DOCUMENT_ID))

        assertNotEquals(before, after)
        assertFalse(File(before).exists())
        assertEquals(2, writer.writes)
    }

    /** AC10: a refused write (an encrypted source) leaves nothing in the directory. */
    @Test
    fun `a refused write leaves no file and reports no base`() = runTest {
        val provider = provider(testScheduler)
        writer.failure = IllegalArgumentException("encrypted document")

        assertNull(provider.pdfPath(DOCUMENT_ID))
        assertEquals(DocumentPdfReadResult.Unavailable, provider.withPdf(DOCUMENT_ID) { it.readText() })
        assertTrue(baseFiles().isEmpty())
    }

    @Test
    fun `out of memory leaves no file and reports no base`() = runTest {
        val provider = provider(testScheduler)
        writer.failure = OutOfMemoryError("synthetic")

        assertNull(provider.pdfPath(DOCUMENT_ID))
        assertTrue(baseFiles().isEmpty())
    }

    @Test
    fun `a source that does not read leaves no file`() = runTest {
        val provider = provider(testScheduler)
        access.available = false

        assertNull(provider.pdfPath(DOCUMENT_ID))
        assertEquals(0, writer.writes)
        assertTrue(baseFiles().isEmpty())
    }

    @Test
    fun `cancelling the caller mid-write leaves no file, propagates and the next request builds again`() = runTest {
        val provider = provider(testScheduler)
        writer.gate = CompletableDeferred()
        var returned = false
        var cancellation: CancellationException? = null

        val job = launch {
            try {
                provider.pdfPath(DOCUMENT_ID)
                returned = true
            } catch (e: CancellationException) {
                cancellation = e
                throw e
            }
        }
        runCurrent()
        assertTrue("the partial write is on disk", baseFiles().isNotEmpty())
        job.cancel()
        job.join()

        assertFalse(returned)
        assertNotNull(cancellation)
        assertTrue(baseFiles().isEmpty())

        writer.gate = null
        assertNotNull(provider.pdfPath(DOCUMENT_ID))
        assertEquals(2, writer.writes)
    }

    private fun provider(scheduler: TestCoroutineScheduler): DocumentEditingBaseAccess {
        val dispatcher = StandardTestDispatcher(scheduler)
        return DerivedEditingBaseProvider(
            pdfAccess = access,
            layouts = { committed },
            writer = writer,
            store = store,
            privacyLogger = PrivacyLogger(),
            dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
        )
    }

    private fun baseFiles(): List<String> = baseDirectory.listFiles()?.map(File::getName).orEmpty()

    /** Writes a partial file first, waits on [gate] when set, then finishes or fails. */
    private class ControllableWriter : EditingBaseWriter {
        var writes = 0
        val layouts = mutableListOf<PageLayout>()
        var gate: CompletableDeferred<Unit>? = null
        var failure: Throwable? = null

        override suspend fun write(source: File, output: File, layout: PageLayout) {
            writes += 1
            layouts += layout
            output.writeText("partial")
            gate?.await()
            failure?.let { throw it }
            output.writeText("base of ${source.readText()} with $layout")
        }
    }

    private inner class SourceAccess : DocumentPdfAccess {
        val purposes = mutableListOf<DocumentPdfPurpose>()
        var available = true

        override suspend fun <T> withPdf(
            documentId: Long,
            purpose: DocumentPdfPurpose,
            block: suspend (File) -> T
        ): DocumentPdfReadResult<T> {
            purposes += purpose
            return if (available) DocumentPdfReadResult.Read(block(source)) else DocumentPdfReadResult.Unavailable
        }

        override suspend fun pdfPath(documentId: Long, purpose: DocumentPdfPurpose): String? {
            purposes += purpose
            return source.absolutePath
        }

        override suspend fun select(documentId: Long, purpose: DocumentPdfPurpose): SelectedDocumentPdf? = unsupported()
        override suspend fun revisionSnapshot(documentId: Long): DocumentRevisionSnapshot? = unsupported()
    }

    private companion object {
        const val DOCUMENT_ID = 7L
        val MOVED = requireNotNull(PageLayout.of(listOf(2, 0, 1), listOf(0, 0, 0)))
        val TURNED = requireNotNull(PageLayout.of(listOf(2, 0, 1), listOf(0, 90, 0)))

        fun unsupported(): Nothing = throw UnsupportedOperationException()
    }
}
