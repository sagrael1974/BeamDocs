package com.rafaelpaula.beamdocs.core.file

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

class EncryptedLegacyDeletionIntentStoreTest {

    private val root = Files.createTempDirectory("beamdocs-legacy-intents").toFile()
    private val documents = File(root, "Documents").also { it.mkdirs() }
    private val outside = File(root, "Outside").also { it.mkdirs() }
    private val payloadDir = File(root, "LegacyDeletionIntents")
    private val layout = FakeLayout(legacyRoots = listOf(documents), payloadDir = payloadDir)
    private val store = EncryptedLegacyDeletionIntentStore(
        layout = layout,
        targetPolicy = LegacyDeletionTargetPolicy(layout),
        cipher = DocumentEnvelopeCipher(StaticKeyProvider)
    )

    @Test
    fun `prepare then read returns the canonical target`() {
        val pdf = File(documents, "scan.pdf").also { it.writeText("pdf") }

        assertEquals(
            LegacyDeletionIntentPrepareResult.Prepared,
            store.prepare(INTENT_ID, pdf.absolutePath)
        )
        val result = store.read(INTENT_ID)

        assertTrue(result is LegacyDeletionIntentReadResult.Readable)
        assertEquals(pdf.canonicalFile, (result as LegacyDeletionIntentReadResult.Readable).target)
    }

    @Test
    fun `payload holds no plaintext locator`() {
        val pdf = File(documents, "scan.pdf").also { it.writeText("pdf") }
        store.prepare(INTENT_ID, pdf.absolutePath)

        val bytes = payloadFile().readBytes()

        assertFalse(String(bytes, Charsets.ISO_8859_1).contains("scan.pdf"))
        assertFalse(String(bytes, Charsets.ISO_8859_1).contains(documents.name))
    }

    @Test
    fun `prepare leaves nothing behind for a locator outside the roots`() {
        val stray = File(outside, "secret.pdf").also { it.writeText("pdf") }

        assertEquals(
            LegacyDeletionIntentPrepareResult.Quarantined,
            store.prepare(INTENT_ID, stray.absolutePath)
        )
        assertFalse(payloadFile().exists())
    }

    @Test
    fun `prepare refuses an id that could escape the payload directory`() {
        val pdf = File(documents, "scan.pdf").also { it.writeText("pdf") }

        assertEquals(
            LegacyDeletionIntentPrepareResult.Failed,
            store.prepare("../../escape", pdf.absolutePath)
        )
        assertEquals(LegacyDeletionIntentReadResult.Missing, store.read("../../escape"))
    }

    @Test
    fun `read reports a missing payload`() {
        assertEquals(LegacyDeletionIntentReadResult.Missing, store.read(INTENT_ID))
    }

    @Test
    fun `read reports a tampered payload as corrupt`() {
        val pdf = File(documents, "scan.pdf").also { it.writeText("pdf") }
        store.prepare(INTENT_ID, pdf.absolutePath)
        val payload = payloadFile()
        payload.writeBytes(payload.readBytes().also { it[it.lastIndex] = (it.last() + 1).toByte() })

        assertEquals(LegacyDeletionIntentReadResult.Corrupt, store.read(INTENT_ID))
    }

    @Test
    fun `read reports a foreign payload as corrupt`() {
        payloadDir.mkdirs()
        payloadFile().writeText("not an envelope at all")

        assertEquals(LegacyDeletionIntentReadResult.Corrupt, store.read(INTENT_ID))
    }

    @Test
    fun `read quarantines a target that left the allowed roots`() {
        val pdf = File(documents, "scan.pdf").also { it.writeText("pdf") }
        store.prepare(INTENT_ID, pdf.absolutePath)
        // The same payload, read by a store whose roots no longer cover it.
        val narrowedLayout = FakeLayout(
            legacyRoots = listOf(File(root, "Thumbnails").also { it.mkdirs() }),
            payloadDir = payloadDir
        )
        val narrowedStore = EncryptedLegacyDeletionIntentStore(
            layout = narrowedLayout,
            targetPolicy = LegacyDeletionTargetPolicy(narrowedLayout),
            cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        )

        assertEquals(LegacyDeletionIntentReadResult.Quarantined, narrowedStore.read(INTENT_ID))
    }

    @Test
    fun `read never accepts a payload written under another key`() {
        val pdf = File(documents, "scan.pdf").also { it.writeText("pdf") }
        store.prepare(INTENT_ID, pdf.absolutePath)
        val otherKeyStore = EncryptedLegacyDeletionIntentStore(
            layout = layout,
            targetPolicy = LegacyDeletionTargetPolicy(layout),
            cipher = DocumentEnvelopeCipher(OtherStaticKeyProvider)
        )

        // GCM cannot tell a wrong key from a tampered payload, so this is Corrupt by design.
        // What matters is that it is never Readable: a failed decrypt may not delete a file.
        assertEquals(LegacyDeletionIntentReadResult.Corrupt, otherKeyStore.read(INTENT_ID))
    }

    @Test
    fun `discard removes the payload and is idempotent`() {
        val pdf = File(documents, "scan.pdf").also { it.writeText("pdf") }
        store.prepare(INTENT_ID, pdf.absolutePath)

        store.discard(INTENT_ID)
        store.discard(INTENT_ID)

        assertFalse(payloadFile().exists())
        assertEquals(LegacyDeletionIntentReadResult.Missing, store.read(INTENT_ID))
    }

