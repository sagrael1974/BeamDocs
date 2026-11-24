package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * What the committer does with each source kind (SEC2h-b): a [CommitArtifactSource.KeptFile] is
 * copied like a [CommitArtifactSource.File] and stays its owner's on every exit, and a failed copy
 * names the source that failed, so a caller can tell a lost PDF from a lost thumbnail.
 */
class DocumentArtifactCommitterSourcesTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var database: FakeArtifactCommitDatabase
    private lateinit var documentStore: FakeSecureDocumentStore
    private lateinit var committer: DocumentArtifactCommitter

    @Before
    fun setUp() {
        database = FakeArtifactCommitDatabase()
        documentStore = FakeSecureDocumentStore()
        documentStore.produce(KEPT_SOURCE)
        documentStore.produce(PLAIN_SOURCE)
        committer = DocumentArtifactCommitter(
            liveIntents = database.liveIntents,
            store = database,
            recovery = ArtifactCommitJournalRecovery(
                liveIntents = database.liveIntents,
                journal = database,
                documentStore = documentStore,
                dispatchers = dispatchers(),
                clock = { FakeArtifactCommitDatabase.NOW },
                graceWindowMillis = 0L
            ),
            documentStore = documentStore,
            dispatchers = dispatchers(),
            intentIds = { INTENT_ID }
        )
    }

    @Test
    fun `a committed kept file is copied and stays while a plain file is deleted`() = runTest(dispatcher) {
        val result = committer.commitArtifacts(keptThenPlain()) { refs ->
            refs.forEach { database.ownerColumns += it.toString() }
            DOCUMENT_ID
        }

        assertEquals(DocumentCommitResult.Committed(DOCUMENT_ID), result)
        assertEquals(listOf(ArtifactKind.DOCUMENT_PDF, ArtifactKind.DOCUMENT_THUMBNAIL), documentStore.copiedKinds)
        assertEquals(2, documentStore.storageKeyFilesLeft().size)
        assertTrue("a kept file is its owner's after the commit", documentStore.exists(KEPT_SOURCE))
        assertFalse("a kept file is never deleted", KEPT_SOURCE in documentStore.deleted)
        assertTrue("a plain file is still deleted after the commit", PLAIN_SOURCE in documentStore.deleted)
        assertFalse(documentStore.exists(PLAIN_SOURCE))
    }

    @Test
    fun `a declined row takes the copies back and keeps the kept file`() = runTest(dispatcher) {
        val result = committer.commitArtifacts<Long>(keptThenPlain()) { null }

        assertEquals(DocumentCommitResult.Failed(DocumentCommitFailure.ROW_NOT_WRITTEN), result)
        assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        assertTrue(documentStore.exists(KEPT_SOURCE))
        assertFalse(KEPT_SOURCE in documentStore.deleted)
    }

    @Test
    fun `a failed copy of the first source names index 0`() = runTest(dispatcher) {
        documentStore.failCopyOf(ArtifactKind.DOCUMENT_PDF)

        val result = committer.commitArtifacts<Long>(keptThenPlain()) { error("no row after a failed copy") }

        assertEquals(DocumentCommitResult.Failed(DocumentCommitFailure.COPY_FAILED, failedSourceIndex = 0), result)
        assertRolledBackWithSourcesKept()
    }

    @Test
    fun `a failed copy of the second source names index 1`() = runTest(dispatcher) {
        documentStore.failCopyOf(ArtifactKind.DOCUMENT_THUMBNAIL)

        val result = committer.commitArtifacts<Long>(keptThenPlain()) { error("no row after a failed copy") }

        assertEquals(DocumentCommitResult.Failed(DocumentCommitFailure.COPY_FAILED, failedSourceIndex = 1), result)
        assertRolledBackWithSourcesKept()
    }

    @Test
    fun `a write that throws is a copy failure of that source`() = runTest(dispatcher) {
        val sources = listOf(
            CommitArtifactSource.KeptFile(ArtifactKind.DOCUMENT_PDF, KEPT_SOURCE),
            CommitArtifactSource.EncryptedBytes(ArtifactKind.DOCUMENT_THUMBNAIL) { _, _ ->
                throw IllegalStateException("disk full")
            }
        )

        val result = committer.commitArtifacts<Long>(sources) { error("no row after a failed copy") }

        assertEquals(DocumentCommitResult.Failed(DocumentCommitFailure.COPY_FAILED, failedSourceIndex = 1), result)
        assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertTrue(documentStore.exists(KEPT_SOURCE))
    }

    @Test
    fun `a kept file never prints its path`() {
        val source = CommitArtifactSource.KeptFile(ArtifactKind.DOCUMENT_PDF, KEPT_SOURCE)

        assertEquals("CommitArtifactSource.KeptFile(redacted)", source.toString())
        assertFalse(KEPT_SOURCE in source.toString())
    }

    private fun assertRolledBackWithSourcesKept() {
        assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        assertTrue(documentStore.exists(KEPT_SOURCE) && documentStore.exists(PLAIN_SOURCE))
        assertEquals("a rollback never touches a caller's source", emptyList<String>(), documentStore.deleted.filter {
            it == KEPT_SOURCE || it == PLAIN_SOURCE
        })
    }

    private fun keptThenPlain(): List<CommitArtifactSource> = listOf(
        CommitArtifactSource.KeptFile(ArtifactKind.DOCUMENT_PDF, KEPT_SOURCE),
        CommitArtifactSource.File(ArtifactKind.DOCUMENT_THUMBNAIL, PLAIN_SOURCE)
    )

    private fun dispatchers() = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)

    private companion object {
        const val INTENT_ID = "intent-1"
        const val DOCUMENT_ID = 42L
        const val KEPT_SOURCE = "/secure/spdf/staged-key"
        const val PLAIN_SOURCE = "/plain/render.jpg"
    }
}
