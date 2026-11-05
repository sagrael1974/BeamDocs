package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.DocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedLegacyDeletionIntentStore
import com.rafaelpaula.beamdocs.core.file.FileSystemOrphanTextArtifactStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentPrepareResult
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionStorageLayout
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionTargetPolicy
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactClaimOutcome
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactRetireOutcome
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactDeletionRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OrphanTextArtifactSweep
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyDeletionRecords
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OpenCommitIntent
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OpenLegacyDeletionIntent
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
import java.io.IOException
import java.nio.file.Files
import java.security.KeyStoreException
import java.security.ProviderException
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * The deletion order, proved without a device.
 *
 * `RoomDocumentDeletionStoreTest` proves the transaction is atomic — only SQLite can. What is left
 * is everything around it: that the snapshot is taken before the row is written, that each of the
 * three artifact kinds takes its own disposal route, and that a crash or a cancellation at any
 * point leaves work that is recoverable rather than lost.
 */
class DocumentDeletionCoordinatorTest {

    private val root = Files.createTempDirectory("beamdocs-deletion").toFile()
    private val documents = File(root, "Documents").also { it.mkdirs() }
    private val outside = File(root, "Outside").also { it.mkdirs() }
    private val layout = FakeLayout(listOf(documents), File(root, "LegacyDeletionIntents"))
    private val policy = LegacyDeletionTargetPolicy(layout)
    private val intentStore =
        EncryptedLegacyDeletionIntentStore(layout, policy, DocumentEnvelopeCipher(StaticKey))

    private val snapshots = FakeSnapshots()
    private val deletionStore = RecordingDeletionStore()
    private val documentStore = FakeDocumentStore()
    private val journalStore = FakeJournalStore()
    private val legacyRecords = FakeLegacyRecords()
    private val preparing = SelectiveIntentStore()
    private val readers = ArtifactReaderGate()
    private val legacyRecovery = LegacyArtifactDeletionRecovery(
        records = legacyRecords,
        intentStore = intentStore,
        targetPolicy = policy,
        documentStore = documentStore,
        orphanTextSweep = OrphanTextArtifactSweep(
            store = FileSystemOrphanTextArtifactStore(layout),
            // Every document counts as living: these tests never exercise the OCR sweep.
            existingDocumentIds = { candidates -> candidates },
            dispatchers = dispatchers(),
            clock = System::currentTimeMillis,
            graceWindowMillis = OrphanTextArtifactSweep.DEFAULT_GRACE_WINDOW_MILLIS,
            readers = readers
        ),
        dispatchers = dispatchers(),
        readers = readers
    )

    private var mintedIds = 0
    private val coordinator = DocumentDeletionCoordinator(
        snapshots = snapshots,
        deletionStore = deletionStore,
        intentStore = preparing,
        journalRecovery = ArtifactCommitJournalRecovery(
            journal = journalStore,
            documentStore = documentStore,
            dispatchers = dispatchers()
        ),
        legacyRecovery = legacyRecovery,
        documentStore = documentStore,
        newIntentId = { "intent%010d".format(++mintedIds) },
        readers = readers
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
            assertTrue(commit.legacyIntents.isEmpty())
            assertFalse(pdf.exists())
        }

    @Test
    fun `a legacy artifact gets a durable intent before the transaction and is swept after it`() =
        runTest {
            val pdf = pdf("legacy.pdf")
            snapshots.snapshot = snapshot(
                legacy = listOf(
                    LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, pdf.absolutePath, null)
                )
            )

            coordinator.delete(DOCUMENT_ID)

            val commit = deletionStore.committed.single()
            assertEquals(1, commit.legacyIntents.size)
            // The payload existed before the transaction ran: that is what makes the sweep possible
            // after a kill, and the sweep in the tail is what makes it immediate when there is none.
            assertTrue(deletionStore.payloadExistedAtCommit)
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
    fun `a locator outside the allowed roots is never journalled and its file is left alone`() =
        runTest {
            val stray = File(outside, "foreign.pdf").also { it.writeText("pdf") }
            snapshots.snapshot = snapshot(
                legacy = listOf(
                    LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, stray.absolutePath, null)
                )
            )

            coordinator.delete(DOCUMENT_ID)

