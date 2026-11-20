package com.rafaelpaula.beamdocs.architecture

import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.KtAnnotated
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every document role resolves to one shared `DocumentsRepositoryImpl` (B1).
 *
 * The roles are views of one repository, so a second instance behind any role would split the
 * in-process state they share. Hilt hands out one instance when the
 * implementation class is `@Singleton`, the module lives in `SingletonComponent`, and each role is
 * an unscoped `@Binds` from that class. This gate reads those declarations.
 *
 * Limits of a parse without type resolution: names are matched as written. An aliased import, a
 * fully qualified role type, or a binding declared in another module is not followed, which errs
 * towards failing. Object identity at runtime was shown once, on a device, for `3de258f2`; this
 * test guards the declarations that identity rests on.
 */
class DocumentRoleBindingContractTest {

    @Test
    fun everyDocumentRoleIsBoundOnceToTheSingletonRepository() {
        val module = parse(MODULE_PATH)
        val impl = parse(IMPL_PATH)

        assertEquals(
            "Each document role needs one unscoped @Binds from a @Singleton DocumentsRepositoryImpl.",
            emptyList<String>(),
            violations(module, impl),
        )
    }

    @Test
    fun theGateFailsForEachBrokenDeclaration() {
        val impl = KotlinSourceAnalyzer.parse(IMPL_PATH, VALID_IMPL)
        val module = { body: String -> KotlinSourceAnalyzer.parse(MODULE_PATH, moduleSource(body)) }
        val allBindings = ROLES.joinToString("\n") { binding(it) }

        assertEquals(emptyList<String>(), violations(module(allBindings), impl))
        assertTrue(
            violations(module(allBindings), KotlinSourceAnalyzer.parse(IMPL_PATH, VALID_IMPL.replace("@Singleton\n", "")))
                .contains("$IMPL is not @Singleton"),
        )
        assertTrue(
            violations(module(allBindings.replace(binding("DocumentDeletion"), "")), impl)
                .contains("DocumentDeletion: 0 @Binds"),
        )
        assertTrue(
            violations(module(allBindings + "\n" + binding("DocumentQueries")), impl)
                .contains("DocumentQueries: 2 @Binds"),
        )
        assertTrue(
            violations(
                module(allBindings.replace(binding("DocumentOcrState"), binding("DocumentOcrState", "OtherImpl"))),
                impl,
            ).contains("DocumentOcrState: binds (OtherImpl), not ($IMPL)"),
        )
        assertTrue(
            violations(
                KotlinSourceAnalyzer.parse(
                    MODULE_PATH,
                    moduleSource(allBindings).replace("SingletonComponent::class", "ViewModelComponent::class"),
                ),
                impl,
            ).contains("RepositoryModule is not @InstallIn(SingletonComponent::class)"),
        )
    }

    private fun violations(module: KtFile, impl: KtFile): List<String> {
        val failures = mutableListOf<String>()

        val implClass = classNamed(impl, IMPL)
        if (implClass == null || "Singleton" !in annotationNames(implClass)) {
            failures += "$IMPL is not @Singleton"
        }

        val moduleClass = classNamed(module, MODULE)
        val installedInSingleton = moduleClass?.annotationEntries.orEmpty().any { entry ->
            entry.shortName?.asString() == "InstallIn" &&
                entry.valueArguments.map { it.getArgumentExpression()?.text } == listOf("SingletonComponent::class")
        }
        if (!installedInSingleton) failures += "$MODULE is not @InstallIn(SingletonComponent::class)"

        val bindings = moduleClass?.declarations.orEmpty()
            .filterIsInstance<KtNamedFunction>()
            .filter { "Binds" in annotationNames(it) }
        ROLES.forEach { role ->
            val forRole = bindings.filter { it.typeReference?.text == role }
            if (forRole.size != 1) {
                failures += "$role: ${forRole.size} @Binds"
                return@forEach
            }
            val parameterTypes = forRole.single().valueParameters.map { it.typeReference?.text }
            if (parameterTypes != listOf(IMPL)) {
                failures += "$role: binds (${parameterTypes.joinToString()}), not ($IMPL)"
            }
        }
        return failures
    }

    private fun parse(path: String): KtFile =
        KotlinSourceAnalyzer.parse(path, ProductionSourceCorpus.rootDir.resolve(path).readText())

    private fun classNamed(file: KtFile, name: String): KtClass? =
        PsiTreeUtil.findChildrenOfType(file, KtClass::class.java).firstOrNull { it.name == name }

    private fun annotationNames(element: KtAnnotated): Set<String> =
        element.annotationEntries.mapNotNull { it.shortName?.asString() }.toSet()

    private fun binding(role: String, impl: String = IMPL) =
        "@Binds abstract fun bind$role(impl: $impl): $role"

    private fun moduleSource(body: String) =
        "@Module\n@InstallIn(SingletonComponent::class)\nabstract class $MODULE {\n$body\n}\n"

    private companion object {
        const val IMPL = "DocumentsRepositoryImpl"
        const val MODULE = "RepositoryModule"
        const val MODULE_PATH = "app/src/main/java/com/rafaelpaula/beamdocs/core/di/RepositoryModule.kt"
        const val IMPL_PATH =
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/DocumentsRepositoryImpl.kt"
        const val VALID_IMPL = "@Singleton\nclass DocumentsRepositoryImpl @Inject constructor()\n"

        /** Named one by one so a role added without a binding, or a binding dropped, is decided here. */
        val ROLES = listOf(
            "DocumentQueries",
            "DocumentCommands",
            "DocumentCreation",
            "PendingDocuments",
            "DocumentOcrState",
            "DocumentDeletion",
            "DocumentMaintenance",
        )
    }
}
