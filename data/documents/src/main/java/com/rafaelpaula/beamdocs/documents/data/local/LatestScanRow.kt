package com.rafaelpaula.beamdocs.documents.data.local

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.LatestScanSummary

/** The columns `DocumentsDao.observeLatestScan` reads. */
data class LatestScanRow(
    val id: Long,
    val fileName: String,
    val folderId: Long?,
    val folderName: String?,
    val createdAt: Long,
    val pageCount: Int,
    val nameSource: DocumentNameSource
)

fun LatestScanRow.toSummary(): LatestScanSummary = LatestScanSummary(
    id = id,
    fileName = fileName,
    folderId = folderId,
    folderName = folderName,
    createdAt = createdAt,
    pageCount = pageCount,
    nameSource = nameSource
)
