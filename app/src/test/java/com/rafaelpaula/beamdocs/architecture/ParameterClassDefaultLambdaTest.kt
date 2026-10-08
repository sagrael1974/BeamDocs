package com.rafaelpaula.beamdocs.architecture

import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtLabeledExpression
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A data class property must not default to a lambda literal.
 *
 * On a device each construction that uses such a default gets a new lambda instance, so two
 * otherwise identical objects are never equal. When the class is a composable parameter, Compose
 * cannot skip the composable: `DocumentsRoute` recomposed the whole Home list in both first frames
 * of every Detail entry for this reason (DETAIL_ENTRY_SMOOTHNESS_PLAN section 9). The JVM keeps one
 * instance of a stateless lambda, so only a device test or this gate can see the defect. Default to
 * a shared instance instead, e.g. `noOp()` from `core.ui.compose`.
 */
class ParameterClassDefaultLambdaTest {

    @Test
    fun noDataClassPropertyDefaultsToALambdaLiteral() {
        val violations = ProductionSourceCorpus.files().flatMap { source ->
            val sourceKey = source.relativeTo(ProductionSourceCorpus.rootDir).invariantSeparatorsPath
            lambdaDefaultsIn(sourceKey, source.readText())
        }

        assertEquals(
            "Data class properties defaulting to a lambda literal (use a shared instance):",
            emptyList<String>(),
            violations,
        )
    }

    @Test
    fun theGateSeesEveryLambdaDefaultShape() {
        val source = """
            data class Flagged(
                val plain: () -> Unit = {},
                val withParameter: (Int) -> Unit = { value -> println(value) },
                val parenthesized: () -> Unit = ({}),
                val labeled: () -> Unit = label@{ return@label },
            )
        """.trimIndent()

        assertEquals(
            listOf(
                "Subject.kt:2 Flagged.plain",
                "Subject.kt:3 Flagged.withParameter",
                "Subject.kt:4 Flagged.parenthesized",
                "Subject.kt:5 Flagged.labeled",
            ),
            lambdaDefaultsIn("Subject.kt", source),
        )
    }

    @Test
    fun sharedInstancesAndOtherClassesAreAllowed() {
        val source = """
            private val NoReport: () -> Unit = {}
            data class Shared(val report: () -> Unit = NoReport, val count: Int = 0)
            class Plain(val report: () -> Unit = {})
            data class NotAProperty(val value: Int) {
                constructor(report: () -> Unit = {}) : this(0)
            }
            @Composable
            fun Screen(onClick: () -> Unit = {}) = Unit
        """.trimIndent()

        assertEquals(emptyList<String>(), lambdaDefaultsIn("Subject.kt", source))
    }

    private fun lambdaDefaultsIn(sourceKey: String, source: String): List<String> {
        val file = KotlinSourceAnalyzer.parse(sourceKey, source)
        val normalized = source.replace("\r\n", "\n").replace('\r', '\n')
        return PsiTreeUtil.findChildrenOfType(file, KtClass::class.java)
            .filter { it.isData() }
            .flatMap { dataClass ->
                dataClass.primaryConstructorParameters
                    .filter { it.hasValOrVar() && it.defaultValue?.isLambdaLiteral() == true }
                    .map { parameter ->
                        val line = normalized.substring(0, parameter.textRange.startOffset).count { it == '\n' } + 1
                        "$sourceKey:$line ${dataClass.name}.${parameter.name}"
                    }
            }
    }

    private fun KtExpression.isLambdaLiteral(): Boolean = when (this) {
        is KtLambdaExpression -> true
        is KtParenthesizedExpression -> expression?.isLambdaLiteral() == true
        is KtLabeledExpression -> baseExpression?.isLambdaLiteral() == true
        else -> false
    }
}
