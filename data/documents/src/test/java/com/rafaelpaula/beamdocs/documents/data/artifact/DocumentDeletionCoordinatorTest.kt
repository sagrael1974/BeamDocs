package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactKind
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactClaimOutcome
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactRetireOutcome
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OpenCommitIntent
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * The deletion order, proved without a device.
 *
 * `RoomDocumentDeletionStoreTest` proves the transaction is atomic — only SQLite can. What is left
 * is everything around it: that the snapshot is taken before the row is written, that each of the
 * two artifact kinds takes its own disposal route, and that a crash or a cancellation at any
 * point leaves work that is recoverable rather than lost. Since D3 group 2 a legacy path owns
 * nothing a deletion removes; the snapshot reader's own tests pin that.
 */
class DocumentDeletionCoordinatorTest {

    private val root = Files.createTempDirectory("beamdocs-deletion").toFile()
    private val documents = File(root, "Documents").also { it.mkdirs() }
    private val snapshots = FakeSnapshots()
    private val deletionStore = RecordingDeletionStore()
    private val documentStore = FakeDocumentStore()
    private val journalStore = FakeJournalStore()
    private val readers = ArtifactReaderGate()
    private var enqueued = 0

    private var mintedIds = 0
    private val coordinator = DocumentDeletionCoordinator(
        snapshots = snapshots,
        deletionStore = deletionStore,
        journalRecovery = ArtifactCommitJournalRecovery(
            journal = journalStore,
            documentStore = documentStore,
            dispatchers = dispatchers(),
            clock = SystemDefaultZoneClock
        ),
        documentStore = documentStore,
        newIntentId = { "intent%010d".format(++mintedIds) },
        readers = readers,
        materialization = object : ArtifactMaterializationScheduler {
            override fun enqueue() {
                enqueued++
            }
        }
    )

    @Test
    fun `a document that is already gone writes nothing`() = runTest {
        coordinator.delete(DOCUMENT_ID)

        assertTrue(deletionStore.committed.isEmpty())
        assertTrue(documentStore.deleted.isEmpty())
    }

    @Test
    fun `a typed artifact is journalled in the transaction and its file removed afterwards`() =
        runTest {
            val pdf = pdf("typed.pdf")
            documentStore.pathsByStorageKey[STORAGE_KEY] = pdf.absolutePath
            snapshots.snapshot = snapshot(
                typed = listOf(TypedArtifactDeletion(PDF_REF, STORAGE_KEY))
            )

            coordinator.delete(DOCUMENT_ID)

            val commit = deletionStore.committed.single()
            assertEquals(1, commit.typedArtifacts.size)
            assertFalse(pdf.exists())
        }

    @Test
    fun `every OCR value goes to deleteTextArtifact and none to deleteArtifact`() = runTest {
        val ocrValues = listOf("inline text", "/secure/layout.bdtxt", "{\"entities\":[]}")
        snapshots.snapshot = snapshot(ocr = ocrValues)

        coordinator.delete(DOCUMENT_ID)

        assertEquals(ocrValues, documentStore.textDeleted)
        assertTrue(documentStore.deleted.isEmpty())
    }

    @Test
    fun `a failed transaction leaves the files`() = runTest {
        val pdf = pdf("typed.pdf")
        snapshots.snapshot = snapshot(typed = listOf(typed(pdf)))
        deletionStore.failWith = IllegalStateException("constraint")

        val thrown = runCatching { coordinator.delete(DOCUMENT_ID) }.exceptionOrNull()

        assertTrue(thrown is IllegalStateException)
        assertTrue(pdf.exists())
        assertTrue(documentStore.deleted.isEmpty())
    }

    @Test
    fun `a cancelled caller still gets its files swept`() = runTest {
        val pdf = pdf("typed.pdf")
        documentStore.pathsByStorageKey[STORAGE_KEY] = pdf.absolutePath
        snapshots.snapshot = snapshot(
            typed = listOf(TypedArtifactDeletion(PDF_REF, STORAGE_KEY)),
            ocr = listOf("inline text")
        )
        // The caller's job dies inside the transaction: everything after that point runs only
        // because the commit and the tail are NonCancellable.
        val job = launch { coordinator.delete(DOCUMENT_ID) }
        deletionStore.cancelCallerInTransaction = job
        job.join()

        assertTrue(job.isCancelled)
        assertFalse(pdf.exists())
        assertEquals(listOf("inline text"), documentStore.textDeleted)
    }

