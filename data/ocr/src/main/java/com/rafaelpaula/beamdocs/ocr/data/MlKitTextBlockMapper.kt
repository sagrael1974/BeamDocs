package com.rafaelpaula.beamdocs.ocr.data

import android.graphics.Point
import android.graphics.Rect
import com.google.mlkit.vision.text.Text
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrBox
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrPoint
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextBlock
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextLine

/**
 * What ML Kit recognized on one page, as the extraction contract describes it. Bounding boxes and
 * corner points are carried over as reported, and they are reported in the pixels of the bitmap
 * that was handed to recognition - which is why the caller records that bitmap's size as the page
 * geometry. Nothing is scaled or rotated here.
 *
 * A block or line without a box keeps none: the block's box is never used as a line's box, because
 * a block spanning several lines would then place every one of them at the same height.
 */
internal object MlKitTextBlockMapper {

    fun toExtractedBlocks(recognized: Text, pageIndex: Int): List<OcrExtractedTextBlock> =
        recognized.textBlocks.mapIndexedNotNull { blockIndex, block ->
            val lines = block.lines.mapIndexedNotNull { lineIndex, line ->
                line.text
                    .takeIf { it.isNotBlank() }
                    ?.let { text ->
                        OcrExtractedTextLine(
                            text = text,
                            pageIndex = pageIndex,
                            blockIndex = blockIndex,
                            lineIndex = lineIndex,
                            bounds = line.boundingBox.toBox(),
                            corners = line.cornerPoints.toCorners()
                        )
                    }
            }
            if (lines.isEmpty()) {
                null
            } else {
                OcrExtractedTextBlock(
                    pageIndex = pageIndex,
                    blockIndex = blockIndex,
                    lines = lines,
                    bounds = block.boundingBox.toBox(),
                    corners = block.cornerPoints.toCorners()
                )
            }
        }

    private fun Rect?.toBox(): CanonicalOcrBox? =
        this?.let {
            CanonicalOcrBox(
                left = it.left.toFloat(),
                top = it.top.toFloat(),
                right = it.right.toFloat(),
                bottom = it.bottom.toFloat()
            )
        }

    private fun Array<Point>?.toCorners(): List<CanonicalOcrPoint> =
        this?.map { CanonicalOcrPoint(x = it.x.toFloat(), y = it.y.toFloat()) }.orEmpty()
}
