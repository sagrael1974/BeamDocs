package com.rafaelpaula.beamdocs.core.navigation

object Routes {
    const val DOCUMENTS = "documents"
    const val SCAN = "scan"
    const val SETTINGS = "settings"
    const val DOCUMENT_DETAIL = "documentDetail/{id}?review={review}"
    const val POST_SCAN_REVIEW = "postScanReview/{id}"
    const val PAYWALL = "paywall?source={source}"

    fun documentDetail(id: Long, review: Boolean = false) = "documentDetail/$id?review=$review"
    fun postScanReview(id: Long) = "postScanReview/$id"
    fun paywall(source: String) = "paywall?source=$source"
}
