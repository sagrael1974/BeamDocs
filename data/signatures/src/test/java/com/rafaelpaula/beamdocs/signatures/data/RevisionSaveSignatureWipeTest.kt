package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevision
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevisionRead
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
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionSaveOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.committedSignature
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * Revision save wipe: the save owns the committed snapshot PNG from the moment the read returned
 * and a saved PNG from the moment the load returned (I1), keeps both intact while the renderer and
 * the publisher can read them (I2) and zeroes them on every exit (I3). Each test seeds its own
 * arrays; "intact during the call" is a copy the fake took inside that call.
 */
class RevisionSaveSignatureWipeTest {

    private val documents = mock<DocumentQueries>()
    private val savedSignatures = mock<SavedSignatureRepository>()
    private val renderer = FakeRevisionRenderer(OUTPUT_PDF, OUTPUT_THUMB, SOURCE_THUMB)
    private val publisher = FakeRevisionPublisher()
    private val committedPng = COMMITTED_FIXTURE.copyOf()
    private val savedPng = SAVED_FIXTURE.copyOf()
    private var read: CommittedRevisionRead = signedRead()
    private var reads = 0
    private val repository = DocumentRevisionSigningRepository(
        documentsRepository = documents,
        revisions = { reads += 1; read },
        renderer = renderer,
        publisher = publisher,
        savedSignatures = savedSignatures,
        privacyLogger = PrivacyLogger()
    )

    private var committedAtRender: ByteArray? = null
    private var committedAtPublish: ByteArray? = null
    private var savedAtPublish: ByteArray? = null

    init {
        renderer.onRender = { committedAtRender = committedPng.copyOf() }
        publisher.onPublish = {
            committedAtPublish = committedPng.copyOf()
            savedAtPublish = savedPng.copyOf()
        }
    }

    // AC1: every validation exit after a read with a committed PNG.

    @Test fun `a stale save wipes the committed signature`() = assertValidationExit(RevisionSaveOutcome.Stale) {
        save(expectedRevision = 0, elements = listOf(kept(1)))
    }

    @Test fun `an undecodable payload wipes the committed signature`() = assertValidationExit(RevisionSaveOutcome.SaveFailed) {
        read = signedRead(payload = byteArrayOf(1, 2, 3))
        save(elements = listOf(kept(1)))
    }

    @Test fun `a page count mismatch wipes the committed signature`() = assertValidationExit(RevisionSaveOutcome.InvalidPlacement) {
        save(layout = PageLayout.identity(PAGES + 1), elements = listOf(kept(1)))
    }

    @Test fun `a turned page with an element wipes the committed signature`() = assertValidationExit(RevisionSaveOutcome.InvalidPlacement) {
        save(layout = TURNS_ELEMENT_PAGE, elements = listOf(kept(1)))
    }

    @Test fun `more than one signature wipes the committed signature`() = assertValidationExit(RevisionSaveOutcome.InvalidPlacement) {
        save(elements = listOf(kept(1), kept(2)))
    }

    @Test fun `a missing signature wipes the committed signature`() = assertValidationExit(RevisionSaveOutcome.SignatureMissing) {
        save(elements = listOf(RevisionElement(1, committedSignature(OTHER_SNAPSHOT), PLACEMENT, 2f)))
    }

    @Test fun `an invalid preview wipes the committed signature`() = assertValidationExit(RevisionSaveOutcome.InvalidPlacement) {
        save(elements = listOf(kept(1), text(1)))
    }

    // AC2: a signature new to the session, committed and saved PNG seeded independently.

    @Test fun `a rejected preview wipes the loaded and the committed signature`() = runTest {
        givenSavedSignature()

        assertEquals(RevisionSaveOutcome.InvalidPlacement, save(elements = listOf(fresh(1), text(1))))

        verify(savedSignatures).loadSignatureBytes(SETTINGS_REF)
        assertNothingRenderedOrPublished()
        assertBothWiped()
    }

    @Test fun `a failed render keeps both signatures intact while rendering and wipes them after`() = runTest {
        givenSavedSignature()
        renderer.result = RenderedRevision.Failed(SignedPdfOutcome.TooLarge)

        assertEquals(RevisionSaveOutcome.TooLarge, save(elements = listOf(fresh(1), text(2))))

        assertIntactDuringRender()
        assertTrue("no publish after a failed render", publisher.requests.isEmpty())
        assertTrue(renderer.discarded.isEmpty())
        assertBothWiped()
    }

