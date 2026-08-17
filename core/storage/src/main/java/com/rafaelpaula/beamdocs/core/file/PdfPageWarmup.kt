package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Owns renderer warm-up behind the storage contract. It intentionally preserves repository
 * priority and cache semantics: first page only, [PdfPageRenderPriority.DELAYED_PRELOAD].
 */
@Singleton
class PdfPageWarmup @Inject constructor(
    private val pageRepository: PdfPageRepository,
    dispatchers: CoroutineDispatchers
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    @Volatile private var job: Job? = null
    @Volatile private var jobDocumentId: Long? = null

    fun warmUpFirstPage(documentId: Long, pdfPath: String, targetWidthPx: Int) {
        if (jobDocumentId == documentId && job?.isActive == true) return
        job?.cancel()
        jobDocumentId = documentId
        job = scope.launch {
            try {
                val openResult = pageRepository.openDocument(documentId, pdfPath)
                if (openResult is PdfPageOpenResult.Success) {
                    pageRepository.renderPage(
                        documentId = documentId,
                        pageIndex = FIRST_PAGE_INDEX,
                        targetWidthPx = targetWidthPx,
                        priority = PdfPageRenderPriority.DELAYED_PRELOAD
                    )
                }
            } finally {
                if (jobDocumentId == documentId) jobDocumentId = null
            }
        }
    }

    private companion object {
        const val FIRST_PAGE_INDEX = 0
    }
}
