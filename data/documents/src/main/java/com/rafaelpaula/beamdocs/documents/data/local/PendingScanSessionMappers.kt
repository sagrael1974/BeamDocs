package com.rafaelpaula.beamdocs.documents.data.local

import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession

fun PendingScanSessionEntity.toDomain(): PendingScanSession =
    PendingScanSession(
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
