package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.FileSystemOrphanTextArtifactStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionStorageLayout
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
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

/**
 * The OCR text sweep (D1 F4) on its own: only files of documents that are gone, only after the
 * grace window, never while a reader is inside the gate. A busy gate asks to come back; a failed
 * sweep does not.
 */
class OrphanTextArtifactSweepTest {

    private val root = Files.createTempDirectory("beamdocs-orphan-text").toFile()
    private val textArtifacts = File(root, "SecureTextArtifacts").also { it.mkdirs() }
    private val layout = object : LegacyDeletionStorageLayout {
        override fun legacyRoots(): List<File> = unsupported()
        override fun payloadDir(): File = unsupported()
        override fun textArtifactDir(): File = textArtifacts
    }

    /** Real time to start with: the sweep compares against a real file's `lastModified`. */
    private var now = System.currentTimeMillis()
    private val livingDocumentIds = mutableSetOf<Long>()
    private var beforeExistingDocumentIds: () -> Unit = {}
    private val readers = ArtifactReaderGate()

    private val sweep = OrphanTextArtifactSweep(
        store = FileSystemOrphanTextArtifactStore(layout),
        existingDocumentIds = { candidates ->
            beforeExistingDocumentIds()
            candidates intersect livingDocumentIds
        },
        dispatchers = testDispatchers(),
        clock = { now },
        graceWindowMillis = GRACE_WINDOW,
        readers = readers
    )

    @Test
    fun `an OCR text artifact whose document is gone is swept`() = runTest {
        val artifact = textArtifact("document_7_ocr_layout.bdtxt")
        now += GRACE_WINDOW * 2

        val result = sweep.run()

        assertEquals(1, result.removed)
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
        livingDocumentIds += 7L
        now += GRACE_WINDOW * 2

        val result = sweep.run()

        assertEquals(0, result.removed)
        assertTrue(artifact.exists())
    }

    /** The window between writing an artifact and the transaction that creates its document. */
    @Test
    fun `an OCR text artifact younger than the grace window is never touched`() = runTest {
        val artifact = textArtifact("document_7_ocr_layout.bdtxt")

        val result = sweep.run()

        assertEquals(0, result.removed)
        assertTrue(artifact.exists())
    }

    /** Housekeeping must never be the reason the worker comes back. */
    @Test
    fun `a swept text artifact does not ask to come back`() = runTest {
        textArtifact("document_7_ocr_layout.bdtxt")
        now += GRACE_WINDOW * 2

        val result = sweep.run()

        assertEquals(1, result.removed)
        assertFalse(result.needsRetry)
    }

    /** A failure of the sweep itself is housekeeping too: nothing deleted, and no retry. */
    @Test
    fun `a failed sweep deletes nothing and does not ask to come back`() = runTest {
        val artifact = textArtifact("document_7_ocr_layout.bdtxt")
        now += GRACE_WINDOW * 2
        beforeExistingDocumentIds = { throw IllegalStateException("db closed") }

        val result = sweep.run()

        assertEquals(0, result.removed)
        assertFalse(result.needsRetry)
        assertTrue(artifact.exists())
    }

    /** A reader may hold a file it picked before the deletion committed: skip, and come back. */
    @Test
    fun `a pass while a reader is inside deletes nothing and asks to come back`() = runTest {
        val artifact = textArtifact("document_7_ocr_layout.bdtxt")
        now += GRACE_WINDOW * 2

        val held = readers.reading { sweep.run() }

        assertEquals(0, held.removed)
        assertTrue(held.needsRetry)
        assertTrue(artifact.exists())

        assertEquals(1, sweep.run().removed)
        assertFalse(artifact.exists())
    }

    /** Guard: a cancellation during the sweep reaches the caller, with nothing deleted after it. */
    @Test
    fun `a sweep cancelled while asking for living documents reaches the caller`() = runTest {
        val artifact = textArtifact("document_7_ocr_layout.bdtxt")
        now += GRACE_WINDOW * 2
        lateinit var caller: Job
        beforeExistingDocumentIds = {
            caller.cancel()
            throw IllegalStateException("db closed")
        }

        caller = launch { sweep.run() }
        caller.join()

        assertTrue(caller.isCancelled)
        assertTrue(artifact.exists())
    }

    private fun textArtifact(name: String): File =
        File(textArtifacts, name).also { it.writeText("cipher") }

    private fun testDispatchers(): CoroutineDispatchers {
        val dispatcher = UnconfinedTestDispatcher()
        return CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
    }

    private fun unsupported(): Nothing =
        throw AssertionError("The OCR text sweep must not reach this member.")

    private companion object {
        const val GRACE_WINDOW = 5L * 60L * 1_000L
    }
}
