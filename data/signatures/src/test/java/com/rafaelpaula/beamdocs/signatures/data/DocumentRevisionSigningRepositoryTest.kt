package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevision
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevisionRead
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionCommit
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionOutcome
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionOutput
import com.rafaelpaula.beamdocs.documents.data.artifact.RevisionSignature
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElement
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElements
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElementsCodec
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableElementContent
import com.rafaelpaula.beamdocs.signatures.domain.model.PlacedStamp
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionLoadOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionSaveOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.committedSignature
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * The save/reopen policy of an editable revision, without `PdfRenderer` or Room: what is rendered,
 * which signature the revision owns, what the payload holds and which outputs are taken back.
 */
class DocumentRevisionSigningRepositoryTest {

    private val documents = mock<DocumentQueries>()
    private val savedSignatures = mock<SavedSignatureRepository>()
    private val renderer = FakeRenderer()
    private val publisher = FakePublisher()
    private var committed = CommittedRevision(0, SOURCE, null, null, null)
    private val repository = DocumentRevisionSigningRepository(
        documentsRepository = documents,
        revisions = { CommittedRevisionRead.Read(committed) },
        renderer = renderer,
        publisher = publisher,
        savedSignatures = savedSignatures,
        privacyLogger = PrivacyLogger()
    )

    private suspend fun givenDocument() {
        whenever(documents.getDocument(DOCUMENT_ID)).thenReturn(DOCUMENT)
    }

    @Test
    fun `a text-only save renders the source and publishes a payload of the same elements`() = runTest {
        givenDocument()

        val outcome = repository.saveRevision(DOCUMENT_ID, 0, listOf(text(3, "Rafael")))

        assertEquals(RevisionSaveOutcome.Saved(1, DOCUMENT), outcome)
        val request = publisher.requests.single()
        val output = request.output as DocumentRevisionOutput.Edited
        // The list thumbnail and every output read the rendered current, never the source.
        assertEquals(OUTPUT_PDF, output.currentPdfSourcePath)
        assertEquals(OUTPUT_THUMB, output.thumbnailSourcePath)
        assertSame(RevisionSignature.None, output.signature)
        assertEquals(false, request.clearsSignatureRequest)
        val decoded = decode(output.payload(1, null)!!, revision = 1)
        assertEquals("a Fill save keeps the source layout", PageLayout.identity(PAGES), decoded.layout)
        assertEquals(listOf(3L), decoded.elements.map { it.id })
        assertEquals(EditableElementContent.Text("Rafael", TextStampKind.Text), decoded.elements.single().content)
        assertTrue(renderer.discarded.isEmpty())
        verify(savedSignatures, never()).loadSignatureBytes(any())
    }

    @Test
    fun `a signature new to the session becomes a snapshot the document owns`() = runTest {
        givenDocument()
        whenever(savedSignatures.loadSignatureBytes(SETTINGS_REF)).thenReturn(PNG)

        val outcome = repository.saveRevision(DOCUMENT_ID, 0, listOf(signature(1, SETTINGS_REF), text(2, "Date")))

        assertEquals(RevisionSaveOutcome.Saved(1, DOCUMENT), outcome)
        assertSame(PNG, renderer.inMemory[SETTINGS_REF])
        val request = publisher.requests.single()
        assertTrue(request.clearsSignatureRequest)
        val output = request.output as DocumentRevisionOutput.Edited
        assertSame(PNG, (output.signature as RevisionSignature.New).pngBytes)
        val decoded = decode(output.payload(1, SNAPSHOT)!!, revision = 1)
        assertEquals(EditableElementContent.Signature(SNAPSHOT), decoded.elements.first().content)
    }

