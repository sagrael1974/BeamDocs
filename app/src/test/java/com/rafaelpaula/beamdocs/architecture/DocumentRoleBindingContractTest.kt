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
 * Every document role resolves to its one shared owner (B1): five roles to `DocumentsRepositoryImpl`,
 * `DocumentDeletion` to `DocumentDeletionImpl` (B3b) and `DocumentOcrState` to `DocumentOcrStateImpl`
 * (SEC2j), both moved out to keep the repository within its constructor dependency limit.
 *
 * The roles of one owner are views of one instance, so a second instance behind any role would
 * split the in-process state they share. Hilt hands out one instance when the implementation class
 * is `@Singleton`, the module lives in `SingletonComponent`, and each role is an unscoped `@Binds`
 * from that class. This gate reads those declarations.
 *
 * Limits of a parse without type resolution: names are matched as written. An aliased import, a
 * fully qualified role type, or a binding declared in another module is not followed, which errs
 * towards failing. Object identity at runtime was shown once, on a device, for `3de258f2`; this
 * test guards the declarations that identity rests on.
 */
class DocumentRoleBindingContractTest {

    @Test
    fun everyDocumentRoleIsBoundOnceToItsSingletonOwner() {
        val module = parse(MODULE_PATH)
        val impls = mapOf(
            REPOSITORY to parse(REPOSITORY_PATH),
            DELETION to parse(DELETION_PATH),
            OCR_STATE to parse(OCR_STATE_PATH),
        )

        assertEquals(
            "Each document role needs one unscoped @Binds from its @Singleton owner.",
            emptyList<String>(),
            violations(module, impls),
        )
    }

    @Test
    fun theGateFailsForEachBrokenDeclaration() {
        val impl = validImpls()
        val module = { body: String -> KotlinSourceAnalyzer.parse(MODULE_PATH, moduleSource(body)) }
        val allBindings = ROLE_OWNERS.entries.joinToString("\n") { (role, owner) -> binding(role, owner) }

        assertEquals(emptyList<String>(), violations(module(allBindings), impl))
        assertTrue(
            violations(module(allBindings), validImpls(unscoped = REPOSITORY)).contains("$REPOSITORY is not @Singleton"),
        )
        assertTrue(
            violations(module(allBindings), validImpls(unscoped = DELETION)).contains("$DELETION is not @Singleton"),
        )
        assertTrue(
            violations(
                module(allBindings.replace(binding("DocumentDeletion", DELETION), binding("DocumentDeletion", REPOSITORY))),
                impl,
            ).contains("DocumentDeletion: binds ($REPOSITORY), not ($DELETION)"),
        )
        assertTrue(
            violations(module(allBindings.replace(binding("DocumentDeletion", DELETION), "")), impl)
                .contains("DocumentDeletion: 0 @Binds"),
        )
        assertTrue(
            violations(module(allBindings + "\n" + binding("DocumentQueries", REPOSITORY)), impl)
                .contains("DocumentQueries: 2 @Binds"),
        )
        assertTrue(
            violations(module(allBindings), validImpls(unscoped = OCR_STATE)).contains("$OCR_STATE is not @Singleton"),
        )
        assertTrue(
            violations(
                module(
                    allBindings.replace(binding("DocumentOcrState", OCR_STATE), binding("DocumentOcrState", REPOSITORY)),
                ),
                impl,
            ).contains("DocumentOcrState: binds ($REPOSITORY), not ($OCR_STATE)"),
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

    private fun violations(module: KtFile, impls: Map<String, KtFile>): List<String> {
        val failures = mutableListOf<String>()

        ROLE_OWNERS.values.distinct().forEach { owner ->
            val implClass = impls[owner]?.let { classNamed(it, owner) }
            if (implClass == null || "Singleton" !in annotationNames(implClass)) {
                failures += "$owner is not @Singleton"
            }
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
        ROLE_OWNERS.forEach { (role, owner) ->
            val forRole = bindings.filter { it.typeReference?.text == role }
            if (forRole.size != 1) {
                failures += "$role: ${forRole.size} @Binds"
                return@forEach
            }
            val parameterTypes = forRole.single().valueParameters.map { it.typeReference?.text }
            if (parameterTypes != listOf(owner)) {
                failures += "$role: binds (${parameterTypes.joinToString()}), not ($owner)"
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

    private fun validImpls(unscoped: String? = null): Map<String, KtFile> =
        listOf(REPOSITORY to REPOSITORY_PATH, DELETION to DELETION_PATH, OCR_STATE to OCR_STATE_PATH).associate { (owner, path) ->
            val scope = if (owner == unscoped) "" else "@Singleton\n"
            owner to KotlinSourceAnalyzer.parse(path, "${scope}class $owner @Inject constructor()\n")
        }

    private fun binding(role: String, impl: String) =
        "@Binds abstract fun bind$role(impl: $impl): $role"

    private fun moduleSource(body: String) =
        "@Module\n@InstallIn(SingletonComponent::class)\nabstract class $MODULE {\n$body\n}\n"

    private companion object {
        const val REPOSITORY = "DocumentsRepositoryImpl"
        const val DELETION = "DocumentDeletionImpl"
        const val OCR_STATE = "DocumentOcrStateImpl"
        const val MODULE = "RepositoryModule"
        const val MODULE_PATH = "app/src/main/java/com/rafaelpaula/beamdocs/core/di/RepositoryModule.kt"
        const val REPOSITORY_PATH =
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/DocumentsRepositoryImpl.kt"
        const val DELETION_PATH =
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/DocumentDeletionImpl.kt"
        const val OCR_STATE_PATH =
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/DocumentOcrStateImpl.kt"

        /**
         * Named one by one, each with its owner, so a role added without a binding, a binding
         * dropped, or a role moved to another class is decided here.
         */
        val ROLE_OWNERS = linkedMapOf(
            "DocumentQueries" to REPOSITORY,
            "DocumentCommands" to REPOSITORY,
            "DocumentCreation" to REPOSITORY,
            "PendingDocuments" to REPOSITORY,
            "DocumentOcrState" to OCR_STATE,
            "DocumentDeletion" to DELETION,
            "DocumentMaintenance" to REPOSITORY,
        )
    }
}
