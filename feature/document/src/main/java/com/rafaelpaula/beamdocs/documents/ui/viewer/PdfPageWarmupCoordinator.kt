package com.rafaelpaula.beamdocs.documents.ui.viewer

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfPageWarmup
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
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
    private val pdfPageWarmup: PdfPageWarmup,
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
                val pdfPath = document.currentPdfPath ?: return@launch
                pdfPageWarmup.warmUpFirstPage(documentId, pdfPath, targetWidthPx)
            } finally {
                if (jobDocumentId == documentId) {
                    jobDocumentId = null
                }
            }
        }
    }

    private companion object {
        const val DEFAULT_TARGET_WIDTH_PX = 1_200
    }
}
