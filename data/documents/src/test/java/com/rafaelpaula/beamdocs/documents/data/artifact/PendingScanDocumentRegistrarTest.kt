package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.documents.data.artifact.PendingScanRegistrarFixture.Companion.DOCUMENT_ID
import com.rafaelpaula.beamdocs.documents.data.artifact.PendingScanRegistrarFixture.Companion.RENDERED_THUMBNAIL
import com.rafaelpaula.beamdocs.documents.data.artifact.PendingScanRegistrarFixture.Companion.SESSION_ID
import com.rafaelpaula.beamdocs.documents.data.artifact.PendingScanRegistrarFixture.Companion.STAGED_PATH
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanDocumentResult
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mockingDetails
import org.mockito.kotlin.whenever

/**
 * The pending-scan commit (S0-c1b, SEC2h-b): the staged PDF and its render are adopted by one
 * `commitArtifacts`, the staged artifact stays the session's on every exit, and a failure says
 * whether the scan itself could be saved. Cancellation and the journal are pinned by
 * `PendingScanDocumentRegistrarJournalTest`.
 */
class PendingScanDocumentRegistrarTest {

    private val dispatcher = StandardTestDispatcher()
    private val fixture = PendingScanRegistrarFixture(dispatcher)
    private val database get() = fixture.database
    private val documentStore get() = fixture.documentStore

