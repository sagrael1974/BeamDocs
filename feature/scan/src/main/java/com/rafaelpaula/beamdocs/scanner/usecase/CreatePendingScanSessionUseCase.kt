package com.rafaelpaula.beamdocs.scanner.usecase

import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanProcessingMode
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationFailure
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationRequest
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationResult
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreator
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSourceType
import com.rafaelpaula.beamdocs.scanner.ui.ScanError
import javax.inject.Inject

/** Feature-facing adapter: it maps the data-owned staging contract into presentation errors. */
class CreatePendingScanSessionUseCase @Inject constructor(
    private val pendingScanSessionCreator: PendingScanSessionCreator
) {
    suspend operator fun invoke(request: CommitScannedDocumentRequest): CreatePendingScanSessionResult =
        when (val result = pendingScanSessionCreator(request.toCreationRequest())) {
            is PendingScanSessionCreationResult.Success -> CreatePendingScanSessionResult.Success(
                sessionId = result.sessionId,
                pageCount = result.pageCount
            )
            is PendingScanSessionCreationResult.Failure -> CreatePendingScanSessionResult.Failure(
                error = result.reason.toScanError(),
                analyticsKey = result.reason.analyticsKey
            )
        }

    private fun CommitScannedDocumentRequest.toCreationRequest() = PendingScanSessionCreationRequest(
        requestedName = requestedName,
        fallbackFileName = fallbackFileName,
        sourceUri = uri,
        reportedPageCount = reportedPageCount,
        sourceType = if (sourceType == SOURCE_TYPE_IMPORT) {
            PendingScanSourceType.IMPORT
        } else {
            PendingScanSourceType.SCAN
        },
        requiresSignature = requiresSignature,
        processingMode = processingMode.toDomainMode()
    )

    private fun ScanProcessingMode.toDomainMode(): PendingScanProcessingMode = when (this) {
        ScanProcessingMode.FAST -> PendingScanProcessingMode.FAST
        ScanProcessingMode.HIGH_QUALITY -> PendingScanProcessingMode.HIGH_QUALITY
    }

    private fun PendingScanSessionCreationFailure.toScanError(): ScanError = when (this) {
        PendingScanSessionCreationFailure.DOCUMENT_CAPACITY_REACHED -> ScanError.DocumentLimitReached
        PendingScanSessionCreationFailure.IMPORT_NOT_PDF,
        PendingScanSessionCreationFailure.PDF_FILE_MISSING,
        PendingScanSessionCreationFailure.PDF_EMPTY,
        PendingScanSessionCreationFailure.PDF_UNREADABLE -> ScanError.PdfUnreadable
        PendingScanSessionCreationFailure.NO_STORAGE -> ScanError.NoStorage
        PendingScanSessionCreationFailure.SAVE_IO_ERROR,
        PendingScanSessionCreationFailure.SESSION_SAVE_FAILED -> ScanError.SaveFailed
        PendingScanSessionCreationFailure.PDF_TOO_LARGE -> ScanError.PdfTooLarge
        PendingScanSessionCreationFailure.PDF_TOO_MANY_PAGES -> ScanError.PdfTooManyPages
    }
}

sealed interface CreatePendingScanSessionResult {
    data class Success(
        val sessionId: String,
        val pageCount: Int
    ) : CreatePendingScanSessionResult

    data class Failure(
        val error: ScanError,
        val analyticsKey: String
    ) : CreatePendingScanSessionResult
}
