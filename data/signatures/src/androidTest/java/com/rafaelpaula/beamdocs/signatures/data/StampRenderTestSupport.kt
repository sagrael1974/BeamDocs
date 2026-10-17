package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import org.junit.Assert.assertTrue
import java.io.File
import kotlin.math.abs

/** Render-and-measure helpers shared by the signed-copy androidTests. */
internal const val RENDER_WIDTH = 800

internal fun assertNear(label: String, expected: Float, actual: Float, tolerance: Float) {
    assertTrue(
        "$label: expected $expected ± $tolerance px, got $actual",
        abs(expected - actual) <= tolerance
    )
}

/** Renders [pageIndex] of [pdf] on white, [RENDER_WIDTH] pixels wide, as a reader would show it. */
internal fun renderPage(pdf: File, pageIndex: Int): Bitmap =
    ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
        PdfRenderer(pfd).use { renderer ->
            renderer.openPage(pageIndex).use { page ->
                val width = RENDER_WIDTH
                val height = (width.toFloat() * page.height / page.width).toInt()
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                }
            }
        }
    }

internal class Bounds(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** The bounding box of every pixel whose RGB matches [match], or null when none does. */
internal fun Bitmap.boundsOf(match: (Int, Int, Int) -> Boolean): Bounds? {
    val pixels = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }
    var left = width
    var top = height
    var right = -1
    var bottom = -1
    for (y in 0 until height) {
        for (x in 0 until width) {
            val pixel = pixels[y * width + x]
            if (match(Color.red(pixel), Color.green(pixel), Color.blue(pixel))) {
                if (x < left) left = x
                if (x > right) right = x
                if (y < top) top = y
                if (y > bottom) bottom = y
            }
        }
    }
    if (right < 0) return null
    return Bounds(left.toFloat(), top.toFloat(), right + 1f, bottom + 1f)
}

internal fun writeBlankPdf(
    target: File,
    size: PDRectangle,
    pageCount: Int,
    rotation: Int = 0,
    encrypted: Boolean = false
) {
    PDDocument().use { document ->
        repeat(pageCount) {
            document.addPage(PDPage(size).apply { this.rotation = rotation })
        }
        if (encrypted) {
            // Empty user password: every reader opens it, but PDFBox reports it as encrypted.
            val policy = StandardProtectionPolicy("owner-only", "", AccessPermission())
            policy.encryptionKeyLength = 128
            document.protect(policy)
        }
        document.save(target)
    }
}
