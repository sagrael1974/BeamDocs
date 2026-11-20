package com.rafaelpaula.beamdocs.documents.data.scan.optimization

import kotlin.time.TimeSource

/**
 * The render budget of one optimization run, started when the run is created.
 *
 * Checked before each page only: the next page may start while at most [maxElapsedMs] have
 * passed; once more than that has passed, the run stops with
 * [ScanPdfOptimizationReason.TimeBudgetExceeded]. A page already rendering, and the final write,
 * are not interrupted. Time comes from [timeSource], a monotonic source in production, so a
 * wall-clock change cannot end or extend the budget.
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
