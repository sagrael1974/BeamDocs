package com.rafaelpaula.beamdocs.core.security

object BeamSecurityRoutes {
    const val DOCUMENT_DETAIL = "documentDetail/{id}?review={review}&openReminder={openReminder}"
    const val PDF_VIEWER = "pdfViewer/{id}"
    const val POST_SCAN_REVIEW = "postScanReview/{id}"
    const val POST_SCAN_REVIEW_SESSION = "postScanReview/session/{sessionId}"
    const val SIGN_DOCUMENT = "signDocument/{id}"
    const val SETTINGS_BACKUP = "settings/backup"
    const val SETTINGS_SIGNATURE = "settings/signature"
}
