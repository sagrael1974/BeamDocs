package com.rafaelpaula.beamdocs.documents.data.local

import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand

fun DocumentEntity.toDomain(): DocumentItem = DocumentItem(
    id = id,
    fileName = fileName,
    nameSource = nameSource,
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
    suggestedNameBasis = suggestedNameBasis?.let { stored -> SuggestedNameBasis.entries.firstOrNull { it.name == stored } },
    namingSuppressedFieldCount = namingSuppressedFieldCount.coerceAtLeast(0),
    isFavorite = isFavorite,
    isPending = isPending,
    revision = revisionNumber
)

fun DocumentItem.toEntity(fileRef: String): DocumentEntity = DocumentEntity(
    id = id,
    fileName = fileName,
    nameSource = nameSource,
    fileUri = fileRef,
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
    suggestedNameBasis = suggestedNameBasis?.name,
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
        reminderTime = reminderTime,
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
        reminderTime = reminderTime,
        reminderOption = reminderOption,
        source = source,
        isPending = isPending,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

/**
 * The name source a freshly created document is born with. Scanned and imported documents get a
 * generated name; everything else carries a name the user chose. The rule lives here because both
 * write paths - the repository and [com.rafaelpaula.beamdocs.documents.data.artifact.PendingScanDocumentRegistrar]
 * - have to agree on it.
 */
internal fun String.toInitialNameSource(): DocumentNameSource =
    when (this) {
        SOURCE_TYPE_SCAN, SOURCE_TYPE_IMPORT -> DocumentNameSource.GENERATED
        else -> DocumentNameSource.USER
    }