    /** C1: the outcome decides, so a commit that landed runs its tail before the cancellation travels on. */
    @Test
    fun `a cancellation inside the commit reaches the caller only after the tail`() = runTest {
        val pdf = pdf("typed.pdf")
        snapshots.snapshot = snapshot(typed = listOf(typed(pdf)))

        var returned = false
        val job = launch {
            coordinator.delete(DOCUMENT_ID)
            returned = true
        }
        deletionStore.cancelCallerInTransaction = job
        job.join()

        assertTrue(job.isCancelled)
        assertFalse("the cancellation is rethrown after the tail", returned)
        assertEquals(1, deletionStore.committed.size)
        assertFalse("the tail removed the file", pdf.exists())
    }

    @Test
    fun `a cancellation inside the commit while a reader is inside leaves the work to recovery`() = runTest {
        val pdf = pdf("typed.pdf")
        snapshots.snapshot = snapshot(typed = listOf(typed(pdf)))

        val job = launch { readers.reading { coordinator.delete(DOCUMENT_ID) } }
        deletionStore.cancelCallerInTransaction = job
        job.join()

        // The reader kept the file; the journal row the commit wrote is the background pass's work.
        assertTrue(job.isCancelled)
        assertEquals(1, deletionStore.committed.size)
        assertTrue(pdf.exists())
        assertEquals("the background pass is asked to come", 1, enqueued)
    }

    @Test
    fun `a caller cancelled while planning commits nothing`() = runTest {
        val pdf = pdf("typed.pdf")
        snapshots.snapshot = snapshot(typed = listOf(typed(pdf)))
        lateinit var job: Job
        // The reader returns normally after the cancellation, so only the check before the
        // NonCancellable commit can still stop it.
        snapshots.onSnapshot = { job.cancel() }

        job = launch { coordinator.delete(DOCUMENT_ID) }
        job.join()

        assertTrue(job.isCancelled)
        assertEquals(0, deletionStore.batches)
        assertTrue(pdf.exists())
    }

    @Test
    fun `a cancellation inside a stale commit plans nothing again`() = runTest {
        val pdf = pdf("typed.pdf")
        snapshots.snapshot = snapshot(typed = listOf(typed(pdf)))
        deletionStore.staleBatches = 1

        val job = launch { coordinator.delete(DOCUMENT_ID) }
        deletionStore.cancelCallerInTransaction = job
        job.join()

        assertTrue(job.isCancelled)
        assertEquals(1, deletionStore.batches)
        assertEquals("a cancelled caller is not planned again", listOf("snapshot"), snapshots.order)
        assertTrue(deletionStore.committed.isEmpty())
        assertTrue(pdf.exists())
    }

    @Test
    fun `a cancellation inside a skipped commit keeps the files`() = runTest {
        val pdf = pdf("typed.pdf")
        snapshots.snapshot = snapshot(typed = listOf(typed(pdf)))
        deletionStore.ineligible += DOCUMENT_ID

        var returned = false
        val job = launch {
            coordinator.deleteExpiredDraft(DOCUMENT_ID, CUTOFF)
            returned = true
        }
        deletionStore.cancelCallerInTransaction = job
        job.join()

        assertTrue(job.isCancelled)
        assertFalse("the cancellation still reaches the caller", returned)
        assertEquals(1, deletionStore.skipped.size)
        assertTrue(pdf.exists())
    }

    @Test
    fun `a snapshot that fails mid-batch commits nothing`() = runTest {
        val first = pdf("first.pdf")
        snapshots.byId[1L] = snapshot(typed = listOf(typed(first, index = 1)), documentId = 1L)
        val failure = IllegalStateException("database closed")
        snapshots.onSnapshot = { id -> if (id == 2L) throw failure }

        val thrown = runCatching { coordinator.delete(listOf(1L, 2L)) }.exceptionOrNull()

        assertSame(failure, thrown)
        assertEquals(0, deletionStore.batches)
        assertTrue(first.exists())
    }

    @Test
    fun `the snapshot is read before the transaction, never after it`() = runTest {
        snapshots.snapshot = snapshot(ocr = listOf("inline text"))

        coordinator.delete(DOCUMENT_ID)

        assertEquals(listOf("snapshot", "commit"), snapshots.order + deletionStore.order)
    }

    @Test
    fun `a batch commits every document in a single transaction`() = runTest {
        val first = pdf("first.pdf")
        val second = pdf("second.pdf")
        snapshots.byId[1L] = snapshot(typed = listOf(typed(first, index = 1)), documentId = 1L)
        snapshots.byId[2L] = snapshot(
            typed = listOf(typed(second, index = 2)),
            ocr = listOf("inline text"),
            documentId = 2L
        )

        coordinator.delete(listOf(1L, 2L))

        assertEquals(1, deletionStore.batches)
        assertEquals(listOf(1L, 2L), deletionStore.committed.map { it.documentId })
        assertFalse(first.exists())
        assertFalse(second.exists())
        assertEquals(listOf("inline text"), documentStore.textDeleted)
    }

