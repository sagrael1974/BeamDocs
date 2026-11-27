package com.rafaelpaula.beamdocs.signatures.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionLoadOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionSaveOutcome

/** Editable revisions of one document: same id, immutable source, one current result. */
interface DocumentRevisionRepository {
    suspend fun loadRevision(documentId: Long): RevisionLoadOutcome

    /**
     * Applies [layout] to the source, renders [elements] onto it and publishes the result as the
     * revision after [expectedRevision]. Element page indices are source indices (page tools K2).
     * The editor passes the layout it loaded, so a save never applies a layout a second time. No
     * elements with the source layout restores the source as current (K1). No capacity is consumed.
     */
    suspend fun saveRevision(
        documentId: Long,
        expectedRevision: Long,
        layout: PageLayout,
        elements: List<RevisionElement>
    ): RevisionSaveOutcome
}