    @Test
    fun `the staged pdf and its render are committed as refs in one commit`() = runTest(dispatcher) {
        fixture.givenRenderableStagedPdf()
        fixture.givenRowInsert()

        val saved = fixture.registrar.savePendingDocument(SESSION_ID)

        assertEquals(PendingScanDocumentResult.Created(DOCUMENT_ID), saved)
        val row = requireNotNull(fixture.written)
        assertNotNullRef(row.fileUri, ArtifactKind.DOCUMENT_PDF)
        assertNotNullRef(row.thumbnailUri, ArtifactKind.DOCUMENT_THUMBNAIL)
        assertEquals(listOf(ArtifactState.REGISTERED, ArtifactState.REGISTERED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(
            listOf(ArtifactKind.DOCUMENT_PDF, ArtifactKind.DOCUMENT_THUMBNAIL),
            documentStore.copiedKinds
        )
        assertTrue(documentStore.exists(fixture.committedFileOf(row.fileUri, ArtifactKind.DOCUMENT_PDF)))
        assertTrue("the staged scan stays the session's", fixture.stagedIntact())
        assertTrue("the plaintext render is a duplicate once the row owns the copy", RENDERED_THUMBNAIL in documentStore.deleted)
        assertFalse(documentStore.exists(RENDERED_THUMBNAIL))
    }

    @Test
    fun `no render still saves the document with a pdf-only commit`() = runTest(dispatcher) {
        fixture.givenRowInsert()

        val saved = fixture.registrar.savePendingDocument(SESSION_ID)

        assertEquals(PendingScanDocumentResult.Created(DOCUMENT_ID), saved)
        assertNull(requireNotNull(fixture.written).thumbnailUri)
        assertEquals(listOf(ArtifactState.REGISTERED), database.states())
        assertEquals(listOf(ArtifactKind.DOCUMENT_PDF), documentStore.copiedKinds)
        assertEquals(emptyList<String>(), database.openIntents())
        assertTrue(fixture.stagedIntact())
        val warnings = mockingDetails(fixture.logger).invocations.filter { it.method.name.startsWith("warn") }
        assertEquals(
            "a missing render is logged by its code only",
            listOf("pending_session_thumbnail_failed"),
            warnings.map { it.arguments[0].toString() }
        )
    }

    @Test
    fun `an existing row answers first and reserves nothing`() = runTest(dispatcher) {
        fixture.givenRenderableStagedPdf()
        fixture.givenRowInsert()
        whenever(fixture.dao.getPendingBySessionId(SESSION_ID)).thenReturn(fixture.entity(DOCUMENT_ID, "dpdf:canonical"))

        val saved = fixture.registrar.savePendingDocument(SESSION_ID)

        assertEquals(PendingScanDocumentResult.Existing(DOCUMENT_ID), saved)
        assertEquals("nothing was reserved", emptyList<ArtifactState>(), database.states())
        assertEquals(emptyList<ArtifactKind>(), documentStore.copiedKinds)
        assertTrue(fixture.stagedIntact())
    }

    @Test
    fun `a legacy staged path saves nothing`() = runTest(dispatcher) {
        fixture.givenRowInsert()
        fixture.artifacts.stagedPath = null

        val saved = fixture.registrar.savePendingDocument(SESSION_ID)

        assertEquals(PendingScanDocumentResult.PdfUnavailable, saved)
        assertEquals(emptyList<ArtifactState>(), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
    }

    @Test
    fun `a pdf copy failure is pdf unavailable`() = runTest(dispatcher) {
        fixture.givenRenderableStagedPdf()
        fixture.givenRowInsert()
        documentStore.failCopyOf(ArtifactKind.DOCUMENT_PDF)

        val saved = fixture.registrar.savePendingDocument(SESSION_ID)

        assertEquals(PendingScanDocumentResult.PdfUnavailable, saved)
        assertFailedBranchCleaned(reserved = 2)
    }

    @Test
    fun `a thumbnail copy failure is not written`() = runTest(dispatcher) {
        fixture.givenRenderableStagedPdf()
        fixture.givenRowInsert()
        documentStore.failCopyOf(ArtifactKind.DOCUMENT_THUMBNAIL)

        val saved = fixture.registrar.savePendingDocument(SESSION_ID)

        assertEquals(PendingScanDocumentResult.NotWritten, saved)
        assertFailedBranchCleaned(reserved = 2)
    }

    @Test
    fun `a reservation failure is pdf unavailable`() = runTest(dispatcher) {
        fixture.givenRenderableStagedPdf()
        fixture.givenRowInsert()
        database.reserveFailure = IllegalStateException("database closed")

        val saved = fixture.registrar.savePendingDocument(SESSION_ID)

        assertEquals(PendingScanDocumentResult.PdfUnavailable, saved)
        assertFailedBranchCleaned(reserved = 0)
    }

    @Test
    fun `a declined row is not written and takes back every copy`() = runTest(dispatcher) {
        fixture.givenRenderableStagedPdf()
        fixture.givenRowInsert(finalized = { 0 })

        val saved = fixture.registrar.savePendingDocument(SESSION_ID)

        assertEquals(PendingScanDocumentResult.NotWritten, saved)
        assertFailedBranchCleaned(reserved = 2)
    }

    @Test
    fun `a lost race returns the canonical row and takes back only the losing artifacts`() =
        runTest(dispatcher) {
            fixture.givenRenderableStagedPdf()
            // The winner committed its own copy of the staged PDF before this call's insert.
            val winnerPdf = "dpdf:44444444-4444-4444-8444-444444444444"
            val winnerFile = "/secure/dpdf/winner-key"
            documentStore.produce(winnerFile)
            database.ownerColumns += winnerPdf
            fixture.givenRowInsert(inserted = { -1L })
            whenever(fixture.dao.getPendingBySessionId(SESSION_ID)).thenReturn(
                null,
                fixture.entity(DOCUMENT_ID, winnerPdf)
            )

            val saved = fixture.registrar.savePendingDocument(SESSION_ID)

            assertEquals(PendingScanDocumentResult.Existing(DOCUMENT_ID), saved)
            assertFailedBranchCleaned(reserved = 2)
            assertTrue("the winner's row still owns its PDF", winnerPdf in database.ownerColumns)
            assertTrue("the winner's PDF still opens", documentStore.exists(winnerFile))
        }

    /** Every failing branch: refs retired, journal empty, no copy left, staged intact, render gone. */
    private fun assertFailedBranchCleaned(reserved: Int) {
        assertEquals(List(reserved) { ArtifactState.DELETED }, database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        assertTrue("the staged scan stays the session's", fixture.stagedIntact())
        assertTrue(STAGED_PATH !in documentStore.deleted)
        assertTrue("the render no row owns is discarded", RENDERED_THUMBNAIL in documentStore.deleted)
        assertFalse(documentStore.exists(RENDERED_THUMBNAIL))
    }

    private fun assertNotNullRef(stored: String?, kind: ArtifactKind) {
        assertTrue(
            "expected a ${kind.token} ref, was a non-ref value",
            ArtifactRefCodec.decodeOrNull(stored, kind) != null
        )
    }
}