    @Test fun `a throwing renderer propagates unchanged and both signatures are wiped`() = runTest {
        givenSavedSignature()
        val failure = IllegalStateException("render")
        renderer.failure = failure

        assertSame(failure, thrownBy { save(elements = listOf(fresh(1), text(2))) })

        assertIntactDuringRender()
        assertTrue(publisher.requests.isEmpty())
        assertBothWiped()
    }

    @Test fun `a committed new signature is intact while publishing and wiped after`() =
        assertNewSignaturePublished(DocumentRevisionOutcome.Committed(2), RevisionSaveOutcome.Saved(2, DOCUMENT))

    @Test fun `a stale publish wipes both signatures`() =
        assertNewSignaturePublished(DocumentRevisionOutcome.Stale, RevisionSaveOutcome.Stale)

    @Test fun `a publish to a missing document wipes both signatures`() =
        assertNewSignaturePublished(DocumentRevisionOutcome.DocumentMissing, RevisionSaveOutcome.DocumentMissing)

    @Test fun `a failed publish wipes both signatures`() =
        assertNewSignaturePublished(DocumentRevisionOutcome.Failed, RevisionSaveOutcome.SaveFailed)

    @Test fun `a throwing publisher wipes both signatures`() =
        assertNewSignaturePublished(null, RevisionSaveOutcome.SaveFailed, failure = IllegalStateException("commit"))

    // AC3: the owned snapshot is kept by ref.

    @Test fun `a kept signature is intact while rendering and wiped after a commit`() = assertKeptSignature(null, RevisionSaveOutcome.Saved(2, DOCUMENT))

    @Test fun `a kept signature is wiped after a failed publish`() =
        assertKeptSignature(DocumentRevisionOutcome.Failed, RevisionSaveOutcome.SaveFailed)

    // AC4: cancellation and throws propagate unchanged; nothing owned survives.

    @Test fun `cancellation while rendering propagates and both signatures are wiped`() = runTest {
        givenSavedSignature()
        val cancellation = CancellationException("render")
        renderer.failure = cancellation

        assertSame(cancellation, thrownBy { save(elements = listOf(fresh(1), text(2))) })

        assertTrue(publisher.requests.isEmpty())
        assertBothWiped()
    }

    @Test fun `cancellation while publishing discards the outputs and wipes both signatures`() = runTest {
        givenSavedSignature()
        val cancellation = CancellationException("publish")
        publisher.failure = cancellation

        assertSame(cancellation, thrownBy { save(elements = listOf(fresh(1), text(2))) })

        assertIntactDuringPublish()
        assertEquals(listOf(OUTPUT_PDF, OUTPUT_THUMB), renderer.discarded)
        assertBothWiped()
    }

    @Test fun `cancellation while staging the reset thumbnail wipes the committed signature`() = runTest {
        givenDocument()
        var atThumbnail: ByteArray? = null
        renderer.onSourceThumbnail = { atThumbnail = committedPng.copyOf() }
        val cancellation = CancellationException("thumbnail")
        renderer.sourceThumbnailFailure = cancellation

        assertSame(cancellation, thrownBy { save(elements = emptyList()) })

        assertArrayEquals(COMMITTED_FIXTURE, atThumbnail)
        assertTrue(publisher.requests.isEmpty())
        assertWiped(committedPng)
    }

    @Test fun `cancellation while refreshing after the commit wipes both signatures`() = runTest {
        val cancellation = CancellationException("refresh")
        whenever(documents.getDocument(DOCUMENT_ID)).thenReturn(DOCUMENT).thenThrow(cancellation)
        whenever(savedSignatures.loadSignatureBytes(SETTINGS_REF)).thenReturn(savedPng)

        assertSame(cancellation, thrownBy { save(elements = listOf(fresh(1), text(2))) })

        assertEquals("the commit already happened", 1, publisher.requests.size)
        assertIntactDuringPublish()
        assertTrue(renderer.discarded.isEmpty())
        assertBothWiped()
    }

    @Test fun `cancellation while loading the saved signature wipes the committed one`() =
        assertLoadFailurePropagates(CancellationException("load"))

    @Test fun `a throwing saved-signature load propagates and wipes the committed one`() =
        assertLoadFailurePropagates(IllegalStateException("load"))

    // AC5: a signed committed revision returns to its source.

