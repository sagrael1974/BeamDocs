package com.rafaelpaula.beamdocs.architecture

import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtTypeAlias
import org.jetbrains.kotlin.psi.KtTypeReference
import org.jetbrains.kotlin.psi.KtUserType
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pins the fully qualified class name of every WorkManager worker (B4).
 *
 * WorkManager stores a worker's fully qualified class name in each work item when it is enqueued,
 * and `HiltWorkerFactory` creates the worker from that stored name when the item runs. A reminder
 * saved for next week therefore needs its worker class to keep the name it had when the work was
 * enqueued. A rename, a package move, a removal or a new worker is decided here, in the same slice
 * that handles work already stored under the old name.
 *
 * The expected names are literals on purpose: they must not be derived from the code they check.
 * The discovered side walks the shipped source sets (`main`, `release`, `debug`) of every production
 * module and collects each concrete class that extends a WorkManager worker base, directly, through
 * another production class, or through a type alias or import alias of one.
 *
 * Limits of a parse without type resolution: supertypes are matched by simple name across the whole
 * corpus, so an unrelated class that shares a simple name with a worker base (`Worker`, or an
 * intermediate base class) is reported as a worker. That fails closed. Kotlin sources only: there is
 * no production Java in this repository.
 */
class WorkerClassNameContractTest {

    @Test
    fun everyProductionWorkerKeepsItsPinnedClassName() {
        val discovered = discoveredWorkers(
            ProductionSourceCorpus.files(SHIPPED_SOURCE_SETS).map { file ->
                KotlinSourceAnalyzer.parse(file.path, file.readText())
            }
        )

        assertEquals(
            "WorkManager stores these class names in scheduled work. A rename, move, removal or new " +
                "worker must handle work stored under the old name; then update this list.",
            PINNED_WORKERS.sorted(),
            discovered.sorted(),
        )
    }

    @Test
    fun discoveryFindsDirectIndirectAndNestedWorkersOnly() {
        val source = """
            package sample.work

            import androidx.work.CoroutineWorker
            import androidx.work.ListenableWorker
            import androidx.work.Worker
            import androidx.work.CoroutineWorker as AliasedBase

            class DirectWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params)
            class PlainWorker(context: Context, params: WorkerParameters) : Worker(context, params)
            class QualifiedWorker(context: Context, params: WorkerParameters) :
                androidx.work.ListenableWorker(context, params)
            abstract class BaseWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params)
            class IndirectWorker(context: Context, params: WorkerParameters) : BaseWorker(context, params)
            class Outer {
                class NestedWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params)
            }
            typealias WorkBase = CoroutineWorker
            class TypeAliasWorker(context: Context, params: WorkerParameters) : WorkBase(context, params)
            class ImportAliasWorker(context: Context, params: WorkerParameters) : AliasedBase(context, params)
            fun probe() {
                class LocalWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params)
            }
            class NotAWorker : Runnable
            interface WorkerContract
        """.trimIndent()

        assertEquals(
            listOf(
                "local class LocalWorker in Sample.kt",
                "sample.work.DirectWorker",
                "sample.work.ImportAliasWorker",
                "sample.work.IndirectWorker",
                "sample.work.Outer.NestedWorker",
                "sample.work.PlainWorker",
                "sample.work.QualifiedWorker",
                "sample.work.TypeAliasWorker",
            ),
            discoveredWorkers(listOf(KotlinSourceAnalyzer.parse("Sample.kt", source))).sorted(),
        )
    }

    private fun discoveredWorkers(files: List<KtFile>): List<String> {
        val classes = files.flatMap { file ->
            PsiTreeUtil.findChildrenOfType(file, KtClass::class.java).filterNot { it.isInterface() }
        }
        val typeAliases = files.flatMap { file -> PsiTreeUtil.findChildrenOfType(file, KtTypeAlias::class.java) }
        val importAliases = files.flatMap { it.importDirectives }.mapNotNull { directive ->
            val alias = directive.aliasName ?: return@mapNotNull null
            directive.importedFqName?.shortName()?.asString()?.let { target -> alias to target }
        }
        val workerTypeNames = WORKER_BASE_TYPES.toMutableSet()
        do {
            val subclasses = classes
                .filter { klass -> superTypeNamesOf(klass).any(workerTypeNames::contains) }
                .mapNotNull { it.name }
            val aliases = typeAliases
                .filter { alias -> simpleNameOf(alias.getTypeReference()) in workerTypeNames }
                .mapNotNull { it.name }
            val imported = importAliases.filter { (_, target) -> target in workerTypeNames }.map { (alias, _) -> alias }
            val added = (subclasses + aliases + imported).filter(workerTypeNames::add)
        } while (added.isNotEmpty())
        return classes
            .filter { klass -> superTypeNamesOf(klass).any(workerTypeNames::contains) }
            .filterNot { klass ->
                klass.hasModifier(KtTokens.ABSTRACT_KEYWORD) || klass.hasModifier(KtTokens.SEALED_KEYWORD)
            }
            .map { klass ->
                klass.fqName?.asString() ?: "local class ${klass.name} in ${klass.containingKtFile.name}"
            }
    }

    private fun superTypeNamesOf(klass: KtClass): List<String> =
        klass.superTypeListEntries.mapNotNull { entry -> simpleNameOf(entry.typeReference) }

    private fun simpleNameOf(reference: KtTypeReference?): String? =
        (reference?.typeElement as? KtUserType)?.referencedName

    private companion object {
        val SHIPPED_SOURCE_SETS = listOf("main", "release", "debug")
        val WORKER_BASE_TYPES = setOf("ListenableWorker", "CoroutineWorker", "Worker", "RxWorker")
        val PINNED_WORKERS = listOf(
            "com.rafaelpaula.beamdocs.documents.data.worker.DocumentReminderWorker",
            "com.rafaelpaula.beamdocs.documents.data.worker.DocumentThumbnailRepairWorker",
            "com.rafaelpaula.beamdocs.documents.data.worker.PendingScanSessionFinalizeWorker",
            "com.rafaelpaula.beamdocs.worker.ArtifactMaterializationWorker",
            "com.rafaelpaula.beamdocs.backup.data.AutoBackupWorker",
            "com.rafaelpaula.beamdocs.backup.data.EncryptedBackupWorker",
            "com.rafaelpaula.beamdocs.ocr.data.worker.OcrWorker",
        )
    }
}
