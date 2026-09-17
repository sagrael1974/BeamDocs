package com.rafaelpaula.beamdocs.ocr.data

import android.graphics.RectF
import android.graphics.pdf.content.PdfPageTextContent
import androidx.annotation.RequiresApi
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrBox
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutContract
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedPageGeometry
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextBlock
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextLine

/** One fragment of a PDF's own text layer, with the bounds the platform reported for it, if any. */
internal data class NativeTextFragment(
    val text: String,
    val bounds: CanonicalOcrBox?
)

/**
 * One page of a PDF's own text layer, as the extraction contract describes it. Each fragment the
 * platform returned becomes one block, in the order it was returned.
 *
 * **Geometry.** The platform reports bounds per fragment, and often reports none at all
 * (`OcrNativeTextShapeInstrumentedTest`). A fragment's bounds are the bounds of the whole fragment,
 * so they become a line's bounds only when that fragment holds exactly one line. A multi-line
 * fragment keeps its block bounds and leaves its lines without any, because placing every line of
 * it at the block's height would invent a layout the platform never reported. A page where nothing
 * had bounds reports no geometry at all, and its blocks keep source order.
 */
internal object NativePdfPageTextMapper {

    fun toPageText(
        fragments: List<NativeTextFragment>,
        pageIndex: Int,
        pageWidth: Int,
        pageHeight: Int
    ): OcrNativePageText {
        val readable = fragments.mapNotNull { fragment ->
            fragment.text.trim()
                .takeIf(String::isNotBlank)
                ?.let { fragment.copy(text = it) }
        }

        val blocks = readable.mapIndexedNotNull { blockIndex, fragment ->
            val lineTexts = fragment.text
                .lines()
                .map { it.trim() }
                .filter { it.isNotBlank() }
            if (lineTexts.isEmpty()) return@mapIndexedNotNull null

            val singleLineBounds = fragment.bounds.takeIf { lineTexts.size == 1 }
            OcrExtractedTextBlock(
                pageIndex = pageIndex,
                blockIndex = blockIndex,
                lines = lineTexts.mapIndexed { lineIndex, lineText ->
                    OcrExtractedTextLine(
                        text = lineText,
                        pageIndex = pageIndex,
                        blockIndex = blockIndex,
                        lineIndex = lineIndex,
                        bounds = singleLineBounds
                    )
                },
                bounds = fragment.bounds
            )
        }

        return OcrNativePageText(
            text = readable.joinToString(separator = "\n") { it.text }.trim(),
            blocks = blocks,
            geometry = if (blocks.any { it.bounds != null }) {
                OcrExtractedPageGeometry(
                    pageIndex = pageIndex,
                    width = pageWidth,
                    height = pageHeight,
                    coordUnit = CanonicalOcrLayoutContract.COORD_UNIT_PDF_POINTS
                )
            } else {
                null
            }
        )
    }
}

/**
 * The platform's text contents as fragments. This is the only place that touches the PDF text
 * classes, so the mapping policy above stays testable off a device.
 */
@RequiresApi(NATIVE_PDF_TEXT_API)
internal fun List<PdfPageTextContent>.toNativeTextFragments(): List<NativeTextFragment> =
    map { content -> NativeTextFragment(text = content.text, bounds = content.bounds.union()) }

private fun List<RectF>.union(): CanonicalOcrBox? {
    if (isEmpty()) return null
    var left = first().left
    var top = first().top
    var right = first().right
    var bottom = first().bottom
    forEach { rect ->
        left = minOf(left, rect.left)
        top = minOf(top, rect.top)
        right = maxOf(right, rect.right)
        bottom = maxOf(bottom, rect.bottom)
    }
    return CanonicalOcrBox(left = left, top = top, right = right, bottom = bottom)
}

/** `PdfRenderer.Page.getTextContents` and its bounds exist from this API level. */
internal const val NATIVE_PDF_TEXT_API = 35
