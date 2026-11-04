package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.*
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.*
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.domain.repository.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import org.mockito.kotlin.*

class DocumentPdfSelectorTest {
    private val dao = mock<DocumentsDao>()
    private val registry = mock<ArtifactRegistry>()
    private val store = mock<SecureDocumentStore>()
    private val source = DocumentPdfRef(id(1))
    private val current = DocumentPdfRef(id(2))
    private val elements = DocumentTextArtifactRef(id(3))
    private val signature = DocumentThumbnailRef(id(4))
    private val thumbnail = DocumentThumbnailRef(id(5))
    private val originalThumbnail = DocumentThumbnailRef(id(6))
    private val sourcePurposes = setOf(DocumentPdfPurpose.OCR, DocumentPdfPurpose.SMART, DocumentPdfPurpose.EDITOR,
        DocumentPdfPurpose.ORIGINAL_PREVIEW, DocumentPdfPurpose.ORIGINAL_SHARE)

    private fun subject(
        scheduler: TestCoroutineScheduler,
        readers: ArtifactReaderGate = ArtifactReaderGate()
    ): DocumentPdfSelector {
        val dispatcher = StandardTestDispatcher(scheduler)
        val locators = LegacyArtifactLocatorResolver()
        val paths = DocumentArtifactPaths(locators, ArtifactStoragePathResolver(registry, store))
        return DocumentPdfSelector(dao, DocumentArtifactRefs(locators), paths, store,
            CoroutineDispatchers(dispatcher, dispatcher, dispatcher), readers)
    }

    @Test fun `a read is one reader from the row read to the end of its block`() = runTest {
        val readers = ArtifactReaderGate()
        var idleAtRowRead: Boolean? = null
        var idleInBlock: Boolean? = null
        whenever(dao.getById(7)).thenAnswer {
            idleAtRowRead = readers.isIdle
            edited()
        }
        readable(current, "/current")
        whenever(store.withReadablePdfSuspending<DocumentPdfReadResult<String>>(eq("/current"), any(), any()))
            .thenAnswer {
                idleInBlock = readers.isIdle
                DocumentPdfReadResult.Read("current")
            }

        val read = subject(testScheduler, readers).withPdf(7, DocumentPdfPurpose.SHARE) { "unused" }

        assertEquals(DocumentPdfReadResult.Read("current"), read)
        assertEquals(false, idleAtRowRead)
        assertEquals(false, idleInBlock)
        assertTrue(readers.isIdle)
    }

    @Test fun `purpose matrix selects source for recognition editor original and current for every output`() = runTest {
        whenever(dao.getById(7)).thenReturn(edited())
        val subject = subject(testScheduler)
        DocumentPdfPurpose.entries.forEach { purpose ->
            assertEquals(SelectedDocumentPdf(if (purpose in sourcePurposes) source else current, 4), subject.select(7, purpose))
        }
        assertEquals(DocumentRevisionSnapshot(7, 4, source, current, elements, signature, originalThumbnail, thumbnail),
            subject.revisionSnapshot(7))
    }

    @Test fun `unmodified and reset revisions use source while malformed committed current never falls back`() = runTest {
        val subject = subject(testScheduler)
        listOf(0L, 5L).forEach { revision ->
            whenever(dao.getById(7)).thenReturn(edited().copy(revisionNumber = revision, currentPdfRef = null,
                editingPayloadRef = null, signatureSnapshotRef = null))
            DocumentPdfPurpose.entries.forEach { purpose ->
                assertEquals(SelectedDocumentPdf(source, revision), subject.select(7, purpose))
            }
        }
        listOf("", "corrupt", encode(signature)).forEach { broken ->
            whenever(dao.getById(7)).thenReturn(edited().copy(currentPdfRef = broken))
            assertNull(subject.select(7, DocumentPdfPurpose.SHARE))
            assertNull(subject.revisionSnapshot(7))
            assertEquals(source, subject.select(7, DocumentPdfPurpose.OCR)?.ref)
        }
        whenever(dao.getById(7)).thenReturn(edited().copy(currentPdfRef = null))
        assertNull(subject.select(7, DocumentPdfPurpose.EXPORT))
    }

