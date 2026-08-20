package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The in-process half of the ref-first commit (S0-c1). The crash half — a journal row that outlives
 * the process — is pinned by `ArtifactCommitJournalRecoveryTest`; both run against the same
 * hand-built database state, because the rollback here goes through the very same
 * [ArtifactCommitJournalRecovery.retireReserved] a later background pass would use.
 *
 * Every case asserts three things together: what the owning row ended up holding, which artifacts
 * survived on disk, and whether the journal is empty. A commit that satisfies two of the three is
 * exactly the ambiguity the journal exists to remove.
 */
class DocumentArtifactCommitterTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var database: FakeArtifactCommitDatabase
    private lateinit var documentStore: FakeSecureDocumentStore
    private lateinit var committer: DocumentArtifactCommitter

    @Before
    fun setUp() {
        database = FakeArtifactCommitDatabase(clock = { NOW })
        documentStore = FakeSecureDocumentStore()
        documentStore.produce(PDF_SOURCE)
        documentStore.produce(THUMBNAIL_SOURCE)
        committer = DocumentArtifactCommitter(
            store = database,
            recovery = ArtifactCommitJournalRecovery(
                journal = database,
                documentStore = documentStore,
                dispatchers = dispatchers(),
                clock = { NOW },
                graceWindowMillis = 0L
            ),
            documentStore = documentStore,
            dispatchers = dispatchers(),
            intentIds = { INTENT_ID }
        )
    }

    @Test
    fun `commit hands the row fresh refs and removes the plaintext sources`() = runTest(dispatcher) {
        val result = committer.commit(PDF_SOURCE, THUMBNAIL_SOURCE) { pdfRef, thumbnailRef ->
            database.writeOwningRow(pdfRef, thumbnailRef)
            DOCUMENT_ID
        }

        assertEquals(DocumentCommitResult.Committed(DOCUMENT_ID), result)
        assertEquals(2, database.ownerColumns.size)
        assertTrue(
            "the row must own encoded refs, never a path",
            database.ownerColumns.all { ArtifactRefCodec.looksLikeRef(it) }
        )
        assertEquals(listOf(ArtifactState.REGISTERED, ArtifactState.REGISTERED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(documentStore.storageKeyPaths(), documentStore.existingFiles())
        assertTrue(
            "the plaintext sources are duplicates once the row owns the copies",
            documentStore.deleted.containsAll(listOf(PDF_SOURCE, THUMBNAIL_SOURCE))
        )
    }

    @Test
    fun `a failed copy retires every reserved ref and leaves nothing behind`() = runTest(dispatcher) {
        documentStore.failCopyOf(ArtifactKind.DOCUMENT_THUMBNAIL)

        val result = committer.commit(PDF_SOURCE, THUMBNAIL_SOURCE) { _, _ ->
            error("the row must not be written after a failed copy")
        }

        assertEquals(DocumentCommitResult.Failed(DocumentCommitFailure.COPY_FAILED), result)
        assertEquals(emptySet<String>(), database.ownerColumns)
        assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        assertSourcesKept()
    }

    @Test
    fun `a declined row rolls the commit back and takes the copies with it`() = runTest(dispatcher) {
        val result = committer.commit(PDF_SOURCE, THUMBNAIL_SOURCE) { _, _ -> null }

        assertEquals(DocumentCommitResult.Failed(DocumentCommitFailure.ROW_NOT_WRITTEN), result)
        assertEquals(emptySet<String>(), database.ownerColumns)
        assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        assertSourcesKept()
    }

    @Test
    fun `a throwing row propagates and still takes the copies back`() = runTest(dispatcher) {
        val thrown = runCatching {
            committer.commit(PDF_SOURCE, THUMBNAIL_SOURCE) { _, _ ->
                throw IllegalStateException("database unavailable")
            }
        }.exceptionOrNull()

        assertTrue(thrown is IllegalStateException)
        assertEquals(emptySet<String>(), database.ownerColumns)
        assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        assertSourcesKept()
    }

    @Test
    fun `a cancelled row write propagates rather than becoming a commit failure`() = runTest(dispatcher) {
        val thrown = runCatching {
            committer.commit(PDF_SOURCE, THUMBNAIL_SOURCE) { _, _ ->
                throw CancellationException("scope cancelled")
            }
        }.exceptionOrNull()

        assertTrue("cancellation must not become a business outcome", thrown is CancellationException)
        assertEquals(emptySet<String>(), database.ownerColumns)
        assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        assertSourcesKept()
    }

    @Test
    fun `a source that refuses to be deleted still leaves a committed document`() = runTest(dispatcher) {
        documentStore.refuseDeletionOf(PDF_SOURCE)

        val result = committer.commit(PDF_SOURCE, THUMBNAIL_SOURCE) { pdfRef, thumbnailRef ->
            database.writeOwningRow(pdfRef, thumbnailRef)
            DOCUMENT_ID
        }

        assertEquals(DocumentCommitResult.Committed(DOCUMENT_ID), result)
        assertEquals(listOf(ArtifactState.REGISTERED, ArtifactState.REGISTERED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertTrue(
            "the stale source is not worth failing a committed document",
            documentStore.exists(PDF_SOURCE)
        )
    }

    @Test
    fun `a reservation that fails creates neither a ref nor a journal row`() = runTest(dispatcher) {
        database.reserveFailure = IllegalStateException("registry unavailable")

        val result = committer.commit(PDF_SOURCE, THUMBNAIL_SOURCE) { _, _ ->
            error("the row must not be written without reserved refs")
        }

        assertEquals(DocumentCommitResult.Failed(DocumentCommitFailure.RESERVATION_FAILED), result)
        assertEquals(emptyList<ArtifactState>(), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        assertSourcesKept()
    }

    @Test
    fun `a document without a thumbnail reserves the pdf ref only`() = runTest(dispatcher) {
        val result = committer.commit(PDF_SOURCE, thumbnailSourcePath = null) { pdfRef, thumbnailRef ->
            assertNull("no thumbnail source means no thumbnail ref", thumbnailRef)
            database.writeOwningRow(pdfRef, thumbnailRef)
            DOCUMENT_ID
        }

        assertEquals(DocumentCommitResult.Committed(DOCUMENT_ID), result)
        assertEquals(listOf(ArtifactState.REGISTERED), database.states())
        assertEquals(setOf(ArtifactKind.DOCUMENT_PDF), documentStore.copiedKinds.toSet())
        assertEquals(emptyList<String>(), database.openIntents())
    }

    private fun assertSourcesKept() {
        assertTrue(
            "a failed commit never deletes what the caller produced",
            documentStore.exists(PDF_SOURCE) && documentStore.exists(THUMBNAIL_SOURCE)
        )
    }

    private fun dispatchers() = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)

    private companion object {
        const val INTENT_ID = "intent-1"
        const val NOW = 1_000L
        const val DOCUMENT_ID = 42L
        const val PDF_SOURCE = "/plain/copy.pdf"
        const val THUMBNAIL_SOURCE = "/plain/copy-thumb.jpg"
    }

    /**
     * Files addressed either by the caller's plaintext path or by a storage key, so a test can tell
     * "the copy survived" apart from "the source survived" — the distinction every rollback branch
     * turns on.
     */
    private class FakeSecureDocumentStore : SecureDocumentStore {
        val copiedKinds = mutableListOf<ArtifactKind>()
        val deleted = mutableListOf<String>()
        private val files = mutableSetOf<String>()
        private val storageKeyPaths = mutableSetOf<String>()
        private val undeletable = mutableSetOf<String>()
        private var failingCopyKind: ArtifactKind? = null

        fun produce(path: String) {
            files += path
        }

        fun failCopyOf(kind: ArtifactKind) {
            failingCopyKind = kind
        }

        fun refuseDeletionOf(path: String) {
            undeletable += path
        }

        fun storageKeyPaths(): List<String> = storageKeyPaths.sorted()

        fun existingFiles(): List<String> = files.sorted()

        fun storageKeyFilesLeft(): List<String> = storageKeyPaths.filter { it in files }.sorted()

        override fun artifactPath(storageKey: String, kind: ArtifactKind): String =
            "/secure/${kind.token}/$storageKey"

        override fun copyArtifactToStorageKey(
            sourcePath: String,
            storageKey: String,
            kind: ArtifactKind
        ): SecureArtifactCopyResult {
            if (sourcePath !in files) return SecureArtifactCopyResult.SourceMissing
            if (kind == failingCopyKind) return SecureArtifactCopyResult.Failed
            copiedKinds += kind
            val destination = artifactPath(storageKey, kind)
            storageKeyPaths += destination
            files += destination
            return SecureArtifactCopyResult.Created
        }

        override fun exists(path: String): Boolean = path in files

        override fun deleteArtifact(path: String) {
            deleted += path
            // The real store swallows its own IO failure and reports nothing, which is why recovery
            // confirms a deletion by looking again rather than by a return value.
            if (path !in undeletable) files -= path
        }

        override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = null
        override fun securePdf(plainPdfPath: String): String? = null
        override fun <T> withReadablePdf(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: (File) -> T
        ): T? = null

        override suspend fun <T> withReadablePdfSuspending(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: suspend (File) -> T
        ): T? = null

        override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? = null
        override fun isSecurePath(path: String): Boolean = false
        override fun validatePdf(pdfPath: String): PdfValidationResult =
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = 1L)

        override fun generateThumbnail(pdfPath: String): String? = null
        override fun renamePdf(currentPath: String, newName: String): String? = null
        override fun createDocumentFile(fileName: String): File = File(fileName)
    }
}
