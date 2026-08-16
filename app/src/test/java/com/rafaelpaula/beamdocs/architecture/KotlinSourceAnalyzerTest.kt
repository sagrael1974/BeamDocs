package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every case here is a defect class the previous hand-rolled scanner got wrong, or a construct the
 * composable gates must not choke on. Both gates share this analyzer, so both share these tests.
 */
class KotlinSourceAnalyzerTest {

    @Test
    fun trailingCommaDoesNotAddAParameter() {
        val model = analyze(
            """
            class Subject @Inject constructor(
                private val first: First,
                private val second: Second,
            )
            """
        )

        assertEquals(2, model.injectedConstructors.single().parameterCount)
    }

    @Test
    fun functionTypeParametersDoNotSwallowLaterParameters() {
        val model = analyze(
            """
            class Subject @Inject constructor(
                private val onEvent: (Int) -> Unit,
                private val second: Second,
                private val third: Third
            )
            """
        )

        assertEquals(3, model.injectedConstructors.single().parameterCount)
    }

    @Test
    fun genericArgumentsCountAsOneParameter() {
        val model = analyze(
            """
            class Subject @Inject constructor(
                private val values: Map<String, List<Pair<Int, Int>>>,
                private val second: Second
            )
            """
        )

        assertEquals(2, model.injectedConstructors.single().parameterCount)
    }

    @Test
    fun lambdaDefaultValuesWithCommasCountAsOneParameter() {
        val model = analyze(
            """
            class Subject @Inject constructor(
                private val reducer: (Int, Int) -> Int = { left, right -> left + right },
                private val second: Second
            )
            """
        )

        assertEquals(2, model.injectedConstructors.single().parameterCount)
    }

    @Test
    fun commasInCommentsAndStringsAreIgnored() {
        val model = analyze(
            """
            class Subject @Inject constructor(
                // first, second, third
                private val separator: String = "a, b, c", /* d, e */
                private val second: Second
            )
            """
        )

        assertEquals(2, model.injectedConstructors.single().parameterCount)
    }

    @Test
    fun constructorsWithoutInjectAreNotReported() {
        val model = analyze(
            """
            class Subject(private val first: First)
            """
        )

        assertTrue(model.injectedConstructors.isEmpty())
    }

    @Test
    fun composableLineCountSpansFunKeywordToClosingBrace() {
        val model = analyze(
            """
            @Composable
            fun Subject() {
                val value = 1
            }
            """
        )

        val composable = model.composables.single()
        assertEquals("Subject", composable.name)
        assertEquals(3, composable.lineCount)
    }

    @Test
    fun annotationsAndCommentsAreNotCountedTowardsComposableLength() {
        val model = analyze(
            """
            // leading comment
            @Composable
            @Suppress("LongMethod")
            fun Subject() = Unit
            """
        )

        assertEquals(1, model.composables.single().lineCount)
    }

    @Test
    fun privateNestedAndLocalComposablesAreAllReported() {
        val model = analyze(
            """
            object Host {
                @Composable
                private fun Inner() {
                    @Composable
                    fun Local() = Unit
                }
            }
            """
        )

        assertEquals(
            listOf("Host.Inner", "Host.Inner.Local"),
            model.composables.map { it.name }.sorted(),
        )
    }

    @Test
    fun previewComposablesAreParsedAndFlagged() {
        val model = analyze(
            """
            @Preview
            @Composable
            private fun SubjectPreview() = Unit
            """
        )

        assertTrue(model.composables.single().isPreview)
    }

    @Test
    fun overloadedComposablesGetDistinctNames() {
        val model = analyze(
            """
            @Composable
            fun Subject() = Unit

            @Composable
            fun Subject(value: Int) = Unit
            """
        )

        assertEquals(listOf("Subject", "Subject#2"), model.composables.map { it.name })
    }

    @Test
    fun composableParametersCountTrailingCommasAndFunctionTypesOnce() {
        val model = analyze(
            """
            @Composable
            fun Subject(
                modifier: Modifier = Modifier,
                onClick: () -> Unit,
                state: SubjectState,
            ) = Unit
            """
        )

        assertEquals(3, model.composables.single().parameterCount)
    }

    @Test
    fun windowsLineEndingsAreAccepted() {
        val model = KotlinSourceAnalyzer.analyze(
            sourceKey = "Subject.kt",
            source = "@Composable\r\nfun Subject() {\r\n    val value = 1\r\n}\r\n",
        )

        assertEquals(3, model.composables.single().lineCount)
    }

    private fun analyze(source: String) =
        KotlinSourceAnalyzer.analyze(sourceKey = "Subject.kt", source = source.trimIndent())
}
