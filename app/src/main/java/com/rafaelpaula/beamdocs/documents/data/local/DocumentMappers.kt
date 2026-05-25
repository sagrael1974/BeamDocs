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
    folderId = folderId,
    category = category,
    suggestedName = suggestedName,
    requiresSignature = requiresSignature,
    signatureSourceDocumentId = signatureSourceDocumentId,
    sourceType = sourceType,
    analysisType = analysisType,
    analysisIssuer = analysisIssuer,
    analysisDate = analysisDate,
    analysisConfidence = analysisConfidence,
    isPending = isPending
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
    folderId = folderId,
    category = category,
    suggestedName = suggestedName,
    requiresSignature = requiresSignature,
    signatureSourceDocumentId = signatureSourceDocumentId,
    sourceType = sourceType,
    analysisType = analysisType,
    analysisIssuer = analysisIssuer,
    analysisDate = analysisDate,
    analysisConfidence = analysisConfidence,
    isPending = isPending
)

fun FolderEntity.toDomain(): com.rafaelpaula.beamdocs.documents.domain.model.FolderItem =
    com.rafaelpaula.beamdocs.documents.domain.model.FolderItem(
        id = id,
        name = name,
        createdAt = createdAt
    )

fun com.rafaelpaula.beamdocs.documents.domain.model.FolderItem.toEntity(): FolderEntity =
    FolderEntity(
        id = id,
        name = name,
        createdAt = createdAt
    )
