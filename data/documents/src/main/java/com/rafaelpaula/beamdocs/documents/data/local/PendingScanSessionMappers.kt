package com.rafaelpaula.beamdocs.documents.data.local

import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.documents.data.local.artifact.PendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.StagedPreviewSource
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN

/**
 * Resolves the staged locator while mapping, so nothing above the data layer ever sees the stored
 * column value. A staged PDF that no longer resolves becomes `null`, never the raw locator.
 */
suspend fun PendingScanSessionEntity.toDomain(
    artifacts: PendingScanArtifactAccess
): PendingScanSession {
    // One resolution, not two: the preview source carries the readable path, so asking for both
    // separately would resolve the same locator twice and could answer inconsistently.
    val previewSource = artifacts.stagedPreviewSource(stagedPdfRef)
    return toDomain(
        stagedPdfPath = previewSource.pdfPath,
        stagedPdf = artifacts.stagedPdfRef(sessionId, stagedPdfRef),
        stagedPreviewSource = previewSource
    )
}

fun PendingScanSessionEntity.toDomain(
    stagedPdfPath: String?,
    stagedPdf: StagedPdfRef? = null,
    stagedPreviewSource: StagedPreviewSource = StagedPreviewSource.Unavailable
): PendingScanSession =
    PendingScanSession(
        sessionId = sessionId,
        sourceType = sourceType,
        stagedPdfRef = stagedPdfRef,
        stagedPdfPath = stagedPdfPath,
        stagedPdf = stagedPdf,
        stagedPreviewSource = stagedPreviewSource,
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

/**
 * The `documents.sourceType` a session of this kind becomes. It lives here rather than in the
 * finalize use case because the row it feeds is written by the data layer.
 */
internal fun PendingScanSessionSourceType.toDocumentSourceType(): String =
    when (this) {
        PendingScanSessionSourceType.SCAN -> SOURCE_TYPE_SCAN
        PendingScanSessionSourceType.IMPORT -> SOURCE_TYPE_IMPORT
    }
