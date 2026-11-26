package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevision
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevisionRead
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionOutcome
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionOutput
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElement
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElements
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElementsCodec
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableElementContent
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionLoadOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionSaveOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/**
 * Page tools R2: a save with a page layout (`PAGE_TOOLS_PLAN.md` K1, K2, P3-a). The layout reaches
 * the renderer, stamps land on the display page while the payload keeps source pages, and every
 * refusal happens before anything is rendered or published.
 */
class DocumentRevisionLayoutSaveTest {

    private val documents = mock<DocumentQueries>()
    private val renderer = FakeRevisionRenderer(OUTPUT_PDF, OUTPUT_THUMB, SOURCE_THUMB)
    private val publisher = FakeRevisionPublisher()
    private var committed = CommittedRevision(0, SOURCE, null, null, null)
    private val repository = DocumentRevisionSigningRepository(
        documentsRepository = documents,
        revisions = { CommittedRevisionRead.Read(committed) },
        renderer = renderer,
        publisher = publisher,
        savedSignatures = mock<SavedSignatureRepository>(),
        privacyLogger = PrivacyLogger()
    )

    @Before
    fun setUp() = runTest {
        whenever(documents.getDocument(DOCUMENT_ID)).thenReturn(DOCUMENT)
    }

    @Test
    fun `an element on a moved page is stamped on its display page and keeps its source page in the payload`() = runTest {
        val outcome = repository.saveRevision(DOCUMENT_ID, 0, MOVED, listOf(text(1, pageIndex = 1)))

        assertEquals(RevisionSaveOutcome.Saved(1, DOCUMENT), outcome)
        assertEquals(listOf(MOVED), renderer.layouts)
        assertEquals("source page 1 is displayed third", 2, renderer.rendered.single().single().placement.pageIndex)
        val payload = payloadOf(publisher.requests.single().output as DocumentRevisionOutput.Edited, revision = 1)
        assertEquals(MOVED, payload.layout)
        assertEquals("K2: the payload keeps the source page", 1, payload.elements.single().placement.pageIndex)
    }

    @Test
    fun `a stale session is stale even with a layout that does not fit, and renders nothing`() = runTest {
        committed = CommittedRevision(2, SOURCE, payload(2, PageLayout.identity(PAGES), textElement(1, 0)), null, null)

        assertEquals(RevisionSaveOutcome.Stale, repository.saveRevision(DOCUMENT_ID, 1, MOVED, listOf(text(1, 0))))
        assertEquals(RevisionSaveOutcome.Stale, repository.saveRevision(DOCUMENT_ID, 1, TWO_PAGES, emptyList()))
        assertNothingRenderedOrPublished()
    }

    @Test
    fun `a failed render with a layout publishes nothing and keeps the previous revision`() = runTest {
        renderer.result = RenderedRevision.Failed(SignedPdfOutcome.UnreadablePdf)

        assertEquals(RevisionSaveOutcome.UnreadablePdf, repository.saveRevision(DOCUMENT_ID, 0, ROTATED_FIRST, emptyList()))
        assertEquals(listOf(ROTATED_FIRST), renderer.layouts)
        assertTrue(publisher.requests.isEmpty())
        assertTrue("the renderer took back its own output", renderer.discarded.isEmpty())
    }

    @Test
    fun `a failed publication with a layout takes the rendered outputs back`() = runTest {
        publisher.outcome = DocumentRevisionOutcome.Failed

        assertEquals(RevisionSaveOutcome.SaveFailed, repository.saveRevision(DOCUMENT_ID, 0, MOVED, emptyList()))
        assertEquals(listOf(OUTPUT_PDF, OUTPUT_THUMB), renderer.discarded)
    }

    @Test
    fun `cancellation while rendering with a layout propagates and publishes nothing`() = runTest {
        renderer.failure = CancellationException("closed")

        assertCancelled { repository.saveRevision(DOCUMENT_ID, 0, MOVED, listOf(text(1, 0))) }
        assertTrue("the previous revision stays current", publisher.requests.isEmpty())
        assertTrue(renderer.discarded.isEmpty())
    }

