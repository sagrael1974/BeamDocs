package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentTextArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.EncryptedDocumentPayloadStore
import com.rafaelpaula.beamdocs.core.file.EncryptedPayloadKind
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevision
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevisionRead
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionReader
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.CommittedPageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentEditingBaseAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRevisionSnapshot
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElements
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElementsCodec
import kotlinx.coroutines.Dispatchers.Unconfined
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

/** Page tools R3a: the committed layout the editing base and the viewer's page mapping read. */
class CommittedLayoutReaderTest {

    private val documents = mock<DocumentQueries>()
    private var read: CommittedRevisionRead = CommittedRevisionRead.Read(CommittedRevision(0, SOURCE, null, null, null))
    private val pdfAccess = mock<DocumentPdfAccess>()
    private val registry = mock<ArtifactRegistry>()
    private val payloads = mock<EncryptedDocumentPayloadStore>()
    private val delivered = mutableListOf<ByteArray>()
    /** The decrypted editing payload; each read hands out a recorded copy, so its wipe is visible. */
    private var storedBytes: ByteArray? = null

    init {
        whenever(payloads.read("payload", EncryptedPayloadKind.EDITING_ELEMENTS)).thenAnswer {
            storedBytes?.copyOf()?.also { delivered += it }
        }
    }
    private val reader = CommittedLayoutReader(
        documents,
        { read },
        DocumentRevisionReader(pdfAccess, registry, payloads, CoroutineDispatchers(Unconfined, Unconfined, Unconfined))
    )

    @Test
    fun `a revision without a payload and one with the source layout are the source`() = runTest {
        whenever(documents.getDocument(DOCUMENT_ID)).thenReturn(DOCUMENT)
        assertSame(CommittedLayout.Source, reader.read(DOCUMENT_ID))

        read = committed(2, PageLayout.identity(PAGES))
        assertSame(CommittedLayout.Source, reader.read(DOCUMENT_ID))
    }

    @Test
    fun `a reordered revision carries its layout and revision, and the decrypted bytes are wiped`() = runTest {
        whenever(documents.getDocument(DOCUMENT_ID)).thenReturn(DOCUMENT)
        val signature = byteArrayOf(9, 9, 9)
        val payload = EditableDocumentElementsCodec.encode(EditableDocumentElements(SOURCE, 3, PAGES, MOVED, emptyList()))
        read = CommittedRevisionRead.Read(CommittedRevision(3, SOURCE, payload, null, signature))

        val layout = reader.read(DOCUMENT_ID) as CommittedLayout.Applied

        assertEquals(3, layout.revision)
        assertEquals(MOVED, layout.layout)
        assertTrue(payload.all { it == 0.toByte() })
        assertTrue(signature.all { it == 0.toByte() })
    }

    /** As before R3a: a revision that does not read (e.g. its signature asset) keeps the raw source. */
    @Test
    fun `a missing document and an unreadable revision read the raw source`() = runTest {
        assertSame(CommittedLayout.Source, reader.read(DOCUMENT_ID))

        whenever(documents.getDocument(DOCUMENT_ID)).thenReturn(DOCUMENT)
        read = CommittedRevisionRead.Unreadable
        assertSame(CommittedLayout.Source, reader.read(DOCUMENT_ID))
    }

    @Test
    fun `a payload that does not decode is unreadable`() = runTest {
        whenever(documents.getDocument(DOCUMENT_ID)).thenReturn(DOCUMENT)
        read = CommittedRevisionRead.Read(CommittedRevision(1, SOURCE, byteArrayOf(1, 2, 3), null, null))
        assertSame(CommittedLayout.Unreadable, reader.read(DOCUMENT_ID))
    }

    /**
     * AC13: the Fill page preview and the signature field detection render through the editing base
     * ([DerivedEditingBaseProviderTest] proves its routing), never through the raw document access.
     */
    @Test
    fun `renderPage reads through the editing base only`() {
        val parameters = PdfSigningRepository::class.java.constructors.single().parameterTypes.toList()

        assertTrue(DocumentEditingBaseAccess::class.java in parameters)
        assertFalse(DocumentPdfAccess::class.java in parameters)
    }

