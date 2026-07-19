package com.rafaelpaula.beamdocs.documents.data.local

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand

fun DocumentEntity.toDomain(): DocumentItem = DocumentItem(
    id = id,
    fileName = fileName,
    nameSource = nameSource,
    fileUri = fileUri,
    thumbnailRef = thumbnailUri,
    thumbnailUri = thumbnailUri,
    createdAt = createdAt,
    pageCount = pageCount,
    fileSizeBytes = fileSizeBytes,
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
    analysisSignalFingerprint = analysisSignalFingerprint,
    namingFinalPrivacyBand = namingFinalPrivacyBand.toPrivacySafetyBandOrNull(),
    namingSuppressedFieldCount = namingSuppressedFieldCount.coerceAtLeast(0),
    isFavorite = isFavorite,
    isPending = isPending
)

fun DocumentItem.toEntity(): DocumentEntity = DocumentEntity(
    id = id,
    fileName = fileName,
    nameSource = nameSource,
    fileUri = fileUri,
    thumbnailUri = thumbnailUri ?: thumbnailRef,
    createdAt = createdAt,
    pageCount = pageCount,
    fileSizeBytes = fileSizeBytes,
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
    analysisSignalFingerprint = analysisSignalFingerprint,
    namingFinalPrivacyBand = namingFinalPrivacyBand?.name,
    namingSuppressedFieldCount = namingSuppressedFieldCount.coerceAtLeast(0),
    isFavorite = isFavorite,
    isPending = isPending
)

private fun String?.toPrivacySafetyBandOrNull(): PrivacySafetyBand? =
    this?.let { value -> PrivacySafetyBand.entries.find { it.name == value } }

fun FolderEntity.toDomain(): com.rafaelpaula.beamdocs.documents.domain.model.FolderItem =
    com.rafaelpaula.beamdocs.documents.domain.model.FolderItem(
        id = id,
        name = name,
        createdAt = createdAt,
        isPinned = isPinned
    )

fun com.rafaelpaula.beamdocs.documents.domain.model.FolderItem.toEntity(): FolderEntity =
    FolderEntity(
        id = id,
        name = name,
        createdAt = createdAt,
        isPinned = isPinned
    )

fun DocumentReminderEntity.toDomain(): DocumentReminder =
    DocumentReminder(
        reminderId = reminderId,
        documentId = documentId,
        title = title,
        dueDate = dueDate,
        reminderOption = reminderOption,
        source = source,
        isPending = isPending,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

fun DocumentReminder.toEntity(): DocumentReminderEntity =
    DocumentReminderEntity(
        reminderId = reminderId,
        documentId = documentId,
        title = title,
        dueDate = dueDate,
        reminderOption = reminderOption,
        source = source,
        isPending = isPending,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
