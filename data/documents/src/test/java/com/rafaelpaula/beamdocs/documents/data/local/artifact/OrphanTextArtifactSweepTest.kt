package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.FileSystemOrphanTextArtifactStore
import com.rafaelpaula.beamdocs.core.file.OrphanTextArtifact
import com.rafaelpaula.beamdocs.core.file.OrphanTextArtifactStore
import com.rafaelpaula.beamdocs.core.file.TextArtifactStorageLayout
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import com.rafaelpaula.beamdocs.documents.data.artifact.LiveOcrResultWrites
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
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
 * The OCR text sweep (D1 F4, SEC2j). A deleted document's files go, every kind. A living
 * document's layout, text snapshot or quality summary goes only when none of its three columns
 * resolves to it, no OCR write for it is live, it is older than the grace window and no reader is
 * inside the gate. A busy gate asks to come back; a failed sweep does not.
 */
class OrphanTextArtifactSweepTest {

    private val root = Files.createTempDirectory("beamdocs-orphan-text").toFile()
    private val textArtifacts = File(root, "SecureTextArtifacts").also { it.mkdirs() }
    private val layout = object : TextArtifactStorageLayout {
        override fun textArtifactDir(): File = textArtifacts
    }

    /** Real time to start with: the sweep compares against a real file's `lastModified`. */
    private var now = System.currentTimeMillis()
    private val livingDocumentIds = mutableSetOf<Long>()
    private val columns = mutableMapOf<Long, List<String>>()
    private var beforeExistingDocumentIds: suspend () -> Unit = {}
    private var onOcrResultValues: suspend (List<Long>) -> Unit = {}
    private val columnQueries = mutableListOf<List<Long>>()
    private val existingQueries = mutableListOf<List<Long>>()
    private val readers = ArtifactReaderGate()
    private val liveWrites = LiveOcrResultWrites()

    private val evidence = object : OrphanTextArtifactEvidence {
        override suspend fun existingDocumentIds(documentIds: List<Long>): Set<Long> {
            existingQueries += documentIds
            beforeExistingDocumentIds()
            return documentIds.toSet() intersect livingDocumentIds
        }

        override suspend fun ocrResultValues(documentIds: List<Long>): Map<Long, List<String>> {
            columnQueries += documentIds
            val read = documentIds.mapNotNull { id -> columns[id]?.let { id to it } }.toMap()
            onOcrResultValues(documentIds)
            return read
        }
    }

    /** The real store, listed in document-id order so a test can put an orphan behind the batch. */
    private val store = object : OrphanTextArtifactStore {
        private val real = FileSystemOrphanTextArtifactStore(layout)
        override fun candidates(writtenBefore: Long): List<OrphanTextArtifact> =
            real.candidates(writtenBefore).sortedBy { it.documentId }

        override fun delete(artifact: OrphanTextArtifact): Boolean = real.delete(artifact)
    }