    /** Page tools R3c AC7: the layout Detail labels the OCR coverage notice with. */
    @Test
    fun `the page layout query reads source, applied and unknown from the production reader`() = runTest {
        snapshotOf(revision = 2, elements = null)
        assertSame(CommittedPageLayout.Source, reader.read(DOCUMENT_ID, 2, PAGES))

        storedPayload(revision = 3, layout = MOVED)
        assertEquals(CommittedPageLayout.Applied(MOVED), reader.read(DOCUMENT_ID, 3, PAGES))

        storedPayload(revision = 3, layout = PageLayout.identity(PAGES))
        assertSame(CommittedPageLayout.Source, reader.read(DOCUMENT_ID, 3, PAGES))

        storedPayload(revision = 3, bytes = byteArrayOf(1, 2, 3))
        assertSame(CommittedPageLayout.Unknown, reader.read(DOCUMENT_ID, 3, PAGES))

        storedPayload(revision = 3, layout = MOVED)
        assertSame("another page count does not decode", CommittedPageLayout.Unknown, reader.read(DOCUMENT_ID, 3, PAGES + 1))

        assertTrue(delivered.size >= 4)
        delivered.forEach { bytes -> assertTrue(bytes.all { it == 0.toByte() }) }
        verifyNoInteractions(documents)
    }

    @Test
    fun `a missing row or an unreadable payload is unknown`() = runTest {
        whenever(pdfAccess.revisionSnapshot(DOCUMENT_ID)).thenReturn(null)
        assertSame(CommittedPageLayout.Unknown, reader.read(DOCUMENT_ID, 3, PAGES))

        snapshotOf(revision = 3, elements = PAYLOAD)
        whenever(registry.recordOf(PAYLOAD)).thenReturn(ArtifactRecord(PAYLOAD, ArtifactState.REGISTERED, "payload", updatedAtMillis = 1))
        storedBytes = null
        assertSame(CommittedPageLayout.Unknown, reader.read(DOCUMENT_ID, 3, PAGES))
        verifyNoInteractions(documents)
    }

    /** The layout needs no signature: a missing signature asset does not hide a readable order. */
    @Test
    fun `a readable reordered payload whose signature asset is missing is applied`() = runTest {
        storedPayload(revision = 3, layout = MOVED, signature = SIGNATURE)

        assertEquals(CommittedPageLayout.Applied(MOVED), reader.read(DOCUMENT_ID, 3, PAGES))
        verify(payloads, never()).read(any(), eq(EncryptedPayloadKind.SIGNATURE_SNAPSHOT))
        verify(registry, never()).recordOf(SIGNATURE)
    }

    /** Detail shows revision N; a committed N+1 with another order of the same pages lends nothing. */
    @Test
    fun `a snapshot of another revision than the one shown is unknown`() = runTest {
        storedPayload(revision = 4, layout = MOVED)

        assertSame(CommittedPageLayout.Unknown, reader.read(DOCUMENT_ID, 3, PAGES))
    }

    private suspend fun snapshotOf(revision: Long, elements: DocumentTextArtifactRef?, signature: DocumentThumbnailRef? = null) {
        whenever(pdfAccess.revisionSnapshot(DOCUMENT_ID)).thenReturn(
            DocumentRevisionSnapshot(
                DOCUMENT_ID, revision, SOURCE,
                current = elements?.let { DocumentPdfRef(ArtifactId("00000000-0000-4000-8000-000000000019")) },
                elements = elements, signature = signature, sourceThumbnail = null, currentThumbnail = null
            )
        )
    }

    private suspend fun storedPayload(
        revision: Long,
        layout: PageLayout? = null,
        bytes: ByteArray? = null,
        signature: DocumentThumbnailRef? = null
    ) {
        snapshotOf(revision, PAYLOAD, signature)
        whenever(registry.recordOf(PAYLOAD)).thenReturn(ArtifactRecord(PAYLOAD, ArtifactState.REGISTERED, "payload", updatedAtMillis = 1))
        storedBytes = bytes ?: EditableDocumentElementsCodec.encode(
            EditableDocumentElements(SOURCE, revision, PAGES, requireNotNull(layout), emptyList())
        )
    }

    private fun committed(revision: Long, layout: PageLayout) = CommittedRevisionRead.Read(
        CommittedRevision(
            revision,
            SOURCE,
            EditableDocumentElementsCodec.encode(EditableDocumentElements(SOURCE, revision, PAGES, layout, emptyList())),
            null,
            null
        )
    )

    private companion object {
        const val DOCUMENT_ID = 5L
        const val PAGES = 3
        val SOURCE = DocumentPdfRef(ArtifactId("00000000-0000-4000-8000-000000000011"))
        val PAYLOAD = DocumentTextArtifactRef(ArtifactId("00000000-0000-4000-8000-000000000012"))
        val SIGNATURE = DocumentThumbnailRef(ArtifactId("00000000-0000-4000-8000-000000000013"))
        val MOVED = requireNotNull(PageLayout.of(listOf(2, 0, 1), listOf(0, 90, 0)))
        val DOCUMENT = DocumentItem(id = DOCUMENT_ID, fileName = "Synthetic.pdf", fileUri = "", thumbnailUri = null, createdAt = 1, pageCount = PAGES)
    }
}
