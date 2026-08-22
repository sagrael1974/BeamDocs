package com.rafaelpaula.beamdocs.ocr.data

import android.graphics.Bitmap
import android.graphics.Color

internal object OcrImagePreprocessor {

    data class ToneMapping(
        val blackPoint: Int,
        val whitePoint: Int,
        val contrast: Float = DEFAULT_CONTRAST
    ) {
        val usesHistogramStretch: Boolean =
            whitePoint - blackPoint >= MIN_USEFUL_SPREAD && (blackPoint > 0 || whitePoint < MAX_GRAY)
    }

    fun preprocess(bitmap: Bitmap) {
        val toneMapping = calculateToneMapping(bitmap)
        val width = bitmap.width
        val height = bitmap.height
        val row = IntArray(width)

        for (y in 0 until height) {
            bitmap.getPixels(row, 0, width, 0, y, width, 1)
            for (x in 0 until width) {
                val pixel = row[x]
                val gray = toGray(pixel)
                val mappedGray = mapGray(gray, toneMapping)
                row[x] = Color.argb(Color.alpha(pixel), mappedGray, mappedGray, mappedGray)
            }
            bitmap.setPixels(row, 0, width, 0, y, width, 1)
        }
    }

    internal fun calculateToneMapping(histogram: IntArray, pixelCount: Int): ToneMapping {
        if (pixelCount <= 0) return ToneMapping(0, 255)

        val lowerTarget = (pixelCount * LOW_PERCENTILE).toInt().coerceAtLeast(0)
        val upperTarget = (pixelCount * HIGH_PERCENTILE).toInt().coerceAtLeast(lowerTarget)
        val blackPoint = percentile(histogram, lowerTarget)
        val whitePoint = percentile(histogram, upperTarget)

        return if (whitePoint - blackPoint >= MIN_USEFUL_SPREAD) {
            ToneMapping(blackPoint, whitePoint)
        } else {
            ToneMapping(0, 255)
        }
    }

    internal fun mapGray(gray: Int, toneMapping: ToneMapping): Int {
        val normalized = if (toneMapping.usesHistogramStretch) {
            ((gray - toneMapping.blackPoint).toFloat() * MAX_GRAY / (toneMapping.whitePoint - toneMapping.blackPoint))
                .toInt()
                .coerceIn(0, MAX_GRAY)
        } else {
            gray.coerceIn(0, MAX_GRAY)
        }

        return (((normalized - MID_GRAY) * toneMapping.contrast) + MID_GRAY)
            .toInt()
            .coerceIn(0, MAX_GRAY)
    }

    private fun calculateToneMapping(bitmap: Bitmap): ToneMapping {
        val histogram = IntArray(HISTOGRAM_SIZE)
        val width = bitmap.width
        val height = bitmap.height
        val row = IntArray(width)

        for (y in 0 until height) {
            bitmap.getPixels(row, 0, width, 0, y, width, 1)
            for (x in 0 until width) {
                histogram[toGray(row[x])]++
            }
        }

        return calculateToneMapping(histogram, width * height)
    }

    private fun percentile(histogram: IntArray, targetCount: Int): Int {
        var seen = 0
        for (gray in 0 until HISTOGRAM_SIZE) {
            seen += histogram.getOrElse(gray) { 0 }
            if (seen >= targetCount) return gray
        }
        return MAX_GRAY
    }

    private fun toGray(pixel: Int): Int =
        (
            Color.red(pixel) * RED_LUMA +
                Color.green(pixel) * GREEN_LUMA +
                Color.blue(pixel) * BLUE_LUMA
            ).toInt()

    private const val HISTOGRAM_SIZE = 256
    private const val MAX_GRAY = 255
    private const val MID_GRAY = 128
    private const val DEFAULT_CONTRAST = 1.18f
    private const val MIN_USEFUL_SPREAD = 32
    private const val LOW_PERCENTILE = 0.05f
    private const val HIGH_PERCENTILE = 0.95f
    private const val RED_LUMA = 0.299f
    private const val GREEN_LUMA = 0.587f
    private const val BLUE_LUMA = 0.114f
}
