package com.rafaelpaula.beamdocs.documents.data.scan.optimization

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScanPdfOptimizationTimeBudgetTest {

    private val time = TestTimeSource()
    private val maxElapsedMs = ScanPdfOptimizationPolicy().maxElapsedMs

    @Test
    fun `the production budget is 2500 ms`() {
        assertEquals(2_500L, maxElapsedMs)
    }

    @Test
    fun `the next page may still start at exactly the budget`() {
        val budget = ScanPdfOptimizationTimeBudget(maxElapsedMs, time)

        assertNull(budget.checkBeforeNextPage())
        time += 2_500.milliseconds

        assertNull(budget.checkBeforeNextPage())
    }

    @Test
    fun `one millisecond past the budget stops the run`() {
        val budget = ScanPdfOptimizationTimeBudget(maxElapsedMs, time)

        time += 2_501.milliseconds

        assertEquals(ScanPdfOptimizationReason.TimeBudgetExceeded, budget.checkBeforeNextPage())
    }

    @Test
    fun `the budget starts when it is created, not when the source started`() {
        time += 10_000.milliseconds
        val budget = ScanPdfOptimizationTimeBudget(maxElapsedMs, time)

        time += 2_500.milliseconds

        assertNull(budget.checkBeforeNextPage())
    }
}
