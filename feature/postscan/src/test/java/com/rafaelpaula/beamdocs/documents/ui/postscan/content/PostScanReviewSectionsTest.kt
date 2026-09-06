package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartStripRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The review's reading order.
 *
 * Post-scan used to swap the name and folder rows out for the Smart strip while
 * a proposal was pending, so the two values Save would actually commit were
 * invisible until the reviewer opened a sheet. These cases pin the correction:
 * the values are unconditional and the proposal follows them.
 */
class PostScanReviewSectionsTest {

    @Test
    fun `a pending proposal never replaces the values save writes`() {
        val sections = postScanReviewSections(
            stripRole = PostScanSmartStripRole.Smart,
            isImported = false
        )

        assertTrue(
            "A pending Smart proposal must not hide the name and folder: $sections",
            sections.contains(PostScanReviewSection.Values)
        )
        assertTrue(
            "The proposal is a review below the values, never above them: $sections",
            sections.indexOf(PostScanReviewSection.Values) <
                sections.indexOf(PostScanReviewSection.SmartReview)
        )
    }

    @Test
    fun `without a proposal the review is preview and values`() {
        val sections = postScanReviewSections(
            stripRole = PostScanSmartStripRole.Hidden,
            isImported = false
        )

        assertEquals(
            listOf(PostScanReviewSection.Preview, PostScanReviewSection.Values),
            sections
        )
    }

    @Test
    fun `the import notice stays last on an imported document`() {
        val sections = postScanReviewSections(
            stripRole = PostScanSmartStripRole.Smart,
            isImported = true
        )

        assertEquals(
            listOf(
                PostScanReviewSection.Preview,
                PostScanReviewSection.Values,
                PostScanReviewSection.SmartReview,
                PostScanReviewSection.ImportNotice
            ),
            sections
        )
    }

    @Test
    fun `a scan carries no import notice`() {
        val sections = postScanReviewSections(
            stripRole = PostScanSmartStripRole.Hidden,
            isImported = false
        )

        assertTrue(
            "Only an import mentions the untouched original: $sections",
            !sections.contains(PostScanReviewSection.ImportNotice)
        )
    }
}
