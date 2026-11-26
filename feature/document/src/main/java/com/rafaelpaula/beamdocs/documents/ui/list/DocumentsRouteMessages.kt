package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.ui.R

/**
 * The route's count-bearing snackbar texts. Each is one plural resource holding the whole
 * sentence, so every locale chooses its own word form and word order; the count is never glued
 * to a fixed phrase.
 */
internal object DocumentsRouteMessages {

    fun documentsMoved(platform: DocumentsRoutePlatform, count: Int, folderName: String?): String {
        val target = folderName ?: platform.string(R.string.unfiled_documents)
        return platform.formattedQuantityString(R.plurals.documents_moved, count, target)
    }

    fun folderDeleted(platform: DocumentsRoutePlatform, keptDocumentCount: Int): String =
        if (keptDocumentCount > 0) {
            platform.quantityString(R.plurals.folder_deleted_documents_kept, keptDocumentCount)
        } else {
            platform.string(R.string.folder_deleted)
        }
}
