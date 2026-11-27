package com.rafaelpaula.beamdocs.documents.ui.viewer

import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout

/**
 * The page a version switch opens on (page tools K3, inventory row 3). [PdfViewerVersion.ORIGINAL]
 * is in source order; [PdfViewerVersion.CURRENT] and [PdfViewerVersion.EDITING_BASE] are both in
 * display order, so only a switch across that line maps, through [PageLayout] alone.
 */
internal object PdfViewerVersionPages {

    /** Whether a switch from [from] to [to] needs the committed layout. */
    fun needsLayout(from: PdfViewerVersion, to: PdfViewerVersion): Boolean = from.isSourceOrder != to.isSourceOrder

    /**
     * [page] of [from] as a page of [to] under [layout], clamped to the layout's pages; unchanged
     * without a layout (the source layout) or when both versions share an order.
     */
    fun map(page: Int, from: PdfViewerVersion, to: PdfViewerVersion, layout: PageLayout?): Int {
        if (layout == null || !needsLayout(from, to)) return page
        val clamped = page.coerceIn(0, layout.pageCount - 1)
        return if (to.isSourceOrder) layout.sourceIndexOf(clamped) else layout.displayIndexOf(clamped)
    }

    private val PdfViewerVersion.isSourceOrder: Boolean get() = this == PdfViewerVersion.ORIGINAL
}
