package com.rafaelpaula.beamdocs.scanner.usecase

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationFailureReason
import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationResult
import com.rafaelpaula.beamdocs.core.file.PdfA4Normalizer
import com.rafaelpaula.beamdocs.core.file.PdfLayoutPolicy
import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspection
import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspector
import com.rafaelpaula.beamdocs.core.file.PdfValidationError
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionCleanupResult
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.CheckDocumentCreationCapacityUseCase
import com.rafaelpaula.beamdocs.scanner.cleanup.PdfScanEnhancer
import com.rafaelpaula.beamdocs.scanner.cleanup.ScanCleanupReason
import com.rafaelpaula.beamdocs.scanner.cleanup.ScanCleanupResult
import com.rafaelpaula.beamdocs.scanner.optimization.ScanPdfOptimizationReason
import com.rafaelpaula.beamdocs.scanner.optimization.ScanPdfOptimizationResult
import com.rafaelpaula.beamdocs.scanner.optimization.ScanPdfOptimizer
import com.rafaelpaula.beamdocs.scanner.ui.ScanError
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class CreatePendingScanSessionUseCaseTest {
    private lateinit var documentStore: SecureDocumentStore
    private lateinit var pdfScanEnhancer: PdfScanEnhancer
    private lateinit var scanPdfOptimizer: RecordingScanPdfOptimizer
    private lateinit var pdfA4Normalizer: PdfA4Normalizer
    private lateinit var pdfPageFormatInspector: PdfPageFormatInspector
    private lateinit var documentsRepository: DocumentsRepository
    private lateinit var proAccessManager: ProAccessManager
    private lateinit var pendingScanSessionRepository: RecordingPendingScanSessionRepository
    private lateinit var context: Context
    private lateinit var contentResolver: ContentResolver
    private lateinit var documentCountFlow: MutableStateFlow<Int>
    private lateinit var useCase: CreatePendingScanSessionUseCase

    @Before
    fun setUp() {
        documentStore = mock()
        pdfScanEnhancer = mock()
        scanPdfOptimizer = RecordingScanPdfOptimizer()
        pdfA4Normalizer = mock()
        pdfPageFormatInspector = mock()
        documentCountFlow = MutableStateFlow(0)
        documentsRepository = mock {
            on { getDocumentCount() }.thenReturn(documentCountFlow)
        }
        proAccessManager = mock {
            on { isProUnlockedFlow }.thenReturn(MutableStateFlow(false))
        }
        pendingScanSessionRepository = RecordingPendingScanSessionRepository()
        context = mock()
        contentResolver = mock()
        whenever(context.contentResolver).thenReturn(contentResolver)
        whenever(documentStore.createDocumentFile(any())).thenReturn(
            File("build/test-pending-session/a4-normalized.pdf")
        )
        whenever(pdfA4Normalizer.normalize(any(), any(), any())).thenReturn(
            PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.PAGE_RENDER_FAILED)
        )
        useCase = CreatePendingScanSessionUseCase(
            documentStore = documentStore,
            pdfScanEnhancer = pdfScanEnhancer,
            scanPdfOptimizer = scanPdfOptimizer,
            pdfA4Normalizer = pdfA4Normalizer,
            pdfPageFormatInspector = pdfPageFormatInspector,
            checkDocumentCreationCapacity = CheckDocumentCreationCapacityUseCase(
                documentsRepository = documentsRepository,
                proAccessManager = proAccessManager
            ),
            pendingScanSessionRepository = pendingScanSessionRepository,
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
    fun `scan creates ready session from validated staged pdf without finalizing document`() = runTest {
        whenever(documentStore.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfPageFormatInspector.inspect(eq(File("saved.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(
            portraitA4Inspection()
        )
        whenever(documentStore.validatePdf("saved.pdf")).thenReturn(
            PdfValidationResult.Valid(pageCount = 2, sizeBytes = 10)
        )

        val result = useCase(scanRequest(reportedPageCount = 1))

        assertTrue(result is CreatePendingScanSessionResult.Success)
        assertEquals(2, (result as CreatePendingScanSessionResult.Success).pageCount)
        val session = pendingScanSessionRepository.sessions.single()
        assertEquals(result.sessionId, session.sessionId)
        assertEquals(PendingScanSessionSourceType.SCAN, session.sourceType)
        assertEquals("saved.pdf", session.stagedPdfRef)
        assertEquals("Scan.pdf", session.displayName)
        assertEquals(2, session.pageCount)
        assertEquals(PendingScanSessionStatus.READY_FOR_REVIEW, session.status)
        verify(documentStore, never()).generateThumbnail(any())
        verify(documentStore, never()).securePdf(any())
        assertEquals(listOf("saved.pdf"), scanPdfOptimizer.calls)
    }

    @Test
    fun `import creates ready session after mime validation`() = runTest {
        val uri = mock<Uri>()
        whenever(contentResolver.getType(uri)).thenReturn("application/pdf")
        whenever(documentStore.savePdf(any(), eq("Import.pdf"))).thenReturn("import.pdf")
        whenever(documentStore.validatePdf("import.pdf")).thenReturn(
            PdfValidationResult.Valid(pageCount = 3, sizeBytes = 10)
        )

        val result = useCase(importRequest(uri))

        assertTrue(result is CreatePendingScanSessionResult.Success)
        val session = pendingScanSessionRepository.sessions.single()
        assertEquals(PendingScanSessionSourceType.IMPORT, session.sourceType)
        assertEquals("import.pdf", session.stagedPdfRef)
        assertEquals("Import.pdf", session.displayName)
        assertEquals(3, session.pageCount)
        verify(pdfScanEnhancer, never()).enhanceScannedPdf(any())
        assertTrue(scanPdfOptimizer.calls.isEmpty())
        verify(pdfA4Normalizer, never()).normalize(any(), any(), any())
        verify(documentStore, never()).securePdf(any())
    }

    @Test
    fun `scan optimization can replace staged pdf and delete original after session is created`() = runTest {
        scanPdfOptimizer.nextResult = ScanPdfOptimizationResult.Optimized(
            filePath = "optimized.pdf",
            originalBytes = 4_000_000,
            optimizedBytes = 1_700_000,
            pageCount = 2
        )
        whenever(documentStore.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfPageFormatInspector.inspect(eq(File("optimized.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(
            portraitA4Inspection()
        )
        whenever(documentStore.validatePdf("optimized.pdf")).thenReturn(
            PdfValidationResult.Valid(pageCount = 2, sizeBytes = 1_700_000)
        )

        val result = useCase(scanRequest(reportedPageCount = 2))

        assertTrue(result is CreatePendingScanSessionResult.Success)
        assertEquals("optimized.pdf", pendingScanSessionRepository.sessions.single().stagedPdfRef)
        assertEquals(listOf("saved.pdf"), scanPdfOptimizer.calls)
        verify(documentStore).deleteArtifact("saved.pdf")
        verify(documentStore, never()).deleteArtifact("optimized.pdf")
    }

    @Test
    fun `scan optimization failure keeps original staged pdf without deleting it`() = runTest {
        scanPdfOptimizer.nextResult = ScanPdfOptimizationResult.Failed(
            ScanPdfOptimizationReason.OutputValidationFailed
        )
        whenever(documentStore.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfPageFormatInspector.inspect(eq(File("saved.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(
            portraitA4Inspection()
        )
        whenever(documentStore.validatePdf("saved.pdf")).thenReturn(
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10)
        )

        val result = useCase(scanRequest())

        assertTrue(result is CreatePendingScanSessionResult.Success)
        assertEquals("saved.pdf", pendingScanSessionRepository.sessions.single().stagedPdfRef)
        verify(documentStore, never()).deleteArtifact("saved.pdf")
    }

    @Test
    fun `capacity block happens before storage work`() = runTest {
        documentCountFlow.value = 60

        val result = useCase(scanRequest(reportedPageCount = 1))

        assertEquals(
            CreatePendingScanSessionResult.Failure(
                error = ScanError.DocumentLimitReached,
                analyticsKey = "document_capacity_reached_preflight"
            ),
            result
        )
        verify(documentStore, never()).savePdf(any(), any())
        assertTrue(pendingScanSessionRepository.sessions.isEmpty())
    }

    @Test
    fun `invalid import is rejected before storage work`() = runTest {
        val uri = mock<Uri>()
        whenever(contentResolver.getType(uri)).thenReturn("image/png")

        val result = useCase(importRequest(uri))

        assertEquals(
            CreatePendingScanSessionResult.Failure(
                error = ScanError.PdfUnreadable,
                analyticsKey = "import_not_pdf"
            ),
            result
        )
        verify(documentStore, never()).savePdf(any(), any())
        assertTrue(pendingScanSessionRepository.sessions.isEmpty())
    }

    @Test
    fun `validation failure cleans staged pdf and does not create session`() = runTest {
        whenever(documentStore.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfPageFormatInspector.inspect(eq(File("saved.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(
            portraitA4Inspection()
        )
        whenever(documentStore.validatePdf("saved.pdf")).thenReturn(
            PdfValidationResult.Invalid(PdfValidationError.TooManyPages)
        )

        val result = useCase(scanRequest())

        assertEquals(
            CreatePendingScanSessionResult.Failure(
                error = ScanError.PdfTooManyPages,
                analyticsKey = "pdf_validation_too_many_pages"
            ),
            result
        )
        verify(documentStore).deleteArtifact("saved.pdf")
        assertTrue(pendingScanSessionRepository.sessions.isEmpty())
    }

    @Test
    fun `session save failure cleans staged artifacts`() = runTest {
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
        pendingScanSessionRepository.failOnUpsert = true

        val result = useCase(scanRequest(processingMode = ScanProcessingMode.HIGH_QUALITY))

        assertEquals(
            CreatePendingScanSessionResult.Failure(
                error = ScanError.SaveFailed,
                analyticsKey = "pending_session_db_save_failed"
            ),
            result
        )
        verify(documentStore).deleteArtifact("saved.pdf")
        verify(documentStore).deleteArtifact("cleaned.pdf")
        verify(documentStore).deleteArtifact(argThat { endsWith(".a4.pdf") })
    }

    @Test
    fun `successful high quality session keeps effective pdf and deletes obsolete inputs`() = runTest {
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

        val result = useCase(scanRequest(processingMode = ScanProcessingMode.HIGH_QUALITY))

        assertTrue(result is CreatePendingScanSessionResult.Success)
        assertTrue(pendingScanSessionRepository.sessions.single().stagedPdfRef.endsWith(".a4.pdf"))
        verify(documentStore).deleteArtifact("saved.pdf")
        verify(documentStore).deleteArtifact("cleaned.pdf")
        verify(documentStore, never()).deleteArtifact(argThat { endsWith(".a4.pdf") })
    }

    @Test
    fun `cleanup fallback keeps saved pdf as staged session source`() = runTest {
        whenever(documentStore.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfScanEnhancer.enhanceScannedPdf("saved.pdf")).thenReturn(
            ScanCleanupResult.Skipped(ScanCleanupReason.QualityGuardFailed)
        )
        whenever(pdfPageFormatInspector.inspect(eq(File("saved.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(
            nonA4Inspection()
        )
        whenever(documentStore.validatePdf("saved.pdf")).thenReturn(
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10)
        )

        val result = useCase(scanRequest(processingMode = ScanProcessingMode.HIGH_QUALITY))

        assertTrue(result is CreatePendingScanSessionResult.Success)
        assertEquals("saved.pdf", pendingScanSessionRepository.sessions.single().stagedPdfRef)
        verify(documentStore, never()).deleteArtifact("saved.pdf")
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
            processingMode = processingMode
        )

    private fun importRequest(uri: Uri): CommitScannedDocumentRequest =
        CommitScannedDocumentRequest(
            requestedName = null,
            fallbackFileName = "Import.pdf",
            uri = OperationalUri.from(uri),
            reportedPageCount = null,
            sourceType = "import",
            requiresSignature = false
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

private class RecordingPendingScanSessionRepository : PendingScanSessionRepository {
    val sessions = mutableListOf<PendingScanSession>()
    var failOnUpsert = false

    override suspend fun upsertSession(session: PendingScanSession) {
        if (failOnUpsert) throw IllegalStateException("db unavailable")
        sessions += session
    }

    override suspend fun getSession(sessionId: String): PendingScanSession? =
        sessions.firstOrNull { it.sessionId == sessionId }

    override fun observeSession(sessionId: String): Flow<PendingScanSession?> = emptyFlow()

    override suspend fun updateStatus(
        sessionId: String,
        status: PendingScanSessionStatus,
        errorCode: String?,
        updatedAt: Long
    ) = Unit

    override suspend fun markSessionActive(
        sessionId: String,
        lastOpenedAt: Long,
        activeLeaseUntil: Long
    ) = Unit

    override suspend fun attachFinalizedArtifacts(
        sessionId: String,
        documentId: Long,
        thumbnailRef: String?,
        updatedAt: Long
    ) = Unit

    override suspend fun deleteSession(sessionId: String) = Unit

    override suspend fun cleanupExpiredSessions(nowMillis: Long): PendingScanSessionCleanupResult =
        PendingScanSessionCleanupResult(deletedSessionCount = 0)
}

private class RecordingScanPdfOptimizer : ScanPdfOptimizer {
    val calls = mutableListOf<String>()
    var nextResult: ScanPdfOptimizationResult =
        ScanPdfOptimizationResult.Skipped(ScanPdfOptimizationReason.Disabled)

    override suspend fun optimizeScannedPdf(inputPath: String): ScanPdfOptimizationResult {
        calls += inputPath
        return nextResult
    }
}
