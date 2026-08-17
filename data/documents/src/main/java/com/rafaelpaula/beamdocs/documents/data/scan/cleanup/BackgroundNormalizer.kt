package com.rafaelpaula.beamdocs.documents.data.scan.cleanup

internal class BackgroundNormalizer(
    private val policy: CleanupPolicy = CleanupPolicy()
) {
    fun normalize(luminance: IntArray, width: Int, height: Int): IntArray {
        val background = estimateLocalBackground(luminance, width, height)
        return IntArray(luminance.size) { index ->
            val value = luminance[index].coerceLuminance()
            val localBackground = background[index].coerceIn(96, 255)
            (value * policy.targetBackground.toFloat() / localBackground)
                .toInt()
                .coerceLuminance()
        }
    }

    private fun estimateLocalBackground(
        luminance: IntArray,
        width: Int,
        height: Int
    ): IntArray {
        val tileSize = policy.backgroundTileSize.coerceAtLeast(16)
        val tilesX = ((width + tileSize - 1) / tileSize).coerceAtLeast(1)
        val tilesY = ((height + tileSize - 1) / tileSize).coerceAtLeast(1)
        val tileBackgrounds = IntArray(tilesX * tilesY)

        for (tileY in 0 until tilesY) {
            for (tileX in 0 until tilesX) {
                tileBackgrounds[tileY * tilesX + tileX] = estimateTileBackground(
                    luminance = luminance,
                    width = width,
                    startX = tileX * tileSize,
                    startY = tileY * tileSize,
                    endX = minOf(width, (tileX + 1) * tileSize),
                    endY = minOf(height, (tileY + 1) * tileSize)
                )
            }
        }

        val background = IntArray(luminance.size)
        for (y in 0 until height) {
            val tileY = (y / tileSize).coerceIn(0, tilesY - 1)
            val rowOffset = y * width
            for (x in 0 until width) {
                val tileX = (x / tileSize).coerceIn(0, tilesX - 1)
                background[rowOffset + x] = smoothedTileBackground(
                    tileBackgrounds = tileBackgrounds,
                    tilesX = tilesX,
                    tilesY = tilesY,
                    tileX = tileX,
                    tileY = tileY
                )
            }
        }
        return background
    }

    private fun estimateTileBackground(
        luminance: IntArray,
        width: Int,
        startX: Int,
        startY: Int,
        endX: Int,
        endY: Int
    ): Int {
        if (startX >= endX || startY >= endY) return 255
        val histogram = IntArray(256)
        var count = 0
        for (y in startY until endY) {
            val rowOffset = y * width
            for (x in startX until endX) {
                histogram[luminance[rowOffset + x].coerceLuminance()]++
                count++
            }
        }
        val target = (count * policy.backgroundPercentile / 100).coerceAtLeast(1)
        var accumulated = 0
        for (value in histogram.indices) {
            accumulated += histogram[value]
            if (accumulated >= target) return value.coerceAtLeast(120)
        }
        return 255
    }

    private fun smoothedTileBackground(
        tileBackgrounds: IntArray,
        tilesX: Int,
        tilesY: Int,
        tileX: Int,
        tileY: Int
    ): Int {
        var sum = 0
        var count = 0
        for (dy in -1..1) {
            val y = tileY + dy
            if (y !in 0 until tilesY) continue
            for (dx in -1..1) {
                val x = tileX + dx
                if (x !in 0 until tilesX) continue
                sum += tileBackgrounds[y * tilesX + x]
                count++
            }
        }
        return if (count == 0) 255 else sum / count
    }
}