    /** The committer side ("cancellation after the publication committed ...") is `DocumentRevisionCommitterTest`. */
    @Test
    fun `cancellation after the publication committed propagates and takes back only the plaintext render`() = runTest {
        publisher.failure = CancellationException("closed after commit")

        assertCancelled { repository.saveRevision(DOCUMENT_ID, 0, MOVED, emptyList()) }
        assertEquals("the revision was handed to the commit", 1, publisher.requests.size)
        assertEquals(listOf(OUTPUT_PDF, OUTPUT_THUMB), renderer.discarded)
        assertEquals("no source thumbnail and nothing else is touched", 0, renderer.sourceThumbnails)
    }

    @Test
    fun `an empty save resets only with the source layout, a reorder or rotation alone is a revision`() = runTest {
        listOf(MOVED, ROTATED_FIRST).forEach { layout ->
            committed = CommittedRevision(1, SOURCE, payload(1, PageLayout.identity(PAGES), textElement(4, 0)), null, null)

            assertEquals(RevisionSaveOutcome.Saved(2, DOCUMENT), repository.saveRevision(DOCUMENT_ID, 1, layout, emptyList()))
            val edited = publisher.requests.last().output as DocumentRevisionOutput.Edited
            val payload = payloadOf(edited, revision = 2)
            assertEquals(layout, payload.layout)
            assertTrue(payload.elements.isEmpty())
        }
        assertTrue("no stamps on either", renderer.rendered.size == 2 && renderer.rendered.all { it.isEmpty() })

        committed = CommittedRevision(1, SOURCE, payload(1, MOVED, textElement(4, 0)), null, null)
        assertEquals(RevisionSaveOutcome.Saved(2, DOCUMENT), repository.saveRevision(DOCUMENT_ID, 1, PageLayout.identity(PAGES), emptyList()))
        assertTrue(publisher.requests.last().output is DocumentRevisionOutput.Reset)
        assertEquals(1, renderer.sourceThumbnails)
    }

    @Test
    fun `an empty save with a layout on a never edited document is a revision, not a refused reset`() = runTest {
        assertEquals(RevisionSaveOutcome.Saved(1, DOCUMENT), repository.saveRevision(DOCUMENT_ID, 0, ROTATED_FIRST, emptyList()))
        assertEquals(ROTATED_FIRST, payloadOf(publisher.requests.single().output as DocumentRevisionOutput.Edited, revision = 1).layout)
    }

    @Test
    fun `P3-a refuses turning a page with an element against the committed layout but lets it move`() = runTest {
        committed = CommittedRevision(1, SOURCE, payload(1, PageLayout.identity(PAGES), textElement(4, 1)), null, null)
        val turnsElementPage = layout(listOf(0, 1, 2), listOf(0, 90, 0))
        assertEquals(RevisionSaveOutcome.InvalidPlacement, repository.saveRevision(DOCUMENT_ID, 1, turnsElementPage, listOf(text(4, 1))))
        assertTrue(renderer.rendered.isEmpty())

        val movesElementPageAndTurnsAnother = layout(listOf(2, 0, 1), listOf(180, 0, 0))
        // Each read decrypts the payload anew; the save wiped its copy.
        committed = CommittedRevision(1, SOURCE, payload(1, PageLayout.identity(PAGES), textElement(4, 1)), null, null)
        assertEquals(
            RevisionSaveOutcome.Saved(2, DOCUMENT),
            repository.saveRevision(DOCUMENT_ID, 1, movesElementPageAndTurnsAnother, listOf(text(4, 1)))
        )

        // The committed rotation is what a page with an element keeps, not the source's.
        committed = CommittedRevision(2, SOURCE, payload(2, turnsElementPage, textElement(4, 0)), null, null)
        assertEquals(RevisionSaveOutcome.Saved(3, DOCUMENT), repository.saveRevision(DOCUMENT_ID, 2, turnsElementPage, listOf(text(5, 1))))
        committed = CommittedRevision(3, SOURCE, payload(3, turnsElementPage, textElement(4, 0)), null, null)
        assertEquals(
            RevisionSaveOutcome.InvalidPlacement,
            repository.saveRevision(DOCUMENT_ID, 3, PageLayout.identity(PAGES), listOf(text(5, 1)))
        )
        assertEquals(2, renderer.rendered.size)
    }

