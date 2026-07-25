package com.rafaelpaula.beamdocs.signatures.usecase

import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfResult
import com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class SaveSignedCopyUseCaseTest {
    private lateinit var documentsRepository: DocumentsRepository
    private lateinit var signatureRepository: SavedSignatureRepository
    private lateinit var pdfSigningRepository: PdfSigningRepository
    private lateinit var documentStore: SecureDocumentStore
    private lateinit var proAccessManager: ProAccessManager
    private lateinit var useCase: SaveSignedCopyUseCase

    private val sourceDocument = DocumentItem(
        id = 7L,
        fileName = "Contract.pdf",
        fileUri = "secure/source.pdf",
        thumbnailUri = "secure/source.jpg",
        createdAt = 1_000L,
        pageCount = 2,
        requiresSignature = true
    )
    private val signedDocument = sourceDocument.copy(
        id = 42L,
        fileName = "Contract - signed.pdf",
        fileUri = "secure/signed.pdf",
        requiresSignature = false,
        signatureSourceDocumentId = 7L
    )
    private val placement = SignaturePlacement(xPercent = 0.3f, yPercent = 0.7f, widthPercent = 0.35f)

    @Before
    fun setUp() {
        documentsRepository = mock()
        signatureRepository = mock()
        pdfSigningRepository = mock()
        documentStore = mock()
        proAccessManager = mock()
        whenever(proAccessManager.isProUnlockedFlow).thenReturn(flowOf(false))
        whenever(documentsRepository.getDocumentCount()).thenReturn(flowOf(0))
        useCase = SaveSignedCopyUseCase(
            documentsRepository = documentsRepository,
            signatureRepository = signatureRepository,
            pdfSigningRepository = pdfSigningRepository,
            documentStore = documentStore,
            proAccessManager = proAccessManager
        )
    }

    @Test
    fun `missing saved signature fails before pdf signing work`() = runTest {
        whenever(documentsRepository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(signatureRepository.getDefaultSignature()).thenReturn(null)

        val result = useCase(7L, placement)

        assertEquals(SaveSignedCopyResult.Failure(SaveSignedCopyError.SignatureMissing), result)
        verify(pdfSigningRepository, never()).createSignedCopy(any(), any(), any())
    }

    @Test
    fun `pdf signing error maps to typed failure before storage commit`() = runTest {
        whenever(documentsRepository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(signatureRepository.getDefaultSignature()).thenReturn(SignatureItem("signature.png", 2_000L))
        whenever(pdfSigningRepository.createSignedCopy(sourceDocument, "signature.png", placement))
            .thenReturn(SignedPdfOutcome.TooManyPages)

        val result = useCase(7L, placement)

        assertEquals(SaveSignedCopyResult.Failure(SaveSignedCopyError.TooManyPages), result)
        verify(documentStore, never()).securePdf(any())
        verify(documentsRepository, never()).saveSignedCopyWithinLimit(any(), any(), any(), any(), any(), any(), any())
    }

    @Test
    fun `invalid placement maps to typed failure before storage commit`() = runTest {
        whenever(documentsRepository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(signatureRepository.getDefaultSignature()).thenReturn(SignatureItem("signature.png", 2_000L))
        whenever(pdfSigningRepository.createSignedCopy(sourceDocument, "signature.png", placement))
            .thenReturn(SignedPdfOutcome.InvalidPlacement)

        val result = useCase(7L, placement)

        assertEquals(SaveSignedCopyResult.Failure(SaveSignedCopyError.InvalidPlacement), result)
        verify(documentStore, never()).securePdf(any())
        verify(documentsRepository, never()).saveSignedCopyWithinLimit(any(), any(), any(), any(), any(), any(), any())
    }

    @Test
    fun `secure copy failure deletes generated signed pdf and thumbnail`() = runTest {
        whenever(documentsRepository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(signatureRepository.getDefaultSignature()).thenReturn(SignatureItem("signature.png", 2_000L))
        whenever(pdfSigningRepository.createSignedCopy(sourceDocument, "signature.png", placement))
            .thenReturn(SignedPdfOutcome.Success(signedPdfResult()))
        whenever(documentStore.generateThumbnail("plain/signed.pdf")).thenReturn("plain/signed.jpg")
        whenever(documentStore.securePdf("plain/signed.pdf")).thenReturn(null)

        val result = useCase(7L, placement)

        assertEquals(SaveSignedCopyResult.Failure(SaveSignedCopyError.SaveFailed), result)
        verify(documentStore).deleteArtifact("plain/signed.pdf")
        verify(documentStore).deleteArtifact("plain/signed.jpg")
        verify(documentsRepository, never()).saveSignedCopyWithinLimit(any(), any(), any(), any(), any(), any(), any())
    }

    @Test
    fun `repository failure deletes secure signed pdf and thumbnail without clearing original flag`() = runTest {
        whenever(documentsRepository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(signatureRepository.getDefaultSignature()).thenReturn(SignatureItem("signature.png", 2_000L))
        whenever(pdfSigningRepository.createSignedCopy(sourceDocument, "signature.png", placement))
            .thenReturn(SignedPdfOutcome.Success(signedPdfResult()))
        whenever(documentStore.generateThumbnail("plain/signed.pdf")).thenReturn("plain/signed.jpg")
        whenever(documentStore.securePdf("plain/signed.pdf")).thenReturn("secure/signed.pdf")
        doThrow(IllegalStateException("db failed")).whenever(documentsRepository)
            .saveSignedCopyWithinLimit(
                7L,
                "Contract - signed.pdf",
                "secure/signed.pdf",
                "plain/signed.jpg",
                2,
                null,
                DocumentCreationLimit.Free()
            )

        val result = useCase(7L, placement)

        assertEquals(SaveSignedCopyResult.Failure(SaveSignedCopyError.SaveFailed), result)
        verify(documentStore).deleteArtifact("secure/signed.pdf")
        verify(documentStore).deleteArtifact("plain/signed.jpg")
        verify(documentsRepository, never()).updateRequiresSignature(any(), any())
    }

    @Test
    fun `successful save commits signed copy and clears original signature flag`() = runTest {
        whenever(documentsRepository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(documentsRepository.getDocument(42L)).thenReturn(signedDocument)
        whenever(signatureRepository.getDefaultSignature()).thenReturn(SignatureItem("signature.png", 2_000L))
        whenever(pdfSigningRepository.createSignedCopy(sourceDocument, "signature.png", placement))
            .thenReturn(SignedPdfOutcome.Success(signedPdfResult()))
        whenever(documentStore.generateThumbnail("plain/signed.pdf")).thenReturn("plain/signed.jpg")
        whenever(documentStore.securePdf("plain/signed.pdf")).thenReturn("secure/signed.pdf")
        whenever(
            documentsRepository.saveSignedCopyWithinLimit(
                7L,
                "Contract - signed.pdf",
                "secure/signed.pdf",
                "plain/signed.jpg",
                2,
                null,
                DocumentCreationLimit.Free()
            )
        ).thenReturn(DocumentCreationResult.Created(42L))

        val result = useCase(7L, placement)

        assertEquals(SaveSignedCopyResult.Success(signedDocument), result)
        verify(documentsRepository).updateRequiresSignature(7L, false)
    }

    @Test
    fun `full capacity returns limit reached before pdf signing work`() = runTest {
        whenever(documentsRepository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(documentsRepository.getDocumentCount()).thenReturn(flowOf(60))

        val result = useCase(7L, placement)

        assertEquals(SaveSignedCopyResult.Failure(SaveSignedCopyError.LimitReached), result)
        verify(pdfSigningRepository, never()).createSignedCopy(any(), any(), any())
    }

    @Test
    fun `late capacity rejection cleans generated artifacts and preserves original signature state`() = runTest {
        whenever(documentsRepository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(signatureRepository.getDefaultSignature()).thenReturn(SignatureItem("signature.png", 2_000L))
        whenever(pdfSigningRepository.createSignedCopy(sourceDocument, "signature.png", placement))
            .thenReturn(SignedPdfOutcome.Success(signedPdfResult()))
        whenever(documentStore.generateThumbnail("plain/signed.pdf")).thenReturn("plain/signed.jpg")
        whenever(documentStore.securePdf("plain/signed.pdf")).thenReturn("secure/signed.pdf")
        whenever(
            documentsRepository.saveSignedCopyWithinLimit(
                7L,
                "Contract - signed.pdf",
                "secure/signed.pdf",
                "plain/signed.jpg",
                2,
                null,
                DocumentCreationLimit.Free()
            )
        ).thenReturn(DocumentCreationResult.LimitReached)

        val result = useCase(7L, placement)

        assertEquals(SaveSignedCopyResult.Failure(SaveSignedCopyError.LimitReached), result)
        verify(documentStore).deleteArtifact("secure/signed.pdf")
        verify(documentStore).deleteArtifact("plain/signed.jpg")
        verify(documentsRepository, never()).updateRequiresSignature(any(), any())
    }

    private fun signedPdfResult() = SignedPdfResult(
        fileName = "Contract - signed.pdf",
        filePath = "plain/signed.pdf",
        pageCount = 2
    )
}
