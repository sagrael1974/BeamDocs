package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import org.junit.Assert.assertEquals
import org.junit.Test

class PostScanReviewTopBarTitleTest {

    @Test
    fun `uses the pre-save recognized name when no full OCR suggestion exists`() {
        assertEquals(
            "TARGOBANK AG Bank 2025-04-15",
            postScanReviewTopBarTitle(
                draftName = null,
                draftNameWasExplicitlySelected = false,
                baselineName = "Scan 2025-04-15",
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
                draftName = null,
                draftNameWasExplicitlySelected = false,
                baselineName = "Scan 2026-08-24",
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
                draftName = null,
                draftNameWasExplicitlySelected = false,
                baselineName = "Scan 2026-08-24",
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
                draftName = null,
                draftNameWasExplicitlySelected = false,
                baselineName = "Scan 2025-04-15",
                fullOcrSuggestedName = "  ",
                preSaveHeaderSuggestedName = "TARGOBANK AG Bank 2025-04-15"
            )
        )
    }

    @Test
    fun `uses an accepted or edited draft name before OCR suggestions`() {
        assertEquals(
            "Accepted document name",
            postScanReviewTopBarTitle(
                draftName = "Accepted document name",
                draftNameWasExplicitlySelected = true,
                baselineName = "Scan 2025-04-15",
                fullOcrSuggestedName = "Recognized document name",
                preSaveHeaderSuggestedName = "Header document name"
            )
        )
    }

    @Test
    fun `does not treat the untouched baseline as a recognized title`() {
        assertEquals(
            "Header document name",
            postScanReviewTopBarTitle(
                draftName = "Scan 2025-04-15",
                draftNameWasExplicitlySelected = false,
                baselineName = "Scan 2025-04-15",
                fullOcrSuggestedName = null,
                preSaveHeaderSuggestedName = "Header document name"
            )
        )
    }

    @Test
    fun `keeps a user selected baseline name over a recognized suggestion`() {
        assertEquals(
            "Scan 2025-04-15",
            postScanReviewTopBarTitle(
                draftName = "Scan 2025-04-15",
                draftNameWasExplicitlySelected = true,
                baselineName = "Scan 2025-04-15",
                fullOcrSuggestedName = "Recognized document name",
                preSaveHeaderSuggestedName = "Header document name"
            )
        )
    }
}
