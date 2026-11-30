package com.rafaelpaula.beamdocs.documents.domain.model

/**
 * The newest committed scan Start's "Ostatni skan" tile shows: the fields it renders and opens by,
 * nothing else. No extracted text, file locator or thumbnail is read, so the tile never renders the
 * PDF and the projection carries no path.
 *
 * A scan is a document whose `sourceType` is [SOURCE_TYPE_SCAN]; a scan restored from a `.bdbak`
 * format v4 archive keeps that value and its creation time, so it counts. Imports and legacy
 * [SOURCE_TYPE_RESTORE] rows do not.
 */
data class LatestScanSummary(
    val id: Long,
    val fileName: String,
    val folderId: Long?,
    /** The name of [folderId]'s folder; `null` for an unfiled scan or a folder that no longer exists. */
    val folderName: String?,
    val createdAt: Long,
    val pageCount: Int,
    /** Decides the title casing, as on the document's card (`DocumentDisplayNameResolver`). */
    val nameSource: DocumentNameSource
)
