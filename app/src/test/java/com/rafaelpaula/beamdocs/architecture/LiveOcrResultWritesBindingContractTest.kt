package com.rafaelpaula.beamdocs.architecture

import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.KtAnnotated
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtSecondaryConstructor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The OCR result writer and the orphan text sweep share one [REGISTRY] (SEC2j). The sweep skips a
 * document only because the writer registered it in the same instance; a second instance on either
 * side would let the sweep delete a file a live write is about to commit.
 *
 * Hilt hands out one instance when the class is `@Singleton` with an `@Inject` constructor, and each
 * consumer receives it only when it asks for it with no default to fall back on. This gate reads
 * those declarations. Like [DocumentRoleBindingContractTest] it parses without type resolution, so
 * names are matched as written, which errs towards failing.
 *
 * The writer itself stays `@Singleton` too (SEC2k): it owns the per-document lock that keeps one
 * OCR result write per document at a time, and a second writer would hold a second set of locks.
 */
class LiveOcrResultWritesBindingContractTest {

    @Test
    fun theWriterAndTheSweepShareTheSingletonRegistry() {
        assertEquals(
            emptyList<String>(),
            violations(parse(REGISTRY_PATH), parse(WRITER_PATH), parse(SWEEP_PATH)),
        )
    }

    /** SEC2k: a second writer built by hand would hold its own set of result write locks. */
    @Test
    fun productionCodeNeverBuildsTheWriterItself() {
        val constructions = ProductionSourceCorpus.files()
            .filter { file -> "$WRITER(" in file.readText() }
            .map { it.relativeTo(ProductionSourceCorpus.rootDir).invariantSeparatorsPath }
        assertEquals(emptyList<String>(), constructions)
    }

    @Test
    fun theGateFailsForEachBrokenDeclaration() {
        val registry = "@Singleton\nclass $REGISTRY @Inject constructor()\n"
        val writer = "@Singleton\nclass $WRITER @Inject constructor(private val liveWrites: $REGISTRY)\n"
        val sweep = "class $SWEEP internal constructor(private val liveWrites: $REGISTRY) {\n" +
            "    @Inject constructor(liveWrites: $REGISTRY) : this(liveWrites = liveWrites)\n}\n"
        fun check(r: String = registry, w: String = writer, s: String = sweep) = violations(
            KotlinSourceAnalyzer.parse(REGISTRY_PATH, r),
            KotlinSourceAnalyzer.parse(WRITER_PATH, w),
            KotlinSourceAnalyzer.parse(SWEEP_PATH, s),
        )

        assertEquals(emptyList<String>(), check())
        assertTrue(check(r = registry.replace("@Singleton\n", "")).contains("$REGISTRY is not @Singleton"))
        assertTrue(
            check(r = registry.replace("@Inject constructor()", "constructor()"))
                .contains("$REGISTRY has no @Inject constructor without parameters"),
        )
        assertTrue(check(w = writer.replace("@Singleton\n", "")).contains("$WRITER is not @Singleton"))
        assertTrue(
            check(w = writer.replace("liveWrites: $REGISTRY", "liveWrites: $REGISTRY = $REGISTRY()"))
                .contains("$WRITER: $REGISTRY parameter has a default"),
        )
        assertTrue(
            check(w = writer.replace("private val liveWrites: $REGISTRY", "private val other: Any"))
                .contains("$WRITER: 0 $REGISTRY parameters in its @Inject constructor"),
        )
        assertTrue(
            check(s = sweep.replace("@Inject constructor(liveWrites: $REGISTRY)", "@Inject constructor()"))
                .contains("$SWEEP: 0 $REGISTRY parameters in its @Inject constructor"),
        )
        assertTrue(
            check(s = sweep.replace("internal constructor(private val liveWrites: $REGISTRY)",
                "internal constructor(private val liveWrites: $REGISTRY = $REGISTRY())"))
                .contains("$SWEEP: $REGISTRY parameter has a default"),
        )
    }

    private fun violations(registry: KtFile, writer: KtFile, sweep: KtFile): List<String> {
        val failures = mutableListOf<String>()
        val registryClass = classNamed(registry, REGISTRY)
        if (registryClass == null || "Singleton" !in annotationNames(registryClass)) {
            failures += "$REGISTRY is not @Singleton"
        }
        val primary = registryClass?.primaryConstructor
        if (primary == null || "Inject" !in annotationNames(primary) || primary.valueParameters.isNotEmpty()) {
            failures += "$REGISTRY has no @Inject constructor without parameters"
        }
        failures += consumerViolations(writer, WRITER)
        failures += consumerViolations(sweep, SWEEP)
        // SEC2k: the per-document result write lock is a member of the writer, so one writer per process.
        if (classNamed(writer, WRITER)?.let { "Singleton" in annotationNames(it) } != true) {
            failures += "$WRITER is not @Singleton"
        }
        return failures
    }

    /** The `@Inject` constructor asks for the registry once, and no constructor gives it a default. */
    private fun consumerViolations(file: KtFile, name: String): List<String> {
        val consumer = classNamed(file, name) ?: return listOf("$name not found")
        val constructors = listOfNotNull(consumer.primaryConstructor) +
            consumer.declarations.filterIsInstance<KtSecondaryConstructor>()
        val injected = constructors.filter { "Inject" in annotationNames(it) }
        val failures = mutableListOf<String>()
        val injectedCount = injected.sumOf { constructor -> registryParameters(constructor.valueParameters).size }
        if (injected.size != 1 || injectedCount != 1) {
            failures += "$name: $injectedCount $REGISTRY parameters in its @Inject constructor"
        }
        if (constructors.flatMap { registryParameters(it.valueParameters) }.any { it.hasDefaultValue() }) {
            failures += "$name: $REGISTRY parameter has a default"
        }
        return failures
    }

    private fun registryParameters(parameters: List<KtParameter>): List<KtParameter> =
        parameters.filter { it.typeReference?.text == REGISTRY }

    private fun parse(path: String): KtFile =
        KotlinSourceAnalyzer.parse(path, ProductionSourceCorpus.rootDir.resolve(path).readText())

    private fun classNamed(file: KtFile, name: String): KtClass? =
        PsiTreeUtil.findChildrenOfType(file, KtClass::class.java).firstOrNull { it.name == name }

    private fun annotationNames(element: KtAnnotated): Set<String> =
        element.annotationEntries.mapNotNull { it.shortName?.asString() }.toSet()

    private companion object {
        const val REGISTRY = "LiveOcrResultWrites"
        const val WRITER = "DocumentOcrStateImpl"
        const val SWEEP = "OrphanTextArtifactSweep"
        const val REGISTRY_PATH =
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/artifact/LiveOcrResultWrites.kt"
        const val WRITER_PATH =
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/DocumentOcrStateImpl.kt"
        const val SWEEP_PATH =
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/artifact/OrphanTextArtifactSweep.kt"
    }
}
