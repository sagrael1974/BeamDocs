package com.rafaelpaula.beamdocs.documents.data.scan.optimization

import java.io.File
import kotlin.math.roundToInt

data class ScanPdfOptimizationPolicy(
    val enabled: Boolean = false,
    val targetWidthPx: Int = 1_700,
    val jpegQuality: Int = 82,
    val maxPixelsPerPage: Long = 3_600_000L,
    val minPdfBytes: Long = 512L,
    val minInputBytes: Long = 2L * 1024L * 1024L,
    val minBytesPerPage: Long = 700L * 1024L,
    val maxInputBytes: Long = 50L * 1024L * 1024L,
    val maxPageCount: Int = 30,
    val maxElapsedMs: Long = 2_500L
) {
    fun shouldAttempt(inputFile: File, pageCount: Int): ScanPdfOptimizationDecision {
        if (!enabled) return ScanPdfOptimizationDecision.Skip(ScanPdfOptimizationSkipReason.Disabled)
        if (pageCount <= 0) return ScanPdfOptimizationDecision.Skip(ScanPdfOptimizationSkipReason.InvalidPageCount)
        if (pageCount > maxPageCount) return ScanPdfOptimizationDecision.Skip(ScanPdfOptimizationSkipReason.TooManyPages)
        if (inputFile.nameWithoutExtension.endsWith(OPTIMIZED_SUFFIX)) {
            return ScanPdfOptimizationDecision.Skip(ScanPdfOptimizationSkipReason.AlreadyOptimized)
        }

        val inputBytes = inputFile.length()
        if (inputBytes < minInputBytes) return ScanPdfOptimizationDecision.Skip(ScanPdfOptimizationSkipReason.TooSmall)
        if (inputBytes > maxInputBytes) return ScanPdfOptimizationDecision.Skip(ScanPdfOptimizationSkipReason.TooLarge)
        if (inputBytes / pageCount < minBytesPerPage) {
            return ScanPdfOptimizationDecision.Skip(ScanPdfOptimizationSkipReason.LowBytesPerPage)
        }

        return ScanPdfOptimizationDecision.Attempt
    }

    fun renderSizeForPage(pageWidth: Int, pageHeight: Int): ScanPdfOptimizationRenderSize? {
        if (pageWidth <= 0 || pageHeight <= 0) return null

        val rawHeight = (targetWidthPx.toFloat() / pageWidth * pageHeight)
            .roundToInt()
            .coerceAtLeast(1)
        val rawPixels = targetWidthPx.toLong() * rawHeight
        val scale = if (rawPixels > maxPixelsPerPage) {
            kotlin.math.sqrt(maxPixelsPerPage.toDouble() / rawPixels.toDouble()).toFloat()
        } else {
            1f
        }

        return ScanPdfOptimizationRenderSize(
            width = (targetWidthPx * scale).roundToInt().coerceAtLeast(1),
            height = (rawHeight * scale).roundToInt().coerceAtLeast(1)
        ).takeIf { it.pixels <= maxPixelsPerPage }
    }

    internal companion object {
        const val OPTIMIZED_SUFFIX = "_optimized"
    }
}

sealed interface ScanPdfOptimizationDecision {
    data object Attempt : ScanPdfOptimizationDecision
    data class Skip(val reason: ScanPdfOptimizationSkipReason) : ScanPdfOptimizationDecision
}

enum class ScanPdfOptimizationSkipReason {
    Disabled,
    InvalidPageCount,
    TooManyPages,
    AlreadyOptimized,
    TooSmall,
    TooLarge,
    LowBytesPerPage
}

data class ScanPdfOptimizationRenderSize(
    val width: Int,
    val height: Int
) {
    val pixels: Long = width.toLong() * height.toLong()
}
