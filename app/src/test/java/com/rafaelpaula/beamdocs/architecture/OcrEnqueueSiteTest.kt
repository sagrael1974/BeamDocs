package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Keeps the OCR request after a document write in one place (C3).
 *
 * Five callers used to call `OcrScheduler.enqueue` themselves, each with its own status writes,
 * snapshot check and failure handling. They now go through `EnqueueDocumentOcrUseCase`, whose
 * three modes name the differences. A new direct caller would bring a sixth policy back without
 * anyone deciding it, so the files that may name `OcrScheduler` at all are listed here:
 * the interface, its WorkManager adapter and DI binding, the shared use case, and the two
 * deletion paths, which only cancel OCR or re-enqueue it after a cancelled deletion.
 *
 * The analyzer parses without resolving types, so "names `OcrScheduler`" means imports it. A file in
 * the interface's own package needs no import; that package holds the interface and nothing that
 * schedules work, and the second test keeps it that way.
 */
class OcrEnqueueSiteTest {

    @Test
    fun onlyTheKnownFilesNameTheOcrScheduler() {
        val importers = ProductionSourceCorpus.models
            .filter { model -> OCR_SCHEDULER in model.imports || OCR_PACKAGE in model.imports }
            .map { it.sourceKey }
            .sorted()

        assertEquals(
            "Ask for OCR through EnqueueDocumentOcrUseCase; a new direct OcrScheduler user is decided here.",
            ALLOWED_IMPORTERS.sorted(),
            importers,
        )
    }

    @Test
    fun theSchedulerPackageDeclaresNoOtherCaller() {
        val callersInPackage = ProductionSourceCorpus.models
            .filter { model -> model.sourceKey.startsWith(OCR_PACKAGE_DIR) }
            .filter { model -> model.memberUsages.any { it.name == "enqueue" } }
            .map { it.sourceKey }

        assertEquals(emptyList<String>(), callersInPackage)
    }

    @Test
    fun onlyTheSharedUseCaseAndTheDeletionRepairEnqueue() {
        val enqueuers = ProductionSourceCorpus.models
            .filter { model -> model.sourceKey in ALLOWED_IMPORTERS && model.sourceKey !in SCHEDULER_ITSELF }
            .filter { model -> model.memberUsages.any { it.name == "enqueue" && it.receiver == "ocrScheduler" } }
            .map { it.sourceKey }
            .sorted()

        assertEquals(listOf(DELETE_USE_CASE, ENQUEUE_USE_CASE).sorted(), enqueuers)
    }

    private companion object {
        const val OCR_PACKAGE = "com.rafaelpaula.beamdocs.documents.domain.ocr"
        const val OCR_SCHEDULER = "$OCR_PACKAGE.OcrScheduler"
        const val OCR_PACKAGE_DIR = "domain/ocr/src/main/java/com/rafaelpaula/beamdocs/documents/domain/ocr/"
        const val ENQUEUE_USE_CASE =
            "domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/usecase/EnqueueDocumentOcrUseCase.kt"
        const val DELETE_USE_CASE =
            "domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/usecase/DeleteDocumentUseCase.kt"
        val SCHEDULER_ITSELF = setOf(
            "data/ocr/src/main/java/com/rafaelpaula/beamdocs/ocr/data/worker/WorkManagerOcrScheduler.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/core/di/SchedulerModule.kt",
        )
        val ALLOWED_IMPORTERS = SCHEDULER_ITSELF + setOf(
            ENQUEUE_USE_CASE,
            DELETE_USE_CASE,
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/DiscardPendingScanSessionUseCase.kt",
        )
    }
}
