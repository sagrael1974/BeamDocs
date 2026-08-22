package com.rafaelpaula.beamdocs.documents.domain.repository

/**
 * Where one document's artifacts currently sit on disk.
 *
 * The envelope storage migration is the only consumer: it rewrites plaintext and v1 artifacts into
 * v2 envelopes and needs real paths, not stored column values. Handing it `DocumentItem`s meant
 * handing it raw columns, which stops being a path the moment slice 4E rewrites one into an artifact
 * ref — so the data layer resolves them here instead, and no consumer above it classifies a column.
 *
 * [pdfPath] and [thumbnailPath] are `null` when the document has no artifact of that kind, or when
 * its ref no longer has a legacy locator. [isRegistryOwned] marks a document whose column already
 * holds a ref: that artifact belongs to the materializer of slice 4E, and this migration must leave
 * both the file and the column alone rather than move it and write a path back.
 */
data class DocumentStorageLocation(
    val documentId: Long,
    val pdfPath: String?,
    val thumbnailPath: String?,
    val isRegistryOwned: Boolean = false
)
