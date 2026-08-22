package com.rafaelpaula.beamdocs.core.platform.postscan

import com.rafaelpaula.beamdocs.core.privacy.OperationalUri

/**
 * Creates the durable, app-private artifact used by a pending scan/import review session.
 *
 * The data implementation owns URI inspection, local files and processing. Feature code receives
 * only the session identifier and safe failure categories.
 */
interface PendingScanSessionCreator {
    suspend operator fun invoke(request: PendingScanSessionCreationRequest): PendingScanSessionCreationResult
}

data class PendingScanSessionCreationRequest(
    val requestedName: String?,
    val fallbackFileName: String,
    val sourceUri: OperationalUri,
    val reportedPageCount: Int?,
    val sourceType: PendingScanSourceType,
    val requiresSignature: Boolean,
    val processingMode: PendingScanProcessingMode = PendingScanProcessingMode.FAST
)

enum class PendingScanSourceType {
    SCAN,
    IMPORT
}

enum class PendingScanProcessingMode {
    FAST,
    HIGH_QUALITY
}

sealed interface PendingScanSessionCreationResult {
    data class Success(
        val sessionId: String,
        val pageCount: Int
    ) : PendingScanSessionCreationResult

    data class Failure(val reason: PendingScanSessionCreationFailure) : PendingScanSessionCreationResult
}

enum class PendingScanSessionCreationFailure(val analyticsKey: String) {
    DOCUMENT_CAPACITY_REACHED("document_capacity_reached_preflight"),
    IMPORT_NOT_PDF("import_not_pdf"),
    NO_STORAGE("no_storage"),
    SAVE_IO_ERROR("save_io_error"),
    PDF_FILE_MISSING("pdf_validation_file_missing"),
    PDF_TOO_LARGE("pdf_validation_too_large"),
    PDF_EMPTY("pdf_validation_empty"),
    PDF_TOO_MANY_PAGES("pdf_validation_too_many_pages"),
    PDF_UNREADABLE("pdf_validation_unreadable"),
    SESSION_SAVE_FAILED("pending_session_db_save_failed")
}
