package com.rafaelpaula.beamdocs.core.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorNode
import androidx.compose.ui.graphics.vector.VectorPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * S3-B2c: the selected Dokumenty and Terminy tabs draw the same outline as their unselected glyph at
 * the 2.0 stroke; the plain glyphs keep 1.8 for every other user.
 */
class BeamActiveTabIconsTest {

    @Test
    fun documentActiveIsTheDocumentOutlineAtTwoPointZero() = assertActiveTwin(BeamIcons.Document, BeamIcons.DocumentActive)

    @Test
    fun dueDateActiveIsTheDueDateOutlineAtTwoPointZero() = assertActiveTwin(BeamIcons.DueDate, BeamIcons.DueDateActive)

    private fun assertActiveTwin(plain: ImageVector, active: ImageVector) {
        val plainPaths = paths(plain.root)
        val activePaths = paths(active.root)
        assertTrue(plainPaths.isNotEmpty())
        assertEquals(plainPaths.size, activePaths.size)
        plainPaths.zip(activePaths).forEach { (p, a) ->
            assertEquals(p.pathData, a.pathData)
            assertEquals(1.8f, p.strokeLineWidth)
            assertEquals(2.0f, a.strokeLineWidth)
            assertNull(a.fill)
            assertEquals(p.strokeLineCap, a.strokeLineCap)
            assertEquals(p.strokeLineJoin, a.strokeLineJoin)
        }
        assertEquals(plain.viewportWidth, active.viewportWidth)
        assertEquals(plain.viewportHeight, active.viewportHeight)
    }

    private fun paths(node: VectorNode): List<VectorPath> = when (node) {
        is VectorGroup -> node.flatMap(::paths)
        is VectorPath -> listOf(node)
        else -> emptyList()
    }
}
