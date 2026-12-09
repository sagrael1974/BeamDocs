package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import org.junit.Assert.assertTrue

/**
 * Pixel helpers of the S3-B3a1 card tests (folder tone of the tray and the badge). Synthetic content
 * only; colours are compared per channel with a small tolerance, because the capture is an sRGB
 * bitmap of the composed card.
 */
internal object FolderTonePixels {

    fun close(a: Color, b: Color, tolerance: Int): Boolean {
        val x = a.toArgb()
        val y = b.toArgb()
        return listOf(16, 8, 0).all { abs((x shr it and 0xFF) - (y shr it and 0xFF)) <= tolerance }
    }

    fun hex(c: Color): String = "#%06X".format(c.toArgb() and 0xFFFFFF)

    fun pixel(image: Bitmap, x: Float, y: Float): Color = Color(image.getPixel(x.toInt(), y.toInt()))

    fun assertPixel(label: String, expected: Color, image: Bitmap, x: Float, y: Float, tolerance: Int = 2) {
        val actual = pixel(image, x, y)
        assertTrue(
            "$label at (${x.toInt()}, ${y.toInt()}): ${hex(actual)} expected ${hex(expected)} (+-$tolerance)",
            close(actual, expected, tolerance)
        )
    }

    /** Whether any pixel of [region] is within [tolerance] of [colour]: text ink of a known colour. */
    fun anyPixel(image: Bitmap, region: Rect, colour: Color, tolerance: Int): Boolean {
        for (y in region.top.toInt() until region.bottom.toInt()) for (x in region.left.toInt() until region.right.toInt()) {
            if (x in 0 until image.width && y in 0 until image.height && close(Color(image.getPixel(x, y)), colour, tolerance)) {
                return true
            }
        }
        return false
    }

    /**
     * The box of pixels in [tray] that differ from [fill], outside the tray's rounded corners of
     * [radiusPx]: the page preview. Two pixels in from the tray's edge and three inside the arc,
     * where the anti-aliased boundary lies.
     */
    fun pageBox(image: Bitmap, tray: Rect, fill: Color, radiusPx: Float): Rect {
        var left = Float.MAX_VALUE
        var top = Float.MAX_VALUE
        var right = 0f
        var bottom = 0f
        for (y in tray.top.toInt() + 2 until tray.bottom.toInt() - 2) for (x in tray.left.toInt() + 2 until tray.right.toInt() - 2) {
            val dx = maxOf(tray.left + radiusPx - x, x - (tray.right - radiusPx), 0f)
            val dy = maxOf(tray.top + radiusPx - y, y - (tray.bottom - radiusPx), 0f)
            val inner = radiusPx - 3f
            if (dx * dx + dy * dy > inner * inner) continue
            if (!close(Color(image.getPixel(x, y)), fill, 3)) {
                left = minOf(left, x.toFloat()); right = maxOf(right, x + 1f)
                top = minOf(top, y.toFloat()); bottom = maxOf(bottom, y + 1f)
            }
        }
        return Rect(left, top, right, bottom)
    }
}