    @Test
    fun `a failed batch deletes nothing`() = runTest {
        val first = pdf("first.pdf")
        val second = pdf("second.pdf")
        snapshots.byId[1L] = snapshot(typed = listOf(typed(first, index = 1)), documentId = 1L)
        snapshots.byId[2L] = snapshot(typed = listOf(typed(second, index = 2)), documentId = 2L)
        deletionStore.failWith = IllegalStateException("constraint")

        val thrown = runCatching { coordinator.delete(listOf(1L, 2L)) }.exceptionOrNull()

        assertTrue(thrown is IllegalStateException)
        // The document the failure was not about keeps its file too: the transaction covered both.
        assertTrue(first.exists())
        assertTrue(second.exists())
    }

    @Test
    fun `a batch skips an id whose document is already gone`() = runTest {
        val pdf = pdf("survivor.pdf")
        snapshots.byId[1L] = snapshot(typed = listOf(typed(pdf, index = 1)), documentId = 1L)

        coordinator.delete(listOf(1L, 99L))

        assertEquals(listOf(1L), deletionStore.committed.map { it.documentId })
        assertFalse(pdf.exists())
    }

    @Test
    fun `a selection where nothing is left writes nothing at all`() = runTest {
        coordinator.delete(listOf(98L, 99L))

        assertEquals(0, deletionStore.batches)
        assertTrue(deletionStore.committed.isEmpty())
    }

    @Test
    fun `a revision saved between snapshot and transaction is deleted with its new artifacts`() = runTest {
        val oldCurrent = TypedArtifactDeletion(PDF_REF, STORAGE_KEY)
        val newCurrent = TypedArtifactDeletion(NEW_PDF_REF, NEW_STORAGE_KEY)
        snapshots.snapshot = snapshot(typed = listOf(oldCurrent), fingerprint = "revision-1")
        deletionStore.staleBatches = 1
        deletionStore.onStale = {
            snapshots.snapshot = snapshot(typed = listOf(newCurrent), fingerprint = "revision-2")
        }

        coordinator.delete(DOCUMENT_ID)

        assertEquals(listOf("revision-1"), deletionStore.refused.map { it.expectedFingerprint })
        val commit = deletionStore.committed.single()
        assertEquals("revision-2", commit.expectedFingerprint)
        assertEquals(listOf(NEW_PDF_REF), commit.typedArtifacts.map { it.ref })
    }

    @Test
    fun `a row that keeps changing is left in place and the failure reaches the caller`() = runTest {
        val busy = pdf("busy.pdf")
        snapshots.snapshot = snapshot(typed = listOf(typed(busy)))
        deletionStore.staleBatches = Int.MAX_VALUE

        val thrown = runCatching { coordinator.delete(DOCUMENT_ID) }.exceptionOrNull()

        assertTrue(thrown is IllegalStateException)
        assertTrue(deletionStore.committed.isEmpty())
        assertEquals(3, deletionStore.refused.size)
        assertTrue(busy.exists())
    }

    @Test
    fun `an expired draft saved meanwhile is skipped and keeps everything`() = runTest {
        val typedPdf = pdf("typed.pdf")
        snapshots.snapshot = snapshot(typed = listOf(typed(typedPdf)), ocr = listOf("inline text"))
        deletionStore.ineligible += DOCUMENT_ID

        val deleted = coordinator.deleteExpiredDraft(DOCUMENT_ID, CUTOFF)

        assertFalse(deleted)
        assertEquals("a skipped row is not planned again", 1, deletionStore.batches)
        assertEquals(
            DocumentDeletionPrecondition.ExpiredDraft(CUTOFF),
            deletionStore.skipped.single().precondition
        )
        assertTrue(deletionStore.committed.isEmpty())
        assertTrue(typedPdf.exists())
        assertTrue(documentStore.deleted.isEmpty())
        assertTrue(documentStore.textDeleted.isEmpty())
    }

