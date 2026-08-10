package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The review page pill used to be built as a hardcoded, unlocalized `"1 / N"`.
 * It now formats `pdf_viewer_page_indicator` with a number derived from the page
 * the preview actually renders, so the two can never drift apart.
 */
class PostScanPreviewPageIndicatorTest {

    @Test
    fun `page number is derived from the rendered page index`() {
        assertEquals(PostScanPreviewPageIndex + 1, PostScanPreviewPageNumber)
    }

    @Test
    fun `page number is one-based`() {
        assertEquals(1, PostScanPreviewPageNumber)
    }
}
