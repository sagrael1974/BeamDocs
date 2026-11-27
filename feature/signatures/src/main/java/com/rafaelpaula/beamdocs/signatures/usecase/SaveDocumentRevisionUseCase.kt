package com.rafaelpaula.beamdocs.signatures.usecase

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableRevision
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionSaveOutcome
import com.rafaelpaula.beamdocs.signatures.domain.repository.DocumentRevisionRepository
import javax.inject.Inject

/**
 * Saves an editing session as the next revision of the same document. A signature is optional.
 *
 * Saving exactly what was loaded does no work — which also covers a new empty session, since it
 * loaded no elements. Everything else, including removing every element of an edited document, is
 * published by the repository against the revision the session was loaded from, so a session that
 * another save has overtaken is refused rather than overwriting it.
 */
class SaveDocumentRevisionUseCase @Inject constructor(
    private val revisions: DocumentRevisionRepository
) {
    suspend operator fun invoke(
        documentId: Long,
        loaded: EditableRevision,
        elements: List<RevisionElement>
    ): SaveDocumentRevisionResult {
        if (elements == loaded.elements) return SaveDocumentRevisionResult.Unchanged
        // The layout the session was loaded with; the editor does not change it (page tools R5 may).
        return when (val outcome = revisions.saveRevision(documentId, loaded.revision, loaded.layout, elements)) {
            is RevisionSaveOutcome.Saved -> SaveDocumentRevisionResult.Saved(outcome.revision, outcome.document)
            else -> SaveDocumentRevisionResult.Failed(outcome)
        }
    }
}

sealed interface SaveDocumentRevisionResult {
    /** [document] is `null` when only the refresh after the commit failed. */
    data class Saved(val revision: Long, val document: DocumentItem?) : SaveDocumentRevisionResult
    data object Unchanged : SaveDocumentRevisionResult
    /** Nothing was saved; the last committed revision is still current. */
    data class Failed(val outcome: RevisionSaveOutcome) : SaveDocumentRevisionResult
}
