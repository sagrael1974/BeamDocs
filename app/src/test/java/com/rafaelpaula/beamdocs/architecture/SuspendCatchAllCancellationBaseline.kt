package com.rafaelpaula.beamdocs.architecture

/**
 * Suspend-context catch-alls that still swallow cancellation, measured on `2ab512a5` (C1.0).
 *
 * One entry per site: `file|declaration path|kind|#ordinal within that declaration`. No line
 * numbers, so an edit elsewhere in the file does not move an entry. The list only shrinks: slices
 * C1a-C1c fix sites and delete their entries in the same change, and
 * [SuspendCatchAllCancellationTest] fails when a fixed site is still listed. Never add an entry;
 * new code uses `suspendRunCatching`, `runCatchingNonSuspending` or one of the accepted catch shapes.
 */
internal val suspendCatchAllCancellationBaseline: List<String> = listOf(
    "app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/DocumentThumbnailRepairWorker.kt|DocumentThumbnailRepairWorker.doWork|runCatching|#1",
    "app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/WorkManagerPendingScanSessionFinalizeScheduler.kt|WorkManagerPendingScanSessionFinalizeScheduler.getState.workInfos|runCatching|#1",
    "app/src/main/java/com/rafaelpaula/beamdocs/documents/domain/intelligence/DocumentAnalyzer.kt|DocumentAnalyzer.resolveCorrectionMemoryBoost|runCatching|#1",
    "app/src/main/java/com/rafaelpaula/beamdocs/navigation/PdfViewerRoutePlatform.kt|AndroidPdfViewerRoutePlatform.openExternally|catch Exception|#1",
    "app/src/main/java/com/rafaelpaula/beamdocs/navigation/PdfViewerRoutePlatform.kt|AndroidPdfViewerRoutePlatform.print|catch Exception|#1",
    "app/src/main/java/com/rafaelpaula/beamdocs/navigation/PdfViewerRoutePlatform.kt|AndroidPdfViewerRoutePlatform.share|catch Exception|#1",
    "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/backup/EncryptedBackupCoordinator.kt|EncryptedBackupCoordinator.create.result|runCatching|#1",
    "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/backup/EncryptedBackupCoordinator.kt|EncryptedBackupCoordinator.restore.result|runCatching|#1",
)
