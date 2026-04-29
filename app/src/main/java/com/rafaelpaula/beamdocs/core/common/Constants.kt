package com.rafaelpaula.beamdocs.core.common

object Constants {
    /** Default file name pattern for auto-naming scanned documents. */
    const val DEFAULT_FILE_NAME_PATTERN = "'Scan_'yyyy-MM-dd_HH-mm"
    const val PDF_EXTENSION = ".pdf"
    const val THUMBNAIL_EXTENSION = ".jpg"
    const val DOCUMENTS_DIR = "Documents"
    const val THUMBNAILS_DIR = "Thumbnails"

    /** Analytics event names */
    object Events {
        const val SCAN_STARTED = "scan_started"
        const val SCAN_CANCELLED = "scan_cancelled"
        const val SCAN_COMPLETED = "scan_completed"
        const val PDF_SAVE_STARTED = "pdf_save_started"
        const val PDF_SAVED = "pdf_saved"
        const val PDF_SAVE_FAILED = "pdf_save_failed"
        const val SHARE_CLICKED = "share_clicked"
        const val SHARE_COMPLETED = "share_completed"
        const val SHARE_FAILED = "share_failed"
    }

    /** Analytics parameter keys */
    object Params {
        const val FLOW_ID = "flow_id"
        const val PAGE_COUNT = "page_count"
        const val ERROR_TYPE = "error_type"
        const val SOURCE_SCREEN = "source_screen"
        const val RESULT = "result"
    }
}
