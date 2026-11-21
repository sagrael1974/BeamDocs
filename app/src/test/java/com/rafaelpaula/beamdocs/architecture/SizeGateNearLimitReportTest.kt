package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The near-limit range is inclusive: 360-400 lines for files, 108-120 for composables. */
class SizeGateNearLimitReportTest {

    @Test
    fun warningStartsAtNinetyPercentOfTheLimit() {
        assertEquals(360, SizeGateNearLimitReport.warnFrom(400))
        assertEquals(108, SizeGateNearLimitReport.warnFrom(120))
    }

    @Test
    fun fileRangeIsInclusiveAtBothEnds() {
        val report = render(
            files = listOf("a/Below.kt" to 359, "a/Low.kt" to 360, "a/Limit.kt" to 400, "a/Over.kt" to 401),
        )

        assertFalse(report.contains("Below.kt"))
        assertTrue(report.contains("a/Low.kt: 360 lines"))
        assertTrue(report.contains("a/Limit.kt: 400 lines"))
        assertFalse("a violation is the gate's to report, not a warning", report.contains("Over.kt"))
    }

    @Test
    fun composableRangeIsInclusiveAtBothEnds() {
        val report = render(
            composables = listOf(
                composable("Below", 107),
                composable("Low", 108),
                composable("Limit", 120),
                composable("Over", 121),
            ),
        )

        assertFalse(report.contains("Below"))
        assertTrue(report.contains("f/Ui.kt Low: 108 lines"))
        assertTrue(report.contains("f/Ui.kt Limit: 120 lines"))
        assertFalse(report.contains("Over"))
    }

    @Test
    fun largestComeFirstAndEmptyListsAreStated() {
        val report = render(files = listOf("a/Small.kt" to 361, "a/Big.kt" to 399))

        assertTrue(report.indexOf("a/Big.kt") < report.indexOf("a/Small.kt"))
        assertTrue(report.contains("limit 120): 0"))
    }

    private fun render(
        files: List<Pair<String, Int>> = emptyList(),
        composables: List<ComposableDeclaration> = emptyList(),
    ): String = SizeGateNearLimitReport.render(files, composables, fileLimit = 400, composableLimit = 120)

    private fun composable(name: String, lines: Int) = ComposableDeclaration(
        sourceKey = "f/Ui.kt",
        name = name,
        parameterCount = 1,
        lineCount = lines,
        isPreview = false,
    )
}
