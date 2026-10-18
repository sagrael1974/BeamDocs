package com.rafaelpaula.beamdocs.signatures.domain.repository

import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionLoadOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionSaveOutcome

/** Editable revisions of one document: same id, immutable source, one current result. */
interface DocumentRevisionRepository {
    suspend fun loadRevision(documentId: Long): RevisionLoadOutcome

    /**
     * Renders [elements] onto the source and publishes them as the revision after
     * [expectedRevision]. An empty list restores the source as current. No capacity is consumed.
     */
    suspend fun saveRevision(
        documentId: Long,
        expectedRevision: Long,
        elements: List<RevisionElement>
    ): RevisionSaveOutcome
}
