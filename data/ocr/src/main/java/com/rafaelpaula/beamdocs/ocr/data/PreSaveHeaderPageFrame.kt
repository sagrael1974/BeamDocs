package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrBox
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutContract
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrPoint
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedPageGeometry
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextBlock
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrPageCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrPageOutcome
import kotlin.math.roundToInt

/**
 * Places what ML Kit read on the rendered header crop back onto the page it was cut from.
 *
 * ML Kit reports boxes in the pixels of the crop bitmap, while the analysis reads every position
 * as a fraction of the page. Recording the crop's own size as the page would put a title at the
 * bottom of the crop - 40 % down the page - at the bottom of the page, where body-text rules
 * refuse it. Here the page keeps its real size in the crop's pixel scale ([RenderSpec.scale]) and
 * every box and corner is shifted by the crop's origin on the page.
 *
 * The result describes only the first page, the one the header is cut from.
 */
internal object PreSaveHeaderPageFrame {

    fun extraction(
        text: String,
        cropBlocks: List<OcrExtractedTextBlock>,
        spec: PreSaveHeaderRenderPolicy.RenderSpec,
        pageWidth: Int,
        pageHeight: Int
    ): OcrExtractionResult {
        val scale = spec.scale
        val dx = spec.sourceClip.left * scale
        val dy = spec.sourceClip.top * scale
        val blocks = cropBlocks.map { block ->
            block.copy(
                bounds = block.bounds?.shifted(dx, dy),
                corners = block.corners.map { it.shifted(dx, dy) },
                lines = block.lines.map { line ->
                    line.copy(
                        bounds = line.bounds?.shifted(dx, dy),
                        corners = line.corners.map { it.shifted(dx, dy) }
                    )
                }
            )
        }
        val outcome = if (text.isBlank()) OcrPageOutcome.OCR_NO_TEXT else OcrPageOutcome.OCR_TEXT
        return OcrExtractionResult(
            text = text,
            coverage = OcrExtractionCoverage(
                totalPages = 1,
                pages = listOf(OcrPageCoverage(pageIndex = PAGE_INDEX, outcome = outcome))
            ),
            blocks = blocks,
            pageGeometry = listOf(
                OcrExtractedPageGeometry(
                    pageIndex = PAGE_INDEX,
                    width = (pageWidth * scale).roundToInt().coerceAtLeast(1),
                    height = (pageHeight * scale).roundToInt().coerceAtLeast(1),
                    coordUnit = CanonicalOcrLayoutContract.COORD_UNIT_BITMAP_PIXELS
                )
            )
        )
    }

    const val PAGE_INDEX = 0

    private fun CanonicalOcrBox.shifted(dx: Float, dy: Float) =
        CanonicalOcrBox(left = left + dx, top = top + dy, right = right + dx, bottom = bottom + dy)

    private fun CanonicalOcrPoint.shifted(dx: Float, dy: Float) = CanonicalOcrPoint(x = x + dx, y = y + dy)
}
