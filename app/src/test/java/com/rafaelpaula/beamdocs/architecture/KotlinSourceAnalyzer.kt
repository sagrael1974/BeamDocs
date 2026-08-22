package com.rafaelpaula.beamdocs.architecture

import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.cli.jvm.compiler.EnvironmentConfigFiles
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment
import org.jetbrains.kotlin.com.intellij.openapi.Disposable
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer
import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.config.CommonConfigurationKeys
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.psi.KtAnnotated
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtPrimaryConstructor
import org.jetbrains.kotlin.psi.KtPsiFactory
import org.jetbrains.kotlin.psi.KtSecondaryConstructor
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject

/**
 * Single Kotlin source analyzer behind every architecture size gate.
 *
 * The gates previously counted constructor parameters by hand, which over-counted on a trailing
 * comma and under-counted whenever a function-type parameter's `->` was read as a closing generic
 * bracket. Rather than repair that scanner and add a second one for composables, both gates read
 * one PSI model. See ADR-7 in `docs/design/ARCHITECTURE_REVISION_PLAN.md` for the measurement
 * semantics this implements.
 */
internal object KotlinSourceAnalyzer {

    fun analyze(sourceKey: String, source: String): KotlinSourceModel {
        val normalized = source.replace("\r\n", "\n").replace('\r', '\n')
        val file = psiFactory.createFile(sourceKey.substringAfterLast('/'), normalized)
        val lineStarts = lineStartsOf(normalized)

        return KotlinSourceModel(
            injectedConstructors = injectedConstructorsIn(sourceKey, file),
            composables = composablesIn(sourceKey, file, lineStarts),
        )
    }

    private fun injectedConstructorsIn(sourceKey: String, file: KtFile): List<InjectedConstructorDeclaration> {
        val primary = PsiTreeUtil.findChildrenOfType(file, KtPrimaryConstructor::class.java)
        val secondary = PsiTreeUtil.findChildrenOfType(file, KtSecondaryConstructor::class.java)
        return (primary + secondary)
            .filter { constructor -> constructor.hasAnnotationNamed(INJECT_ANNOTATION) }
            .map { constructor ->
                InjectedConstructorDeclaration(
                    sourceKey = sourceKey,
                    className = constructor.containingClassOrObject?.name ?: "<anonymous>",
                    parameterCount = constructor.valueParameters.size,
                )
            }
    }

    private fun composablesIn(
        sourceKey: String,
        file: KtFile,
        lineStarts: List<Int>,
    ): List<ComposableDeclaration> {
        val seenNames = mutableMapOf<String, Int>()
        return PsiTreeUtil.findChildrenOfType(file, KtNamedFunction::class.java)
            .filter { function -> function.hasAnnotationNamed(COMPOSABLE_ANNOTATION) }
            .map { function ->
                val qualifiedName = qualifiedNameOf(function)
                val occurrence = seenNames.merge(qualifiedName, 1, Int::plus) ?: 1
                ComposableDeclaration(
                    sourceKey = sourceKey,
                    name = if (occurrence == 1) qualifiedName else "$qualifiedName#$occurrence",
                    parameterCount = function.valueParameters.size,
                    lineCount = lineCountOf(function, lineStarts),
                    isPreview = function.annotationEntries.any { entry ->
                        entry.shortName?.asString()?.contains(PREVIEW_ANNOTATION) == true
                    },
                )
            }
    }

    /**
     * Physical lines from the `fun` keyword to the end of the body, per ADR-7. A function without a
     * body (expected only in interfaces) measures its declaration.
     */
    private fun lineCountOf(function: KtNamedFunction, lineStarts: List<Int>): Int {
        val startOffset = (function.funKeyword ?: function).textRange.startOffset
        val endOffset = function.textRange.endOffset
        return lineOf(endOffset, lineStarts) - lineOf(startOffset, lineStarts) + 1
    }

    private fun qualifiedNameOf(function: KtNamedFunction): String {
        val segments = generateSequence<PsiElement>(function) { it.parent }
            .mapNotNull { element ->
                when (element) {
                    is KtNamedFunction -> element.name ?: "<anonymous>"
                    is KtClassOrObject -> element.name ?: "<anonymous>"
                    else -> null
                }
            }
            .toList()
            .asReversed()
        return segments.joinToString(".")
    }

    private fun KtAnnotated.hasAnnotationNamed(shortName: String): Boolean =
        annotationEntries.any { entry -> entry.shortName?.asString() == shortName }

    private fun lineStartsOf(source: String): List<Int> {
        val starts = mutableListOf(0)
        source.forEachIndexed { index, character ->
            if (character == '\n') starts += index + 1
        }
        return starts
    }

    private fun lineOf(offset: Int, lineStarts: List<Int>): Int {
        val index = lineStarts.binarySearch(offset)
        return if (index >= 0) index + 1 else -index - 1
    }

    private const val INJECT_ANNOTATION = "Inject"
    private const val COMPOSABLE_ANNOTATION = "Composable"
    private const val PREVIEW_ANNOTATION = "Preview"

    private val disposable: Disposable = Disposer.newDisposable("BeamDocsArchitectureGate")

    private val psiFactory: KtPsiFactory by lazy {
        val configuration = CompilerConfiguration().apply {
            put(CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY, MessageCollector.NONE)
            put(CommonConfigurationKeys.MODULE_NAME, "beamdocs-architecture-gate")
        }
        val environment = KotlinCoreEnvironment.createForProduction(
            disposable,
            configuration,
            EnvironmentConfigFiles.JVM_CONFIG_FILES,
        )
        KtPsiFactory(environment.project, markGenerated = false)
    }
}

internal data class KotlinSourceModel(
    val injectedConstructors: List<InjectedConstructorDeclaration>,
    val composables: List<ComposableDeclaration>,
)

internal data class InjectedConstructorDeclaration(
    val sourceKey: String,
    val className: String,
    val parameterCount: Int,
)

internal data class ComposableDeclaration(
    val sourceKey: String,
    val name: String,
    val parameterCount: Int,
    val lineCount: Int,
    val isPreview: Boolean,
)
