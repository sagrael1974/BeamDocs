package com.rafaelpaula.beamdocs.core.navigation

object Routes {
    const val DOCUMENTS = "documents"
    const val SCAN = "scan"
    const val SETTINGS = "settings"
    const val DOCUMENT_DETAIL = "documentDetail/{id}"
    const val PAYWALL = "paywall?source={source}"

    fun documentDetail(id: Long) = "documentDetail/$id"
    fun paywall(source: String) = "paywall?source=$source"
}