            assertTrue(deletionStore.committed.single().legacyIntents.isEmpty())
            assertTrue(stray.exists())
            assertTrue(documentStore.deleted.isEmpty())
        }

    @Test
    fun `a failed transaction takes the prepared payload back and leaves the file`() = runTest {
        val pdf = pdf("legacy.pdf")
        snapshots.snapshot = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, pdf.absolutePath, null))
        )
        deletionStore.failWith = IllegalStateException("constraint")

        val thrown = runCatching { coordinator.delete(DOCUMENT_ID) }.exceptionOrNull()

        assertTrue(thrown is IllegalStateException)
        assertTrue(pdf.exists())
        // Nothing may look like work a crash left behind, because the document is still there.
        assertFalse(File(layout.payloadDir(), "intent0000000002.bdintent").exists())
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

    @Test
    fun `a cancellation inside the commit keeps the legacy payload until the tail sweeps it`() = runTest {
        val pdf = pdf("legacy.pdf")
        snapshots.snapshot = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, pdf.absolutePath, null))
        )

        var returned = false
        val job = launch {
            coordinator.delete(DOCUMENT_ID)
            returned = true
        }
        deletionStore.cancelCallerInTransaction = job
        job.join()

        // Asserted after the tail: its sweep read the payload, removed the file, then the payload.
        assertTrue(job.isCancelled)
        assertFalse("the cancellation is rethrown after the tail", returned)
        assertEquals(1, deletionStore.committed.size)
        assertFalse(pdf.exists())
        assertTrue("the sweep closed the intent", legacyRecords.open.isEmpty())
        assertTrue(payloadDirIsEmpty())
    }

    @Test
    fun `a cancellation inside the commit while a reader is inside leaves the work to recovery`() = runTest {
        val pdf = pdf("legacy.pdf")
        snapshots.snapshot = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, pdf.absolutePath, null))
        )

        val job = launch { readers.reading { coordinator.delete(DOCUMENT_ID) } }
        deletionStore.cancelCallerInTransaction = job
        job.join()

        // Asserted before any recovery pass: the reader kept the file, so the payload must be there.
        assertTrue(job.isCancelled)
        assertTrue(pdf.exists())
        assertEquals(1, legacyRecords.open.size)
        assertFalse(payloadDirIsEmpty())

        legacyRecovery.runPending()

        assertFalse(pdf.exists())
        assertTrue(legacyRecords.open.isEmpty())
        assertTrue(payloadDirIsEmpty())
    }

    @Test
    fun `a caller cancelled while planning commits nothing and takes its payloads back`() = runTest {
        val pdf = pdf("legacy.pdf")
        snapshots.snapshot = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, pdf.absolutePath, null))
        )
        lateinit var job: Job
        // The reader returns normally after the cancellation, so only the check before the
        // NonCancellable commit can still stop it.
        snapshots.onSnapshot = { job.cancel() }

        job = launch { coordinator.delete(DOCUMENT_ID) }
        job.join()

        assertTrue(job.isCancelled)
        assertTrue(deletionStore.committed.isEmpty())
        assertTrue(pdf.exists())
        assertTrue(payloadDirIsEmpty())
    }

    @Test
    fun `a cancellation inside a stale commit takes the payloads back and plans nothing again`() = runTest {
        val pdf = pdf("legacy.pdf")
        snapshots.snapshot = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, pdf.absolutePath, null))
        )
        deletionStore.staleBatches = 1

        val job = launch { coordinator.delete(DOCUMENT_ID) }
        deletionStore.cancelCallerInTransaction = job
        job.join()

        assertTrue(job.isCancelled)
        assertEquals(1, deletionStore.batches)
        assertEquals("a cancelled caller is not planned again", listOf("snapshot"), snapshots.order)
        assertTrue(deletionStore.committed.isEmpty())
        assertTrue(pdf.exists())
        assertTrue(payloadDirIsEmpty())
    }

    @Test
    fun `a cancellation inside a skipped commit takes the payloads back`() = runTest {
        val pdf = pdf("legacy.pdf")
        snapshots.snapshot = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_THUMBNAIL, pdf.absolutePath, null))
        )
        deletionStore.ineligible += DOCUMENT_ID

        var returned = false
        val job = launch {
            coordinator.deleteExpiredDraft(DOCUMENT_ID, CUTOFF)
            returned = true
        }
        deletionStore.cancelCallerInTransaction = job
        job.join()

        assertTrue(job.isCancelled)
        assertFalse("the cancellation is rethrown after the discard", returned)
        assertEquals(1, deletionStore.skipped.size)
        assertTrue(pdf.exists())
        assertTrue(payloadDirIsEmpty())
    }

    @Test
    fun `a legacy intent that cannot be written stops the deletion and takes the others back`() = runTest {
        val legacyPdf = pdf("legacy.pdf")
        val legacyThumbnail = pdf("thumb.png")
        snapshots.snapshot = snapshot(
            legacy = listOf(
                LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, legacyPdf.absolutePath, null),
                LegacyArtifactTarget(ArtifactKind.DOCUMENT_THUMBNAIL, legacyThumbnail.absolutePath, null)
            )
        )
        preparing.failing = brokenPayloadDirStore()
        preparing.failingLocators += legacyThumbnail.absolutePath

        val thrown = runCatching { coordinator.delete(DOCUMENT_ID) }.exceptionOrNull()

        assertTrue(thrown is IOException)
        assertEquals("the row is never asked to go", 0, deletionStore.batches)
        assertTrue(legacyPdf.exists())
        assertTrue(legacyThumbnail.exists())
        assertTrue("the PDF's payload was prepared and taken back", payloadDirIsEmpty())
    }

    @Test
    fun `a legacy intent that cannot be encrypted stops the deletion`() = runTest {
        val legacyPdf = pdf("legacy.pdf")
        snapshots.snapshot = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, legacyPdf.absolutePath, null))
        )
        preparing.failing = EncryptedLegacyDeletionIntentStore(layout, policy, DocumentEnvelopeCipher(LockedKey))
        preparing.failingLocators += legacyPdf.absolutePath

        val thrown = runCatching { coordinator.delete(DOCUMENT_ID) }.exceptionOrNull()

        assertTrue(thrown is IOException)
        assertEquals(0, deletionStore.batches)
        assertTrue(legacyPdf.exists())
        assertTrue(payloadDirIsEmpty())
    }

    @Test
    fun `a batch stops when one document's legacy intent fails and every payload goes back`() = runTest {
        val first = pdf("first.pdf")
        val second = pdf("second.pdf")
        snapshots.byId[1L] = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, first.absolutePath, null)),
            documentId = 1L
        )
        snapshots.byId[2L] = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, second.absolutePath, null)),
            documentId = 2L
        )
        preparing.failing = brokenPayloadDirStore()
        preparing.failingLocators += second.absolutePath

        val thrown = runCatching { coordinator.delete(listOf(1L, 2L)) }.exceptionOrNull()

        assertTrue(thrown is IOException)
        assertEquals(0, deletionStore.batches)
        assertTrue(first.exists())
        assertTrue(second.exists())
        assertTrue("the first document's payload goes back too", payloadDirIsEmpty())
    }

    @Test
    fun `an unexpected failure while preparing reaches the caller unchanged after the cleanup`() = runTest {
        val first = pdf("first.pdf")
        val second = pdf("second.pdf")
        snapshots.byId[1L] = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, first.absolutePath, null)),
            documentId = 1L
        )
        snapshots.byId[2L] = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, second.absolutePath, null)),
            documentId = 2L
        )
        val keystore = ProviderException("keystore")
        preparing.throwFor[second.absolutePath] = keystore

        val thrown = runCatching { coordinator.delete(listOf(1L, 2L)) }.exceptionOrNull()

        assertSame(keystore, thrown)
        assertEquals(0, deletionStore.batches)
        assertTrue(payloadDirIsEmpty())
    }

    @Test
    fun `a snapshot that fails mid-batch takes the planned documents' payloads back`() = runTest {
        val first = pdf("first.pdf")
        snapshots.byId[1L] = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, first.absolutePath, null)),
            documentId = 1L
        )
        val failure = IllegalStateException("database closed")
        snapshots.onSnapshot = { id -> if (id == 2L) throw failure }

        val thrown = runCatching { coordinator.delete(listOf(1L, 2L)) }.exceptionOrNull()

        assertSame(failure, thrown)
        assertEquals(0, deletionStore.batches)
        assertTrue(first.exists())
        assertTrue(payloadDirIsEmpty())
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
        snapshots.byId[1L] = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, first.absolutePath, null)),
            documentId = 1L
        )
        snapshots.byId[2L] = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, second.absolutePath, null)),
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
    fun `a failed batch deletes nothing and takes every prepared payload back`() = runTest {
        val first = pdf("first.pdf")
        val second = pdf("second.pdf")
        snapshots.byId[1L] = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, first.absolutePath, null)),
            documentId = 1L
        )
        snapshots.byId[2L] = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, second.absolutePath, null)),
            documentId = 2L
        )
        deletionStore.failWith = IllegalStateException("constraint")

        val thrown = runCatching { coordinator.delete(listOf(1L, 2L)) }.exceptionOrNull()

        assertTrue(thrown is IllegalStateException)
        // The document the failure was not about keeps its file too: the transaction covered both.
        assertTrue(first.exists())
        assertTrue(second.exists())
        assertEquals(emptyList<File>(), layout.payloadDir().listFiles().orEmpty().toList())
    }

    @Test
    fun `a batch skips an id whose document is already gone`() = runTest {
        val pdf = pdf("survivor.pdf")
        snapshots.byId[1L] = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, pdf.absolutePath, null)),
            documentId = 1L
        )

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
        val legacyThumbnail = pdf("thumb.png")
        val oldCurrent = TypedArtifactDeletion(PDF_REF, STORAGE_KEY)
        val newCurrent = TypedArtifactDeletion(NEW_PDF_REF, NEW_STORAGE_KEY)
        snapshots.snapshot = snapshot(
            typed = listOf(oldCurrent),
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_THUMBNAIL, legacyThumbnail.absolutePath, null)),
            fingerprint = "revision-1"
        )
        deletionStore.staleBatches = 1
        deletionStore.onStale = {
            snapshots.snapshot = snapshot(typed = listOf(newCurrent), fingerprint = "revision-2")
        }

        coordinator.delete(DOCUMENT_ID)

        assertEquals(listOf("revision-1"), deletionStore.refused.map { it.expectedFingerprint })
        val commit = deletionStore.committed.single()
        assertEquals("revision-2", commit.expectedFingerprint)
        assertEquals(listOf(NEW_PDF_REF), commit.typedArtifacts.map { it.ref })
        assertTrue("the refused plan's payload is taken back", payloadDirIsEmpty())
        assertTrue("its file belongs to no committed deletion", legacyThumbnail.exists())
    }

    @Test
    fun `a row that keeps changing is left in place and the failure reaches the caller`() = runTest {
        snapshots.snapshot = snapshot(
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_PDF, pdf("busy.pdf").absolutePath, null))
        )
        deletionStore.staleBatches = Int.MAX_VALUE

        val thrown = runCatching { coordinator.delete(DOCUMENT_ID) }.exceptionOrNull()

        assertTrue(thrown is IllegalStateException)
        assertTrue(deletionStore.committed.isEmpty())
        assertEquals(3, deletionStore.refused.size)
        assertTrue(payloadDirIsEmpty())
    }

    @Test
    fun `an expired draft saved meanwhile is skipped and keeps everything`() = runTest {
        val typedPdf = pdf("typed.pdf")
        val legacyThumbnail = pdf("thumb.png")
        documentStore.pathsByStorageKey[STORAGE_KEY] = typedPdf.absolutePath
        snapshots.snapshot = snapshot(
            typed = listOf(TypedArtifactDeletion(PDF_REF, STORAGE_KEY)),
            legacy = listOf(LegacyArtifactTarget(ArtifactKind.DOCUMENT_THUMBNAIL, legacyThumbnail.absolutePath, null)),
            ocr = listOf("inline text")
        )
        deletionStore.ineligible += DOCUMENT_ID

        val deleted = coordinator.deleteExpiredDraft(DOCUMENT_ID, CUTOFF)

        assertFalse(deleted)
        assertEquals("a skipped row is not planned again", 1, deletionStore.batches)
        assertEquals(
            DocumentDeletionPrecondition.ExpiredDraft(CUTOFF),
            deletionStore.skipped.single().precondition
        )
        assertTrue(deletionStore.committed.isEmpty())
        assertTrue("the prepared payload is taken back", payloadDirIsEmpty())
        assertTrue(typedPdf.exists())
        assertTrue(legacyThumbnail.exists())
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

    private fun payloadDirIsEmpty(): Boolean =
        layout.payloadDir().listFiles().orEmpty().none { it.name.endsWith(".bdintent") }

    /** The real store over a payload "directory" that is a regular file: every write fails with IO. */
    private fun brokenPayloadDirStore(): LegacyDeletionIntentStore {
        val notADirectory = File(root, "NotADirectory").also { it.writeText("") }
        val broken = FakeLayout(listOf(documents), notADirectory)
        return EncryptedLegacyDeletionIntentStore(
            broken,
            LegacyDeletionTargetPolicy(broken),
            DocumentEnvelopeCipher(StaticKey)
        )
    }

    @Test
    fun `the same id twice is deleted once`() = runTest {
        snapshots.byId[1L] = snapshot(ocr = listOf("inline text"), documentId = 1L)

        coordinator.delete(listOf(1L, 1L))

        assertEquals(listOf(1L), deletionStore.committed.map { it.documentId })
    }

    private fun pdf(name: String) = File(documents, name).also { it.writeText("pdf") }

    private fun snapshot(
        typed: List<TypedArtifactDeletion> = emptyList(),
        legacy: List<LegacyArtifactTarget> = emptyList(),
        ocr: List<String> = emptyList(),
        documentId: Long = DOCUMENT_ID,
        fingerprint: Any = "row-as-read"
    ) = DocumentDeletionSnapshot(
        documentId = documentId,
        typedArtifacts = typed,
        legacyArtifacts = legacy,
        ocrTextValues = ocr,
        fingerprint = fingerprint
    )

    private fun dispatchers(): CoroutineDispatchers {
        val dispatcher = UnconfinedTestDispatcher()
        return CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
    }

    private class FakeLayout(
        private val roots: List<File>,
        private val payloads: File
    ) : LegacyDeletionStorageLayout {
        override fun legacyRoots(): List<File> = roots
        override fun payloadDir(): File = payloads
        override fun textArtifactDir(): File = File(payloads.parentFile, "SecureTextArtifacts")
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
        var payloadExistedAtCommit = false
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
            val intents = commits.flatMap { it.legacyIntents }
            payloadExistedAtCommit = intents.isNotEmpty() && intents.all { intent ->
                File(layout.payloadDir(), "${intent.intentId}.bdintent").isFile
            }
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
            intents.forEach { intent ->
                legacyRecords.open += OpenLegacyDeletionIntent(
                    intentId = intent.intentId,
                    kind = intent.kind.token,
                    artifactId = intent.artifactId,
                    createdAt = 0L
                )
            }
            return DocumentDeletionOutcome(
                typedArtifactsRetired = commits.sumOf { it.typedArtifacts.size },
                legacyIntentsOpened = intents.size,
                unexpectedTransitions = 0
            )
        }
    }

    /**
     * The real store, except that [failingLocators] are prepared by [failing] instead: a store whose
     * payload directory or key is broken, so the failure is the store's own IO or crypto path.
     * [throwFor] stands for what the store does not catch, such as a Keystore `ProviderException`.
     */
    private inner class SelectiveIntentStore : LegacyDeletionIntentStore by intentStore {
        var failing: LegacyDeletionIntentStore = intentStore
        val failingLocators = mutableSetOf<String>()
        val throwFor = mutableMapOf<String, Throwable>()

        override fun prepare(intentId: String, locator: String): LegacyDeletionIntentPrepareResult {
            throwFor[locator]?.let { throw it }
            return if (locator in failingLocators) {
                failing.prepare(intentId, locator)
            } else {
                intentStore.prepare(intentId, locator)
            }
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

    private class FakeLegacyRecords : LegacyDeletionRecords {
        val open = mutableListOf<OpenLegacyDeletionIntent>()
        override suspend fun pending(limit: Int) = open.take(limit)
        override suspend fun markAttempted(intentIds: List<String>, at: Long) = Unit
        override suspend fun openCount() = open.size
        override suspend fun allOpenIntentIds() = open.map { it.intentId }.toSet()

        override suspend fun close(intentId: String) = open.removeAll { it.intentId == intentId }
        override suspend fun locatorsNaming(fileName: String) = emptyList<String>()
        override suspend fun retireMigrationPending(artifactId: String, kind: ArtifactKind) = true
        override suspend fun deleteEscrowLocator(artifactId: String) = Unit
    }

    private class FakeDocumentStore : SecureDocumentStore {
        val deleted = mutableListOf<String>()
        val textDeleted = mutableListOf<String>()
        val pathsByStorageKey = mutableMapOf<String, String>()

        override fun artifactPath(storageKey: String, kind: ArtifactKind): String? =
            pathsByStorageKey[storageKey]

        override fun exists(path: String): Boolean = File(path).exists()

        override fun deleteArtifact(path: String) {
            deleted += path
            File(path).delete()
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

    private object StaticKey : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> index.toByte() }, "AES")
        override fun getOrCreateKey(): SecretKey = key
    }

    /** A Keystore that refuses its key: the store's encryption failure, not an IO one. */
    private object LockedKey : DocumentEncryptionKeyProvider {
        override fun getOrCreateKey(): SecretKey = throw KeyStoreException("locked")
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