    @Test
    fun `prepare leaves no staging file behind`() {
        val pdf = File(documents, "scan.pdf").also { it.writeText("pdf") }
        store.prepare(INTENT_ID, pdf.absolutePath)

        assertFalse(File(payloadDir, "$INTENT_ID.bdintent.part").exists())
    }

    @Test
    fun `readable result redacts its target`() {
        val pdf = File(documents, "scan.pdf").also { it.writeText("pdf") }
        store.prepare(INTENT_ID, pdf.absolutePath)

        assertFalse(store.read(INTENT_ID).toString().contains("scan.pdf"))
    }

    @Test
    fun `sweepOrphans removes a payload no open intent names`() = runTest {
        val pdf = File(documents, "scan.pdf").also { it.writeText("pdf") }
        store.prepare(INTENT_ID, pdf.absolutePath)
        age(payloadFile())

        val sweep = store.sweepOrphans(liveIntentIds = { emptySet() }, writtenBefore = CUTOFF)

        assertEquals(1, sweep.removed)
        assertFalse(payloadFile().exists())
        // The file the payload pointed at is not this pass's business.
        assertTrue(pdf.exists())
    }

    @Test
    fun `sweepOrphans keeps a payload an open intent still names`() = runTest {
        val pdf = File(documents, "scan.pdf").also { it.writeText("pdf") }
        store.prepare(INTENT_ID, pdf.absolutePath)
        age(payloadFile())

        val sweep = store.sweepOrphans(liveIntentIds = { setOf(INTENT_ID) }, writtenBefore = CUTOFF)

        assertEquals(0, sweep.removed)
        assertTrue(payloadFile().exists())
    }

    /** The window between `prepare` and the transaction that publishes the intent. */
    @Test
    fun `sweepOrphans keeps a payload younger than the cutoff`() = runTest {
        val pdf = File(documents, "scan.pdf").also { it.writeText("pdf") }
        store.prepare(INTENT_ID, pdf.absolutePath)

        val sweep = store.sweepOrphans(liveIntentIds = { emptySet() }, writtenBefore = CUTOFF)

        assertEquals(0, sweep.removed)
        assertTrue(payloadFile().exists())
    }

    @Test
    fun `sweepOrphans removes the staging file of an interrupted write`() = runTest {
        payloadDir.mkdirs()
        val staging = File(payloadDir, "$INTENT_ID.bdintent.part").also { it.writeText("half") }
        age(staging)

        val sweep = store.sweepOrphans(liveIntentIds = { emptySet() }, writtenBefore = CUTOFF)

        assertEquals(1, sweep.removed)
        assertFalse(staging.exists())
    }

    @Test
    fun `sweepOrphans leaves files it does not recognise alone`() = runTest {
        payloadDir.mkdirs()
        val foreign = File(payloadDir, "notes.txt").also { it.writeText("x") }
        val malformed = File(payloadDir, "short.bdintent").also { it.writeText("x") }
        age(foreign)
        age(malformed)

        val sweep = store.sweepOrphans(liveIntentIds = { emptySet() }, writtenBefore = CUTOFF)

        assertEquals(0, sweep.removed)
        assertTrue(foreign.exists())
        // "short" is too short to be a valid intent id, so it is not ours to delete.
        assertTrue(malformed.exists())
    }

    /**
     * The reason [LegacyDeletionIntentStore.sweepOrphans] takes a function and not a set.
     *
     * The payload written while the callback runs is aged past the cutoff on purpose, so the grace
     * window cannot be what saves it. It survives only because the directory was already listed
     * before the open ids were asked for — which is exactly the intent published in the gap between
     * `prepare` and the transaction. Read the ids first and this file is an orphan.
     */
    @Test
    fun `sweepOrphans lists the directory before it asks for the open ids`() = runTest {
        val pdf = File(documents, "scan.pdf").also { it.writeText("pdf") }
        store.prepare(INTENT_ID, pdf.absolutePath)
        age(payloadFile())

        val sweep = store.sweepOrphans(
            liveIntentIds = {
                store.prepare(LATE_INTENT_ID, pdf.absolutePath)
                age(File(payloadDir, "$LATE_INTENT_ID.bdintent"))
                emptySet()
            },
            writtenBefore = CUTOFF
        )

        assertEquals(1, sweep.removed)
        assertFalse(payloadFile().exists())
        assertTrue(File(payloadDir, "$LATE_INTENT_ID.bdintent").exists())
    }

    @Test
    fun `sweepOrphans reports nothing when the directory was never created`() = runTest {
        assertEquals(
            LegacyDeletionOrphanSweep.NONE,
            store.sweepOrphans(liveIntentIds = { emptySet() }, writtenBefore = CUTOFF)
        )
    }

    /** Puts a file safely on the old side of [CUTOFF]. */
    private fun age(file: File) {
        assertTrue(file.setLastModified(CUTOFF - 1_000L))
    }

    private fun payloadFile() = File(payloadDir, "$INTENT_ID.bdintent")

    private object StaticKeyProvider : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> index.toByte() }, "AES")
        override fun getOrCreateKey(): SecretKey = key
    }

    private object OtherStaticKeyProvider : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { 7 }, "AES")
        override fun getOrCreateKey(): SecretKey = key
    }

    private companion object {
        const val INTENT_ID = "0123456789abcdef"
        const val LATE_INTENT_ID = "fedcba9876543210"

        /** Well in the past, so a file written by the test is always younger than it. */
        const val CUTOFF = 1_600_000_000_000L
    }
}
