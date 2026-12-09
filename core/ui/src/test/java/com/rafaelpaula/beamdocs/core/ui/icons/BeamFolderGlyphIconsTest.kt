package com.rafaelpaula.beamdocs.core.ui.icons

import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorNode
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The ten folder-topic glyphs of S3-B3a2 are in the house style of `BeamIcons.Folder`: 24 dp on the
 * 24 grid, outline only, the folder glyph's stroke width, round caps and joins, every path non-empty;
 * and each is its own vector.
 */
class BeamFolderGlyphIconsTest {

    private val glyphs: Map<String, ImageVector> = mapOf(
        "Receipt" to BeamIcons.Receipt,
        "Contract" to BeamIcons.Contract,
        "Percent" to BeamIcons.Percent,
        "Heart" to BeamIcons.Heart,
        "Wallet" to BeamIcons.Wallet,
        "Umbrella" to BeamIcons.Umbrella,
        "Envelope" to BeamIcons.Envelope,
        "Car" to BeamIcons.Car,
        "Briefcase" to BeamIcons.Briefcase,
        "ShieldCheck" to BeamIcons.ShieldCheck
    )

    @Test
    fun everyGlyphIsAnOutlineOnTheTwentyFourGridWithTheFolderStroke() {
        val folderStroke = paths(BeamIcons.Folder.root).first().strokeLineWidth
        glyphs.forEach { (name, vector) ->
            assertEquals(name, 24.dp, vector.defaultWidth)
            assertEquals(name, 24.dp, vector.defaultHeight)
            assertEquals(name, 24f, vector.viewportWidth)
            assertEquals(name, 24f, vector.viewportHeight)
            val paths = paths(vector.root)
            assertTrue("$name has no path", paths.isNotEmpty())
            paths.forEach { path ->
                assertNull("$name is filled", path.fill)
                assertTrue("$name has no stroke", path.stroke != null)
                assertEquals("$name stroke", folderStroke, path.strokeLineWidth)
                assertEquals("$name cap", StrokeCap.Round, path.strokeLineCap)
                assertEquals("$name join", StrokeJoin.Round, path.strokeLineJoin)
                assertTrue("$name has an empty path", path.pathData.isNotEmpty())
            }
        }
    }

    @Test
    fun theTenGlyphsAreTenDistinctVectorsBesideTheExistingOnes() {
        val all = glyphs.values + listOf(BeamIcons.Folder, BeamIcons.Archive, BeamIcons.Edit, BeamIcons.Home)
        assertEquals(14, all.map { it.name }.toSet().size)
        assertEquals(14, all.toSet().size)
    }

    private fun paths(node: VectorNode): List<VectorPath> = when (node) {
        is VectorGroup -> node.flatMap(::paths)
        is VectorPath -> listOf(node)
        else -> emptyList()
    }
}
