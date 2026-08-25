package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import org.junit.Assert.assertEquals
import org.junit.Test

class PostScanReviewTopBarTitleTest {

    @Test
    fun `shows the document name while nothing has been applied`() {
        assertEquals(
            "Scan 2025-04-15",
            postScanReviewTopBarTitle(
                draftName = "Scan 2025-04-15",
                baselineName = "Scan 2025-04-15"
            )
        )
    }

    @Test
    fun `shows the applied name once the draft carries it`() {
        assertEquals(
            "TARGOBANK AG Bank 2025-04-15",
            postScanReviewTopBarTitle(
                draftName = "TARGOBANK AG Bank 2025-04-15",
                baselineName = "Scan 2025-04-15"
            )
        )
    }

    @Test
    fun `falls back to the baseline before the draft is reported`() {
        assertEquals(
            "Scan 2026-08-24",
            postScanReviewTopBarTitle(
                draftName = null,
                baselineName = "Scan 2026-08-24"
            )
        )
    }

    @Test
    fun `treats a blank draft as no title rather than an empty one`() {
        assertEquals(
            "Scan 2026-08-24",
            postScanReviewTopBarTitle(
                draftName = "   ",
                baselineName = "Scan 2026-08-24"
            )
        )
    }

    @Test
    fun `returns null when there is no name at all`() {
        assertEquals(
            null,
            postScanReviewTopBarTitle(
                draftName = null,
                baselineName = null
            )
        )
    }
}
