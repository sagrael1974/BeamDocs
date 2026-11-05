package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentThumbnailRows
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Room adapter for `DocumentThumbnailReplacer`: a compare-and-set of the thumbnail column, inside
 * the commit's transaction.
 */
@Singleton
class RoomDocumentThumbnailRows @Inject constructor(
    private val dao: DocumentsDao
) : DocumentThumbnailRows {

    override suspend fun replaceWithinTransaction(row: DocumentEntity, encodedRef: String): Boolean =
        dao.replaceThumbnail(row.id, expected = row.thumbnailUri, thumbnailUri = encodedRef) == 1
}