    @Test fun `missing or decryption-failed current is unavailable and original remains explicitly readable`() = runTest {
        whenever(dao.getById(7)).thenReturn(edited())
        readable(source, "/source")
        readable(current, "/current")
        whenever(store.withReadablePdfSuspending<DocumentPdfReadResult<String>>(eq("/source"), any(), any()))
            .thenReturn(DocumentPdfReadResult.Read("original"))
        val subject = subject(testScheduler)
        assertEquals(DocumentPdfReadResult.Unavailable, subject.withPdf(7, DocumentPdfPurpose.SHARE) { "never" })
        verify(store, never()).withReadablePdfSuspending<DocumentPdfReadResult<String>>(eq("/source"), any(), any())
        assertEquals(DocumentPdfReadResult.Read("original"), subject.withPdf(7, DocumentPdfPurpose.ORIGINAL_SHARE) { "unused" })
    }

    @Test fun `handed-over paths follow the purpose and a broken current never yields the original`() = runTest {
        whenever(dao.getById(7)).thenReturn(edited())
        readable(source, "/source")
        readable(current, "/current")
        val subject = subject(testScheduler)
        assertEquals("/source", subject.pdfPath(7, DocumentPdfPurpose.ORIGINAL_PREVIEW))
        assertEquals("/source", subject.pdfPath(7, DocumentPdfPurpose.ORIGINAL_SHARE))
        assertEquals("/current", subject.pdfPath(7, DocumentPdfPurpose.VIEW))
        assertEquals("/current", subject.pdfPath(7, DocumentPdfPurpose.SHARE))

        whenever(dao.getById(7)).thenReturn(edited().copy(currentPdfRef = "corrupt"))
        assertNull(subject.pdfPath(7, DocumentPdfPurpose.SHARE))
        assertEquals("/source", subject.pdfPath(7, DocumentPdfPurpose.ORIGINAL_SHARE))
        whenever(dao.getById(7)).thenReturn(null)
        assertNull(subject.pdfPath(7, DocumentPdfPurpose.ORIGINAL_PREVIEW))
    }

    /** D3 group 1: a legacy source path is unavailable and never reaches the secure store. */
    @Test fun `a legacy source is unavailable and never reaches the store`() = runTest {
        whenever(dao.getById(7)).thenReturn(edited().copy(fileUri = "/legacy", revisionNumber = 0,
            currentPdfRef = null, editingPayloadRef = null, signatureSnapshotRef = null))
        val subject = subject(testScheduler)

        assertEquals(DocumentPdfReadResult.Unavailable, subject.withPdf(7, DocumentPdfPurpose.OCR) { "unused" })
        assertNull(subject.select(7, DocumentPdfPurpose.OCR))
        assertNull(subject.pdfPath(7, DocumentPdfPurpose.ORIGINAL_PREVIEW))
        verify(store, never()).withReadablePdfSuspending<Any?>(any(), any(), any())
    }

    @Test fun `cancellation of a source read reaches the caller`() = runTest {
        whenever(dao.getById(7)).thenReturn(edited().copy(revisionNumber = 0,
            currentPdfRef = null, editingPayloadRef = null, signatureSnapshotRef = null))
        readable(source, "/secure/source.bdpdf")
        whenever(store.withReadablePdfSuspending<DocumentPdfReadResult<String>>(eq("/secure/source.bdpdf"), any(), any()))
            .thenThrow(CancellationException("cancel"))
        try {
            subject(testScheduler).withPdf(7, DocumentPdfPurpose.EDITOR) { "unused" }
            fail("Cancellation must reach caller")
        } catch (_: CancellationException) { }
    }

    private suspend fun readable(ref: ArtifactRef, path: String) {
        whenever(registry.recordOf(ref)).thenReturn(ArtifactRecord(ref, ArtifactState.AVAILABLE, "key-${ref.id.value}", updatedAtMillis = 1))
        whenever(store.artifactPath("key-${ref.id.value}", ref.kind)).thenReturn(path)
    }
    private fun edited() = DocumentEntity(id = 7, fileName = "Document.pdf", fileUri = encode(source),
        thumbnailUri = encode(thumbnail), createdAt = 1, pageCount = 2, revisionNumber = 4,
        currentPdfRef = encode(current), editingPayloadRef = encode(elements), signatureSnapshotRef = encode(signature),
        sourceThumbnailRef = encode(originalThumbnail))
    private fun encode(ref: ArtifactRef) = ArtifactRefCodec.encode(ref)
    private fun id(value: Int) = ArtifactId("00000000-0000-4000-8000-%012d".format(value))
}
