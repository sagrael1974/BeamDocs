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
 * Starts opening the PDF session and rendering page zero when the user opens a
 * document (Slice 1a wires this to the row click, before navigation reaches the
 * Detail destination; the press-start variant is Slice 1b).
 *
 * [PdfPageRepository] keeps only one active session, so racing this against
 * [PdfViewerViewModel.loadDocument] is safe **only for the same document**:
 * whichever call lands first opens the session, and the other reuses it (cache
 * hit on the page render). For a *different* document the warm-up takes over the
 * single session — that is intended (the previous document is no longer needed),
 * but it does mean warming up B while A is loading will close A's session.
 *
 * Pass the width from [PdfPreviewRenderWidthPolicy] so the warm-up render and the
 * Detail render hit the same 100px disk bucket (see plan §6.2).
 *
 * [job]/[jobDocumentId] are `@Volatile`: [warmUpFirstPage] mutates them on the
 * caller (main) thread while the coroutine's `finally` clears [jobDocumentId] on
 * the IO thread (F11). The `finally` only clears its own document, so volatile
 * visibility is enough — no lost or stale marker.
 */
@Singleton
class PdfPageWarmupCoordinator @Inject constructor(
    private val pdfPageRepository: PdfPageRepository,
    private val documentsRepository: DocumentsRepository,
    private val dispatchers: CoroutineDispatchers
) {
    private val scope = CoroutineScope(SupervisorJob())
    @Volatile private var job: Job? = null
    @Volatile private var jobDocumentId: Long? = null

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
                // The resolved artifact path, not the stored column value (slice 4C-3). Nothing
                // to warm up without one.
                val pdfPath = document.pdfPath ?: return@launch
                val openResult = traceViewerSection("PdfWorkspace.Warmup.Open.IO") {
                    pdfPageRepository.openDocument(documentId, pdfPath)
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
