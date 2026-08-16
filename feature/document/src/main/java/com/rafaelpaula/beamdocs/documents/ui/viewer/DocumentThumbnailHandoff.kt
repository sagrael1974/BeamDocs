package com.rafaelpaula.beamdocs.documents.ui.viewer

import com.rafaelpaula.beamdocs.documents.ui.contract.NormalizedBoundsUi


/**
 * In-memory thumbnail handoff used while the detail renderer prepares page
 * zero. It intentionally contains neither a URI nor a document identifier.
 */
data class DocumentThumbnailHandoff(
    val cacheKey: String,
    val thumbnailUri: String?,
    val crop: NormalizedBoundsUi
)

fun documentThumbnailCacheKey(documentId: Long): String =
    "document-thumbnail-$documentId"