    @Test
    fun `a stale expired draft is planned again with its precondition`() = runTest {
        snapshots.snapshot = snapshot(ocr = listOf("inline text"), fingerprint = "draft-1")
        deletionStore.staleBatches = 1
        deletionStore.onStale = { snapshots.snapshot = snapshot(ocr = listOf("inline text"), fingerprint = "draft-2") }

        val deleted = coordinator.deleteExpiredDraft(DOCUMENT_ID, CUTOFF)

        assertTrue(deleted)
        val commit = deletionStore.committed.single()
        assertEquals("draft-2", commit.expectedFingerprint)
        assertEquals(DocumentDeletionPrecondition.ExpiredDraft(CUTOFF), commit.precondition)
    }

    @Test
    fun `an expired draft that is already gone reports false and writes nothing`() = runTest {
        assertFalse(coordinator.deleteExpiredDraft(DOCUMENT_ID, CUTOFF))

        assertEquals(0, deletionStore.batches)
    }

    @Test
    fun `a user delete carries no precondition`() = runTest {
        snapshots.snapshot = snapshot(ocr = listOf("inline text"))
        deletionStore.ineligible += DOCUMENT_ID

        coordinator.delete(DOCUMENT_ID)

        assertEquals(DocumentDeletionPrecondition.None, deletionStore.committed.single().precondition)
    }

    @Test
    fun `the same id twice is deleted once`() = runTest {
        snapshots.byId[1L] = snapshot(ocr = listOf("inline text"), documentId = 1L)

        coordinator.delete(listOf(1L, 1L))

        assertEquals(listOf(1L), deletionStore.committed.map { it.documentId })
    }

    private fun pdf(name: String) = File(documents, name).also { it.writeText("pdf") }

    /** A typed PDF whose storage key resolves to [file]; [index] keeps the refs of a batch apart. */
    private fun typed(file: File, index: Int = 0): TypedArtifactDeletion {
        val id = "4444444$index-4444-4444-8444-444444444444"
        val storageKey = "dpdf/$id"
        documentStore.pathsByStorageKey[storageKey] = file.absolutePath
        return TypedArtifactDeletion(ArtifactKind.DOCUMENT_PDF.refOf(ArtifactId(id)), storageKey)
    }

    private fun snapshot(
        typed: List<TypedArtifactDeletion> = emptyList(),
        ocr: List<String> = emptyList(),
        documentId: Long = DOCUMENT_ID,
        fingerprint: Any = "row-as-read"
    ) = DocumentDeletionSnapshot(
        documentId = documentId,
        typedArtifacts = typed,
        ocrTextValues = ocr,
        fingerprint = fingerprint
    )

    private fun dispatchers(): CoroutineDispatchers {
        val dispatcher = UnconfinedTestDispatcher()
        return CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
    }

    private class FakeSnapshots : DocumentDeletionSnapshotReader {
        val byId = mutableMapOf<Long, DocumentDeletionSnapshot>()
        val order = mutableListOf<String>()

        /** The single-document cases speak about one snapshot; the batch cases fill [byId]. */
        var snapshot: DocumentDeletionSnapshot?
            get() = byId[DOCUMENT_ID]
            set(value) {
                if (value == null) byId.remove(DOCUMENT_ID) else byId[DOCUMENT_ID] = value
            }

        /** Runs as each snapshot is read: a cancellation or a failure in the middle of planning. */
        var onSnapshot: (Long) -> Unit = {}

        override suspend fun snapshot(documentId: Long): DocumentDeletionSnapshot? {
            order += "snapshot"
            onSnapshot(documentId)
            return byId[documentId]
        }
    }

