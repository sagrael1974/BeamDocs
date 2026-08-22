package com.rafaelpaula.beamdocs.documents.data.scan.cleanup

internal class CleanupQualityGuard(
    private val policy: CleanupPolicy = CleanupPolicy()
) {
    fun evaluate(
        input: IntArray,
        output: IntArray,
        width: Int,
        height: Int
    ): CleanupGuardResult {
        if (input.size != output.size || input.size != width * height) {
            return CleanupGuardResult.Rejected(ScanCleanupReason.QualityGuardFailed)
        }
        val total = output.size
        if (total <= 0) return CleanupGuardResult.Rejected(ScanCleanupReason.QualityGuardFailed)

        val inputStats = LuminanceStats.from(input)
        val outputStats = LuminanceStats.from(output)
        if (outputStats.whiteRatio > policy.maxWhitePixelRatio) {
            return CleanupGuardResult.Rejected(ScanCleanupReason.QualityGuardFailed)
        }
        if (inputStats.darkRatio >= MIN_MEANINGFUL_RATIO &&
            outputStats.darkRatio / inputStats.darkRatio < policy.minDarkPixelRetentionRatio
        ) {
            return CleanupGuardResult.Rejected(ScanCleanupReason.QualityGuardFailed)
        }
        if (inputStats.midtoneRatio >= MIN_MEANINGFUL_RATIO &&
            outputStats.midtoneRatio / inputStats.midtoneRatio < policy.minMidtoneRetentionRatio
        ) {
            return CleanupGuardResult.Rejected(ScanCleanupReason.QualityGuardFailed)
        }
        return CleanupGuardResult.Accepted
    }

    private data class LuminanceStats(
        val whiteRatio: Float,
        val darkRatio: Float,
        val midtoneRatio: Float
    ) {
        companion object {
            fun from(values: IntArray): LuminanceStats {
                var white = 0
                var dark = 0
                var midtone = 0
                values.forEach { raw ->
                    val value = raw.coerceLuminance()
                    if (value >= WHITE_THRESHOLD) white++
                    if (value <= DARK_THRESHOLD) dark++
                    if (value in MIDTONE_RANGE) midtone++
                }
                val total = values.size.coerceAtLeast(1).toFloat()
                return LuminanceStats(
                    whiteRatio = white / total,
                    darkRatio = dark / total,
                    midtoneRatio = midtone / total
                )
            }
        }
    }

    private companion object {
        const val MIN_MEANINGFUL_RATIO = 0.01f
        const val WHITE_THRESHOLD = 248
        const val DARK_THRESHOLD = 80
        val MIDTONE_RANGE = 96..210
    }
}
internal sealed interface CleanupGuardResult {
    data object Accepted : CleanupGuardResult
    data class Rejected(val reason: ScanCleanupReason) : CleanupGuardResult
}