    @Test
    fun `reopening and saving again keeps the owned snapshot and never reads Settings`() = runTest {
        givenDocument()
        committed = CommittedRevision(2, SOURCE, payload(2, signatureElement(1), textElement(4)), SNAPSHOT, PNG)

        val loaded = (repository.loadRevision(DOCUMENT_ID) as RevisionLoadOutcome.Loaded).revision
        assertEquals(2L, loaded.revision)
        assertSame(PNG, loaded.signaturePng)
        assertEquals(PageLayout.identity(PAGES), loaded.layout)
        assertEquals(committedSignature(SNAPSHOT), loaded.elements.first().content)
        // Each read decrypts the payload anew; the load wiped its copy.
        committed = CommittedRevision(2, SOURCE, payload(2, signatureElement(1), textElement(4)), SNAPSHOT, PNG)

        val outcome = repository.saveRevision(DOCUMENT_ID, 2, loaded.elements)

        assertEquals(RevisionSaveOutcome.Saved(3, DOCUMENT), outcome)
        val output = publisher.requests.single().output as DocumentRevisionOutput.Edited
        assertSame(RevisionSignature.Keep, output.signature)
        assertSame(PNG, renderer.inMemory[committedSignature(SNAPSHOT).ref])
        assertEquals(listOf(1L, 4L), decode(output.payload(3, SNAPSHOT)!!, revision = 3).elements.map { it.id })
        verify(savedSignatures, never()).loadSignatureBytes(any())
    }

    @Test
    fun `a snapshot the document does not own is refused before anything is rendered`() = runTest {
        givenDocument()
        committed = CommittedRevision(1, SOURCE, payload(1, textElement(4)), null, null)

        val outcome = repository.saveRevision(DOCUMENT_ID, 1, listOf(signature(1, committedSignature(SNAPSHOT).ref)))

        assertEquals(RevisionSaveOutcome.SignatureMissing, outcome)
        assertTrue(renderer.rendered.isEmpty())
        assertTrue(publisher.requests.isEmpty())
    }

    @Test
    fun `a session loaded from another revision is stale and renders nothing`() = runTest {
        givenDocument()
        committed = CommittedRevision(4, SOURCE, payload(4, textElement(4)), null, null)

        assertEquals(RevisionSaveOutcome.Stale, repository.saveRevision(DOCUMENT_ID, 3, listOf(text(1, "x"))))
        assertTrue(renderer.rendered.isEmpty())
    }

    @Test
    fun `a stale or failed publication takes the rendered outputs back`() = runTest {
        givenDocument()
        publisher.outcome = DocumentRevisionOutcome.Stale
        assertEquals(RevisionSaveOutcome.Stale, repository.saveRevision(DOCUMENT_ID, 0, listOf(text(1, "x"))))
        publisher.outcome = DocumentRevisionOutcome.Failed
        assertEquals(RevisionSaveOutcome.SaveFailed, repository.saveRevision(DOCUMENT_ID, 0, listOf(text(1, "x"))))
        assertEquals(listOf(OUTPUT_PDF, OUTPUT_THUMB, OUTPUT_PDF, OUTPUT_THUMB), renderer.discarded)
    }

    @Test
    fun `cancellation during publication propagates after the outputs are taken back`() = runTest {
        givenDocument()
        publisher.failure = CancellationException("closed")

        try {
            repository.saveRevision(DOCUMENT_ID, 0, listOf(text(1, "x")))
            fail("cancellation must propagate")
        } catch (_: CancellationException) {
        }
        assertEquals(listOf(OUTPUT_PDF, OUTPUT_THUMB), renderer.discarded)
    }

    @Test
    fun `a save leaves no decrypted copy of the committed payload behind`() = runTest {
        givenDocument()
        val decrypted = payload(1, textElement(4))
        committed = CommittedRevision(1, SOURCE, decrypted, null, null)

        repository.saveRevision(DOCUMENT_ID, 1, listOf(text(1, "x")))

        assertTrue(decrypted.all { it == 0.toByte() })
    }

    @Test
    fun `a failed refresh after the commit is still a saved revision`() = runTest {
        whenever(documents.getDocument(DOCUMENT_ID)).thenReturn(DOCUMENT).thenThrow(IllegalStateException("db"))

        val outcome = repository.saveRevision(DOCUMENT_ID, 0, listOf(text(1, "x")))

        assertEquals(RevisionSaveOutcome.Saved(1, null), outcome)
        assertTrue(renderer.discarded.isEmpty())
    }

    @Test
    fun `removing every element resets only an edited document`() = runTest {
        givenDocument()
        assertEquals(RevisionSaveOutcome.InvalidPlacement, repository.saveRevision(DOCUMENT_ID, 0, emptyList()))
        assertTrue(publisher.requests.isEmpty())

        committed = CommittedRevision(1, SOURCE, payload(1, textElement(4)), null, null)
        assertEquals(RevisionSaveOutcome.Saved(2, DOCUMENT), repository.saveRevision(DOCUMENT_ID, 1, emptyList()))
        val reset = publisher.requests.single().output as DocumentRevisionOutput.Reset
        assertEquals(SOURCE_THUMB, reset.thumbnailSourcePath)
        assertTrue(renderer.rendered.isEmpty())
    }

