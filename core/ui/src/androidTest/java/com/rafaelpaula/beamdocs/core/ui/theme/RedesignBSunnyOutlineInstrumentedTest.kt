package com.rafaelpaula.beamdocs.core.ui.theme

import android.graphics.PathIterator
import android.graphics.RectF
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Proof that `RedesignBSunnyShape` yields a closed outline (F4b AC5), in the 96x96 dp square and the
 * 120x80 dp field, on the emulator `BeamDocs_D1` (API 34, for `android.graphics.PathIterator`). The
 * JVM geometry test cannot see the `Path`, so a dropped `path.close()` is invisible there. Two tests,
 * each failing with its own message: the structure of the Android path, and a rasterised stroke of the
 * outline alone, large enough that the segment from the last point back to the first is 8 px or more.
 */
@SdkSuppress(minSdkVersion = 34)
@RunWith(AndroidJUnit4::class)
class RedesignBSunnyOutlineInstrumentedTest {
    private val density = Density(RedesignBTokenSheet.DENSITY)

    private fun outlinePath(size: Size) =
        (RedesignBSunnyShape.createOutline(size, LayoutDirection.Ltr, density) as Outline.Generic).path

    @Test
    fun theAndroidPathIsOneMoveThreeHundredFiftyNineLinesAndAClose() {
        listOf(96f to 96f, 120f to 80f).forEach { (widthDp, heightDp) ->
            val w = widthDp * density.density
            val h = heightDp * density.density
            val path = outlinePath(Size(w, h)).asAndroidPath()
            val verbs = mutableListOf<Int>()
            val iterator = path.pathIterator
            while (iterator.hasNext()) verbs += iterator.next().verb
            val where = "${widthDp.toInt()}x${heightDp.toInt()} dp"
            assertEquals("$where: one MOVE", 1, verbs.count { it == PathIterator.VERB_MOVE })
            assertEquals("$where: 359 LINE", 359, verbs.count { it == PathIterator.VERB_LINE })
            assertEquals("$where: the path must end with CLOSE, verbs end with ${verbs.takeLast(2)}", PathIterator.VERB_CLOSE, verbs.last())
            val bounds = RectF()
            path.computeBounds(bounds, true)
            val side = minOf(w, h)
            val expected = RectF((w - side) / 2f, (h - side) / 2f, (w + side) / 2f, (h + side) / 2f)
            listOf(bounds.left to expected.left, bounds.top to expected.top, bounds.right to expected.right, bounds.bottom to expected.bottom)
                .forEach { (actual, wanted) -> assertEquals("$where: path bounds $bounds, expected the centred square $expected", wanted, actual, 1f) }
        }
    }

    @Test
    fun aRasterisedOutlineCoversTheSegmentFromTheLastPointBackToTheFirst() {
        listOf(1200f to 1200f, 1800f to 1200f).forEach { (w, h) ->
            val size = Size(w, h)
            val points = RedesignBSunnyShape.outlinePoints(size)
            val last = points.last()
            val first = points.first()
            val chord = hypot(first.x - last.x, first.y - last.y)
            assertTrue("test scale: closing segment is only $chord px", chord >= 8f)
            val margin = 20
            val image = ImageBitmap(w.toInt() + 2 * margin, h.toInt() + 2 * margin)
            CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), Size(image.width.toFloat(), image.height.toFloat())) {
                translate(margin.toFloat(), margin.toFloat()) {
                    drawPath(outlinePath(size), Color.Black, style = Stroke(width = 6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
                }
            }
            val bitmap = image.asAndroidBitmap()
            fun alphaAt(x: Float, y: Float) = bitmap.getPixel((x + margin).toInt(), (y + margin).toInt()) ushr 24
            val where = "${w.toInt()}x${h.toInt()} px"
            val control = (points[100].x + points[101].x) / 2f to (points[100].y + points[101].y) / 2f
            assertTrue("$where: the stroke is not drawn at all (control segment 100-101 has alpha ${alphaAt(control.first, control.second)})", alphaAt(control.first, control.second) >= 128)
            val closing = alphaAt((last.x + first.x) / 2f, (last.y + first.y) / 2f)
            assertTrue("$where: the closing segment from point 359 to point 0 is not drawn (alpha $closing)", closing >= 128)
        }
    }
}
