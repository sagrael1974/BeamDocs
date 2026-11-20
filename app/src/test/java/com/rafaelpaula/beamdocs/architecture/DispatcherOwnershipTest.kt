package com.rafaelpaula.beamdocs.architecture

import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtImportDirective
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtPackageDirective
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * B2: blocking work runs on the injected `CoroutineDispatchers`, built once in `PlatformModule`.
 *
 * `Dispatchers.IO` and `Dispatchers.Default` may be named in production code (`main`, `release`
 * and `debug`) only at the exact sites in [ALLOWED], each with its reason. The gate reads the
 * parsed source, so it also sees a fully qualified `kotlinx.coroutines.Dispatchers.IO`, an aliased
 * `Dispatchers` import, a bare `Dispatchers` handed around as a value, and a member import
 * (`import kotlinx.coroutines.Dispatchers.IO`, after which a bare `IO` names nothing the gate
 * could see; the import itself is the violation). A constructor or function parameter of type
 * `CoroutineDispatchers` or `CoroutineDispatcher` may not have a default either: a default is a
 * second place that picks the dispatcher, and it hides a missing injection. A type alias for
 * either type is not resolved.
 *
 * `Dispatchers.Main` and `Dispatchers.Unconfined` are out of this gate's scope.
 */
class DispatcherOwnershipTest {

    @Test
    fun ioAndDefaultAreNamedOnlyWhereTheDispatchersAreBuilt() {
        val files = ProductionSourceCorpus.files(SOURCE_SETS)
        assertTrue(
            "The dispatcher gate scanned ${files.size} files; the corpus is broken.",
            files.size > MIN_EXPECTED_FILES,
        )

        val found = files
            .map { file -> file.relativeTo(ProductionSourceCorpus.rootDir).invariantSeparatorsPath to file.readText() }
            // Every shape this gate looks for spells `Dispatchers` (import, alias or qualifier) or
            // declares a dispatcher type; a file with neither cannot hold one, so it is not parsed.
            .filter { (_, text) -> "Dispatchers" in text || "CoroutineDispatcher" in text }
            .flatMap { (sourceKey, text) -> sitesIn(sourceKey, KotlinSourceAnalyzer.parse(sourceKey, text)) }

        val allowed = ALLOWED.map { it.site }
        // Counted, not a set: PlatformModule names Dispatchers.Default twice, and losing one of
        // the two is a stale allowance too.
        val missing = allowed.groupingBy { it }.eachCount()
            .filter { (site, expected) -> found.count { it == site } < expected }
            .keys
        assertTrue(
            "The dispatcher gate no longer finds its allowed sites; it may be scanning nothing. " +
                "Missing: $missing",
            missing.isEmpty(),
        )
        assertEquals(
            "Name Dispatchers.IO/Default only where CoroutineDispatchers is built (PlatformModule). " +
                "Inject CoroutineDispatchers and use dispatchers.io / dispatchers.default instead; " +
                "a parameter of a dispatcher type takes no default.",
            allowed.sortedBy(Site::toString),
            found.sortedBy(Site::toString),
        )
    }

    @Test
    fun theGateSeesEveryShapeOfAHardCodedDispatcher() {
        val source = """
            package sample

            import kotlinx.coroutines.Dispatchers
            import kotlinx.coroutines.Dispatchers as D
            import kotlinx.coroutines.Dispatchers.IO
            import kotlinx.coroutines.Dispatchers.Main
            import kotlinx.coroutines.withContext

            class Repository(
                private val io: CoroutineDispatcher = Dispatchers.IO,
                private val dispatchers: CoroutineDispatchers = provided(),
            ) {
                suspend fun read() = withContext(IO) { }
                suspend fun render(dispatcher: CoroutineDispatcher = provided()) = withContext(dispatcher) { }
                suspend fun qualified() = withContext(kotlinx.coroutines.Dispatchers.Default) { }
                suspend fun aliased() = withContext(D.IO) { }
                fun handedAround() = Dispatchers
                suspend fun ui() = withContext(Dispatchers.Main) { }
                suspend fun unconfined() = withContext(Dispatchers.Unconfined) { }
            }
        """.trimIndent()

        val shapes = sitesIn(SAMPLE, KotlinSourceAnalyzer.parse(SAMPLE, source)).map { it.declaration to it.shape }

        assertEquals(
            listOf(
                IMPORTS to "import kotlinx.coroutines.Dispatchers.IO",
                "Repository" to "default value for io: CoroutineDispatcher",
                "Repository" to "default value for dispatchers: CoroutineDispatchers",
                "Repository.render" to "default value for dispatcher: CoroutineDispatcher",
                "Repository" to "Dispatchers.IO",
                "Repository.qualified" to "Dispatchers.Default",
                "Repository.aliased" to "Dispatchers.IO",
                "Repository.handedAround" to "Dispatchers",
            ).sortedBy { it.toString() },
            shapes.sortedBy { it.toString() },
        )
    }

    private data class Site(val sourceKey: String, val declaration: String, val shape: String)

    private class Allowed(val site: Site, @Suppress("unused") val reason: String)