    @Test fun `a reset of a signed revision wipes the committed signature`() = runTest {
        givenDocument()

        assertEquals(RevisionSaveOutcome.Saved(2, DOCUMENT), save(elements = emptyList()))

        val reset = publisher.requests.single().output as DocumentRevisionOutput.Reset
        assertEquals(SOURCE_THUMB, reset.thumbnailSourcePath)
        assertTrue(renderer.rendered.isEmpty())
        assertWiped(committedPng)
    }

    @Test fun `a failed reset discards the thumbnail and wipes the committed signature`() = runTest {
        givenDocument()
        publisher.outcome = DocumentRevisionOutcome.Failed

        assertEquals(RevisionSaveOutcome.SaveFailed, save(elements = emptyList()))

        assertEquals(listOf(SOURCE_THUMB), renderer.discarded)
        assertWiped(committedPng)
    }

    // AC6: outcomes without a committed PNG stay as they were.

    @Test fun `a missing document never reads the revision`() = runTest {
        whenever(documents.getDocument(DOCUMENT_ID)).thenReturn(null)

        assertEquals(RevisionSaveOutcome.DocumentMissing, save(elements = listOf(text(1))))

        assertEquals(0, reads)
        assertNothingRenderedOrPublished()
    }

    @Test fun `an unreadable revision fails the save`() = runTest {
        givenDocument()
        read = CommittedRevisionRead.Unreadable

        assertEquals(RevisionSaveOutcome.SaveFailed, save(elements = listOf(text(1))))

        assertNothingRenderedOrPublished()
    }

    @Test fun `a document without pages and elements has nothing to place on`() = runTest {
        whenever(documents.getDocument(DOCUMENT_ID)).thenReturn(DOCUMENT.copy(pageCount = 0))
        read = CommittedRevisionRead.Read(CommittedRevision(0, SOURCE, null, null, null))

        assertEquals(RevisionSaveOutcome.InvalidPlacement, save(expectedRevision = 0, elements = listOf(text(1))))

        assertNothingRenderedOrPublished()
    }

    @Test fun `an unsigned text-only save is saved`() = runTest {
        givenDocument()
        read = CommittedRevisionRead.Read(CommittedRevision(0, SOURCE, null, null, null))

        assertEquals(RevisionSaveOutcome.Saved(1, DOCUMENT), save(expectedRevision = 0, elements = listOf(text(1))))

        assertSame(RevisionSignature.None, (publisher.requests.single().output as DocumentRevisionOutput.Edited).signature)
    }

    private fun assertValidationExit(expected: RevisionSaveOutcome, attempt: suspend () -> RevisionSaveOutcome) = runTest {
        givenDocument()

        assertEquals(expected, attempt())

        assertNothingRenderedOrPublished()
        assertWiped(committedPng)
    }

    private fun assertNewSignaturePublished(
        outcome: DocumentRevisionOutcome?,
        expected: RevisionSaveOutcome,
        failure: Exception? = null
    ) = runTest {
        givenSavedSignature()
        publisher.outcome = outcome
        publisher.failure = failure

        assertEquals(expected, save(elements = listOf(fresh(1), text(2))))

        assertIntactDuringRender()
        assertIntactDuringPublish()
        val committed = expected is RevisionSaveOutcome.Saved
        assertEquals(if (committed) emptyList() else listOf(OUTPUT_PDF, OUTPUT_THUMB), renderer.discarded)
        assertBothWiped()
    }

    private fun assertKeptSignature(outcome: DocumentRevisionOutcome?, expected: RevisionSaveOutcome) = runTest {
        givenDocument()
        publisher.outcome = outcome

        assertEquals(expected, save(elements = listOf(kept(1), text(2))))

        assertArrayEquals(COMMITTED_FIXTURE, renderer.inMemoryAtRender.getValue(committedSignature(SNAPSHOT).ref))
        assertArrayEquals(COMMITTED_FIXTURE, committedAtPublish)
        assertSame(RevisionSignature.Keep, (publisher.requests.single().output as DocumentRevisionOutput.Edited).signature)
        assertNull("no new bytes are published", publisher.newPngAtPublish)
        assertWiped(committedPng)
    }

    private fun assertLoadFailurePropagates(failure: Exception) = runTest {
        givenDocument()
        whenever(savedSignatures.loadSignatureBytes(SETTINGS_REF)).thenThrow(failure)

        assertSame(failure, thrownBy { save(elements = listOf(fresh(1), text(2))) })

        assertNothingRenderedOrPublished()
        assertWiped(committedPng)
    }

