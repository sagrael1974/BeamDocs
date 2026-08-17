package com.rafaelpaula.beamdocs.documents.data.scan.cleanup

import kotlin.math.roundToInt

internal class ContrastEnhancer {
    fun enhance(luminance: IntArray, width: Int, height: Int): IntArray {
        return IntArray(luminance.size) { index ->
            val x = index % width
            val y = index / width
            val edgeBoost = darkEdgeBoost(
                centerLuminance = luminance[index],
                neighborAverage = neighborAverage(luminance, width, height, x, y)
            )
            mapLuminance(luminance[index], edgeBoost)
        }
    }

    private fun mapLuminance(luminance: Int, darkEdgeBoost: Int): Int {
        val stretched = ((luminance.coerceLuminance() - 14) * 255f / 226f)
            .roundToInt()
            .coerceLuminance()
        val contrasted = ((stretched - 128) * 1.12f + 128)
            .roundToInt()
            .coerceLuminance()
        val whitened = when {
            contrasted >= 204 -> contrasted + ((255 - contrasted) * 0.62f).roundToInt()
            contrasted >= 165 -> contrasted + ((255 - contrasted) * 0.32f).roundToInt()
            else -> contrasted
        }
        return (whitened - darkEdgeBoost.coerceIn(0, 28)).coerceLuminance()
    }

    private fun darkEdgeBoost(centerLuminance: Int, neighborAverage: Int): Int {
        val contrast = neighborAverage.coerceLuminance() - centerLuminance.coerceLuminance()
        if (contrast < 18 || centerLuminance > 150) return 0
        return (contrast * 0.16f).roundToInt().coerceIn(0, 24)
    }

    private fun neighborAverage(
        luminance: IntArray,
        width: Int,
        height: Int,
        x: Int,
        y: Int
    ): Int {
        var sum = 0
        var count = 0
        for (dy in -1..1) {
            val yy = y + dy
            if (yy !in 0 until height) continue
            for (dx in -1..1) {
                val xx = x + dx
                if (xx !in 0 until width || (dx == 0 && dy == 0)) continue
                sum += luminance[yy * width + xx]
                count++
            }
        }
        return if (count == 0) luminance[y * width + x] else sum / count
    }
}
