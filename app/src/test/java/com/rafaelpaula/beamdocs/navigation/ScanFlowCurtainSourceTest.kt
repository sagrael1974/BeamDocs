package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewSource
import org.junit.Assert.assertEquals
import org.junit.Test

/** P2-AC10 (F20): the curtain titles itself by the flow the shell is preparing, never by a guess. */
class ScanFlowCurtainSourceTest {

    @Test
    fun theCurtainFollowsTheShellsPreparingSource() {
        assertEquals(PostScanReviewSource.Scan, PreparingReviewSource.Scan.toReviewSource())
        assertEquals(PostScanReviewSource.Import, PreparingReviewSource.Import.toReviewSource())
        assertEquals(PostScanReviewSource.Unknown, (null as PreparingReviewSource?).toReviewSource())
    }
}
