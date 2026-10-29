package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.DocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedLegacyDeletionIntentStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentPrepareResult
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionStorageLayout
import com.rafaelpaula.beamdocs.core.file.FileSystemOrphanTextArtifactStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionTargetPolicy
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * The crash-recovery half of legacy deletion, proved without a device.
 *
 * Every case here starts where a killed process would leave things: the document row is gone, the
 * intent exists, and the file does not know about either. What the pass may and may not do with
 * that state is the whole point of the class.
 */
class LegacyArtifactDeletionRecoveryTest {

    private val root = Files.createTempDirectory("beamdocs-legacy-recovery").toFile()
    private val documents = File(root, "Documents").also { it.mkdirs() }
    private val outside = File(root, "Outside").also { it.mkdirs() }
    private val textArtifacts = File(root, "SecureTextArtifacts").also { it.mkdirs() }
    private val layout = FakeStorageLayout(
        legacyRoots = listOf(documents),
        payloadDir = File(root, "LegacyDeletionIntents"),
        textArtifactDir = textArtifacts
    )
    private val policy = LegacyDeletionTargetPolicy(layout)
    private val cipher = DocumentEnvelopeCipher(StaticKeyProvider)
    private val intentStore = EncryptedLegacyDeletionIntentStore(layout, policy, cipher)
    private val records = FakeRecords()
    private val orphanTextArtifacts = FileSystemOrphanTextArtifactStore(layout)
    private val documentStore = FakeDocumentStore()

    /** Real time to start with: the sweep compares against a real file's `lastModified`. */
    private var now = System.currentTimeMillis()

    private val readers = ArtifactReaderGate()
    private val recovery = LegacyArtifactDeletionRecovery(
        records = records,
        intentStore = intentStore,
        targetPolicy = policy,
        documentStore = documentStore,
        orphanTextArtifacts = orphanTextArtifacts,
        dispatchers = testDispatchers(),
        clock = { now },
        graceWindowMillis = GRACE_WINDOW,
        readers = readers
    )

    @Test
    fun `a pass while a reader is inside deletes nothing and asks to come back`() = runTest {
        val pdf = pdf("scan.pdf")
        prepare(INTENT, pdf)
        records.open += intent(INTENT)

        val held = readers.reading { recovery.runPending() }

        assertEquals(0, held.deleted)
        assertTrue(held.needsRetry)
        assertTrue(pdf.exists())
        assertEquals(1, records.open.size)

        assertEquals(1, recovery.runPending().deleted)
        assertFalse(pdf.exists())
    }

    @Test
    fun `deletes the file confirms its absence and closes the intent`() = runTest {
        val pdf = pdf("scan.pdf")
        prepare(INTENT, pdf)
        records.open += intent(INTENT)

        val report = recovery.runPending()

        assertEquals(1, report.deleted)
        assertFalse(pdf.exists())
        assertTrue(records.open.isEmpty())
        assertFalse(payloadOf(INTENT).exists())
    }

    @Test
    fun `is idempotent across repeated passes`() = runTest {
        val pdf = pdf("scan.pdf")
        prepare(INTENT, pdf)
        records.open += intent(INTENT)

        recovery.runPending()
        val second = recovery.runPending()

        assertEquals(0, second.deleted)
        assertEquals(0, second.remaining)
    }

    @Test
    fun `a file another living document points at is not deleted`() = runTest {
        val pdf = pdf("shared.pdf")
        prepare(INTENT, pdf)
        records.open += intent(INTENT)
        // Same target, written by the surviving document in a different but equivalent spelling.
        records.locators += "file://" + pdf.absolutePath

        val report = recovery.runPending()

        assertEquals(1, report.shared)
        assertEquals(0, report.deleted)
        assertTrue(pdf.exists())
        // The deleted owner's intent is still finished: it is the file that belongs to someone else.
        assertTrue(records.open.isEmpty())
        assertTrue(documentStore.deleted.isEmpty())
    }

    @Test
    fun `an unrelated document with the same file name does not block the deletion`() = runTest {
        val pdf = pdf("scan.pdf")
        prepare(INTENT, pdf)
        records.open += intent(INTENT)
        // Narrowed in by file name, ruled out by canonical target.
        records.locators += File(outside, "scan.pdf").absolutePath

        val report = recovery.runPending()

        assertEquals(1, report.deleted)
        assertFalse(pdf.exists())
    }

    @Test
    fun `a failed deletion keeps the intent and everything needed to retry`() = runTest {
        val pdf = pdf("stubborn.pdf")
        prepare(INTENT, pdf)
        records.open += intent(INTENT)
        documentStore.refuseDeletion = true

        val report = recovery.runPending()

        assertEquals(1, report.retryable)
        assertTrue(pdf.exists())
        assertEquals(1, records.open.size)
        assertTrue(payloadOf(INTENT).exists())
    }

