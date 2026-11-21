package com.rafaelpaula.beamdocs.architecture

import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtFile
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
 * module and collects each concrete class that extends a WorkManager worker base, directly or
 * through another production class.
 *
 * Limits of a parse without type resolution: supertypes are matched by their simple name as
 * written, so an import alias of a worker base would hide a worker, and an unrelated class named
 * `Worker` would be reported as one.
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

            class DirectWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params)
            class PlainWorker(context: Context, params: WorkerParameters) : Worker(context, params)
            class QualifiedWorker(context: Context, params: WorkerParameters) :
                androidx.work.ListenableWorker(context, params)
            abstract class BaseWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params)
            class IndirectWorker(context: Context, params: WorkerParameters) : BaseWorker(context, params)
            class Outer {
                class NestedWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params)
            }
            class NotAWorker : Runnable
            interface WorkerContract
        """.trimIndent()

        assertEquals(
            listOf(
                "sample.work.DirectWorker",
                "sample.work.IndirectWorker",
                "sample.work.Outer.NestedWorker",
                "sample.work.PlainWorker",
                "sample.work.QualifiedWorker",
            ),
            discoveredWorkers(listOf(KotlinSourceAnalyzer.parse("Sample.kt", source))).sorted(),
        )
    }

    private fun discoveredWorkers(files: List<KtFile>): List<String> {
        val classes = files.flatMap { file ->
            PsiTreeUtil.findChildrenOfType(file, KtClass::class.java).filterNot { it.isInterface() }
        }
        val workerTypeNames = WORKER_BASE_TYPES.toMutableSet()
        do {
            val added = classes
                .filter { klass -> superTypeNamesOf(klass).any(workerTypeNames::contains) }
                .mapNotNull { it.name }
                .filter(workerTypeNames::add)
        } while (added.isNotEmpty())
        return classes
            .filter { klass -> superTypeNamesOf(klass).any(workerTypeNames::contains) }
            .filterNot { klass ->
                klass.hasModifier(KtTokens.ABSTRACT_KEYWORD) || klass.hasModifier(KtTokens.SEALED_KEYWORD)
            }
            .map { klass -> checkNotNull(klass.fqName) { "local worker class ${klass.name}" }.asString() }
    }

    private fun superTypeNamesOf(klass: KtClass): List<String> =
        klass.superTypeListEntries.mapNotNull { entry ->
            (entry.typeReference?.typeElement as? KtUserType)?.referencedName
        }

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