    private inner class RecordingDeletionStore : DocumentDeletionStore {
        /** Every commit of every batch, flattened: assertions are about what was written. */
        val committed = mutableListOf<DocumentDeletionCommit>()
        /** How many times the store was called — one per batch, whatever its size. */
        var batches = 0
            private set
        val order = mutableListOf<String>()
        var failWith: Throwable? = null
        /** A caller whose job dies inside the transaction, after its outcome is decided. */
        var cancelCallerInTransaction: Job? = null
        /** Batches still to refuse as stale, and what changes in the library when one is refused. */
        var staleBatches = 0
        var onStale: () -> Unit = {}
        val refused = mutableListOf<DocumentDeletionCommit>()
        /** Rows the "transaction" finds no longer meeting a conditional commit's precondition. */
        val ineligible = mutableSetOf<Long>()
        val skipped = mutableListOf<DocumentDeletionCommit>()

        /**
         * Room enters and leaves `withTransaction` through `withContext`, so a caller cancelled before
         * the transaction is refused at the door, and one cancelled inside it gets the exception only
         * after every statement committed. Under `NonCancellable` neither check sees the caller's job.
         *
         * What `NonCancellable` does not stop is the last step: Room runs the transaction in a
         * `runBlocking` that is a child of the calling coroutine and finishes just after it handed
         * the result over. When the caller gets there first, `withContext` waits for that child and
         * then resumes the caller cancellably, so a cancelled caller receives the exception instead
         * of the outcome. The child launched here reproduces that order every time; on A065 it was
         * about one run in eight.
         */
        override suspend fun commitDeletion(
            commits: List<DocumentDeletionCommit>
        ): DocumentDeletionOutcome {
            currentCoroutineContext().ensureActive()
            order += "commit"
            batches++
            val outcome = decide(commits)
            cancelCallerInTransaction?.cancel()
            CoroutineScope(currentCoroutineContext()).launch { }
            currentCoroutineContext().ensureActive()
            return outcome
        }

        private fun decide(commits: List<DocumentDeletionCommit>): DocumentDeletionOutcome {
            failWith?.let { throw it }
            val notEligible = commits.filter { commit ->
                commit.precondition != DocumentDeletionPrecondition.None && commit.documentId in ineligible
            }
            if (notEligible.isNotEmpty()) {
                skipped += commits
                return DocumentDeletionOutcome.skipped(notEligible.map { it.documentId })
            }
            if (staleBatches > 0) {
                staleBatches--
                refused += commits
                onStale()
                return DocumentDeletionOutcome.stale(commits.map { it.documentId })
            }
            committed += commits
            return DocumentDeletionOutcome(
                typedArtifactsRetired = commits.sumOf { it.typedArtifacts.size },
                unexpectedTransitions = 0
            )
        }
    }

    private class FakeJournalStore : ArtifactCommitJournalStore {
        override suspend fun due(dueBefore: Long, limit: Int) = emptyList<OpenCommitIntent>()
        override suspend fun deferredCount(dueBefore: Long) = 0
        override suspend fun openCount() = 0
        // The deleting transaction already moved every typed ref to `DELETED`.
        override suspend fun claim(artifactId: String, encodedRef: String, updatedAt: Long) =
            ArtifactClaimOutcome.ALREADY_RETIRED

        override suspend fun retireUndecodable(artifactId: String, updatedAt: Long): ArtifactRetireOutcome =
            throw AssertionError("Deletion journals only refs it decoded itself.")

        override suspend fun close(intentId: String, artifactId: String) = Unit
    }

    private class FakeDocumentStore : SecureDocumentStore {
        override fun saveTextArtifact(documentId: Long, kind: SecureTextArtifactKind, text: String): String? =
            error("text artifact call on a PDF-only test double")

        override fun readTextArtifact(ref: String?): String? = error("text artifact call on a PDF-only test double")

        val deleted = mutableListOf<String>()
        val textDeleted = mutableListOf<String>()
        val pathsByStorageKey = mutableMapOf<String, String>()

        override fun artifactPath(storageKey: String, kind: ArtifactKind): String? =
            pathsByStorageKey[storageKey]

        override fun exists(path: String): Boolean = File(path).exists()

        override fun deleteArtifact(path: String): Boolean {
            deleted += path
            File(path).delete()
            return !File(path).exists()
        }

        override fun deleteTextArtifact(ref: String?) {
            ref?.let { textDeleted += it }
        }

        override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = unsupported()
        override fun securePdf(plainPdfPath: String): String? = unsupported()
        override fun <T> withReadablePdf(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: (File) -> T
        ): T? = unsupported()

        override suspend fun <T> withReadablePdfSuspending(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: suspend (File) -> T
        ): T? = unsupported()

        override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? =
            unsupported()

        override fun isSecurePath(path: String): Boolean = unsupported()
        override fun validatePdf(pdfPath: String): PdfValidationResult = unsupported()
        override fun generateThumbnail(pdfPath: String): String? = unsupported()
        override fun renamePdf(currentPath: String, newName: String): String? = unsupported()
        override fun createDocumentFile(fileName: String): File = unsupported()

        private fun unsupported(): Nothing =
            throw AssertionError("Deletion must not reach this member.")
    }

    private companion object {
        const val DOCUMENT_ID = 7L
        const val CUTOFF = 1_000L
        const val STORAGE_KEY = "dpdf/22222222-2222-4222-8222-222222222222"
        val PDF_REF = ArtifactKind.DOCUMENT_PDF.refOf(
            ArtifactId("22222222-2222-4222-8222-222222222222")
        )
        const val NEW_STORAGE_KEY = "dpdf/33333333-3333-4333-8333-333333333333"
        val NEW_PDF_REF = ArtifactKind.DOCUMENT_PDF.refOf(
            ArtifactId("33333333-3333-4333-8333-333333333333")
        )
    }
}
