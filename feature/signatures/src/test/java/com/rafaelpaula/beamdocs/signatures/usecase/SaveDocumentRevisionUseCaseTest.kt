package com.rafaelpaula.beamdocs.signatures.usecase

import com.rafaelpaula.beamdocs.signatures.domain.model.EditableRevision
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionLoadOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionSaveOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.repository.DocumentRevisionRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveDocumentRevisionUseCaseTest {
    private val repository = FakeRevisions()
    private val save = SaveDocumentRevisionUseCase(repository)

    @Test fun `saving what was loaded does no work, an empty new session included`() = runTest {
        assertEquals(SaveDocumentRevisionResult.Unchanged, save(ID, EditableRevision(0, emptyList(), null), emptyList()))
        val loaded = EditableRevision(2, listOf(text(1, "a")), null)
        assertEquals(SaveDocumentRevisionResult.Unchanged, save(ID, loaded, listOf(text(1, "a"))))
        assertTrue(repository.saves.isEmpty())
    }

    @Test fun `a change is saved against the loaded revision, removing everything included`() = runTest {
        val loaded = EditableRevision(2, listOf(text(1, "a")), null)

        assertEquals(SaveDocumentRevisionResult.Saved(3, null), save(ID, loaded, listOf(text(1, "b"))))
        assertEquals(SaveDocumentRevisionResult.Saved(3, null), save(ID, loaded, emptyList()))

        assertEquals(listOf(2L, 2L), repository.saves.map { it.first })
        assertEquals(listOf(listOf(text(1, "b")), emptyList()), repository.saves.map { it.second })
    }

    @Test fun `a refused save is reported without a result`() = runTest {
        repository.outcome = RevisionSaveOutcome.Stale
        assertEquals(
            SaveDocumentRevisionResult.Failed(RevisionSaveOutcome.Stale),
            save(ID, EditableRevision(0, emptyList(), null), listOf(text(1, "a")))
        )
    }

    private fun text(id: Long, value: String) = RevisionElement(
        id, StampContent.Text(value, TextStampKind.Text), SignaturePlacement(0, 0.1f, 0.1f, 0.2f), 3f
    )

    private class FakeRevisions : DocumentRevisionRepository {
        val saves = mutableListOf<Pair<Long, List<RevisionElement>>>()
        var outcome: RevisionSaveOutcome? = null

        override suspend fun loadRevision(documentId: Long): RevisionLoadOutcome = RevisionLoadOutcome.DocumentMissing

        override suspend fun saveRevision(
            documentId: Long,
            expectedRevision: Long,
            elements: List<RevisionElement>
        ): RevisionSaveOutcome {
            saves += expectedRevision to elements
            return outcome ?: RevisionSaveOutcome.Saved(expectedRevision + 1, null)
        }
    }

    private companion object { const val ID = 7L }
}