    private val sweep = OrphanTextArtifactSweep(
        store = store,
        evidence = evidence,
        liveWrites = liveWrites,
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

    /** Ruling O2: the three-kind filter is for living documents only. */
    @Test
    fun `every kind of a deleted document goes, derived caches and suffixed names included`() = runTest {
        val files = listOf(
            "document_7_ocr_layout.bdtxt",
            "document_7_ocr_text_snapshot (1).bdtxt",
            "document_7_ocr_quality_summary.bdtxt",
            "document_7_ocr_derived_entities.bdtxt",
            "document_7_ocr_derived_smart_summary (2).bdtxt",
        ).map(::textArtifact)
        now += GRACE_WINDOW * 2

        assertEquals(5, sweep.run().removed)
        files.forEach { assertFalse(it.name, it.exists()) }
    }

    /** Criterion 3, red on `main`: a reprocess killed before its commit leaves a suffixed name. */
    @Test
    fun `an old OCR result file of a living document that no column names is swept`() = runTest {
        livingDocumentIds += 7L
        val named = textArtifact("document_7_ocr_layout.bdtxt")
        val orphan = textArtifact("document_7_ocr_layout (1).bdtxt")
        columns[7L] = listOf(named.absolutePath)
        now += GRACE_WINDOW * 2

        val result = sweep.run()

        assertEquals(1, result.removed)
        assertFalse(orphan.exists())
        assertTrue(named.exists())
    }

    /** The first result of a document, killed before its commit: no OCR row names anything yet. */
    @Test
    fun `every OCR result file of a living document without an OCR row is swept`() = runTest {
        livingDocumentIds += 7L
        val files = listOf(
            "document_7_ocr_layout.bdtxt",
            "document_7_ocr_text_snapshot.bdtxt",
            "document_7_ocr_quality_summary.bdtxt",
        ).map(::textArtifact)
        now += GRACE_WINDOW * 2

        assertEquals(3, sweep.run().removed)
        files.forEach { assertFalse(it.name, it.exists()) }
    }

    @Test
    fun `a file any of the three columns names is kept, compared by canonical path`() = runTest {
        livingDocumentIds += 7L
        val files = listOf(
            "document_7_ocr_layout (3).bdtxt",
            "document_7_ocr_text_snapshot.bdtxt",
            "document_7_ocr_quality_summary (1).bdtxt",
        ).map(::textArtifact)
        // Another spelling of the same paths: only the canonical form may decide.
        columns[7L] = files.map { File(File(textArtifacts, "."), it.name).absolutePath }
        now += GRACE_WINDOW * 2

        assertEquals(0, sweep.run().removed)
        files.forEach { assertTrue(it.name, it.exists()) }
    }

    @Test
    fun `a file of a document with a live OCR write is kept at any age`() = runTest {
        livingDocumentIds += 7L
        val artifact = textArtifact("document_7_ocr_layout (1).bdtxt")
        liveWrites.register(7L)
        now += GRACE_WINDOW * 100

        assertEquals(0, sweep.run().removed)
        assertTrue(artifact.exists())
        assertTrue("a live document's columns are not even read", columnQueries.flatten().isEmpty())
    }

    @Test
    fun `a living document's derived caches, foreign names and unparseable names are kept`() = runTest {
        livingDocumentIds += 7L
        columns[7L] = emptyList()
        val kept = listOf(
            "document_7_ocr_derived_entities.bdtxt",
            "document_7_ocr_derived_segments (1).bdtxt",
            "document_7_ocr_derived_smart_summary.bdtxt",
            "document_7_editing_elements.bdtxt",
            "dtext-0f1e2d3c-4b5a-6978-8a9b-0c1d2e3f4a5b.bdtxt",
            "editing-elements-7.bdtxt",
            "document_x_ocr_layout.bdtxt",
            "document_7_ocr_layout.txt",
        ).map(::textArtifact)
        val elsewhere = File(root, "Documents").also { it.mkdirs() }
        val outside = File(elsewhere, "document_8_ocr_layout.bdtxt").also { it.writeText("cipher") }
        now += GRACE_WINDOW * 2

        assertEquals(0, sweep.run().removed)
        (kept + outside).forEach { assertTrue(it.name, it.exists()) }
    }

    /** The window between writing an artifact and the transaction that commits it. */
    @Test
    fun `an OCR text artifact younger than the grace window is never touched`() = runTest {
        val gone = textArtifact("document_7_ocr_layout.bdtxt")
        livingDocumentIds += 8L
        val unnamed = textArtifact("document_8_ocr_layout (1).bdtxt")

        val result = sweep.run()

        assertEquals(0, result.removed)
        assertTrue(gone.exists())
        assertTrue(unnamed.exists())
    }

    /**
     * Forced order (review 11-24): the sweep has listed and reads the old columns, the writer then
     * commits a new result naming a listed file and leaves the registry, and only then does the
     * sweep decide. The live snapshot, taken before the columns, is what keeps the committed file.
     */
    @Test
    fun `a result committed while the sweep reads the old columns survives and reads back`() = runTest {
        livingDocumentIds += setOf(7L, 8L)
        val previous = textArtifact("document_7_ocr_layout.bdtxt")
        val committedFile = textArtifact("document_7_ocr_layout (1).bdtxt", content = "committed result")
        columns[7L] = listOf(previous.absolutePath)
        columns[8L] = listOf(textArtifact("document_8_ocr_layout.bdtxt").absolutePath)
        liveWrites.register(7L)
        onOcrResultValues = {
            // The writer commits, settles the previous file and unregisters.
            columns[7L] = listOf(committedFile.absolutePath)
            assertTrue(previous.delete())
            liveWrites.unregister(7L)
            onOcrResultValues = {}
        }
        now += GRACE_WINDOW * 2

        sweep.run()

        assertTrue(committedFile.exists())
        assertEquals("committed result", File(columns.getValue(7L).single()).readText())
    }

    /**
     * Forced order (review): the listed name is freed by a commit and written again by a newer write
     * that commits and leaves the registry before the sweep decides. Its file is newer than the
     * listing, so the stale columns cannot condemn it.
     */
    @Test
    fun `a file written again under a listed name after the listing is kept`() = runTest {
        livingDocumentIds += setOf(7L, 8L)
        val reused = textArtifact("document_7_ocr_layout.bdtxt").also { assertTrue(it.setLastModified(LISTED_AT)) }
        val first = textArtifact("document_7_ocr_layout (1).bdtxt")
        // The earlier write has committed the suffixed files; its settle removes the listed one next.
        columns[7L] = listOf(first.absolutePath)
        columns[8L] = listOf(textArtifact("document_8_ocr_layout.bdtxt").absolutePath)
        onOcrResultValues = {
            assertTrue(reused.delete())
            // The next write takes the freed name, commits and unregisters.
            liveWrites.register(7L)
            reused.writeText("newer result")
            columns[7L] = listOf(reused.absolutePath)
            liveWrites.unregister(7L)
            onOcrResultValues = {}
        }
        now += GRACE_WINDOW * 2

        sweep.run()

        assertEquals("newer result", reused.readText())
    }

    /** Forced order (review): a write that registers after the snapshot is seen at the deletion. */
    @Test
    fun `a write registered after the snapshot keeps the file at the deletion`() = runTest {
        livingDocumentIds += setOf(7L, 8L)
        val orphan = textArtifact("document_7_ocr_layout (1).bdtxt")
        columns[8L] = listOf(textArtifact("document_8_ocr_layout.bdtxt").absolutePath)
        onOcrResultValues = { liveWrites.register(7L) }
        now += GRACE_WINDOW * 2

        val result = sweep.run()
        assertTrue("orphan kept", orphan.exists())
        assertTrue("live seen", liveWrites.isLive(7L))
        assertEquals(0, result.removed)
    }
    /** Forced order: a reader that enters after the pass began stops it before it deletes. */
    @Test
    fun `a reader entering after the pass began stops it before the first deletion`() = runTest {
        livingDocumentIds += 7L
        val orphan = textArtifact("document_7_ocr_layout (1).bdtxt")
        val gone = textArtifact("document_9_ocr_layout.bdtxt")
        val release = CompletableDeferred<Unit>()
        var reader: Job? = null
        onOcrResultValues = {
            reader = launch(start = CoroutineStart.UNDISPATCHED) { readers.reading { release.await() } }
        }
        now += GRACE_WINDOW * 2

        val held = sweep.run()

        assertEquals(0, held.removed)
        assertTrue(held.needsRetry)
        assertTrue(orphan.exists())
        assertTrue(gone.exists())
        release.complete(Unit)
        reader?.join()
        onOcrResultValues = {}
        assertEquals(2, sweep.run().removed)
    }

    /** Criterion 10: the limit bounds deletion attempts, not the candidates the database sees. */
    @Test
    fun `an orphan behind more files in use than the batch limit goes within one pass`() = runTest {
        val inUse = (1L..30L).map { id ->
            livingDocumentIds += id
            textArtifact("document_${id}_ocr_layout.bdtxt").also { columns[id] = listOf(it.absolutePath) }
        }
        livingDocumentIds += 99L
        val orphan = textArtifact("document_99_ocr_layout (1).bdtxt")
        now += GRACE_WINDOW * 2

        val result = sweep.run(limit = 24)

        assertEquals(1, result.removed)
        assertFalse(orphan.exists())
        inUse.forEach { assertTrue(it.name, it.exists()) }
    }

    @Test
    fun `the batch limit bounds deletion attempts`() = runTest {
        (1L..30L).forEach { id -> textArtifact("document_${id}_ocr_layout.bdtxt") }
        now += GRACE_WINDOW * 2

        assertEquals(24, sweep.run(limit = 24).removed)
        assertEquals(6, sweep.run(limit = 24).removed)
    }

    @Test
    fun `the database is asked in chunks under the bound-variable limit`() = runTest {
        (1L..501L).forEach { id ->
            livingDocumentIds += id
            textArtifact("document_${id}_ocr_layout.bdtxt").also { columns[id] = listOf(it.absolutePath) }
        }
        now += GRACE_WINDOW * 2

        assertEquals(0, sweep.run().removed)
        assertEquals(listOf(500, 1), existingQueries.map { it.size })
        assertEquals(listOf(500, 1), columnQueries.map { it.size })
    }

    /**
     * Criterion 11: a partial file a failed write could not remove has no ref, but its name carries
     * the document id. While the write is live it stays; once the registry lets go it goes.
     */
    @Test
    fun `a partial file left by a failed write goes once the write is no longer live`() = runTest {
        livingDocumentIds += 7L
        val partial = textArtifact("document_7_ocr_layout.bdtxt", content = "BDENC2-partial")
        liveWrites.register(7L)
        now += GRACE_WINDOW * 2

        assertEquals(0, sweep.run().removed)
        assertTrue(partial.exists())

        liveWrites.unregister(7L)
        assertEquals(1, sweep.run().removed)
        assertFalse(partial.exists())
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

    private fun textArtifact(name: String, content: String = "cipher"): File =
        File(textArtifacts, name).also { it.writeText(content) }

    private fun testDispatchers(): CoroutineDispatchers {
        val dispatcher = UnconfinedTestDispatcher()
        return CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
    }

    private companion object {
        const val GRACE_WINDOW = 5L * 60L * 1_000L
        val LISTED_AT = System.currentTimeMillis() - 60_000L
    }
}
