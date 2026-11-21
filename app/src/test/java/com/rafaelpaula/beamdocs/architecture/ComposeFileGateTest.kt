package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Classification cases of the name-independent Compose file gate, on inline sources. */
class ComposeFileGateTest {

    @Test
    fun nonScreenFileThatIsMostlyComposableIsGated() {
        assertTrue(
            gated(
                "ui/Viewer.kt",
                """
                @Composable fun A() {}
                @Composable fun B() {}
                fun helper() {}
                """,
            ),
        )
    }

    @Test
    fun screenFileWithAComposableIsGatedEvenWhenMostlyOtherCode() {
        assertTrue(
            gated(
                "ui/DocumentsScreen.kt",
                """
                @Composable fun A() {}
                fun one() {}
                fun two() {}
                class Three
                """,
            ),
        )
    }

    @Test
    fun routeFileWithoutAComposableIsNotGated() {
        assertFalse(
            gated(
                "ui/DocumentsRoute.kt",
                """
                fun one() {}
                class Two
                """,
            ),
        )
    }

    @Test
    fun exactlyHalfComposableIsNotGated() {
        assertFalse(
            gated(
                "ui/Mixed.kt",
                """
                @Composable fun A() {}
                @Composable fun B() {}
                fun one() {}
                class Two
                """,
            ),
        )
    }

    @Test
    fun oneMoreThanHalfIsGated() {
        assertTrue(
            gated(
                "ui/Mixed.kt",
                """
                @Composable fun A() {}
                @Composable fun B() {}
                @Composable fun C() {}
                fun one() {}
                class Two
                """,
            ),
        )
    }

    @Test
    fun tokenTableWithNoComposableFunctionIsNotGated() {
        assertFalse(
            gated(
                "core/ui/BeamUi.kt",
                """
                object BeamUi {
                    val space4 = 4
                    val space8 = 8
                }
                val topLevelToken = 1
                class Holder
                """,
            ),
        )
    }

    @Test
    fun emptyFileIsNotGated() {
        assertFalse(gated("ui/Empty.kt", "package x\n"))
    }

    @Test
    fun addingPreviewsDoesNotChangeTheResult() {
        val mostlyNot = """
            @Composable fun A() {}
            fun one() {}
            fun two() {}
        """
        val mostly = """
            @Composable fun A() {}
            @Composable fun B() {}
            fun one() {}
        """
        val previews = """
            @Preview @Composable fun P1() {}
            @Preview @Composable fun P2() {}
            @Preview @Composable fun P3() {}
        """

        assertFalse(gated("ui/Panel.kt", mostlyNot))
        assertFalse(gated("ui/Panel.kt", mostlyNot + previews))
        assertTrue(gated("ui/Panel.kt", mostly))
        assertTrue(gated("ui/Panel.kt", mostly + previews))
    }

    @Test
    fun previewsAreCountedOnNeitherSideOfTheCount() {
        val model = KotlinSourceAnalyzer.analyze(
            "ui/Panel.kt",
            """
            @Composable fun A() {}
            fun one() {}
            @Preview @Composable fun P() {}
            """.trimIndent(),
        )

        assertEquals(TopLevelCounts(total = 2, composableFunctions = 1), model.topLevel)
    }

    private fun gated(sourceKey: String, source: String): Boolean =
        ComposeFileGate.isGated(KotlinSourceAnalyzer.analyze(sourceKey, source.trimIndent()))
}
