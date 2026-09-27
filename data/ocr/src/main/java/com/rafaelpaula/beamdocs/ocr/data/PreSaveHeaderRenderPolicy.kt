package com.rafaelpaula.beamdocs.ocr.data

import kotlin.math.roundToInt

internal object PreSaveHeaderRenderPolicy {
    data class SourceClip(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int
    ) {
        val width: Int = (right - left).coerceAtLeast(1)
        val height: Int = (bottom - top).coerceAtLeast(1)
    }

    data class RenderSpec(
        val width: Int,
        val height: Int,
        val sourceClip: SourceClip
    ) {
        val pixelCount: Long = width.toLong() * height.toLong()

        /** Bitmap pixels per page unit; the render and the page frame of its text both use it. */
        val scale: Float = width.toFloat() / sourceClip.width
    }

    fun calculate(pageWidth: Int, pageHeight: Int): RenderSpec {
        val safePageWidth = pageWidth.coerceAtLeast(1)
        val safePageHeight = pageHeight.coerceAtLeast(1)
        val sourceHeight = (safePageHeight * HEADER_HEIGHT_RATIO)
            .roundToInt()
            .coerceIn(1, safePageHeight)
        val targetWidth = TARGET_WIDTH.coerceIn(MIN_WIDTH, MAX_WIDTH)
        val rawTargetHeight = (targetWidth.toFloat() * sourceHeight / safePageWidth)
            .roundToInt()
            .coerceAtLeast(1)

        val scale = if (targetWidth.toLong() * rawTargetHeight <= MAX_PIXELS) {
            1f
        } else {
            kotlin.math.sqrt(MAX_PIXELS.toDouble() / (targetWidth.toDouble() * rawTargetHeight.toDouble())).toFloat()
        }
        val width = (targetWidth * scale).roundToInt().coerceIn(1, MAX_WIDTH)
        val height = (rawTargetHeight * scale)
            .roundToInt()
            .coerceAtLeast(1)
            .coerceAtMost((MAX_PIXELS / width.coerceAtLeast(1)).toInt().coerceAtLeast(1))
        return RenderSpec(
            width = width,
            height = height,
            sourceClip = SourceClip(0, 0, safePageWidth, sourceHeight)
        )
    }

    internal const val HEADER_HEIGHT_RATIO = 0.40f
    internal const val TARGET_WIDTH = 960
    internal const val MIN_WIDTH = 800
    internal const val MAX_WIDTH = 1_200
    internal const val MAX_PIXELS = 2_000_000L
}
