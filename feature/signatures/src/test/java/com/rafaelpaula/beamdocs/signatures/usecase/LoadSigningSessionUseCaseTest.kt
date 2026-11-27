package com.rafaelpaula.beamdocs.signatures.usecase

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableRevision
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionLoadOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePagePreview
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.repository.DocumentRevisionRepository
import com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class LoadSigningSessionUseCaseTest {
    private lateinit var documentsRepository: DocumentQueries
    private lateinit var signatureRepository: SavedSignatureRepository
    private lateinit var pdfSigningRepository: PdfSigningRepository
    private lateinit var revisions: DocumentRevisionRepository
    private lateinit var useCase: LoadSigningSessionUseCase
    private val ink: Bitmap = mock()
    private var decoded: ByteArray? = null
    private var decodes = true

    @Before
    fun setUp() {
        documentsRepository = mock()
        signatureRepository = mock()
        pdfSigningRepository = mock()
        revisions = mock()
        useCase = LoadSigningSessionUseCase(
            documentsRepository = documentsRepository,
            signatureRepository = signatureRepository,
            pdfSigningRepository = pdfSigningRepository,
            revisions = revisions,
            decodePng = { png -> decoded = png.copyOf(); ink.takeIf { decodes } }
        )
    }

    @Test
    fun `missing document short-circuits`() = runTest {
        whenever(documentsRepository.getDocument(1L)).thenReturn(null)

        val result = useCase(1L)

        assertEquals(LoadSigningSessionResult.DocumentMissing, result)
    }

    @Test
    fun `document over the signing page limit is rejected before rendering`() = runTest {
        whenever(documentsRepository.getDocument(1L)).thenReturn(document(pageCount = 45))

        val result = useCase(1L)

        val success = result as LoadSigningSessionResult.Success
        assertEquals(SigningUnavailableReason.TooManyPages(actual = 45, limit = 30), success.unavailableReason)
        verify(pdfSigningRepository, never()).renderPage(any(), any(), any())
    }

    @Test
    fun `oversized document is rejected before rendering`() = runTest {
        whenever(documentsRepository.getDocument(1L))
            .thenReturn(document(pageCount = 5, fileSizeBytes = 60L * 1024L * 1024L))

        val result = useCase(1L)

        val success = result as LoadSigningSessionResult.Success
        assertEquals(SigningUnavailableReason.TooLarge, success.unavailableReason)
        verify(pdfSigningRepository, never()).renderPage(any(), any(), any())
    }

    @Test
    fun `multi-page document defaults to the last page and renders it`() = runTest {
        whenever(documentsRepository.getDocument(1L)).thenReturn(document(pageCount = 20))
        opens(EditableRevision(0L, emptyList(), null, PageLayout.identity(20)))
        whenever(signatureRepository.getDefaultSignature()).thenReturn(null)
        whenever(pdfSigningRepository.renderPage(any(), any(), any()))
            .thenReturn(SignaturePagePreview(ByteArray(1)))
        whenever(pdfSigningRepository.findSignatureField(any())).thenReturn(null)

        val result = useCase(1L)

        val success = result as LoadSigningSessionResult.Success
        assertNull(success.unavailableReason)
        assertEquals(20, success.pageCount)
        assertEquals(19, success.currentPageIndex)
        verify(pdfSigningRepository).renderPage(eq(1L), eq(19), any())
    }

    @Test
    fun `single-page document defaults to page zero`() = runTest {
        whenever(documentsRepository.getDocument(1L)).thenReturn(document(pageCount = 1))
        opens(EditableRevision(0L, emptyList(), null, PageLayout.identity(20)))
        whenever(signatureRepository.getDefaultSignature()).thenReturn(null)
        whenever(pdfSigningRepository.renderPage(any(), any(), any()))
            .thenReturn(SignaturePagePreview(ByteArray(1)))
        whenever(pdfSigningRepository.findSignatureField(any())).thenReturn(null)

        val result = useCase(1L)

        val success = result as LoadSigningSessionResult.Success
        assertEquals(0, success.currentPageIndex)
        verify(pdfSigningRepository).renderPage(eq(1L), eq(0), any())
    }

    @Test
    fun `unrenderable document within the limit reports unreadable`() = runTest {
        whenever(documentsRepository.getDocument(1L)).thenReturn(document(pageCount = 3))
        opens(EditableRevision(0L, emptyList(), null, PageLayout.identity(20)))
        whenever(signatureRepository.getDefaultSignature()).thenReturn(null)
        whenever(pdfSigningRepository.renderPage(any(), any(), any())).thenReturn(null)

        val result = useCase(1L)

        val success = result as LoadSigningSessionResult.Success
        assertTrue(success.unavailableReason is SigningUnavailableReason.Unreadable)
        assertNull(success.revision)
    }

    @Test
    fun `the committed revision opens with the ink of the signature it owns`() = runTest {
        whenever(documentsRepository.getDocument(1L)).thenReturn(document(pageCount = 3))
        val png = byteArrayOf(1, 2, 3)
        val revision = EditableRevision(5L, listOf(signatureElement, textElement), png, PageLayout.identity(20))
        opens(revision)
        renders()

        val success = useCase(1L) as LoadSigningSessionResult.Success

        assertSame(revision, success.revision)
        assertSame(ink, success.signaturePreview)
        assertEquals(listOf<Byte>(1, 2, 3), decoded?.toList())
        // The decrypted PNG does not outlive the decode.
        assertTrue(png.all { it == 0.toByte() })
        assertNull(success.unavailableReason)
    }

    @Test
    fun `entering never loads the saved default signature`() = runTest {
        whenever(documentsRepository.getDocument(1L)).thenReturn(document(pageCount = 3))
        whenever(signatureRepository.getDefaultSignature()).thenReturn(SignatureItem("files/default.png", 1L))
        opens(EditableRevision(0L, emptyList(), null, PageLayout.identity(20)))
        renders()

        val success = useCase(1L) as LoadSigningSessionResult.Success

        assertTrue(success.hasSavedSignature)
        assertNull(success.signaturePreview)
        verify(signatureRepository, never()).loadSignatureBytes(any())
    }

    @Test
    fun `unreadable committed elements open no session`() = runTest {
        whenever(documentsRepository.getDocument(1L)).thenReturn(document(pageCount = 3))
        whenever(revisions.loadRevision(1L)).thenReturn(RevisionLoadOutcome.Unreadable)

        val success = useCase(1L) as LoadSigningSessionResult.Success

        assertEquals(SigningUnavailableReason.Unreadable, success.unavailableReason)
        assertNull(success.revision)
        verify(pdfSigningRepository, never()).renderPage(any(), any(), any())
    }

    @Test
    fun `a committed signature whose ink cannot be decoded opens no session`() = runTest {
        whenever(documentsRepository.getDocument(1L)).thenReturn(document(pageCount = 3))
        decodes = false
        opens(EditableRevision(5L, listOf(signatureElement), byteArrayOf(1), PageLayout.identity(20)))
        renders()

        val success = useCase(1L) as LoadSigningSessionResult.Success

        assertEquals(SigningUnavailableReason.Unreadable, success.unavailableReason)
        assertNull(success.revision)
    }

    @Test
    fun `a committed signature without its ink opens no session`() = runTest {
        whenever(documentsRepository.getDocument(1L)).thenReturn(document(pageCount = 3))
        opens(EditableRevision(5L, listOf(signatureElement), null, PageLayout.identity(20)))
        renders()

        val success = useCase(1L) as LoadSigningSessionResult.Success

        assertEquals(SigningUnavailableReason.Unreadable, success.unavailableReason)
    }

    @Test
    fun `a document gone before its revision is read is missing`() = runTest {
        whenever(documentsRepository.getDocument(1L)).thenReturn(document(pageCount = 3))
        whenever(revisions.loadRevision(1L)).thenReturn(RevisionLoadOutcome.DocumentMissing)

        assertEquals(LoadSigningSessionResult.DocumentMissing, useCase(1L))
    }

    @Test
    fun `an over-limit document does not read its revision`() = runTest {
        whenever(documentsRepository.getDocument(1L)).thenReturn(document(pageCount = 45))

        useCase(1L)

        verify(revisions, never()).loadRevision(any())
    }

    private suspend fun opens(revision: EditableRevision) {
        whenever(revisions.loadRevision(1L)).thenReturn(RevisionLoadOutcome.Loaded(revision))
    }

    private suspend fun renders() {
        whenever(pdfSigningRepository.renderPage(any(), any(), any())).thenReturn(SignaturePagePreview(ByteArray(1)))
    }

    private val signatureElement = RevisionElement(
        id = 1L,
        content = StampContent.Signature("artifact:committed"),
        placement = SignaturePlacement(pageIndex = 2, xPercent = 0.1f, yPercent = 0.7f, widthPercent = 0.2f),
        aspectRatio = 4f
    )
    private val textElement = RevisionElement(
        id = 2L,
        content = StampContent.Text("Jan Kowalski", TextStampKind.Text),
        placement = SignaturePlacement(pageIndex = 0, xPercent = 0.3f, yPercent = 0.3f, widthPercent = 0.25f),
        aspectRatio = 5f
    )

    private fun document(pageCount: Int, fileSizeBytes: Long? = null) = DocumentItem(
        id = 1L,
        fileName = "Contract.pdf",
        fileUri = "secure/source.pdf",
        thumbnailUri = null,
        createdAt = 1_000L,
        pageCount = pageCount,
        fileSizeBytes = fileSizeBytes,
        requiresSignature = true
    )
}