    @Test
    fun `a missing payload closes the intent instead of retrying forever`() = runTest {
        records.open += intent(INTENT)

        val report = recovery.runPending()

        assertEquals(1, report.alreadyGone)
        assertTrue(records.open.isEmpty())
    }

    @Test
    fun `a corrupt payload deletes nothing and keeps the intent`() = runTest {
        val pdf = pdf("scan.pdf")
        prepare(INTENT, pdf)
        val payload = payloadOf(INTENT)
        payload.writeBytes(payload.readBytes().also { it[it.lastIndex] = (it.last() + 1).toByte() })
        records.open += intent(INTENT)

        val report = recovery.runPending()

        assertEquals(1, report.quarantined)
        assertTrue(pdf.exists())
        assertTrue(documentStore.deleted.isEmpty())
        assertEquals(1, records.open.size)
    }

    @Test
    fun `a target outside the allowed roots is quarantined without a deletion`() = runTest {
        val stray = File(outside, "secret.pdf").also { it.writeText("pdf") }
        // Prepared while the root was wide, read after it narrowed: the payload outlives the policy.
        val widePolicy = LegacyDeletionTargetPolicy(
            FakeStorageLayout(listOf(documents, outside), layout.payloadDir(), textArtifacts)
        )
        EncryptedLegacyDeletionIntentStore(layout, widePolicy, cipher)
            .prepare(INTENT, stray.absolutePath)
        records.open += intent(INTENT)

        val report = recovery.runPending()

        assertEquals(1, report.quarantined)
        assertTrue(stray.exists())
        assertTrue(documentStore.deleted.isEmpty())
        assertEquals(1, records.open.size)
    }

    @Test
    fun `a registry record is retired and its escrow dropped only after the file is gone`() =
        runTest {
            val pdf = pdf("scan.pdf")
            prepare(INTENT, pdf)
            records.open += intent(INTENT, artifactId = ARTIFACT_ID)

            val report = recovery.runPending()

            assertEquals(1, report.deleted)
            assertEquals(listOf(ARTIFACT_ID), records.retired)
            assertEquals(listOf(ARTIFACT_ID), records.escrowDropped)
        }

    @Test
    fun `a registry that refuses the transition leaves the intent open`() = runTest {
        val pdf = pdf("scan.pdf")
        prepare(INTENT, pdf)
        records.open += intent(INTENT, artifactId = ARTIFACT_ID)
        records.refuseRetire = true

        val report = recovery.runPending()

        assertEquals(1, report.retryable)
        assertFalse(pdf.exists())
        assertEquals(1, records.open.size)
        assertTrue(records.escrowDropped.isEmpty())
    }

    @Test
    fun `an intent without a registry record touches neither registry nor escrow`() = runTest {
        val pdf = pdf("scan.pdf")
        prepare(INTENT, pdf)
        records.open += intent(INTENT, artifactId = null)

        recovery.runPending()

        assertTrue(records.retired.isEmpty())
        assertTrue(records.escrowDropped.isEmpty())
    }

    @Test
    fun `the report names no locator`() = runTest {
        val pdf = pdf("scan.pdf")
        prepare(INTENT, pdf)
        records.open += intent(INTENT)

        val report = recovery.runPending().toString()

        assertFalse(report.contains("scan.pdf"))
        assertFalse(report.contains(documents.name))
    }

    private fun pdf(name: String) = File(documents, name).also { it.writeText("pdf") }

    @Test
    fun `a permanently quarantined intent does not hold the head of the queue`() = runTest {
        // The older intent can never close; the younger one is an ordinary deletion behind it.
        prepareUnclosable(STUCK_INTENT, "secret.pdf")
        records.open += intent(STUCK_INTENT, createdAt = 1L)
        val pdf = pdf("scan.pdf")
        prepare(INTENT, pdf)
        records.open += intent(INTENT, createdAt = 2L)

        // A batch of one is the whole point: it is the smallest queue the head can block.
        val first = recovery.runPending(limit = 1)
        assertEquals(1, first.quarantined)
        assertTrue(pdf.exists())

        val second = recovery.runPending(limit = 1)

        assertEquals(1, second.deleted)
        assertFalse(pdf.exists())
        assertEquals(listOf(STUCK_INTENT), records.open.map { it.intentId })
    }

    @Test
    fun `marking an unclosable intent leaves it open and counted`() = runTest {
        prepareUnclosable(STUCK_INTENT, "secret.pdf")
        records.open += intent(STUCK_INTENT, createdAt = 1L)

        val report = recovery.runPending()

        assertEquals(1, report.quarantined)
        assertEquals(1, report.remaining)
        assertEquals(1, records.open.size)
        assertEquals(setOf(STUCK_INTENT), records.attempts.keys)
    }

