package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevision
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevisionRead
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentEditingBaseAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElements
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElementsCodec
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/** Page tools R3a: the committed layout the editing base and the viewer's page mapping read. */
class CommittedLayoutReaderTest {

    private val documents = mock<DocumentQueries>()
    private var read: CommittedRevisionRead = CommittedRevisionRead.Read(CommittedRevision(0, SOURCE, null, null, null))
    private val reader = CommittedLayoutReader(documents) { read }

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
        val MOVED = requireNotNull(PageLayout.of(listOf(2, 0, 1), listOf(0, 90, 0)))
        val DOCUMENT = DocumentItem(id = DOCUMENT_ID, fileName = "Synthetic.pdf", fileUri = "", thumbnailUri = null, createdAt = 1, pageCount = PAGES)
    }
}
