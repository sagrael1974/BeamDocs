package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationFailureReason
import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationResult
import com.rafaelpaula.beamdocs.core.file.PdfA4Normalizer
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import com.rafaelpaula.beamdocs.documents.domain.usecase.CheckDocumentCreationCapacityUseCase
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class CreateA4CopyUseCaseTest {
    private lateinit var repository: DocumentsRepository
    private lateinit var documentStore: FakeSecureDocumentStore
    private lateinit var normalizer: PdfA4Normalizer
    private lateinit var eligibilityResolver: DocumentA4CopyEligibilityResolver
    private lateinit var ocrScheduler: OcrScheduler
    private lateinit var proAccessManager: ProAccessManager
    private lateinit var useCase: CreateA4CopyUseCase
    private lateinit var sourceDocument: DocumentItem

    @Before
    fun setUp() {
        repository = mock()
        documentStore = FakeSecureDocumentStore()
        normalizer = mock()
        eligibilityResolver = mock()
        ocrScheduler = mock()
        proAccessManager = mock()
        whenever(proAccessManager.isProUnlockedFlow).thenReturn(flowOf(false))
        whenever(repository.getDocumentCount()).thenReturn(flowOf(0))
        useCase = CreateA4CopyUseCase(
            documentsRepository = repository,
            documentStore = documentStore,
            pdfA4Normalizer = normalizer,
            eligibilityResolver = eligibilityResolver,
            ocrScheduler = ocrScheduler,
            checkDocumentCreationCapacity = CheckDocumentCreationCapacityUseCase(
                documentsRepository = repository,
                proAccessManager = proAccessManager
            )
        )
        sourceDocument = DocumentItem(
            id = 7L,
            fileName = "Invoice.pdf",
            fileUri = "dpdf:11111111-1111-4111-8111-111111111111",
            pdfPath = documentStore.sourceFile.absolutePath,
            thumbnailUri = "original-thumb.jpg",
            createdAt = 0L,
            pageCount = 1,
            sourceType = SOURCE_TYPE_IMPORT
        )
    }

    @Test
    fun `success creates committed A4 copy and enqueues OCR without changing original`() = runTest {
        whenever(repository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(eligibilityResolver.canCreateA4Copy(sourceDocument)).thenReturn(true)
        whenever(
            normalizer.normalize(
                eq(documentStore.sourceFile),
                argThat { name == "Invoice - A4.pdf" },
                any()
            )
        ).thenReturn(PdfA4NormalizationResult.SuccessRasterizedA4(pageCount = 1))
        whenever(repository.createDocumentWithinLimit(any(), any())).thenReturn(
            DocumentCreationResult.Created(42L)
        )

        val result = useCase(7L)

        assertEquals(CreateA4CopyResult.Success(documentId = 42L), result)
        verify(repository).createDocumentWithinLimit(
            argThat {
                fileName == "Invoice - A4.pdf" &&
                    fileUri == "secure-a4.pdf" &&
                    thumbnailUri == "thumb-a4.jpg" &&
                    pageCount == 1 &&
                    !requiresSignature &&
                    sourceType == SOURCE_TYPE_IMPORT
            },
            any()
        )
        verify(repository).updateOcrStatus(42L, null, OcrStatus.PENDING)
        verify(ocrScheduler).enqueue(42L)
        assertFalse(documentStore.deletedArtifacts.contains(sourceDocument.fileUri))
        assertEquals(listOf(documentStore.sourceFile.absolutePath), documentStore.readablePdfRequests)
    }

    @Test
    fun `normalization failure deletes temp output and does not create Room row`() = runTest {
        whenever(repository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(eligibilityResolver.canCreateA4Copy(sourceDocument)).thenReturn(true)
        whenever(normalizer.normalize(any(), any(), any())).thenReturn(
            PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.PAGE_RENDER_FAILED)
        )

        val result = useCase(7L)

        assertEquals(
            CreateA4CopyResult.Failure(CreateA4CopyError.NormalizationFailed),
            result
        )
        verify(repository, never()).createDocumentWithinLimit(any(), any())
        assertEquals(listOf(documentStore.createdOutput.absolutePath), documentStore.deletedArtifacts)
        assertFalse(documentStore.deletedArtifacts.contains(sourceDocument.fileUri))
    }

    @Test
    fun `secure store failure cleans temp and thumbnail and does not create Room row`() = runTest {
        whenever(repository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(eligibilityResolver.canCreateA4Copy(sourceDocument)).thenReturn(true)
        whenever(normalizer.normalize(any(), any(), any())).thenReturn(
            PdfA4NormalizationResult.SuccessRasterizedA4(pageCount = 1)
        )
        documentStore.securePdfResult = null

        val result = useCase(7L)

        assertEquals(
            CreateA4CopyResult.Failure(CreateA4CopyError.SecureStoreFailed),
            result
        )
        verify(repository, never()).createDocumentWithinLimit(any(), any())
        assertEquals(
            listOf(documentStore.createdOutput.absolutePath, "thumb-a4.jpg"),
            documentStore.deletedArtifacts
        )
        assertFalse(documentStore.deletedArtifacts.contains(sourceDocument.fileUri))
    }

    @Test
    fun `repository failure deletes secure pdf and thumbnail but keeps original unchanged`() = runTest {
        whenever(repository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(eligibilityResolver.canCreateA4Copy(sourceDocument)).thenReturn(true)
        whenever(normalizer.normalize(any(), any(), any())).thenReturn(
            PdfA4NormalizationResult.SuccessRasterizedA4(pageCount = 1)
        )
        whenever(repository.createDocumentWithinLimit(any(), any()))
            .thenThrow(IllegalStateException("database unavailable"))

        val result = useCase(7L)

        assertEquals(CreateA4CopyResult.Failure(CreateA4CopyError.SaveFailed), result)
        assertEquals(listOf("secure-a4.pdf", "thumb-a4.jpg"), documentStore.deletedArtifacts)
        assertFalse(documentStore.deletedArtifacts.contains(sourceDocument.fileUri))
    }

    @Test
    fun `ocr enqueue failure keeps committed copy and marks OCR failed`() = runTest {
        whenever(repository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(eligibilityResolver.canCreateA4Copy(sourceDocument)).thenReturn(true)
        whenever(normalizer.normalize(any(), any(), any())).thenReturn(
            PdfA4NormalizationResult.SuccessRasterizedA4(pageCount = 1)
        )
        whenever(repository.createDocumentWithinLimit(any(), any()))
            .thenReturn(DocumentCreationResult.Created(42L))
        doThrow(IllegalStateException("worker unavailable")).whenever(ocrScheduler).enqueue(42L)

        val result = useCase(7L)

        assertEquals(CreateA4CopyResult.Success(documentId = 42L), result)
        verify(repository).updateOcrStatus(42L, null, OcrStatus.PENDING)
        verify(repository).updateOcrStatus(42L, null, OcrStatus.FAILED)
        assertEquals(emptyList<String>(), documentStore.deletedArtifacts)
    }

    @Test
    fun `full capacity returns limit reached before normalization`() = runTest {
        whenever(repository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(repository.getDocumentCount()).thenReturn(flowOf(60))

        val result = useCase(7L)

        assertEquals(CreateA4CopyResult.Failure(CreateA4CopyError.LimitReached), result)
        verify(eligibilityResolver, never()).canCreateA4Copy(any())
        verify(normalizer, never()).normalize(any(), any(), any())
    }

    @Test
    fun `missing resolved pdf path fails without treating the stored ref as a path`() = runTest {
        val unresolvedSource = sourceDocument.copy(pdfPath = null)
        whenever(repository.getDocument(7L)).thenReturn(unresolvedSource)
        whenever(eligibilityResolver.canCreateA4Copy(unresolvedSource)).thenReturn(true)

        val result = useCase(7L)

        assertEquals(
            CreateA4CopyResult.Failure(CreateA4CopyError.SourceUnavailable),
            result
        )
        assertEquals(emptyList<String>(), documentStore.readablePdfRequests)
        verify(normalizer, never()).normalize(any(), any(), any())
    }

    @Test
    fun `late capacity rejection cleans copy artifacts and keeps source`() = runTest {
        whenever(repository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(eligibilityResolver.canCreateA4Copy(sourceDocument)).thenReturn(true)
        whenever(normalizer.normalize(any(), any(), any())).thenReturn(
            PdfA4NormalizationResult.SuccessRasterizedA4(pageCount = 1)
        )
        whenever(repository.createDocumentWithinLimit(any(), any())).thenReturn(
            DocumentCreationResult.LimitReached
        )

        val result = useCase(7L)

        assertEquals(CreateA4CopyResult.Failure(CreateA4CopyError.LimitReached), result)
        assertEquals(listOf("secure-a4.pdf", "thumb-a4.jpg"), documentStore.deletedArtifacts)
        assertFalse(documentStore.deletedArtifacts.contains(sourceDocument.fileUri))
    }

    private class FakeSecureDocumentStore : SecureDocumentStore {
        private val root = Files.createTempDirectory("beamdocs-a4-copy-test").toFile()
        val sourceFile = File(root, "source.pdf").also { it.writeText("%PDF") }
        val createdOutput = File(root, "Invoice - A4.pdf")
        val deletedArtifacts = mutableListOf<String>()
        val readablePdfRequests = mutableListOf<String>()
        var securePdfResult: String? = "secure-a4.pdf"

        override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = null
        override fun securePdf(plainPdfPath: String): String? = securePdfResult
        override fun <T> withReadablePdf(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: (File) -> T
        ): T? {
            readablePdfRequests += pdfPath
            return block(sourceFile)
        }

        override suspend fun <T> withReadablePdfSuspending(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: suspend (File) -> T
        ): T? {
            readablePdfRequests += pdfPath
            return block(sourceFile)
        }

        override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? = null
        override fun isSecurePath(path: String): Boolean = false
        override fun exists(path: String): Boolean = true
        override fun validatePdf(pdfPath: String): PdfValidationResult =
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = 100L)

        override fun generateThumbnail(pdfPath: String): String? = "thumb-a4.jpg"
        override fun renamePdf(currentPath: String, newName: String): String? = null
        override fun createDocumentFile(fileName: String): File = createdOutput
        override fun deleteArtifact(path: String) {
            deletedArtifacts += path
        }
    }
}
