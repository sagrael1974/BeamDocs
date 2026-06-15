package com.rafaelpaula.beamdocs.scanner.usecase

import android.content.Context
import android.provider.OpenableColumns
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.file.NotEnoughSpaceException
import com.rafaelpaula.beamdocs.core.file.PdfValidationError
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.scanner.cleanup.PdfScanEnhancer
import com.rafaelpaula.beamdocs.scanner.cleanup.ScanCleanupResult
import com.rafaelpaula.beamdocs.scanner.ui.ScanError
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.first

class CommitScannedDocumentUseCase @Inject constructor(
    private val documentStore: SecureDocumentStore,
    private val pdfScanEnhancer: PdfScanEnhancer,
    private val repository: DocumentsRepository,
    private val settingsRepository: DocumentSettingsRepository,
    private val ocrScheduler: OcrScheduler,
    private val errorTracker: ErrorTracker,
    private val privacyLogger: PrivacyLogger,
    @ApplicationContext private val context: Context
) {
    suspend operator fun invoke(request: CommitScannedDocumentRequest): CommitScannedDocumentResult {
        val quotaFailure = validateQuota(request)
        if (quotaFailure != null) return quotaFailure

        if (request.sourceType == SOURCE_TYPE_IMPORT && !isImportablePdf(request.uri)) {
            return CommitScannedDocumentResult.Failure(
                error = ScanError.PdfUnreadable,
                analyticsKey = "import_not_pdf"
            )
        }

        val fileName = resolveFileName(request)
        val savedPath = try {
            documentStore.savePdf(request.uri, fileName)
        } catch (e: NotEnoughSpaceException) {
            return CommitScannedDocumentResult.Failure(
                error = ScanError.NoStorage,
                analyticsKey = "no_storage"
            )
        }

        if (savedPath == null) {
            return CommitScannedDocumentResult.Failure(
                error = ScanError.SaveFailed,
                analyticsKey = "save_io_error"
            )
        }

        val effectivePath = resolveEffectivePdfPath(savedPath, request.sourceType)
        val validation = documentStore.validatePdf(effectivePath)
        if (validation is PdfValidationResult.Invalid) {
            deleteDraftArtifacts(savedPath = savedPath, effectivePath = effectivePath)
            return CommitScannedDocumentResult.Failure(
                error = validation.error.toScanError(),
                analyticsKey = "pdf_validation_${validation.error.analyticsKey}"
            )
        }

        val resolvedPageCount = (validation as PdfValidationResult.Valid).pageCount
        val reportedPageCount = request.reportedPageCount
        if (reportedPageCount != null && reportedPageCount != resolvedPageCount) {
            privacyLogger.debug(
                SafeErrorCode.of("scan_page_count_corrected"),
                PrivacyMetadata.of(
                    "reportedPages" to PrivacySafeString.count(reportedPageCount),
                    "resolvedPages" to PrivacySafeString.count(resolvedPageCount)
                )
            )
        }

        val thumbnailPath = documentStore.generateThumbnail(effectivePath)
        val securePath = documentStore.securePdf(effectivePath)
        if (securePath == null) {
            deleteDraftArtifacts(
                savedPath = savedPath,
                effectivePath = effectivePath,
                thumbnailPath = thumbnailPath
            )
            return CommitScannedDocumentResult.Failure(
                error = ScanError.SaveFailed,
                analyticsKey = "secure_store_failed"
            )
        }

        if (effectivePath != savedPath) {
            documentStore.deleteArtifact(savedPath)
        }

        val documentId = try {
            repository.saveDocument(
                fileName = fileName,
                fileUri = securePath,
                thumbnailUri = thumbnailPath,
                pageCount = resolvedPageCount,
                requiresSignature = request.requiresSignature,
                sourceType = request.sourceType,
                isPending = true
            )
        } catch (e: Exception) {
            privacyLogger.error(SafeErrorCode.of("scan_db_insert_failed"))
            errorTracker.logNonFatal(e, "db_save_failed")
            documentStore.deleteArtifact(securePath)
            thumbnailPath?.let(documentStore::deleteArtifact)
            return CommitScannedDocumentResult.Failure(
                error = ScanError.SaveFailed,
                analyticsKey = "db_save_failed"
            )
        }

        privacyLogger.debug(
            SafeErrorCode.of("scan_pending_document_created"),
            documentMetadata(documentId)
        )
        enqueueOcrWork(documentId)

        return CommitScannedDocumentResult.Success(
            documentId = documentId,
            pageCount = resolvedPageCount
        )
    }

    private suspend fun validateQuota(
        request: CommitScannedDocumentRequest
    ): CommitScannedDocumentResult.Failure? {
        if (request.sourceType != SOURCE_TYPE_SCAN || request.isProUnlocked) return null

        val remainingPages = settingsRepository.scanPageQuotaFlow.first().remainingPages
        val requestedPages = request.reportedPageCount ?: return if (remainingPages <= 0) {
            CommitScannedDocumentResult.Failure(
                error = ScanError.FreePageLimitReached,
                analyticsKey = "free_monthly_page_limit_exceeded"
            )
        } else {
            null
        }

        return if (requestedPages > remainingPages) {
            CommitScannedDocumentResult.Failure(
                error = ScanError.FreePageLimitReached,
                analyticsKey = "free_monthly_page_limit_exceeded"
            )
        } else {
            null
        }
    }

    private suspend fun resolveEffectivePdfPath(
        savedPath: String,
        sourceType: String
    ): String {
        if (sourceType != SOURCE_TYPE_SCAN) return savedPath
        return when (val result = pdfScanEnhancer.enhanceScannedPdf(savedPath)) {
            is ScanCleanupResult.Enhanced -> result.filePath
            is ScanCleanupResult.Failed -> {
                privacyLogger.debug(SafeErrorCode.of("scan_cleanup_fallback_${result.reason.name.lowercase()}"))
                savedPath
            }
            is ScanCleanupResult.Skipped -> {
                privacyLogger.debug(SafeErrorCode.of("scan_cleanup_skipped_${result.reason.name.lowercase()}"))
                savedPath
            }
        }
    }

    private fun resolveFileName(request: CommitScannedDocumentRequest): String {
        val baseName = if (request.sourceType == SOURCE_TYPE_IMPORT) {
            resolveDisplayName(request.uri) ?: request.fallbackFileName
        } else {
            request.requestedName ?: request.fallbackFileName
        }
        return if (baseName.endsWith(PDF_FILE_EXTENSION, ignoreCase = true)) {
            baseName
        } else {
            "$baseName$PDF_FILE_EXTENSION"
        }
    }

    private fun resolveDisplayName(uri: OperationalUri): String? {
        return try {
            context.contentResolver.query(
                uri.unwrapForOperation(),
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else null
            }
        } catch (e: Exception) {
            privacyLogger.warn(SafeErrorCode.of("import_display_name_lookup_failed"))
            null
        }
    }

    private fun isImportablePdf(uri: OperationalUri): Boolean {
        val mimeType = try {
            context.contentResolver.getType(uri.unwrapForOperation())
        } catch (e: Exception) {
            privacyLogger.debug(SafeErrorCode.of("import_mime_type_lookup_failed"))
            null
        }
        if (mimeType.equals(PDF_MIME_TYPE, ignoreCase = true)) return true

        val displayName = resolveDisplayName(uri) ?: return false
        return displayName.lowercase(Locale.ROOT).endsWith(PDF_FILE_EXTENSION)
    }

    private suspend fun enqueueOcrWork(documentId: Long) {
        try {
            repository.updateOcrStatus(documentId, null, OcrStatus.PENDING)
            ocrScheduler.enqueue(documentId)
        } catch (e: Exception) {
            privacyLogger.error(SafeErrorCode.of("ocr_enqueue_failed"), documentMetadata(documentId))
            errorTracker.logNonFatal(e, "ocr_enqueue_failed")
            runCatching {
                repository.updateOcrStatus(documentId, null, OcrStatus.FAILED)
            }
        }
    }

    private fun deleteDraftArtifacts(
        savedPath: String,
        effectivePath: String,
        thumbnailPath: String? = null
    ) {
        documentStore.deleteArtifact(effectivePath)
        if (effectivePath != savedPath) {
            documentStore.deleteArtifact(savedPath)
        }
        thumbnailPath?.let(documentStore::deleteArtifact)
    }

    private fun documentMetadata(documentId: Long): PrivacyMetadata =
        PrivacyMetadata.of("documentRef" to DocumentRef.fromId(documentId).asMetadataValue())
}

