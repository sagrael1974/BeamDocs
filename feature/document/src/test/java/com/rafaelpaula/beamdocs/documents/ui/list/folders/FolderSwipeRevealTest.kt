package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderRevealOpenThresholdFraction
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.folderRevealContentAlpha
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.folderRevealDragOffset
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.folderRevealProgress
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.folderRevealSettledOffset
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.shouldOpenFolderReveal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The drag arithmetic that decides whether a folder row exposes its options surface. */
class FolderSwipeRevealTest {

    private val revealWidthPx = 200f

    @Test
    fun `progress spans closed to fully open`() {
        assertEquals(0f, folderRevealProgress(0f, revealWidthPx), 0.0001f)
        assertEquals(0.5f, folderRevealProgress(-100f, revealWidthPx), 0.0001f)
        assertEquals(1f, folderRevealProgress(-200f, revealWidthPx), 0.0001f)
    }

    @Test
    fun `progress clamps beyond both ends`() {
        assertEquals(0f, folderRevealProgress(50f, revealWidthPx), 0.0001f)
        assertEquals(1f, folderRevealProgress(-400f, revealWidthPx), 0.0001f)
    }

    @Test
    fun `progress stays closed without a measured reveal width`() {
        assertEquals(0f, folderRevealProgress(-100f, 0f), 0.0001f)
    }

    @Test
    fun `drag offset clamps to the reveal bounds`() {
        assertEquals(-30f, folderRevealDragOffset(0f, -30f, revealWidthPx), 0.0001f)
        assertEquals(-200f, folderRevealDragOffset(-190f, -50f, revealWidthPx), 0.0001f)
        assertEquals(0f, folderRevealDragOffset(-10f, 40f, revealWidthPx), 0.0001f)
    }

    @Test
    fun `a drag past the threshold settles open and a shorter one snaps back`() {
        val threshold = -revealWidthPx * FolderRevealOpenThresholdFraction
        assertTrue(shouldOpenFolderReveal(threshold, revealWidthPx))
        assertTrue(shouldOpenFolderReveal(threshold - 1f, revealWidthPx))
        assertFalse(shouldOpenFolderReveal(threshold + 1f, revealWidthPx))
        assertFalse(shouldOpenFolderReveal(0f, revealWidthPx))
    }

    @Test
    fun `settled offset follows the open state`() {
        assertEquals(-revealWidthPx, folderRevealSettledOffset(true, revealWidthPx), 0.0001f)
        assertEquals(0f, folderRevealSettledOffset(false, revealWidthPx), 0.0001f)
    }

    @Test
    fun `revealed content stays invisible while the row is barely open`() {
        assertEquals(0f, folderRevealContentAlpha(0f), 0.0001f)
        assertEquals(0f, folderRevealContentAlpha(0.10f), 0.0001f)
        assertTrue(folderRevealContentAlpha(0.5f) > 0f)
        assertEquals(1f, folderRevealContentAlpha(1f), 0.0001f)
    }
}
