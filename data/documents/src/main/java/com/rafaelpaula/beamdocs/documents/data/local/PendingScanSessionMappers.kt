package com.rafaelpaula.beamdocs.documents.data.local

import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.documents.data.local.artifact.PendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession

/**
 * Resolves the staged locator while mapping, so nothing above the data layer ever sees the stored
 * column value. A staged PDF that no longer resolves becomes `null`, never the raw locator.
 */
suspend fun PendingScanSessionEntity.toDomain(
    artifacts: PendingScanArtifactAccess
): PendingScanSession = toDomain(
    stagedPdfPath = artifacts.stagedPdfPath(stagedPdfRef),
    stagedPdf = artifacts.stagedPdfRef(sessionId, stagedPdfRef)
)

fun PendingScanSessionEntity.toDomain(
    stagedPdfPath: String?,
    stagedPdf: StagedPdfRef? = null
): PendingScanSession =
    PendingScanSession(
        sessionId = sessionId,
        sourceType = sourceType,
        stagedPdfRef = stagedPdfRef,
        stagedPdfPath = stagedPdfPath,
        stagedPdf = stagedPdf,
        displayName = displayName,
        pageCount = pageCount,
        fileSizeBytes = fileSizeBytes,
        requiresSignature = requiresSignature,
        status = status,
        documentId = documentId,
        thumbnailRef = thumbnailRef,
        errorCode = errorCode,
        createdAt = createdAt,
        updatedAt = updatedAt,
        lastOpenedAt = lastOpenedAt,
        activeLeaseUntil = activeLeaseUntil
    )

fun PendingScanSession.toEntity(): PendingScanSessionEntity =
    PendingScanSessionEntity(
        sessionId = sessionId,
        sourceType = sourceType,
        stagedPdfRef = stagedPdfRef,
        displayName = displayName,
        pageCount = pageCount,
        fileSizeBytes = fileSizeBytes,
        requiresSignature = requiresSignature,
        status = status,
        documentId = documentId,
        thumbnailRef = thumbnailRef,
        errorCode = errorCode,
        createdAt = createdAt,
        updatedAt = updatedAt,
        lastOpenedAt = lastOpenedAt,
        activeLeaseUntil = activeLeaseUntil
    )
