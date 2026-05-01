package com.rafaelpaula.beamdocs.core.common

object Constants {
    /** Default file name patterns for different tiers. */
    const val PRO_FILE_NAME_PATTERN = "'Document_'dd_MMM_HH-mm-ss"
    const val FREE_FILE_NAME_PATTERN = "'Scan_'dd_MMM_HH-mm-ss"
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
        const val PAYWALL_SHOWN = "paywall_shown"
        const val PAYWALL_CLICKED = "paywall_clicked"
        const val PAYWALL_DISMISSED = "paywall_dismissed"
        const val UPSELL_SHOWN = "upsell_shown"
        const val UPSELL_CLICKED = "upsell_clicked"
    }

    /** Analytics parameter keys */
    object Params {
        const val FLOW_ID = "flow_id"
        const val PAGE_COUNT = "page_count"
        const val ERROR_TYPE = "error_type"
        const val SOURCE_SCREEN = "source_screen"
        const val PAYWALL_SOURCE = "paywall_source"
        const val RESULT = "result"
    }
}