    @Test
    fun `elements beyond the limits are refused before rendering`() = runTest {
        givenDocument()
        val tooMany = (1L..21L).map { text(it, "x") }
        assertEquals(RevisionSaveOutcome.InvalidPlacement, repository.saveRevision(DOCUMENT_ID, 0, tooMany))
        assertEquals(
            RevisionSaveOutcome.InvalidPlacement,
            repository.saveRevision(DOCUMENT_ID, 0, listOf(text(1, "a"), text(1, "b")))
        )
        assertTrue(renderer.rendered.isEmpty())
    }

    @Test
    fun `a payload that does not decode or names a foreign snapshot source or revision never reopens as empty`() = runTest {
        givenDocument()
        committed = CommittedRevision(1, SOURCE, byteArrayOf(1, 2, 3), null, null)
        assertEquals(RevisionLoadOutcome.Unreadable, repository.loadRevision(DOCUMENT_ID))
        committed = CommittedRevision(1, SOURCE, payload(1, signatureElement(1)), OTHER_SNAPSHOT, PNG)
        assertEquals(RevisionLoadOutcome.Unreadable, repository.loadRevision(DOCUMENT_ID))
        committed = CommittedRevision(1, SOURCE, payload(OTHER_SOURCE, 1, textElement(4)), null, null)
        assertEquals(RevisionLoadOutcome.Unreadable, repository.loadRevision(DOCUMENT_ID))
        committed = CommittedRevision(2, SOURCE, payload(1, textElement(4)), null, null)
        assertEquals(RevisionLoadOutcome.Unreadable, repository.loadRevision(DOCUMENT_ID))
        committed = CommittedRevision(0, SOURCE, null, null, null)
        val empty = (repository.loadRevision(DOCUMENT_ID) as RevisionLoadOutcome.Loaded).revision
        assertTrue(empty.elements.isEmpty())
        assertNull(empty.signaturePng)
        assertEquals(PageLayout.identity(PAGES), empty.layout)
    }

    /**
     * Page tools R1 guard: until the editor shows a layout (R3), a revision with a reorder or an
     * extra rotation neither opens for editing nor accepts a save that would drop its layout.
     */
    @Test
    fun `a committed layout other than the source neither opens nor saves until the editor shows it`() = runTest {
        givenDocument()
        listOf(REORDERED, ROTATED).forEach { layout ->
            val payload = payload(SOURCE, 1, layout, textElement(4))
            committed = CommittedRevision(1, SOURCE, payload.copyOf(), null, null)

            assertEquals(RevisionLoadOutcome.Unreadable, repository.loadRevision(DOCUMENT_ID))
            committed = CommittedRevision(1, SOURCE, payload.copyOf(), null, null)
            assertEquals(RevisionSaveOutcome.SaveFailed, repository.saveRevision(DOCUMENT_ID, 1, listOf(text(1, "x"))))
            val decrypted = payload.copyOf()
            committed = CommittedRevision(1, SOURCE, decrypted, null, null)
            assertEquals("an empty save would reset", RevisionSaveOutcome.SaveFailed, repository.saveRevision(DOCUMENT_ID, 1, emptyList()))
            assertTrue("the guard still wipes the decrypted payload", decrypted.all { it == 0.toByte() })
        }
        // A payload that does not decode may hold such a layout, so it is refused the same way.
        committed = CommittedRevision(1, SOURCE, byteArrayOf(1, 2, 3), null, null)
        assertEquals(RevisionSaveOutcome.SaveFailed, repository.saveRevision(DOCUMENT_ID, 1, listOf(text(1, "x"))))
        committed = CommittedRevision(1, SOURCE, byteArrayOf(1, 2, 3), null, null)
        assertEquals(RevisionSaveOutcome.SaveFailed, repository.saveRevision(DOCUMENT_ID, 1, emptyList()))
        assertTrue("nothing rendered", renderer.rendered.isEmpty())
        assertTrue("no source thumbnail staged and nothing taken back", renderer.discarded.isEmpty() && renderer.sourceThumbnails == 0)
        assertTrue("nothing published, so the committed revision stays", publisher.requests.isEmpty())
        verify(savedSignatures, never()).loadSignatureBytes(any())
    }

