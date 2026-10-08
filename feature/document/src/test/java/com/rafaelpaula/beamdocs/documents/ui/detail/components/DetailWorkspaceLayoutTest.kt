package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * When Detail moves its dock beside the page, and how wide that column is. The
 * window sizes are real phones: A065 is 411 x 919 dp, and a 360 dp phone lies at
 * 640 x 360 dp.
 */
class DetailWorkspaceLayoutTest {

    @Test
    fun `a phone in portrait keeps the stacked layout at every text scale`() {
        listOf(1f, 1.3f, 2f).forEach { fontScale ->
            assertEquals(
                "portrait at $fontScale",
                DetailWorkspaceLayout.Stacked,
                detailWorkspaceLayoutFor(411.dp, 919.dp, fontScale)
            )
        }
    }

    @Test
    fun `a phone in landscape moves the dock beside the page`() {
        val layout = detailWorkspaceLayoutFor(919.dp, 411.dp, 1f)

        assertEquals(DetailWorkspaceArrangement.SideBySide, layout.arrangement)
        assertEquals(BeamUi.sidePanePreferredWidth, layout.sideColumnWidth)
    }

    @Test
    fun `portrait never searches for a side column width`() {
        val layout = detailWorkspaceLayoutFor(411.dp, 919.dp, 2f) {
            error("Portrait must not search rail widths")
        }

        assertEquals(DetailWorkspaceLayout.Stacked, layout)
    }

    @Test
    fun `a window too narrow for two panes stays stacked even when it is short`() {
        assertEquals(
            DetailWorkspaceLayout.Stacked,
            detailWorkspaceLayoutFor(BeamUi.mediumWidthBreakpoint - 1.dp, 360.dp, 1f)
        )
    }

    @Test
    fun `a window of medium height stays stacked even when it is wide`() {
        assertEquals(
            DetailWorkspaceLayout.Stacked,
            detailWorkspaceLayoutFor(1280.dp, BeamUi.compactHeightBreakpoint, 1f)
        )
    }

    @Test
    fun `the column widens with the text scale`() {
        val widths = listOf(1f, 1.3f, 1.5f).map { fontScale ->
            detailWorkspaceLayoutFor(2000.dp, 411.dp, fontScale).sideColumnWidth
        }

        assertTrue("widths $widths", widths.zipWithNext().all { (smaller, larger) -> larger > smaller })
    }

    @Test
    fun `a text scale below one never narrows the column`() {
        assertEquals(
            BeamUi.sidePanePreferredWidth,
            detailWorkspaceLayoutFor(919.dp, 411.dp, 0.85f).sideColumnWidth
        )
    }

    @Test
    fun `the page always keeps at least half the window`() {
        listOf(640.dp, 919.dp).forEach { windowWidth ->
            listOf(1f, 2f).forEach { fontScale ->
                val column = detailWorkspaceLayoutFor(windowWidth, 360.dp, fontScale).sideColumnWidth
                assertTrue("$windowWidth at $fontScale gave $column", column <= windowWidth / 2)
            }
        }
        assertEquals(459.5.dp, detailWorkspaceLayoutFor(919.dp, 411.dp, 2f).sideColumnWidth)
    }

    @Test
    fun `stacked has no column width`() {
        assertEquals(Dp.Unspecified, DetailWorkspaceLayout.Stacked.sideColumnWidth)
    }

    @Test
    fun `a rail that needs a second row widens the column to the first width holding one row`() {
        val layout = detailWorkspaceLayoutFor(919.dp, 411.dp, 1f) { column -> column >= 400.dp }

        assertEquals(400.dp, layout.sideColumnWidth)
    }

    @Test
    fun `a rail that cannot hold one row within half the window keeps the starting width`() {
        listOf<(Dp) -> Boolean>({ false }, { column -> column >= 500.dp }).forEach { fits ->
            assertEquals(
                BeamUi.sidePanePreferredWidth,
                detailWorkspaceLayoutFor(919.dp, 411.dp, 1f, fits).sideColumnWidth
            )
        }
    }

    @Test
    fun `the rail fit never pushes the column past half the window`() {
        val layout = detailWorkspaceLayoutFor(919.dp, 411.dp, 1f) { column -> column >= 459.dp }

        assertTrue("${layout.sideColumnWidth}", layout.sideColumnWidth <= 919.dp / 2)
    }
}
