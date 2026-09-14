package com.rafaelpaula.beamdocs.core.navigation

object Routes {
    const val DOCUMENTS = "documents"
    const val DOCUMENT_LIST = "documents/list/{filter}?origin={origin}"
    const val FOLDERS = "folders"
    const val FAVORITES = "favorites"
    const val SCAN = "scan"
    const val WELCOME_VALUE = "welcome/value"
    const val SETTINGS = "settings"
    const val FREE_PRO_INFO = "settings/freeProInfo"
    const val SETTINGS_PRIVACY = "settings/privacy"
    const val SETTINGS_BACKUP = "settings/backup"
    const val SETTINGS_SIGNATURE = "settings/signature"
    const val DOCUMENT_REMINDERS = "documents/reminders?origin={origin}"
    const val DOCUMENT_DETAIL = "documentDetail/{id}"
    // Reserved route, currently unreachable from the UI - see DOCUMENT_OPEN_PERFORMANCE_PLAN §10.1.
    const val PDF_VIEWER = "pdfViewer/{id}"
    const val POST_SCAN_REVIEW = "postScanReview/{id}"
    const val POST_SCAN_REVIEW_SESSION = "postScanReview/session/{sessionId}"
    const val SIGN_DOCUMENT = "signDocument/{id}"
    const val PAYWALL = "paywall?source={source}"

    fun documentDetail(id: Long) = "documentDetail/$id"
    fun documentList(
        filter: DocumentListFilter,
        origin: DocumentListOrigin = DocumentListOrigin.Start
    ) = "documents/list/${filter.routeKey}?origin=${origin.routeKey}"
    fun documentReminders(
        origin: DocumentListOrigin = DocumentListOrigin.Start
    ) = "documents/reminders?origin=${origin.routeKey}"
    fun pdfViewer(id: Long) = "pdfViewer/$id"
    fun postScanReview(id: Long) = "postScanReview/$id"
    fun postScanReviewSession(sessionId: String) = "postScanReview/session/$sessionId"
    fun signDocument(id: Long) = "signDocument/$id"
    fun paywall(source: String) = "paywall?source=$source"
}