    @Test
    fun `a save without a layout over a committed layout and an undecodable payload are refused, loading stays guarded`() = runTest {
        committed = CommittedRevision(1, SOURCE, payload(1, MOVED, textElement(4, 0)), null, null)
        assertEquals(RevisionSaveOutcome.SaveFailed, repository.saveRevision(DOCUMENT_ID, 1, null, listOf(text(1, 0))))
        committed = CommittedRevision(1, SOURCE, payload(1, MOVED, textElement(4, 0)), null, null)
        assertEquals(RevisionSaveOutcome.SaveFailed, repository.saveRevision(DOCUMENT_ID, 1, null, emptyList()))
        committed = CommittedRevision(1, SOURCE, byteArrayOf(1, 2, 3), null, null)
        assertEquals(RevisionSaveOutcome.SaveFailed, repository.saveRevision(DOCUMENT_ID, 1, MOVED, listOf(text(1, 0))))
        assertNothingRenderedOrPublished()

        committed = CommittedRevision(1, SOURCE, payload(1, MOVED, textElement(4, 0)), null, null)
        assertEquals("R1 load guard until R3", RevisionLoadOutcome.Unreadable, repository.loadRevision(DOCUMENT_ID))
        committed = CommittedRevision(1, SOURCE, payload(1, MOVED, textElement(4, 0)), null, null)
        assertEquals(
            "a layout given explicitly may save over a committed layout",
            RevisionSaveOutcome.Saved(2, DOCUMENT),
            repository.saveRevision(DOCUMENT_ID, 1, MOVED, listOf(text(4, 0)))
        )
    }

    @Test
    fun `a layout for another page count is an invalid placement before rendering`() = runTest {
        assertEquals(RevisionSaveOutcome.InvalidPlacement, repository.saveRevision(DOCUMENT_ID, 0, TWO_PAGES, listOf(text(1, 0))))
        assertEquals(RevisionSaveOutcome.InvalidPlacement, repository.saveRevision(DOCUMENT_ID, 0, TWO_PAGES, emptyList()))
        assertNothingRenderedOrPublished()
    }

    private suspend fun assertCancelled(block: suspend () -> Unit) {
        try {
            block()
            fail("cancellation must propagate")
        } catch (_: CancellationException) {
        }
    }

    private fun assertNothingRenderedOrPublished() {
        assertTrue("nothing rendered", renderer.rendered.isEmpty())
        assertTrue("nothing published", publisher.requests.isEmpty())
        assertEquals("no source thumbnail", 0, renderer.sourceThumbnails)
    }

    private fun payloadOf(output: DocumentRevisionOutput.Edited, revision: Long): EditableDocumentElements =
        requireNotNull(EditableDocumentElementsCodec.decode(requireNotNull(output.payload(revision, null)), SOURCE, revision, PAGES))

    private fun payload(revision: Long, layout: PageLayout, vararg elements: EditableDocumentElement): ByteArray =
        EditableDocumentElementsCodec.encode(EditableDocumentElements(SOURCE, revision, PAGES, layout, elements.toList()))

    private fun textElement(id: Long, pageIndex: Int) =
        EditableDocumentElement(id, EditableElementContent.Text("Kept", TextStampKind.Text), placement(pageIndex), 4f)

    private fun text(id: Long, pageIndex: Int) =
        RevisionElement(id, StampContent.Text("x", TextStampKind.Text), placement(pageIndex), 4f)

    private fun placement(pageIndex: Int) =
        SignaturePlacement(pageIndex = pageIndex, xPercent = 0.2f, yPercent = 0.3f, widthPercent = 0.3f)

    private companion object {
        const val DOCUMENT_ID = 7L
        const val PAGES = 3
        const val OUTPUT_PDF = "/plain/out.pdf"
        const val OUTPUT_THUMB = "/plain/out.png"
        const val SOURCE_THUMB = "/plain/source.png"
        val SOURCE = DocumentPdfRef(ArtifactId("00000000-0000-4000-8000-000000000001"))

        fun layout(order: List<Int>, rotations: List<Int>) = requireNotNull(PageLayout.of(order, rotations))

        /** Display order 3-1-2: source page 1 (index) is displayed third. */
        val MOVED = layout(listOf(2, 0, 1), listOf(0, 0, 0))
        val ROTATED_FIRST = layout(listOf(0, 1, 2), listOf(90, 0, 0))
        val TWO_PAGES = layout(listOf(1, 0), listOf(0, 0))

        val DOCUMENT = DocumentItem(id = DOCUMENT_ID, fileName = "Synthetic.pdf", fileUri = "", thumbnailUri = null, createdAt = 1, pageCount = PAGES)
    }
}
