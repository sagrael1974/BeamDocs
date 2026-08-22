package com.rafaelpaula.beamdocs.core.file

data class PdfPageSize(
    val widthPt: Int,
    val heightPt: Int,
    val rotationDegrees: Int = 0
) {
    val hasRotation: Boolean
        get() = rotationDegrees.mod(FULL_ROTATION_DEGREES) != 0

    private companion object {
        const val FULL_ROTATION_DEGREES = 360
    }
}

sealed interface PdfLayoutPolicy {
    data object A4PortraitFit : PdfLayoutPolicy
}

internal object PdfA4Policy {
    fun isPortraitA4(pageSize: PdfPageSize): Boolean =
        isWithinTolerance(pageSize.widthPt, PdfProcessingPolicy.A4_WIDTH_PT) &&
            isWithinTolerance(pageSize.heightPt, PdfProcessingPolicy.A4_HEIGHT_PT)

    fun isLandscapeA4Equivalent(pageSize: PdfPageSize): Boolean =
        isWithinTolerance(pageSize.widthPt, PdfProcessingPolicy.A4_HEIGHT_PT) &&
            isWithinTolerance(pageSize.heightPt, PdfProcessingPolicy.A4_WIDTH_PT)

    fun isA4Equivalent(pageSize: PdfPageSize): Boolean =
        isPortraitA4(pageSize) || isLandscapeA4Equivalent(pageSize)

    fun deviationFromA4(pageSize: PdfPageSize): Int {
        val portraitDeviation = maxOf(
            kotlin.math.abs(pageSize.widthPt - PdfProcessingPolicy.A4_WIDTH_PT),
            kotlin.math.abs(pageSize.heightPt - PdfProcessingPolicy.A4_HEIGHT_PT)
        )
        val landscapeDeviation = maxOf(
            kotlin.math.abs(pageSize.widthPt - PdfProcessingPolicy.A4_HEIGHT_PT),
            kotlin.math.abs(pageSize.heightPt - PdfProcessingPolicy.A4_WIDTH_PT)
        )
        return minOf(portraitDeviation, landscapeDeviation)
    }

    private fun isWithinTolerance(value: Int, target: Int): Boolean =
        kotlin.math.abs(value - target) <= PdfProcessingPolicy.A4_TOLERANCE_PT
}
