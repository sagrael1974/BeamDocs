package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Boundaries of the 500-line non-UI gate, with inline line counts instead of real files. */
class NonUiFileSizeGateTest {

    private val baselined = "core/x/Big.kt"
    private val entry = NonUiSizeEntry(baselined, ceiling = 686, owner = "o", reason = "r", removalPlan = "p")

    @Test
    fun warningRangeIs450To500Inclusive() {
        val report = SizeGateNearLimitReport.render(
            files = emptyList(),
            composables = emptyList(),
            fileLimit = 400,
            composableLimit = 120,
            nonUiFiles = listOf("a/L449.kt" to 449, "a/L450.kt" to 450, "a/L500.kt" to 500, "a/L501.kt" to 501),
        )

        assertFalse(report.contains("L449"))
        assertTrue(report.contains("a/L450.kt: 450 lines"))
        assertTrue(report.contains("a/L500.kt: 500 lines"))
        assertFalse("a violation is the gate's to report", report.contains("L501"))
        assertTrue(report.contains("Non-UI files at 450-500 lines (limit 500): 2"))
    }

    @Test
    fun limitIsFiveHundredWithNoEntry() {
        assertEquals(emptyList<String>(), NonUiFileSizeGate.problems(listOf("a/F.kt" to 449, "a/G.kt" to 500), emptyList()))

        val problems = NonUiFileSizeGate.problems(listOf("a/F.kt" to 501), emptyList())

        assertEquals(1, problems.size)
        assertTrue(problems.single().contains("a/F.kt: 501 lines"))
    }

    @Test
    fun ceilingIsEnforcedAsANumber() {
        assertTrue(NonUiFileSizeGate.problems(listOf(baselined to 686), listOf(entry)).isEmpty())
        assertTrue(NonUiFileSizeGate.problems(listOf(baselined to 680), listOf(entry)).isEmpty())
        assertTrue(NonUiFileSizeGate.problems(listOf(baselined to 501), listOf(entry)).isEmpty())

        val grown = NonUiFileSizeGate.problems(listOf(baselined to 687), listOf(entry))

        assertEquals(1, grown.size)
        assertTrue(grown.single().contains("over its ceiling 686"))
    }

    @Test
    fun entryForAFileAtOrUnderTheLimitIsStale() {
        listOf(500, 300).forEach { lines ->
            val problems = NonUiFileSizeGate.problems(listOf(baselined to lines), listOf(entry))

            assertEquals(1, problems.size)
            assertTrue(problems.single().contains("remove the entry"))
        }
    }

    @Test
    fun entryForAFileOutsideTheGateIsStale() {
        val problems = NonUiFileSizeGate.problems(emptyList(), listOf(entry))

        assertEquals(1, problems.size)
        assertTrue(problems.single().contains("remove the entry"))
    }

    @Test
    fun gateSkipsComposeFilesViewModelsAndTheBeamUiException() {
        assertTrue(NonUiFileSizeGate.isGated(model("core/x/Repo.kt")))
        assertFalse(NonUiFileSizeGate.isGated(model("app/x/DocumentsViewModel.kt")))
        assertFalse(NonUiFileSizeGate.isGated(model(NonUiFileSizeGate.BEAM_UI_EXCEPTION)))
        assertFalse(
            NonUiFileSizeGate.isGated(
                model("core/x/Panel.kt", "@Composable fun A() {}\n@Composable fun B() {}\nfun c() {}\n"),
            ),
        )
        assertTrue(
            "exactly half composable is not a Compose file, so the non-UI gate keeps it",
            NonUiFileSizeGate.isGated(model("core/x/Half.kt", "@Composable fun A() {}\nfun c() {}\n")),
        )
    }

    private fun model(sourceKey: String, source: String = "class A\n") =
        KotlinSourceAnalyzer.analyze(sourceKey = sourceKey, source = source)
}