    private fun sitesIn(sourceKey: String, file: KtFile): List<Site> {
        val receivers = mutableSetOf(DISPATCHERS)
        val sites = mutableListOf<Site>()
        file.importDirectives.forEach { directive ->
            val imported = directive.importedFqName?.asString() ?: return@forEach
            when {
                imported == DISPATCHERS_FQ && directive.isAllUnder ->
                    sites += Site(sourceKey, IMPORTS, "import $DISPATCHERS_FQ.*")
                imported == DISPATCHERS_FQ -> directive.aliasName?.let(receivers::add)
                imported.startsWith("$DISPATCHERS_FQ.") &&
                    imported.substringAfterLast('.') !in OUT_OF_SCOPE_MEMBERS ->
                    sites += Site(sourceKey, IMPORTS, "import $imported")
            }
        }
        PsiTreeUtil.findChildrenOfType(file, KtNameReferenceExpression::class.java)
            .filter { reference -> reference.getReferencedName() in receivers }
            .filterNot { reference -> reference.isInside<KtImportDirective>() || reference.isInside<KtPackageDirective>() }
            .forEach { reference ->
                // `kotlinx.coroutines.Dispatchers` is one qualifier, whose selector is the reference.
                val qualifier = (reference.parent as? KtDotQualifiedExpression)
                    ?.takeIf { it.selectorExpression === reference && it.receiverExpression.text == COROUTINES_PACKAGE }
                    ?: reference
                val member = (qualifier.parent as? KtDotQualifiedExpression)
                    ?.takeIf { it.receiverExpression === qualifier }
                    ?.let { (it.selectorExpression as? KtNameReferenceExpression)?.getReferencedName() }
                if (member in OUT_OF_SCOPE_MEMBERS) return@forEach
                sites += Site(sourceKey, declarationOf(reference), member?.let { "$DISPATCHERS.$it" } ?: DISPATCHERS)
            }
        // Constructor and function parameters alike: either default picks a dispatcher.
        PsiTreeUtil.findChildrenOfType(file, KtParameter::class.java)
            .filter { parameter -> parameter.hasDefaultValue() }
            .forEach { parameter ->
                val type = parameter.typeReference?.text?.removeSuffix("?")?.substringAfterLast('.')
                if (type in DISPATCHER_TYPES) {
                    sites += Site(sourceKey, declarationOf(parameter), "default value for ${parameter.name}: $type")
                }
            }
        return sites
    }

    private inline fun <reified T : PsiElement> PsiElement.isInside(): Boolean =
        PsiTreeUtil.getParentOfType(this, T::class.java) != null

    /** The named declarations around [element], outermost first: `Class.function` or `Class.property`. */
    private fun declarationOf(element: PsiElement): String =
        generateSequence(element.parent) { it.parent }
            .mapNotNull { node ->
                when (node) {
                    is KtNamedFunction -> node.name
                    is KtProperty -> node.name
                    is KtClassOrObject -> node.name
                    else -> null
                }
            }
            .toList()
            .asReversed()
            .joinToString(".")

    private companion object {
        val SOURCE_SETS = listOf("main", "release", "debug")
        const val MIN_EXPECTED_FILES = 500
        const val DISPATCHERS = "Dispatchers"
        const val COROUTINES_PACKAGE = "kotlinx.coroutines"
        const val DISPATCHERS_FQ = "$COROUTINES_PACKAGE.$DISPATCHERS"
        const val IMPORTS = "<imports>"
        const val SAMPLE = "sample/src/main/Sample.kt"
        val OUT_OF_SCOPE_MEMBERS = setOf("Main", "Unconfined")
        val DISPATCHER_TYPES = setOf("CoroutineDispatchers", "CoroutineDispatcher")

        const val PLATFORM_MODULE = "app/src/main/java/com/rafaelpaula/beamdocs/core/di/PlatformModule.kt"
        const val SCANNER_APP = "app/src/main/java/com/rafaelpaula/beamdocs/ScannerApp.kt"
        const val OCR_TEXT_VIEWER =
            "ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/OcrTextViewer.kt"
        const val COROUTINE_DISPATCHERS =
            "core/common/src/main/java/com/rafaelpaula/beamdocs/core/common/CoroutineDispatchers.kt"

        val ALLOWED = listOf(
            Allowed(
                Site(PLATFORM_MODULE, "PlatformModule.provideCoroutineDispatchers", "Dispatchers.IO"),
                "The one place the production io is built.",
            ),
            Allowed(
                Site(PLATFORM_MODULE, "PlatformModule.provideCoroutineDispatchers", "Dispatchers.Default"),
                "The one place the production default is built.",
            ),
            Allowed(
                Site(PLATFORM_MODULE, "PlatformModule.provideCoroutineDispatchers", "Dispatchers.Default"),
                "The renderer is two lanes of the production default, built here.",
            ),
            Allowed(
                Site(SCANNER_APP, "ScannerApp.appScope", "Dispatchers.IO"),
                "The Application's scope is built with the object, before Hilt injects its fields.",
            ),
            Allowed(
                Site(OCR_TEXT_VIEWER, "DocumentTextPanel.viewerText", "Dispatchers.Default"),
                "A stateless composable's produceState has no injection seam; moving the text " +
                    "preparation into a ViewModel is UI work outside B2.",
            ),
            Allowed(
                Site(COROUTINE_DISPATCHERS, "CoroutineDispatchers", "default value for renderer: CoroutineDispatcher"),
                "The contract itself: a renderer that is not configured shares the injected default.",
            ),
        )
    }
}
