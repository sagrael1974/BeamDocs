package com.rafaelpaula.beamdocs.documents.data.staging

import android.content.ContentResolver
import android.net.Uri
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.documents.data.local.artifact.PendingScanArtifactAccess
import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationFailureReason
import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationResult
import com.rafaelpaula.beamdocs.core.file.PdfA4Normalizer
import com.rafaelpaula.beamdocs.core.file.PdfLayoutPolicy
import com.rafaelpaula.beamdocs.core.file.PdfFileSizeLimitExceededException
import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspection
import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspector
import com.rafaelpaula.beamdocs.core.file.PdfValidationError
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanProcessingMode
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationFailure
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationRequest
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationResult
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSourceType
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.scan.cleanup.PdfScanEnhancer
import com.rafaelpaula.beamdocs.documents.data.scan.cleanup.ScanCleanupResult
import com.rafaelpaula.beamdocs.documents.data.scan.optimization.ScanPdfOptimizationReason
import com.rafaelpaula.beamdocs.documents.data.scan.optimization.ScanPdfOptimizationResult
import com.rafaelpaula.beamdocs.documents.data.scan.optimization.ScanPdfOptimizer
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.model.StagedPreviewSource
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionCleanupResult
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.CheckDocumentCreationCapacityUseCase
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class DataPendingScanSessionCreatorTest {
    private lateinit var store: SecureDocumentStore
    private lateinit var resolver: ContentResolver
    private lateinit var enhancer: PdfScanEnhancer
    private lateinit var optimizer: ScanPdfOptimizer
    private lateinit var normalizer: PdfA4Normalizer
    private lateinit var inspector: PdfPageFormatInspector
    private lateinit var sessions: RecordingSessions
    private lateinit var stagedArtifacts: RecordingStagedArtifacts
    private lateinit var documentCount: MutableStateFlow<Int>
    private lateinit var creator: DataPendingScanSessionCreator

    @Before
    fun setUp() {
        store = mock()
        resolver = mock()
        enhancer = mock()
        optimizer = RecordingOptimizer()
        normalizer = mock()
        inspector = mock()
        sessions = RecordingSessions()
        stagedArtifacts = RecordingStagedArtifacts()
        documentCount = MutableStateFlow(0)
        whenever(store.createDocumentFile(any())).thenReturn(File("build/test-pending-session/a4-normalized.pdf"))
        whenever(normalizer.normalize(any(), any(), any())).thenReturn(
            PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.PAGE_RENDER_FAILED)
        )
        val dispatchers = CoroutineDispatchers(
            main = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            renderer = Dispatchers.Unconfined
        )
        val pipeline = PendingScanArtifactPipeline(
            contentResolver = resolver,
            documentStore = store,
            pdfScanEnhancer = enhancer,
            scanPdfOptimizer = optimizer,
            pdfA4Normalizer = normalizer,
            pdfPageFormatInspector = inspector,
            privacyLogger = PrivacyLogger(),
            dispatchers = dispatchers
        )
        creator = DataPendingScanSessionCreator(
            pipeline = pipeline,
            checkDocumentCreationCapacity = CheckDocumentCreationCapacityUseCase(
                documentsRepository = mock<DocumentQueries> {
                    on { getDocumentCount() }.thenReturn(documentCount)
                },
                proAccessManager = mock<ProAccessManager> {
                    on { isProUnlockedFlow }.thenReturn(MutableStateFlow(false))
                }
            ),
            pendingScanSessionRepository = sessions,
            stagedArtifacts = stagedArtifacts,
            privacyLogger = PrivacyLogger(),
            dispatchers = dispatchers,
            clock = SystemDefaultZoneClock
        )
    }

    @Test
    fun `scan creates a ready review session from the validated staged pdf`() = runTest {
        whenever(store.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(inspector.inspect(eq(File("saved.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(a4())
        whenever(store.validatePdf("saved.pdf")).thenReturn(PdfValidationResult.Valid(2, 10))

        val result = creator(scanRequest(reportedPageCount = 1))

        assertTrue(result is PendingScanSessionCreationResult.Success)
        assertEquals(2, (result as PendingScanSessionCreationResult.Success).pageCount)
        assertEquals(listOf("saved.pdf"), stagedArtifacts.registered)
        assertEquals("ref:saved.pdf", sessions.sessions.single().stagedPdfRef)
        assertEquals(PendingScanSessionStatus.READY_FOR_REVIEW, sessions.sessions.single().status)
        // The session points at the registered copy, so the pipeline's own staged file goes.
        verify(store).deleteArtifact("saved.pdf")
        assertTrue(stagedArtifacts.removed.isEmpty())
    }

    @Test
    fun `invalid import is rejected before app-private storage work`() = runTest {
        whenever(resolver.getType(any())).thenReturn("image/png")

        assertEquals(
            PendingScanSessionCreationResult.Failure(PendingScanSessionCreationFailure.IMPORT_NOT_PDF),
            creator(importRequest())
        )
        verify(store, never()).savePdf(any(), any())
    }

    @Test
    fun `validation failure deletes staged artifact and does not create a session`() = runTest {
        whenever(store.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(inspector.inspect(eq(File("saved.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(a4())
        whenever(store.validatePdf("saved.pdf")).thenReturn(PdfValidationResult.Invalid(PdfValidationError.TooManyPages))

        assertEquals(
            PendingScanSessionCreationResult.Failure(PendingScanSessionCreationFailure.PDF_TOO_MANY_PAGES),
            creator(scanRequest())
        )
        verify(store).deleteArtifact("saved.pdf")
        assertTrue(sessions.sessions.isEmpty())
    }

    @Test
    fun `oversized import is reported as a PDF size validation failure`() = runTest {
        whenever(store.savePdf(any(), eq("Scan.pdf"))).thenThrow(PdfFileSizeLimitExceededException())

        assertEquals(
            PendingScanSessionCreationResult.Failure(PendingScanSessionCreationFailure.PDF_TOO_LARGE),
            creator(scanRequest())
        )
        assertTrue(sessions.sessions.isEmpty())
    }

    @Test
    fun `session write failure removes every staged artifact`() = runTest {
        whenever(store.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(enhancer.enhanceScannedPdf("saved.pdf")).thenReturn(ScanCleanupResult.Enhanced("cleaned.pdf"))
        whenever(inspector.inspect(eq(File("cleaned.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(nonA4())
        whenever(normalizer.normalize(eq(File("cleaned.pdf")), any(), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(
            PdfA4NormalizationResult.SuccessRasterizedA4(1)
        )
        whenever(store.validatePdf(any())).thenReturn(PdfValidationResult.Valid(1, 10))
        sessions.failOnUpsert = true

        assertEquals(
            PendingScanSessionCreationResult.Failure(PendingScanSessionCreationFailure.SESSION_SAVE_FAILED),
            creator(scanRequest(PendingScanProcessingMode.HIGH_QUALITY))
        )
        verify(store).deleteArtifact("saved.pdf")
        verify(store).deleteArtifact("cleaned.pdf")
        verify(store, times(3)).deleteArtifact(any())
        assertEquals(stagedArtifacts.registered.map { "ref:$it" }, stagedArtifacts.removed)
    }

    @Test
    fun `optimization replaces staged pdf and releases original only after session write`() = runTest {
        whenever(store.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        (optimizer as RecordingOptimizer).nextResult =
            ScanPdfOptimizationResult.Optimized("optimized.pdf", 4_000_000, 1_700_000, 2)
        whenever(inspector.inspect(eq(File("optimized.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(a4())
        whenever(store.validatePdf("optimized.pdf")).thenReturn(PdfValidationResult.Valid(2, 1_700_000))

        assertTrue(creator(scanRequest()) is PendingScanSessionCreationResult.Success)
        assertEquals("ref:optimized.pdf", sessions.sessions.single().stagedPdfRef)
        verify(store).deleteArtifact("saved.pdf")
        verify(store).deleteArtifact("optimized.pdf")
    }

    private fun scanRequest(
        processingMode: PendingScanProcessingMode = PendingScanProcessingMode.FAST,
        reportedPageCount: Int? = 1
    ) = PendingScanSessionCreationRequest(
        requestedName = "Scan",
        fallbackFileName = "Scan.pdf",
        sourceUri = OperationalUri.from(mock<Uri>()),
        reportedPageCount = reportedPageCount,
        sourceType = PendingScanSourceType.SCAN,
        requiresSignature = false,
        processingMode = processingMode
    )

    private fun importRequest() = PendingScanSessionCreationRequest(
        requestedName = null,
        fallbackFileName = "Import.pdf",
        sourceUri = OperationalUri.from(mock<Uri>()),
        reportedPageCount = null,
        sourceType = PendingScanSourceType.IMPORT,
        requiresSignature = false
    )

    private fun a4() = PdfPageFormatInspection(1, true, true, false, false, false, 0, 0)
    private fun nonA4() = PdfPageFormatInspection(1, false, false, false, false, false, 1, 120)
}

private class RecordingSessions : PendingScanSessionRepository {
    val sessions = mutableListOf<PendingScanSession>()
    var failOnUpsert = false

    override suspend fun upsertSession(session: PendingScanSession) {
        if (failOnUpsert) error("db unavailable")
        sessions += session
    }
    override suspend fun getSession(sessionId: String): PendingScanSession? = sessions.firstOrNull { it.sessionId == sessionId }
    override fun observeSession(sessionId: String): Flow<PendingScanSession?> = emptyFlow()
    override suspend fun updateStatus(sessionId: String, status: PendingScanSessionStatus, errorCode: String?, updatedAt: Long) = Unit
    override suspend fun markSessionActive(sessionId: String, lastOpenedAt: Long, activeLeaseUntil: Long) = Unit
    override suspend fun deleteSession(sessionId: String) = Unit
    override suspend fun cleanupExpiredSessions(nowMillis: Long) = PendingScanSessionCleanupResult(0)
}

private class RecordingStagedArtifacts : PendingScanArtifactAccess {
    val registered = mutableListOf<String>()
    val removed = mutableListOf<String>()

    override suspend fun stagedPdfPath(stored: String?): String? = stored?.removePrefix("ref:")

    override suspend fun stagedPreviewSource(stored: String?): StagedPreviewSource =
        stagedPdfPath(stored)?.let(StagedPreviewSource::Stable) ?: StagedPreviewSource.Unavailable

    override suspend fun stagedPdfRef(sessionId: String, stored: String?): StagedPdfRef? = null

    override suspend fun register(stagedPath: String): String? {
        registered += stagedPath
        return "ref:$stagedPath"
    }

    override suspend fun promoteToDocumentPdf(sessionId: String, stored: String?): String? = null
    override suspend fun removeStagedPdf(sessionId: String, stored: String?) = Unit

    override suspend fun releaseStagedPdf(sessionId: String, stored: String?): Boolean = true

    override suspend fun releaseThumbnail(stored: String?): Boolean = true

    override suspend fun remove(stored: String?, kind: ArtifactKind) {
        stored?.let { removed += it }
    }
}

private class RecordingOptimizer : ScanPdfOptimizer {
    var nextResult: ScanPdfOptimizationResult =
        ScanPdfOptimizationResult.Skipped(ScanPdfOptimizationReason.Disabled)

    override suspend fun optimizeScannedPdf(inputPath: String): ScanPdfOptimizationResult = nextResult
}
