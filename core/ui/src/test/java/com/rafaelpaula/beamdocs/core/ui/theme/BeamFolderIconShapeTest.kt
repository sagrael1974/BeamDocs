package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * G3 of S3-B3a2, JVM half: the public folder icon shape is the 29 % shape of `RedesignBShape.kt`
 * (`RedesignBShapeGeometryTest` holds that shape itself), and no other production file writes the
 * 29 % corner, so the accessor and `BeamFolderSquircle` stay the only way to it.
 */
class BeamFolderIconShapeTest {

    @Test
    fun theAccessorIsTheRedesignBFolderIconShape() {
        assertSame(RedesignBFolderIconShape, BeamFolderIconShape)
    }

    @Test
    fun theAccessorsCornersAreTwentyNinePercentOfTheSide() {
        listOf(36f, 64f, 94.5f, 168f).forEach { side ->
            val outline = BeamFolderIconShape.createOutline(Size(side, side), LayoutDirection.Ltr, Density(1f))
            assertTrue("side $side: $outline", outline is Outline.Rounded)
            val r = (outline as Outline.Rounded).roundRect
            listOf(r.topLeftCornerRadius, r.topRightCornerRadius, r.bottomLeftCornerRadius, r.bottomRightCornerRadius).forEach {
                assertEquals("side $side", 0.29f * side, it.x, 1e-3f)
                assertEquals("side $side", 0.29f * side, it.y, 1e-3f)
            }
        }
    }

    @Test
    fun noOtherProductionFileWritesTheTwentyNinePercentCorner() {
        val root = findProjectRoot()
        val violations = productionSourceFiles(root)
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .filter { it != SHAPE_OWNER }
            .filter { path -> TWENTY_NINE_PERCENT.containsMatchIn(File(root, path).readText()) }
        assertTrue("production files that write the 29 % folder corner instead of BeamFolderIconShape: $violations", violations.isEmpty())
    }

    private companion object {
        const val SHAPE_OWNER = "core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/RedesignBShape.kt"
        val TWENTY_NINE_PERCENT = Regex("""percent\s*=\s*29\b|(RoundedCornerShape|CornerSize)\(\s*29\s*\)|(?<![\d.])0?\.29[fF]\b""")
    }
}
