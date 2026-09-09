package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The handover between the confirmation screen and the finished review.
 *
 * The curtain may only show a consistent triple: the image of page N, the counter that says N of M,
 * and a review that opens its pager on N. These tests pin the two halves the JVM can see - which
 * page is chosen, and what the curtain and the review are then told. A rendered page cannot be
 * built here (`Bitmap` is a stubbed platform class), so the surface state is exercised with the
 * slot passed in rather than with a real image.
 */
class PostScanHandoffPreviewTest {

    /** 1. The visible, settled page is the one that is frozen - image and counter together. */
    @Test
    fun `the curtain shows the page the user was on, out of the document's count`() {
        val curtain = postScanHandoffViewerState(
            pageIndex = 2,
            pageCount = 5,
            slot = PdfViewerPageSlot.Loading
        )

        assertEquals(2, curtain.visiblePage)
        assertEquals(5, curtain.pageCount)
        assertEquals(setOf(2), curtain.slots.keys)
    }

    /** 2. The review opens on that same page, clamped to the document that was actually saved. */
    @Test
    fun `the finished review opens on the handed page`() {
        assertEquals(2, postScanInitialPreviewPage(handedPage = 2, documentPageCount = 5))
    }

    @Test
    fun `a handed page beyond the saved document is clamped to its last page`() {
        assertEquals(2, postScanInitialPreviewPage(handedPage = 7, documentPageCount = 3))
        assertEquals(0, postScanInitialPreviewPage(handedPage = 4, documentPageCount = 0))
    }

    /** 3. The target page is not ready yet - and page one is not a substitute for it. */
    @Test
    fun `no page is frozen while the visible one has not rendered`() {
        val state = PdfViewerUiState(
            pageCount = 5,
            visiblePage = 2,
            slots = mapOf(2 to PdfViewerPageSlot.Loading)
        )

        assertNull(state.handoffPageIndex())
    }

    @Test
    fun `a rendered first page is not offered in place of the visible one`() {
        val state = PdfViewerUiState(
            pageCount = 5,
            visiblePage = 2,
            // Page one settled long ago; the user has since paged away from it.
            slots = mapOf(
                0 to PdfViewerPageSlot.Error(PdfViewerPageRenderError.RENDER_FAILED),
                2 to PdfViewerPageSlot.Loading
            )
        )

        assertNull(state.handoffPageIndex())
        assertNull(state.renderedBitmap(2))
    }

    /** A failed page is an answer for the surface, but it is not an image to freeze. */
    @Test
    fun `a failed page is not frozen either`() {
        val state = PdfViewerUiState(
            pageCount = 3,
            visiblePage = 1,
            slots = mapOf(1 to PdfViewerPageSlot.Error(PdfViewerPageRenderError.RENDER_FAILED))
        )

        assertNull(state.handoffPageIndex())
    }

    /** The curtain never claims a page the document does not have. */
    @Test
    fun `the curtain clamps its page to the count it was given`() {
        val curtain = postScanHandoffViewerState(
            pageIndex = 9,
            pageCount = 2,
            slot = PdfViewerPageSlot.Loading
        )

        assertEquals(1, curtain.visiblePage)
        assertEquals(setOf(1), curtain.slots.keys)
    }
}
