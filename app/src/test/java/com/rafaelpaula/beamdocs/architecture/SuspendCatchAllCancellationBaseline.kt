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
    "data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/ExternalPdfBackupWriter.kt|ExternalPdfBackupWriter.writeAutoDocument|runCatching|#1",
    "data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/ExternalPdfBackupWriter.kt|ExternalPdfBackupWriter.writeManualSnapshot|runCatching|#1",
    "data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/usecase/RunEncryptedRestoreUseCase.kt|RunEncryptedRestoreUseCase.invoke|catch Exception|#1",
    "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/artifact/LegacyArtifactDeletionRecovery.kt|LegacyArtifactDeletionRecovery.sweepOrphanPayloads|runCatching|#1",
    "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/artifact/LegacyArtifactDeletionRecovery.kt|LegacyArtifactDeletionRecovery.sweepOrphanTextArtifacts|runCatching|#1",
    "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/RestoredWorkspaceRepositoryImpl.kt|RestoredWorkspaceRepositoryImpl.resolveFolderIds.folderId|runCatching|#1",
    "data/ocr/src/main/java/com/rafaelpaula/beamdocs/ocr/data/AndroidMlKitLanguageDetector.kt|AndroidMlKitLanguageDetector.detect|runCatching|#1",
    "data/ocr/src/main/java/com/rafaelpaula/beamdocs/ocr/data/AndroidPreSaveHeaderRecognizer.kt|AndroidPreSaveHeaderRecognizer.recognizeReadablePdf|runCatching|#1",
    "data/ocr/src/main/java/com/rafaelpaula/beamdocs/ocr/data/OcrManager.kt|OcrManager.readNativePages|runCatching|#1",
    "data/ocr/src/main/java/com/rafaelpaula/beamdocs/ocr/data/OcrManager.kt|OcrManager.runBitmapOcrWithOptionalHighResRetry.highResPage|runCatching|#1",
    "data/ocr/src/main/java/com/rafaelpaula/beamdocs/ocr/data/worker/OcrDocumentAnalysis.kt|OcrDocumentAnalysis.analyze.detectedLanguage|runCatching|#1",
    "data/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/data/PdfSigningRepository.kt|PdfSigningRepository.renderPage|runCatching|#1",
    "domain/folders/src/main/java/com/rafaelpaula/beamdocs/documents/domain/usecase/FolderCommands.kt|FolderCommands.documentCountIn|catch Exception|#1",
    "domain/folders/src/main/java/com/rafaelpaula/beamdocs/documents/domain/usecase/FolderCommands.kt|FolderCommands.move|catch Exception|#1",
    "domain/folders/src/main/java/com/rafaelpaula/beamdocs/documents/domain/usecase/FolderCommands.kt|FolderCommands.runFolderCommand|catch Exception|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/CreateA4CopyUseCase.kt|CreateA4CopyUseCase.enqueueOcrBestEffort|runCatching|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/CreateA4CopyUseCase.kt|CreateA4CopyUseCase.enqueueOcrBestEffort|runCatching|#2",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailDocumentActions.kt|DocumentDetailDocumentActions.changeDocumentType|catch Exception|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailDocumentActions.kt|DocumentDetailDocumentActions.createA4Copy.result|catch Exception|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailDocumentActions.kt|DocumentDetailDocumentActions.deleteOrphan|runCatching|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailDocumentActions.kt|DocumentDetailDocumentActions.delete|catch Exception|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailDocumentActions.kt|DocumentDetailDocumentActions.rename|catch Exception|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailDocumentActions.kt|DocumentDetailDocumentActions.toggleFavorite|catch Exception|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailFolderCommands.kt|DocumentDetailFolderCommands.move|catch Exception|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailFolderCommands.kt|DocumentDetailFolderCommands.runFolderCommand|catch Exception|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailPostScanActions.kt|DocumentDetailPostScanActions.discard|catch Exception|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailPostScanActions.kt|DocumentDetailPostScanActions.recordSaveLearning|runCatching|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentPostScanReviewCommands.kt|DocumentPostScanReviewCommands.enqueueOcrBestEffort.snapshot|runCatching|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentPostScanReviewCommands.kt|DocumentPostScanReviewCommands.enqueueOcrBestEffort|runCatching|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentPostScanReviewCommands.kt|DocumentPostScanReviewCommands.enqueueOcrBestEffort|runCatching|#2",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentReminderCommands.kt|DocumentReminderCommands.delete|catch Exception|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentReminderCommands.kt|DocumentReminderCommands.upsert|catch Exception|#3",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentReminderCommands.kt|DocumentReminderCommands.upsert|runCatching|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentReminderCommands.kt|DocumentReminderCommands.upsert|runCatching|#2",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/PreSaveHeaderRecognitionCoordinator.kt|PreSaveHeaderRecognitionCoordinator.start.result|runCatching|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsDocumentActions.kt|DocumentsDocumentActions.confirmDelete|catch Exception|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsDocumentActions.kt|DocumentsDocumentActions.deleteReminder|catch Exception|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsDocumentActions.kt|DocumentsDocumentActions.share|catch Exception|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsDocumentActions.kt|DocumentsDocumentActions.sign|catch Exception|#1",
    "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsDocumentActions.kt|DocumentsDocumentActions.toggleFavorite|catch Exception|#1",
    "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/StagedPreSaveHeaderRecognitionUseCase.kt|DefaultStagedPreSaveHeaderRecognitionUseCase.invoke.result|runCatching|#1",
    "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/BackupSettingsViewModel.kt|BackupSettingsViewModel.onBackupFolderSelected.saveSucceeded|runCatching|#1",
    "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/BackupSettingsViewModel.kt|BackupSettingsViewModel.startManualBackup.result|runCatching|#1",
    "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/backup/AutoRestoreCoordinator.kt|AutoRestoreCoordinator.previewNow.previews|runCatching|#1",
    "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/backup/AutoRestoreCoordinator.kt|AutoRestoreCoordinator.previewNow|runCatching|#1",
    "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/backup/EncryptedBackupCoordinator.kt|EncryptedBackupCoordinator.create.result|runCatching|#1",
    "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/backup/EncryptedBackupCoordinator.kt|EncryptedBackupCoordinator.restore.result|runCatching|#1",
    "ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/DocumentShareActions.kt|handleOpen|catch Exception|#1",
    "ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/DocumentShareActions.kt|handlePrint|catch Exception|#1",
    "ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/DocumentShareActions.kt|handleShare|catch Exception|#1",
)