data class CommitScannedDocumentRequest(
    val requestedName: String?,
    val fallbackFileName: String,
    val uri: OperationalUri,
    val reportedPageCount: Int?,
    val sourceType: String,
    val requiresSignature: Boolean,
    val isProUnlocked: Boolean
)

sealed interface CommitScannedDocumentResult {
    data class Success(
        val documentId: Long,
        val pageCount: Int
    ) : CommitScannedDocumentResult

    data class Failure(
        val error: ScanError,
        val analyticsKey: String
    ) : CommitScannedDocumentResult
}

private val PdfValidationError.analyticsKey: String
    get() = when (this) {
        PdfValidationError.FileMissing -> "file_missing"
        PdfValidationError.TooLarge -> "too_large"
        PdfValidationError.Empty -> "empty"
        PdfValidationError.TooManyPages -> "too_many_pages"
        PdfValidationError.Unreadable -> "unreadable"
    }

private fun PdfValidationError.toScanError(): ScanError {
    return when (this) {
        PdfValidationError.TooLarge -> ScanError.PdfTooLarge
        PdfValidationError.TooManyPages -> ScanError.PdfTooManyPages
        PdfValidationError.FileMissing,
        PdfValidationError.Empty,
        PdfValidationError.Unreadable -> ScanError.PdfUnreadable
    }
}

private const val PDF_MIME_TYPE = "application/pdf"
private const val PDF_FILE_EXTENSION = ".pdf"
