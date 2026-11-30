package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.LatestScanSummary
import kotlinx.coroutines.flow.Flow

/** Reads and streams of document rows. Nothing here writes. */
interface DocumentQueries {
    fun getDocuments(): Flow<List<DocumentItem>>
    fun getRecentDocuments(limit: Int): Flow<List<DocumentItem>>
    fun getDocumentCount(): Flow<Int>
    /** Committed documents in no folder, counted over the whole library. */
    fun observeUnfiledCount(): Flow<Int>
    /** The newest committed scan by creation time, or `null` when the library holds no scan. */
    fun observeLatestScan(): Flow<LatestScanSummary?>
    suspend fun getDocument(id: Long): DocumentItem?
    suspend fun getDocumentSnapshot(
        id: Long,
        resolveReadableThumbnail: Boolean = true
    ): DocumentItem?
    fun getDocumentFlow(
        id: Long,
        resolveReadableThumbnail: Boolean
    ): Flow<DocumentItem?>
    suspend fun resolveReadableThumbnail(thumbnailRef: String?): String?
    suspend fun getDocumentCountByFolder(folderId: Long): Int
}
