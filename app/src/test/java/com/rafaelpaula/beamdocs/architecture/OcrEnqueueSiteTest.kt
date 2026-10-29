package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Keeps the OCR request after a document write in one place (C3).
 *
 * Five callers used to call `OcrScheduler.enqueue` themselves, each with its own status writes,
 * snapshot check and failure handling. They now go through `EnqueueDocumentOcrUseCase`, whose
 * three modes name the differences. A new direct caller would bring a sixth policy back without
 * anyone deciding it, so the files that may name `OcrScheduler` at all are listed here: its
 * WorkManager adapter and DI binding, the shared use case, and `DeleteDocumentUseCase`, which
 * cancels OCR and re-enqueues it after a cancelled draft deletion. Of those, only the shared use
 * case and the deletion repair may call `enqueue`.
 *
 * Limits of a parse without type resolution:
 * - "Names `OcrScheduler`" means imports it, directly or with the package wildcard. A file in the
 *   interface's own package needs no import; that package holds the interface and nothing that
 *   schedules work, and [theSchedulerPackageCallsNoEnqueue] keeps it that way. A class that gets
 *   a scheduler without naming its type (a generic or `Any` parameter) is not seen.
 * - `enqueue` is matched by name, not by receiver type: any `x.enqueue(...)` or `x::enqueue` in an
 *   importing file counts, whatever the receiver is called. A same-named call on another type in
 *   such a file counts too, which errs towards failing.
 */
class OcrEnqueueSiteTest {

    @Test
    fun onlyTheKnownFilesNameTheOcrScheduler() {
        assertEquals(
            "Ask for OCR through EnqueueDocumentOcrUseCase; a new direct OcrScheduler user is decided here.",
            ALLOWED_IMPORTERS.sorted(),
            importers().map { it.sourceKey }.sorted(),
        )
    }

    @Test
    fun theSchedulerPackageCallsNoEnqueue() {
        val callersInPackage = ProductionSourceCorpus.models
            .filter { model -> model.sourceKey.startsWith(OCR_PACKAGE_DIR) }
            .filter { model -> model.memberUsages.any { it.name == ENQUEUE } }
            .map { it.sourceKey }

        assertEquals(emptyList<String>(), callersInPackage)
    }

    @Test
    fun onlyTheSharedUseCaseAndTheDeletionRepairEnqueue() {
        val enqueuers = importers()
            .filter { model -> model.memberUsages.any { it.name == ENQUEUE } }
            .map { it.sourceKey }
            .sorted()

        assertEquals(listOf(DELETE_USE_CASE, ENQUEUE_USE_CASE).sorted(), enqueuers)
    }

    private fun importers(): List<KotlinSourceModel> =
        ProductionSourceCorpus.models.filter { model ->
            OCR_SCHEDULER in model.imports || OCR_PACKAGE in model.imports
        }

    private companion object {
        const val ENQUEUE = "enqueue"
        const val OCR_PACKAGE = "com.rafaelpaula.beamdocs.documents.domain.ocr"
        const val OCR_SCHEDULER = "$OCR_PACKAGE.OcrScheduler"
        const val OCR_PACKAGE_DIR = "domain/ocr/src/main/java/com/rafaelpaula/beamdocs/documents/domain/ocr/"
        const val ENQUEUE_USE_CASE =
            "domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/usecase/EnqueueDocumentOcrUseCase.kt"
        const val DELETE_USE_CASE =
            "domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/usecase/DeleteDocumentUseCase.kt"
        val ALLOWED_IMPORTERS = setOf(
            "data/ocr/src/main/java/com/rafaelpaula/beamdocs/ocr/data/worker/WorkManagerOcrScheduler.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/core/di/SchedulerModule.kt",
            ENQUEUE_USE_CASE,
            DELETE_USE_CASE,
        )
    }
}
