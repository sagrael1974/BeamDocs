package com.rafaelpaula.beamdocs.documents.ui.viewer

import android.content.Context
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfPageOpenResult
import com.rafaelpaula.beamdocs.core.file.PdfPageRenderPriority
import com.rafaelpaula.beamdocs.core.file.PdfPageRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Starts opening the PDF session and rendering page zero as soon as the user
 * presses a document row, before navigation even reaches the Detail destination.
 * [PdfPageRepository] keeps only one active session, so this is safe to race
 * against [PdfViewerViewModel.loadDocument]: whichever call lands first opens
 * the session, and the other reuses it (cache hit on the page render).
 */
@Singleton
class PdfPageWarmupCoordinator @Inject constructor(
    private val pdfPageRepository: PdfPageRepository,
    private val documentsRepository: DocumentsRepository,
    private val dispatchers: CoroutineDispatchers
) {
    private val scope = CoroutineScope(SupervisorJob())
    private var job: Job? = null
    private var jobDocumentId: Long? = null

    fun warmUpFirstPage(documentId: Long, targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX) {
        if (jobDocumentId == documentId && job?.isActive == true) return
        job?.cancel()
        jobDocumentId = documentId
        job = scope.launch(dispatchers.io) {
            try {
                val document = traceViewerSection("PdfWorkspace.Warmup.Resolve.IO") {
                    documentsRepository.getDocumentSnapshot(
                        id = documentId,
                        resolveReadableThumbnail = false
                    )
                } ?: return@launch
                val openResult = traceViewerSection("PdfWorkspace.Warmup.Open.IO") {
                    pdfPageRepository.openDocument(documentId, document.fileUri)
                }
                if (openResult is PdfPageOpenResult.Success) {
                    traceViewerSection("PdfWorkspace.Warmup.Page0.Renderer") {
                        pdfPageRepository.renderPage(
                            documentId = documentId,
                            pageIndex = FIRST_PAGE_INDEX,
                            targetWidthPx = targetWidthPx,
                            priority = PdfPageRenderPriority.DELAYED_PRELOAD
                        )
                    }
                }
            } finally {
                if (jobDocumentId == documentId) {
                    jobDocumentId = null
                }
            }
        }
    }

    private companion object {
        const val DEFAULT_TARGET_WIDTH_PX = 1_200
        const val FIRST_PAGE_INDEX = 0
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface PdfPageWarmupCoordinatorEntryPoint {
    fun pdfPageWarmupCoordinator(): PdfPageWarmupCoordinator
}

object PdfPageWarmupCoordinatorEntryPoints {
    fun from(context: Context): PdfPageWarmupCoordinator =
        EntryPointAccessors
            .fromApplication(context.applicationContext, PdfPageWarmupCoordinatorEntryPoint::class.java)
            .pdfPageWarmupCoordinator()
}
