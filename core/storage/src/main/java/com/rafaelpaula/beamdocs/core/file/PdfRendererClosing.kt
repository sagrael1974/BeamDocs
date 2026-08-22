package com.rafaelpaula.beamdocs.core.file

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer

/**
 * Scoped closing for [PdfRenderer] and [PdfRenderer.Page].
 *
 * Both types only became [AutoCloseable] on API 35, so every call site used to carry its own
 * `try { } finally { close() }` wrapper. They hold file descriptors: leaking one keeps the
 * underlying PDF descriptor open until the process dies, so the close must never be optional.
 *
 * Named `usePdfRenderer` / `usePage` rather than `use` so they cannot silently shadow (or be
 * shadowed by) `kotlin.io.use` once the platform types become closeable on newer API levels.
 */
inline fun <T> PdfRenderer.usePdfRenderer(block: (PdfRenderer) -> T): T {
    return try {
        block(this)
    } finally {
        close()
    }
}

/** @see usePdfRenderer */
inline fun <T> PdfRenderer.Page.usePage(block: (PdfRenderer.Page) -> T): T {
    return try {
        block(this)
    } finally {
        close()
    }
}

/**
 * Renders this page into a white-backed ARGB_8888 bitmap scaled to [targetWidth], keeping the
 * page aspect ratio and never exceeding [maxPixels] total pixels.
 *
 * The caller owns the returned bitmap and must recycle it. The default [maxPixels] applies no
 * cap; pass the purpose-specific limit from [PdfProcessingPolicy] where one exists.
 */
fun PdfRenderer.Page.renderPageBitmap(
    targetWidth: Int,
    maxPixels: Long = Long.MAX_VALUE,
    renderMode: Int = PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
): Bitmap {
    val size = PdfProcessingPolicy.calculateBoundedBitmapSize(
        pageWidth = width,
        pageHeight = height,
        targetWidth = targetWidth,
        maxPixels = maxPixels
    )
    val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
    bitmap.eraseColor(Color.WHITE)
    render(bitmap, null, null, renderMode)
    return bitmap
}
