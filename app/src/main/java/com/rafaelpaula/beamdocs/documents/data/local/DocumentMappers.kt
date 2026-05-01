package com.rafaelpaula.beamdocs.documents.data.local

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem

fun DocumentEntity.toDomain(): DocumentItem = DocumentItem(
    id = id,
    fileName = fileName,
    fileUri = fileUri,
    thumbnailUri = thumbnailUri,
    createdAt = createdAt,
    pageCount = pageCount,
    extractedText = extractedText,
    ocrStatus = ocrStatus,
    folderId = folderId
)

fun DocumentItem.toEntity(): DocumentEntity = DocumentEntity(
    id = id,
    fileName = fileName,
    fileUri = fileUri,
    thumbnailUri = thumbnailUri,
    createdAt = createdAt,
    pageCount = pageCount,
    extractedText = extractedText,
    ocrStatus = ocrStatus,
    folderId = folderId
)
