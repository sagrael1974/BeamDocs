package com.rafaelpaula.beamdocs.documents.data.scan.optimization

import kotlin.time.TimeSource

/**
 * The render budget of one optimization run, started when the run is created.
 *
 * The next page may start while at most [maxElapsedMs] have passed; once more than that has
 * passed, the run stops with [ScanPdfOptimizationReason.TimeBudgetExceeded]. Time comes from
 * [timeSource], a monotonic source in production, so a wall-clock change cannot end or extend it.
 */
internal class ScanPdfOptimizationTimeBudget(
    private val maxElapsedMs: Long,
    timeSource: TimeSource.WithComparableMarks
) {
    private val startedAt = timeSource.markNow()

    /** Null when the next page may start, otherwise the reason the run stops. */
    fun checkBeforeNextPage(): ScanPdfOptimizationReason? =
        if (startedAt.elapsedNow().inWholeMilliseconds > maxElapsedMs) {
            ScanPdfOptimizationReason.TimeBudgetExceeded
        } else {
            null
        }
}
