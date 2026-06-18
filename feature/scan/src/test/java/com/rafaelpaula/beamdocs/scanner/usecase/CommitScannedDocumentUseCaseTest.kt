package com.rafaelpaula.beamdocs.scanner.usecase

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationFailureReason
import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationResult
import com.rafaelpaula.beamdocs.core.file.PdfA4Normalizer
import com.rafaelpaula.beamdocs.core.file.PdfLayoutPolicy
import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspection
import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspector
import com.rafaelpaula.beamdocs.core.file.PdfValidationError
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.ScanPageQuota
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.scanner.cleanup.PdfScanEnhancer
import com.rafaelpaula.beamdocs.scanner.cleanup.ScanCleanupReason
import com.rafaelpaula.beamdocs.scanner.cleanup.ScanCleanupResult
import com.rafaelpaula.beamdocs.scanner.ui.ScanError
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.argThat
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class CommitScannedDocumentUseCaseTest {
    private lateinit var documentStore: SecureDocumentStore
    private lateinit var pdfScanEnhancer: PdfScanEnhancer
    private lateinit var pdfA4Normalizer: PdfA4Normalizer
    private lateinit var pdfPageFormatInspector: PdfPageFormatInspector
    private lateinit var repository: DocumentsRepository
    private lateinit var settingsRepository: DocumentSettingsRepository
    private lateinit var ocrScheduler: OcrScheduler
    private lateinit var errorTracker: ErrorTracker
    private lateinit var context: Context
    private lateinit var contentResolver: ContentResolver
    private lateinit var quotaFlow: MutableStateFlow<ScanPageQuota>
    private lateinit var useCase: CommitScannedDocumentUseCase

    @Before
    fun setUp() {
        documentStore = mock()
        pdfScanEnhancer = mock()
        pdfA4Normalizer = mock()
        pdfPageFormatInspector = mock()
        repository = mock()
        quotaFlow = MutableStateFlow(ScanPageQuota(usedPages = 0))
        settingsRepository = mock {
            on { scanPageQuotaFlow }.thenReturn(quotaFlow)
        }
        ocrScheduler = mock()
        errorTracker = mock()
        context = mock()
        contentResolver = mock()
        whenever(context.contentResolver).thenReturn(contentResolver)
        whenever(documentStore.securePdf(any())).thenAnswer { invocation ->
            invocation.arguments[0] as String
        }
        whenever(documentStore.createDocumentFile(any())).thenReturn(
            File("build/test-a4/a4-normalized.pdf")
        )
        whenever(pdfA4Normalizer.normalize(any(), any(), any())).thenReturn(
            PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.PAGE_RENDER_FAILED)
        )
        useCase = CommitScannedDocumentUseCase(
            documentStore = documentStore,
            pdfScanEnhancer = pdfScanEnhancer,
            pdfA4Normalizer = pdfA4Normalizer,
            pdfPageFormatInspector = pdfPageFormatInspector,
            repository = repository,
            settingsRepository = settingsRepository,
            ocrScheduler = ocrScheduler,
            errorTracker = errorTracker,
            privacyLogger = PrivacyLogger(),
            dispatchers = CoroutineDispatchers(
                main = Dispatchers.Unconfined,
                io = Dispatchers.Unconfined,
                default = Dispatchers.Unconfined
            ),
            context = context
        )
    }

    @Test
    fun `scan quota is enforced inside use case before storage work`() = runTest {
        quotaFlow.value = ScanPageQuota(usedPages = 20)

        val result = useCase(scanRequest(reportedPageCount = 1))

        assertEquals(
            CommitScannedDocumentResult.Failure(
                error = ScanError.FreePageLimitReached,
                analyticsKey = "free_monthly_page_limit_exceeded"
            ),
            result
        )
        verify(documentStore, never()).savePdf(any(), any())
    }

    @Test
    fun `scan request defaults to fast processing mode`() {
        assertEquals(ScanProcessingMode.FAST, scanRequest().processingMode)
    }

    @Test
    fun `scan source uses saved ML Kit pdf directly when it is portrait A4`() = runTest {
        val request = scanRequest()
        whenever(documentStore.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfPageFormatInspector.inspect(eq(File("saved.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(
            portraitA4Inspection()
        )
        whenever(documentStore.validatePdf("saved.pdf")).thenReturn(
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10)
        )
        whenever(documentStore.generateThumbnail("saved.pdf")).thenReturn("scan.jpg")
        whenever(documentStore.securePdf("saved.pdf")).thenReturn("secure-scan.bdpdf")
        whenever(
            repository.saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any())
        ).thenReturn(42L)

        val result = useCase(request)

        assertEquals(CommitScannedDocumentResult.Success(documentId = 42L, pageCount = 1), result)
        verify(pdfScanEnhancer, never()).enhanceScannedPdf(any())
        verify(pdfA4Normalizer, never()).normalize(any(), any(), any())
        verify(documentStore).validatePdf("saved.pdf")
        verify(documentStore).generateThumbnail("saved.pdf")
        verify(repository).saveDocument(
            fileName = "Scan.pdf",
            fileUri = "secure-scan.bdpdf",
            thumbnailUri = "scan.jpg",
            pageCount = 1,
            requiresSignature = false,
            sourceType = "scan",
            isPending = true
        )
    }

    @Test
    fun `fast scan uses saved ML Kit pdf directly when it is not portrait A4`() = runTest {
        whenever(documentStore.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfPageFormatInspector.inspect(eq(File("saved.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(
            nonA4Inspection()
        )
        whenever(documentStore.validatePdf("saved.pdf")).thenReturn(
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10)
        )
        whenever(documentStore.generateThumbnail("saved.pdf")).thenReturn("scan.jpg")
        whenever(documentStore.securePdf("saved.pdf")).thenReturn("secure-scan.bdpdf")
        whenever(
            repository.saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any())
        ).thenReturn(42L)

        val result = useCase(scanRequest())

        assertEquals(CommitScannedDocumentResult.Success(documentId = 42L, pageCount = 1), result)
        verify(pdfScanEnhancer, never()).enhanceScannedPdf(any())
        verify(pdfA4Normalizer, never()).normalize(any(), any(), any())
        verify(documentStore).validatePdf("saved.pdf")
        verify(documentStore).generateThumbnail("saved.pdf")
        verify(repository).saveDocument(
            fileName = "Scan.pdf",
            fileUri = "secure-scan.bdpdf",
            thumbnailUri = "scan.jpg",
            pageCount = 1,
            requiresSignature = false,
            sourceType = "scan",
            isPending = true
        )
    }

    @Test
    fun `high quality scan uses enhanced pdf directly when enhanced output is portrait A4`() = runTest {
        whenever(documentStore.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfScanEnhancer.enhanceScannedPdf("saved.pdf")).thenReturn(
            ScanCleanupResult.Enhanced("cleaned.pdf")
        )
        whenever(pdfPageFormatInspector.inspect(eq(File("cleaned.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(
            portraitA4Inspection()
        )
        whenever(documentStore.validatePdf("cleaned.pdf")).thenReturn(
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10)
        )
        whenever(documentStore.generateThumbnail("cleaned.pdf")).thenReturn("cleaned.jpg")
        whenever(documentStore.securePdf("cleaned.pdf")).thenReturn("secure-cleaned.bdpdf")
        whenever(repository.saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any())).thenReturn(42L)

        val result = useCase(scanRequest(processingMode = ScanProcessingMode.HIGH_QUALITY))

        assertEquals(CommitScannedDocumentResult.Success(documentId = 42L, pageCount = 1), result)
        verify(pdfScanEnhancer).enhanceScannedPdf("saved.pdf")
        verify(pdfA4Normalizer, never()).normalize(any(), any(), any())
        verify(documentStore).validatePdf("cleaned.pdf")
        verify(documentStore).generateThumbnail("cleaned.pdf")
        verify(documentStore).deleteArtifact("saved.pdf")
        verify(repository).saveDocument(
            fileName = "Scan.pdf",
            fileUri = "secure-cleaned.bdpdf",
            thumbnailUri = "cleaned.jpg",
            pageCount = 1,
            requiresSignature = false,
            sourceType = "scan",
            isPending = true
        )
    }

    @Test
    fun `high quality scan normalizes enhanced pdf when enhanced output is not portrait A4`() = runTest {
        whenever(documentStore.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfScanEnhancer.enhanceScannedPdf("saved.pdf")).thenReturn(
            ScanCleanupResult.Enhanced("cleaned.pdf")
        )
        whenever(pdfPageFormatInspector.inspect(eq(File("cleaned.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(
            nonA4Inspection()
        )
        whenever(
            pdfA4Normalizer.normalize(
                eq(File("cleaned.pdf")),
                argThat { name.endsWith(".a4.pdf") },
                eq(PdfLayoutPolicy.A4PortraitFit)
            )
        ).thenReturn(PdfA4NormalizationResult.SuccessRasterizedA4(pageCount = 1))
        whenever(documentStore.validatePdf(argThat { endsWith(".a4.pdf") })).thenReturn(
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10)
        )
        whenever(documentStore.generateThumbnail(argThat { endsWith(".a4.pdf") })).thenReturn("a4.jpg")
        whenever(documentStore.securePdf(argThat { endsWith(".a4.pdf") })).thenReturn("secure-a4.bdpdf")
        whenever(repository.saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any())).thenReturn(42L)

        val result = useCase(scanRequest(processingMode = ScanProcessingMode.HIGH_QUALITY))

        assertEquals(CommitScannedDocumentResult.Success(documentId = 42L, pageCount = 1), result)
        verify(pdfScanEnhancer).enhanceScannedPdf("saved.pdf")
        verify(documentStore).validatePdf(argThat { endsWith(".a4.pdf") })
        verify(documentStore).generateThumbnail(argThat { endsWith(".a4.pdf") })
        verify(documentStore).deleteArtifact("saved.pdf")
        verify(documentStore).deleteArtifact("cleaned.pdf")
        verify(repository).saveDocument(
            fileName = "Scan.pdf",
            fileUri = "secure-a4.bdpdf",
            thumbnailUri = "a4.jpg",
            pageCount = 1,
            requiresSignature = false,
            sourceType = "scan",
            isPending = true
        )
    }

    @Test
    fun `scan source falls back to saved ML Kit pdf when A4 normalization fails`() = runTest {
        whenever(documentStore.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfScanEnhancer.enhanceScannedPdf("saved.pdf")).thenReturn(
            ScanCleanupResult.Skipped(ScanCleanupReason.QualityGuardFailed)
        )
        whenever(pdfPageFormatInspector.inspect(eq(File("saved.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(
            nonA4Inspection()
        )
        whenever(
            pdfA4Normalizer.normalize(
                eq(File("saved.pdf")),
                argThat { name.endsWith(".a4.pdf") },
                eq(PdfLayoutPolicy.A4PortraitFit)
            )
        ).thenReturn(
            PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.PAGE_RENDER_FAILED)
        )
        whenever(documentStore.validatePdf("saved.pdf")).thenReturn(
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10)
        )
        whenever(documentStore.generateThumbnail("saved.pdf")).thenReturn(null)
        whenever(repository.saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any())).thenReturn(42L)

        val result = useCase(scanRequest(processingMode = ScanProcessingMode.HIGH_QUALITY))

        assertEquals(CommitScannedDocumentResult.Success(documentId = 42L, pageCount = 1), result)
        verify(documentStore).validatePdf("saved.pdf")
        verify(repository).saveDocument(
            fileName = "Scan.pdf",
            fileUri = "saved.pdf",
            thumbnailUri = null,
            pageCount = 1,
            requiresSignature = false,
            sourceType = "scan",
            isPending = true
        )
    }

    @Test
    fun `import source rejects non pdf before storage work`() = runTest {
        val uri = mock<Uri>()
        whenever(contentResolver.getType(uri)).thenReturn("image/png")

        val result = useCase(importRequest(uri))

        assertEquals(
            CommitScannedDocumentResult.Failure(
                error = ScanError.PdfUnreadable,
                analyticsKey = "import_not_pdf"
            ),
            result
        )
        verify(documentStore, never()).savePdf(any(), any())
    }

    @Test
    fun `import source skips enhancer and uses original saved pdf path`() = runTest {
        val uri = mock<Uri>()
        whenever(contentResolver.getType(uri)).thenReturn("application/pdf")
        whenever(documentStore.savePdf(any(), eq("Import.pdf"))).thenReturn("import.pdf")
        whenever(documentStore.validatePdf("import.pdf")).thenReturn(
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10)
        )
        whenever(documentStore.generateThumbnail("import.pdf")).thenReturn(null)
        whenever(repository.saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any())).thenReturn(42L)

        val result = useCase(importRequest(uri))

        assertEquals(CommitScannedDocumentResult.Success(documentId = 42L, pageCount = 1), result)
        verify(pdfScanEnhancer, never()).enhanceScannedPdf(any())
        verify(pdfA4Normalizer, never()).normalize(any(), any(), any())
        verify(repository).saveDocument(
            fileName = "Import.pdf",
            fileUri = "import.pdf",
            thumbnailUri = null,
            pageCount = 1,
            requiresSignature = false,
            sourceType = "import",
            isPending = true
        )
    }

    @Test
    fun `validation failure deletes draft artifacts and returns safe error`() = runTest {
        whenever(documentStore.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfScanEnhancer.enhanceScannedPdf("saved.pdf")).thenReturn(
            ScanCleanupResult.Skipped(ScanCleanupReason.QualityGuardFailed)
        )
        whenever(pdfPageFormatInspector.inspect(eq(File("saved.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(
            nonA4Inspection()
        )
        whenever(
            pdfA4Normalizer.normalize(
                eq(File("saved.pdf")),
                argThat { name.endsWith(".a4.pdf") },
                eq(PdfLayoutPolicy.A4PortraitFit)
            )
        ).thenReturn(PdfA4NormalizationResult.SuccessRasterizedA4(pageCount = 1))
        whenever(documentStore.validatePdf(argThat { endsWith(".a4.pdf") })).thenReturn(
            PdfValidationResult.Invalid(PdfValidationError.TooManyPages)
        )

        val result = useCase(scanRequest(processingMode = ScanProcessingMode.HIGH_QUALITY))

        assertEquals(
            CommitScannedDocumentResult.Failure(
                error = ScanError.PdfTooManyPages,
                analyticsKey = "pdf_validation_too_many_pages"
            ),
            result
        )
        verify(documentStore).deleteArtifact(argThat { endsWith(".a4.pdf") })
        verify(documentStore).deleteArtifact("saved.pdf")
        verify(repository, never()).saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any())
    }

    @Test
    fun `secure store failure deletes draft and thumbnail artifacts`() = runTest {
        whenever(documentStore.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfPageFormatInspector.inspect(eq(File("saved.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(
            portraitA4Inspection()
        )
        whenever(documentStore.validatePdf("saved.pdf")).thenReturn(
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10)
        )
        whenever(documentStore.generateThumbnail("saved.pdf")).thenReturn("thumb.jpg")
        whenever(documentStore.securePdf("saved.pdf")).thenReturn(null)

        val result = useCase(scanRequest())

        assertEquals(
            CommitScannedDocumentResult.Failure(
                error = ScanError.SaveFailed,
                analyticsKey = "secure_store_failed"
            ),
            result
        )
        verify(documentStore).deleteArtifact("saved.pdf")
        verify(documentStore).deleteArtifact("thumb.jpg")
        verify(repository, never()).saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any())
    }

    @Test
    fun `ocr enqueue failure keeps pending document success and marks ocr failed`() = runTest {
        whenever(documentStore.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfPageFormatInspector.inspect(eq(File("saved.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(
            portraitA4Inspection()
        )
        whenever(documentStore.validatePdf("saved.pdf")).thenReturn(
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10)
        )
        whenever(documentStore.generateThumbnail("saved.pdf")).thenReturn(null)
        whenever(repository.saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any())).thenReturn(42L)
        doThrow(IllegalStateException("worker failed")).whenever(ocrScheduler).enqueue(42L)

        val result = useCase(scanRequest())

        assertEquals(CommitScannedDocumentResult.Success(documentId = 42L, pageCount = 1), result)
        verify(repository).updateOcrStatus(42L, null, OcrStatus.PENDING)
        verify(repository).updateOcrStatus(42L, null, OcrStatus.FAILED)
        verify(errorTracker).logNonFatal(any(), eq("ocr_enqueue_failed"))
    }

    @Test
    fun `room save failure cleans draft artifacts and returns save failure`() = runTest {
        whenever(documentStore.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfPageFormatInspector.inspect(eq(File("saved.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(
            portraitA4Inspection()
        )
        whenever(documentStore.validatePdf("saved.pdf")).thenReturn(
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10)
        )
        whenever(documentStore.generateThumbnail("saved.pdf")).thenReturn("thumb.jpg")
        whenever(documentStore.securePdf("saved.pdf")).thenReturn("secure.bdpdf")
        whenever(repository.saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any()))
            .thenThrow(IllegalStateException("db unavailable"))

        val result = useCase(scanRequest())

        assertEquals(
            CommitScannedDocumentResult.Failure(
                error = ScanError.SaveFailed,
                analyticsKey = "db_save_failed"
            ),
            result
        )
        verify(documentStore).deleteArtifact("saved.pdf")
        verify(documentStore).deleteArtifact("thumb.jpg")
        verify(documentStore).deleteArtifact("secure.bdpdf")
        verify(errorTracker).logNonFatal(any(), eq("db_save_failed"))
    }

    @Test
    fun `cancellation before room row cleans draft artifacts and rethrows without save failure analytics`() = runTest {
        whenever(documentStore.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfPageFormatInspector.inspect(eq(File("saved.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(
            portraitA4Inspection()
        )
        whenever(documentStore.validatePdf("saved.pdf")).thenReturn(
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10)
        )
        whenever(documentStore.generateThumbnail("saved.pdf")).thenReturn("thumb.jpg")
        whenever(documentStore.securePdf("saved.pdf")).thenReturn("secure.bdpdf")
        whenever(repository.saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any()))
            .thenThrow(CancellationException("cancelled"))

        try {
            useCase(scanRequest())
            fail("Expected cancellation to be rethrown")
        } catch (expected: CancellationException) {
            // Expected: cancellation is control flow, not a save failure result.
        }

        verify(documentStore).deleteArtifact("saved.pdf")
        verify(documentStore).deleteArtifact("thumb.jpg")
        verify(documentStore).deleteArtifact("secure.bdpdf")
        verify(errorTracker, never()).logNonFatal(any(), eq("db_save_failed"))
    }

    private fun scanRequest(
        reportedPageCount: Int? = 1,
        processingMode: ScanProcessingMode = ScanProcessingMode.FAST
    ): CommitScannedDocumentRequest =
        CommitScannedDocumentRequest(
            requestedName = "Scan",
            fallbackFileName = "Scan.pdf",
            uri = OperationalUri.from(mock()),
            reportedPageCount = reportedPageCount,
            sourceType = "scan",
            requiresSignature = false,
            isProUnlocked = false,
            processingMode = processingMode
        )

    private fun importRequest(uri: Uri): CommitScannedDocumentRequest =
        CommitScannedDocumentRequest(
            requestedName = null,
            fallbackFileName = "Import.pdf",
            uri = OperationalUri.from(uri),
            reportedPageCount = null,
            sourceType = "import",
            requiresSignature = false,
            isProUnlocked = false
        )

    private fun portraitA4Inspection(): PdfPageFormatInspection =
        PdfPageFormatInspection(
            pageCount = 1,
            allPagesA4 = true,
            allPagesPortraitA4 = true,
            allPagesLandscapeA4Equivalent = false,
            hasMixedPageSizes = false,
            hasRotation = false,
            nonA4PageCount = 0,
            maxDeviationPt = 0
        )

    private fun nonA4Inspection(): PdfPageFormatInspection =
        PdfPageFormatInspection(
            pageCount = 1,
            allPagesA4 = false,
            allPagesPortraitA4 = false,
            allPagesLandscapeA4Equivalent = false,
            hasMixedPageSizes = false,
            hasRotation = false,
            nonA4PageCount = 1,
            maxDeviationPt = 120
        )
}