    private fun prepare(intentId: String, target: File) {
        assertEquals(
            LegacyDeletionIntentPrepareResult.Prepared,
            intentStore.prepare(intentId, target.absolutePath)
        )
    }

    private fun payloadOf(intentId: String) = File(layout.payloadDir(), "$intentId.bdintent")

    private fun intent(
        intentId: String,
        artifactId: String? = null,
        createdAt: Long = 0L
    ) = OpenLegacyDeletionIntent(
        intentId = intentId,
        kind = ArtifactKind.DOCUMENT_PDF.token,
        artifactId = artifactId,
        createdAt = createdAt
    )

    /** An intent that can never close: its target sits outside the roots recovery may touch. */
    private fun prepareUnclosable(intentId: String, name: String) {
        val stray = File(outside, name).also { it.writeText("pdf") }
        val widePolicy = LegacyDeletionTargetPolicy(
            FakeStorageLayout(listOf(documents, outside), layout.payloadDir(), textArtifacts)
        )
        EncryptedLegacyDeletionIntentStore(layout, widePolicy, cipher)
            .prepare(intentId, stray.absolutePath)
    }

    private fun testDispatchers(): CoroutineDispatchers {
        val dispatcher = UnconfinedTestDispatcher()
        return CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
    }

    private class FakeStorageLayout(
        private val legacyRoots: List<File>,
        private val payloadDir: File,
        private val textArtifactDir: File
    ) : LegacyDeletionStorageLayout {
        override fun legacyRoots(): List<File> = legacyRoots
        override fun payloadDir(): File = payloadDir
        override fun textArtifactDir(): File = textArtifactDir
    }

    /**
     * The half of a crash `prepare` leaves behind: the payload is written, the transaction that
     * would have published its intent never ran. Nothing points at the file, so nothing but this
     * sweep will ever remove it.
     */
    @Test
    fun `removes a payload whose intent was never published`() = runTest {
        val pdf = pdf("scan.pdf")
        prepare(INTENT, pdf)
        now += GRACE_WINDOW * 2

        val report = recovery.runPending()

        assertEquals(1, report.orphanPayloadsRemoved)
        assertFalse(payloadOf(INTENT).exists())
        // The sweep removes the note, never the file the note pointed at.
        assertTrue(pdf.exists())
    }

    @Test
    fun `leaves a payload alone while its transaction could still be in flight`() = runTest {
        prepare(INTENT, pdf("scan.pdf"))

        val report = recovery.runPending()

        assertEquals(0, report.orphanPayloadsRemoved)
        assertTrue(payloadOf(INTENT).exists())
    }

    @Test
    fun `never sweeps the payload of an open intent however old it is`() = runTest {
        val pdf = pdf("scan.pdf")
        prepare(INTENT, pdf)
        records.open += intent(INTENT)
        now += GRACE_WINDOW * 100

        val report = recovery.runPending()

        // Swept by the intent, not by the orphan pass: the intent was live the whole time.
        assertEquals(1, report.deleted)
        assertEquals(0, report.orphanPayloadsRemoved)
        assertFalse(pdf.exists())
    }

    /** Housekeeping may not drive the worker: a payload left behind is not unfinished deletion. */
    @Test
    fun `an orphan payload alone is not a reason to come back`() = runTest {
        prepare(INTENT, pdf("scan.pdf"))
        now += GRACE_WINDOW * 2

        val report = recovery.runPending()

        assertEquals(1, report.orphanPayloadsRemoved)
        assertFalse(report.needsRetry)
    }

    /**
     * Ordering is part of what is under test, so the fake reproduces the DAO's `ORDER BY
     * lastAttemptAt ASC, createdAt ASC` rather than handing back insertion order. A fake that
     * ignored the mark would let the head-of-line case pass on the unfixed code.
     */
    private class FakeRecords : LegacyDeletionRecords {
        val open = mutableListOf<OpenLegacyDeletionIntent>()
        val attempts = mutableMapOf<String, Long>()
        val locators = mutableListOf<String>()
        val retired = mutableListOf<String>()
        val escrowDropped = mutableListOf<String>()
        var refuseRetire = false

        override suspend fun pending(limit: Int) = open
            .sortedWith(compareBy({ attempts[it.intentId] ?: 0L }, { it.createdAt }))
            .take(limit)

        override suspend fun markAttempted(intentIds: List<String>, at: Long) {
            intentIds.forEach { attempts[it] = at }
        }

        override suspend fun openCount() = open.size

        var beforeOpenIntentIds: () -> Unit = {}
        var beforeExistingDocumentIds: () -> Unit = {}

        override suspend fun allOpenIntentIds(): Set<String> {
            beforeOpenIntentIds()
            return open.map { it.intentId }.toSet()
        }

