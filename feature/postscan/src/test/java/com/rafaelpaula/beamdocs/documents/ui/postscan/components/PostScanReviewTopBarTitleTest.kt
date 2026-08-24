package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import org.junit.Assert.assertEquals
import org.junit.Test

class PostScanReviewTopBarTitleTest {

    @Test
    fun `uses the pre-save recognized name when no full OCR suggestion exists`() {
        assertEquals(
            "TARGOBANK AG Bank 2025-04-15",
            postScanReviewTopBarTitle(
                fullOcrSuggestedName = null,
                preSaveHeaderSuggestedName = "TARGOBANK AG Bank 2025-04-15"
            )
        )
    }

    @Test
    fun `uses the full OCR name when it supersedes the pre-save result`() {
        assertEquals(
            "Invoice 2026-08-24",
            postScanReviewTopBarTitle(
                fullOcrSuggestedName = "Invoice 2026-08-24",
                preSaveHeaderSuggestedName = "Invoice 2026-08-23"
            )
        )
    }

    @Test
    fun `returns null when no usable recognized name exists`() {
        assertEquals(
            null,
            postScanReviewTopBarTitle(
                fullOcrSuggestedName = "  ",
                preSaveHeaderSuggestedName = null
            )
        )
    }

    @Test
    fun `falls back to the pre-save name when the full OCR name is blank`() {
        assertEquals(
            "TARGOBANK AG Bank 2025-04-15",
            postScanReviewTopBarTitle(
                fullOcrSuggestedName = "  ",
                preSaveHeaderSuggestedName = "TARGOBANK AG Bank 2025-04-15"
            )
        )
    }
}