    private fun decode(bytes: ByteArray, revision: Long): EditableDocumentElements =
        requireNotNull(EditableDocumentElementsCodec.decode(bytes, SOURCE, revision, PAGES))

    private fun payload(revision: Long, vararg elements: EditableDocumentElement): ByteArray =
        payload(SOURCE, revision, *elements)

    private fun payload(source: DocumentPdfRef, revision: Long, vararg elements: EditableDocumentElement): ByteArray =
        payload(source, revision, PageLayout.identity(PAGES), *elements)

    private fun payload(
        source: DocumentPdfRef,
        revision: Long,
        layout: PageLayout,
        vararg elements: EditableDocumentElement
    ): ByteArray = EditableDocumentElementsCodec.encode(EditableDocumentElements(source, revision, PAGES, layout, elements.toList()))

    private fun signatureElement(id: Long) =
        EditableDocumentElement(id, EditableElementContent.Signature(SNAPSHOT), PLACEMENT, 2f)

    private fun textElement(id: Long) =
        EditableDocumentElement(id, EditableElementContent.Text("Kept", TextStampKind.Text), PLACEMENT, 4f)

    private fun text(id: Long, value: String) =
        RevisionElement(id, StampContent.Text(value, TextStampKind.Text), PLACEMENT, 4f)

    private fun signature(id: Long, ref: String) =
        RevisionElement(id, StampContent.Signature(ref), PLACEMENT, 2f)

    private class FakeRenderer : RevisionRenderer {
        val rendered = mutableListOf<List<PlacedStamp>>()
        val discarded = mutableListOf<String>()
        var inMemory: Map<String, ByteArray> = emptyMap()

        override suspend fun render(
            documentId: Long,
            outputName: String,
            stamps: List<PlacedStamp>,
            inMemorySignatures: Map<String, ByteArray>
        ): RenderedRevision {
            rendered += stamps
            inMemory = inMemorySignatures
            return RenderedRevision.Rendered(OUTPUT_PDF, OUTPUT_THUMB)
        }

        var sourceThumbnails = 0

        override suspend fun sourceThumbnail(documentId: Long): String = SOURCE_THUMB.also { sourceThumbnails += 1 }

        override suspend fun discard(paths: List<String>) {
            discarded += paths
        }
    }

    private class FakePublisher : RevisionPublisher {
        val requests = mutableListOf<DocumentRevisionCommit>()
        var outcome: DocumentRevisionOutcome? = null
        var failure: Exception? = null

        override suspend fun publish(request: DocumentRevisionCommit): DocumentRevisionOutcome {
            requests += request
            failure?.let { throw it }
            return outcome ?: DocumentRevisionOutcome.Committed(request.expectedRevision + 1)
        }
    }

    private companion object {
        const val DOCUMENT_ID = 7L
        const val PAGES = 2
        const val SETTINGS_REF = "/data/signatures/default_signature.enc"
        const val OUTPUT_PDF = "/plain/out.pdf"
        const val OUTPUT_THUMB = "/plain/out.png"
        const val SOURCE_THUMB = "/plain/source.png"
        val SOURCE = DocumentPdfRef(ArtifactId("00000000-0000-4000-8000-000000000001"))
        val OTHER_SOURCE = DocumentPdfRef(ArtifactId("00000000-0000-4000-8000-000000000004"))
        val SNAPSHOT = DocumentThumbnailRef(ArtifactId("00000000-0000-4000-8000-000000000002"))
        val OTHER_SNAPSHOT = DocumentThumbnailRef(ArtifactId("00000000-0000-4000-8000-000000000003"))
        val PNG = byteArrayOf(9, 8, 7)
        val PLACEMENT = SignaturePlacement(pageIndex = 1, xPercent = 0.2f, yPercent = 0.3f, widthPercent = 0.3f)
        val REORDERED = requireNotNull(PageLayout.of(listOf(1, 0), listOf(0, 0)))
        val ROTATED = requireNotNull(PageLayout.of(listOf(0, 1), listOf(0, 90)))

        val DOCUMENT = DocumentItem(id = DOCUMENT_ID, fileName = "Contract.pdf", fileUri = "", thumbnailUri = null, createdAt = 1, pageCount = PAGES)
    }
}