        /** Ids the fake still has a row for. A test opts a document out by leaving it here. */
        val livingDocumentIds = mutableSetOf<Long>()

        override suspend fun existingDocumentIds(candidates: Set<Long>): Set<Long> {
            beforeExistingDocumentIds()
            return candidates intersect livingDocumentIds
        }

        override suspend fun close(intentId: String): Boolean {
            attempts -= intentId
            return open.removeAll { it.intentId == intentId }
        }

        override suspend fun locatorsNaming(fileName: String): List<String> =
            locators.filter { it.endsWith(fileName) }

        override suspend fun retireMigrationPending(
            artifactId: String,
            kind: ArtifactKind
        ): Boolean {
            if (refuseRetire) return false
            retired += artifactId
            return true
        }

        override suspend fun deleteEscrowLocator(artifactId: String) {
            escrowDropped += artifactId
        }
    }

    /** Only the three members the recovery touches do anything; the rest must never be called. */
    private class FakeDocumentStore : SecureDocumentStore {
        val deleted = mutableListOf<String>()
        var refuseDeletion = false

        override fun exists(path: String): Boolean = File(path).exists()

        override fun deleteArtifact(path: String) {
            deleted += path
            if (!refuseDeletion) File(path).delete()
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
            throw AssertionError("Legacy deletion recovery must not reach this member.")
    }

    private object StaticKeyProvider : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> index.toByte() }, "AES")
        override fun getOrCreateKey(): SecretKey = key
    }

    /** Cancelled during the payload sweep: the pass stops there instead of sweeping on. */
    @Test
    fun `a pass cancelled during the payload sweep does not go on to the text sweep`() = runTest {
        prepare(INTENT, pdf("scan.pdf"))
        val artifact = textArtifact("document_7_ocr_layout.bdtxt")
        now += GRACE_WINDOW * 2
        lateinit var caller: Job
        records.beforeOpenIntentIds = {
            caller.cancel()
            throw IllegalStateException("db closed")
        }

        caller = launch { recovery.runPending() }
        caller.join()

        assertTrue(caller.isCancelled)
        assertTrue("the text sweep must not run after the cancellation", artifact.exists())
    }

    /** Guard: a cancellation during the text sweep reaches the caller, with nothing deleted after it. */
    @Test
    fun `a pass cancelled during the text sweep reaches the caller`() = runTest {
        val artifact = textArtifact("document_7_ocr_layout.bdtxt")
        now += GRACE_WINDOW * 2
        lateinit var caller: Job
        records.beforeExistingDocumentIds = {
            caller.cancel()
            throw IllegalStateException("db closed")
        }

        caller = launch { recovery.runPending() }
        caller.join()

        assertTrue(caller.isCancelled)
        assertTrue(artifact.exists())
    }

    @Test
    fun `an OCR text artifact whose document is gone is swept`() = runTest {
        val artifact = textArtifact("document_7_ocr_layout.bdtxt")
        now += GRACE_WINDOW * 2

        val report = recovery.runPending()

        assertEquals(1, report.orphanTextArtifactsRemoved)
        assertFalse(artifact.exists())
    }

    /**
     * The rule that keeps this sweep off live data. A document may hold its OCR text inline, or
     * in a file no column points at any more; neither makes the file collectable. Only the
     * absence of the row does.
     */
    @Test
    fun `an OCR text artifact of a living document is never touched`() = runTest {
        val artifact = textArtifact("document_7_ocr_layout.bdtxt")
        records.livingDocumentIds += 7L
        now += GRACE_WINDOW * 2

        val report = recovery.runPending()

        assertEquals(0, report.orphanTextArtifactsRemoved)
        assertTrue(artifact.exists())
    }

    /** The window between writing an artifact and the transaction that creates its document. */
    @Test
    fun `an OCR text artifact younger than the grace window is never touched`() = runTest {
        val artifact = textArtifact("document_7_ocr_layout.bdtxt")

        val report = recovery.runPending()

        assertEquals(0, report.orphanTextArtifactsRemoved)
        assertTrue(artifact.exists())
    }

    /** Housekeeping must never be the reason the worker comes back. */
    @Test
    fun `a swept text artifact does not make the pass retryable`() = runTest {
        textArtifact("document_7_ocr_layout.bdtxt")
        now += GRACE_WINDOW * 2

        val report = recovery.runPending()

        assertEquals(1, report.orphanTextArtifactsRemoved)
        assertFalse(report.needsRetry)
    }

    private fun textArtifact(name: String): File =
        File(textArtifacts, name).also { it.writeText("cipher") }

    private companion object {
        const val INTENT = "0123456789abcdef"
        const val STUCK_INTENT = "fedcba9876543210"
        const val ARTIFACT_ID = "00000000-0000-4000-8000-000000000001"
        const val GRACE_WINDOW = 5L * 60L * 1_000L
    }
}
