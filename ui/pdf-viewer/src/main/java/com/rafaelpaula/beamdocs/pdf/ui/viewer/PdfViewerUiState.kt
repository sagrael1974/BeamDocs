package com.rafaelpaula.beamdocs.pdf.ui.viewer

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionError

/**
 * State of the shared PDF surface, read by [PdfWorkspaceContent].
 *
 * The host feature owns the session that produces it; this module only renders it.
 */
data class PdfViewerUiState(
    val documentTitle: String? = null,
    val thumbnailUri: String? = null,
    val pageCount: Int = 0,
    val visiblePage: Int = 0,
    val pageScrollRequest: PdfViewerPageScrollRequest? = null,
    val slots: Map<Int, PdfViewerPageSlot> = emptyMap(),
    val isSessionOpening: Boolean = false,
    val viewerError: PdfViewerSessionError? = null
)

data class PdfViewerPageScrollRequest(val id: Long, val pageIndex: Int)

sealed interface PdfViewerPageSlot {
    data object Empty : PdfViewerPageSlot
    data object Loading : PdfViewerPageSlot
    data class Ready(val bitmap: Bitmap) : PdfViewerPageSlot
    data class Error(val error: PdfViewerPageRenderError) : PdfViewerPageSlot
}