    private suspend fun save(
        expectedRevision: Long = 1,
        layout: PageLayout = PageLayout.identity(PAGES),
        elements: List<RevisionElement>
    ): RevisionSaveOutcome = repository.saveRevision(DOCUMENT_ID, expectedRevision, layout, elements)

    private suspend fun givenDocument() {
        whenever(documents.getDocument(DOCUMENT_ID)).thenReturn(DOCUMENT)
    }

    private suspend fun givenSavedSignature() {
        givenDocument()
        whenever(savedSignatures.loadSignatureBytes(SETTINGS_REF)).thenReturn(savedPng)
    }

    private suspend fun thrownBy(block: suspend () -> Unit): Throwable {
        try {
            block()
        } catch (thrown: Throwable) {
            return thrown
        }
        fail("the save must throw")
        throw AssertionError()
    }

    private fun assertIntactDuringRender() {
        assertArrayEquals("the committed PNG while rendering", COMMITTED_FIXTURE, committedAtRender)
        assertArrayEquals("the saved PNG while rendering", SAVED_FIXTURE, renderer.inMemoryAtRender.getValue(SETTINGS_REF))
    }

    private fun assertIntactDuringPublish() {
        assertArrayEquals("the committed PNG while publishing", COMMITTED_FIXTURE, committedAtPublish)
        assertArrayEquals("the saved PNG while publishing", SAVED_FIXTURE, savedAtPublish)
        assertArrayEquals("the published new signature", SAVED_FIXTURE, publisher.newPngAtPublish)
    }

    private fun assertNothingRenderedOrPublished() {
        assertTrue("nothing rendered", renderer.rendered.isEmpty())
        assertTrue("nothing published", publisher.requests.isEmpty())
    }

    private fun assertBothWiped() {
        assertWiped(committedPng)
        assertWiped(savedPng)
    }

    private fun assertWiped(bytes: ByteArray) {
        assertTrue("the signature PNG is zeroed", bytes.all { it == 0.toByte() })
    }

    private fun signedRead(payload: ByteArray = signedPayload()): CommittedRevisionRead =
        CommittedRevisionRead.Read(CommittedRevision(1, SOURCE, payload, SNAPSHOT, committedPng))

    private fun kept(id: Long) = RevisionElement(id, committedSignature(SNAPSHOT), PLACEMENT, 2f)

    private fun fresh(id: Long) = RevisionElement(id, StampContent.Signature(SETTINGS_REF), PLACEMENT, 2f)

    private fun text(id: Long) = RevisionElement(id, StampContent.Text("x", TextStampKind.Text), PLACEMENT, 4f)

    private companion object {
        const val DOCUMENT_ID = 7L
        const val PAGES = 2
        const val SETTINGS_REF = "/data/signatures/default_signature.enc"
        const val OUTPUT_PDF = "/plain/out.pdf"
        const val OUTPUT_THUMB = "/plain/out.png"
        const val SOURCE_THUMB = "/plain/source.png"
        val COMMITTED_FIXTURE = byteArrayOf(11, 12, 13, 14)
        val SAVED_FIXTURE = byteArrayOf(21, 22, 23, 24)
        val SOURCE = DocumentPdfRef(ArtifactId("00000000-0000-4000-8000-000000000001"))
        val SNAPSHOT = DocumentThumbnailRef(ArtifactId("00000000-0000-4000-8000-000000000002"))
        val OTHER_SNAPSHOT = DocumentThumbnailRef(ArtifactId("00000000-0000-4000-8000-000000000003"))
        val PLACEMENT = SignaturePlacement(pageIndex = 1, xPercent = 0.2f, yPercent = 0.3f, widthPercent = 0.3f)
        val TURNS_ELEMENT_PAGE = requireNotNull(PageLayout.of(listOf(0, 1), listOf(0, 90)))
        val DOCUMENT = DocumentItem(id = DOCUMENT_ID, fileName = "Synthetic.pdf", fileUri = "", thumbnailUri = null, createdAt = 1, pageCount = PAGES)

        /** Revision 1 on the source layout with the owned snapshot on page 1: decrypted anew per read. */
        fun signedPayload(): ByteArray = EditableDocumentElementsCodec.encode(
            EditableDocumentElements(
                SOURCE,
                1,
                PAGES,
                PageLayout.identity(PAGES),
                listOf(EditableDocumentElement(1, EditableElementContent.Signature(SNAPSHOT), PLACEMENT, 2f))
            )
        )
    }
}
