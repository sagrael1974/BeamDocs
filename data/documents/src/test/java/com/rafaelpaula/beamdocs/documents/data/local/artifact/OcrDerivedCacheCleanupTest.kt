package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.FileSystemRetiredOcrCacheArtifactStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionStorageLayout
import com.rafaelpaula.beamdocs.core.file.RetiredOcrCacheArtifact
import com.rafaelpaula.beamdocs.core.file.RetiredOcrCacheArtifactStore
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random

/**
 * D1b: the derived-cache retirement removes files by name and rows by batch, asks for another run
 * only after progress, and hands cancellation on. Files are real files in a temporary directory;
 * failures are injected per document.
 */
class OcrDerivedCacheCleanupTest {

    private val root = Files.createTempDirectory("beamdocs-derived-cleanup").toFile()
    private val textArtifacts = File(root, "SecureTextArtifacts").also { it.mkdirs() }
    private val files = FailingStore(FileSystemRetiredOcrCacheArtifactStore(Layout(textArtifacts)))
    private val rows = FakeRows()
    private var caller: Job? = null
    private var returned = false

    @Test
    fun `a pass removes the derived files and rows and leaves the canonical OCR files`() = runTest {
        val derived = (1L..3L).map { derivedFile(it) }
        val canonical = (1L..3L).map { canonicalFile(it) }
        rows.remaining = 3

        val result = cleanup().runBatch(limit = 10)

        assertEquals(OcrDerivedCacheCleanupResult(3, 0, 3, needsRetry = false), result)
        assertTrue(derived.none(File::exists))
        assertTrue(canonical.all(File::exists))
        assertEquals(0, rows.remaining)
    }

    @Test
    fun `a full batch whose deletions all fail asks for no retry`() = runTest {
        (1L..5L).forEach { derivedFile(it) }
        files.failingDocuments += (1L..5L)

        val result = cleanup().runBatch(limit = 3)

        assertEquals(OcrDerivedCacheCleanupResult(0, 3, 0, needsRetry = false), result)
    }

    @Test
    fun `progress with candidates left over asks for another run`() = runTest {
        (1L..5L).forEach { derivedFile(it) }

        val result = cleanup().runBatch(limit = 3)

        assertEquals(3, result.filesRemoved)
        assertTrue(result.needsRetry)
    }

    @Test
    fun `progress that took the last candidates asks for nothing more`() = runTest {
        (1L..3L).forEach { derivedFile(it) }
        files.failingDocuments += 1L

        val result = cleanup().runBatch(limit = 3)

        assertEquals(OcrDerivedCacheCleanupResult(2, 1, 0, needsRetry = false), result)
    }

    @Test
    fun `a full row batch asks for another run and a partial one does not`() = runTest {
        rows.remaining = 5

        assertTrue(cleanup().runBatch(limit = 3).needsRetry)
        assertFalse(cleanup().runBatch(limit = 3).needsRetry)
        assertEquals(0, rows.remaining)
    }

    @Test
    fun `a failed row delete is no progress and does not stop the files`() = runTest {
        derivedFile(1L)
        rows.remaining = 5
        rows.failure = IllegalStateException("disk")

        val result = cleanup().runBatch(limit = 3)

        assertEquals(OcrDerivedCacheCleanupResult(1, 0, 0, needsRetry = false), result)
        assertEquals(5, rows.remaining)
    }

    /** A random order per pass: a file that never deletes cannot sit at the head of every batch. */
    @Test
    fun `a file that cannot be deleted does not hide the others for good`() = runTest {
        (1L..6L).forEach { derivedFile(it) }
        files.failingDocuments += 1L
        val cleanup = cleanup(Random(SEED))

        repeat(PASSES) { cleanup.runBatch(limit = 1) }

        assertEquals(listOf(1L), files.candidates().map { it.documentId })
    }

    @Test
    fun `a cancellation among the files reaches the caller before any row goes`() = runTest {
        (1L..3L).forEach { derivedFile(it) }
        rows.remaining = 3
        files.onDelete = { checkNotNull(caller).cancel() }

        val job = launchCaller { cleanup().runBatch(limit = 10) }

        assertTrue(job.isCancelled)
        assertFalse(returned)
        assertEquals(3, rows.remaining)
    }

    /** A guard: `withContext` would deliver the caller's cancellation at its boundary on its own. */
    @Test
    fun `a cancellation in the row step reaches the caller`() = runTest {
        rows.remaining = 3
        rows.onDelete = {
            checkNotNull(caller).cancel()
            throw CancellationException("cancelled_in_rows")
        }

        val job = launchCaller { cleanup().runBatch(limit = 10) }

        assertTrue(job.isCancelled)
        assertFalse(returned)
    }

    @Test
    fun `a pass stopped between files and rows is finished by the next one`() = runTest {
        val derived = (1L..3L).map { derivedFile(it) }
        rows.remaining = 3
        rows.onDelete = {
            checkNotNull(caller).cancel()
            throw CancellationException("process_gone")
        }
        launchCaller { cleanup().runBatch(limit = 10) }
        assertTrue("the files went before the stop", derived.none(File::exists))
        assertEquals("the rows are still there", 3, rows.remaining)

        rows.onDelete = null
        val result = cleanup().runBatch(limit = 10)

        assertEquals(OcrDerivedCacheCleanupResult(0, 0, 3, needsRetry = false), result)
        assertEquals(0, rows.remaining)
    }

    private fun cleanup(random: Random = Random(SEED)) = OcrDerivedCacheCleanup(
        rows = rows,
        files = files,
        dispatchers = CoroutineDispatchers(Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined),
        random = random
    )

    private suspend fun TestScope.launchCaller(block: suspend () -> Unit): Job =
        launch(start = CoroutineStart.LAZY) {
            block()
            returned = true
        }.also { job ->
            caller = job
            job.join()
        }

    private fun derivedFile(documentId: Long): File =
        File(textArtifacts, "document_${documentId}_ocr_derived_entities.bdtxt").also { it.writeText("cipher") }

    private fun canonicalFile(documentId: Long): File =
        File(textArtifacts, "document_${documentId}_ocr_layout.bdtxt").also { it.writeText("cipher") }

    private class FailingStore(private val real: RetiredOcrCacheArtifactStore) : RetiredOcrCacheArtifactStore {
        val failingDocuments = mutableSetOf<Long>()
        var onDelete: (() -> Unit)? = null

        override fun candidates(): List<RetiredOcrCacheArtifact> = real.candidates()

        override fun delete(artifact: RetiredOcrCacheArtifact): Boolean {
            onDelete?.invoke()
            if (artifact.documentId in failingDocuments) return false
            return real.delete(artifact)
        }
    }

    private class FakeRows : OcrDerivedCacheRows {
        var remaining = 0
        var failure: Exception? = null
        var onDelete: (() -> Unit)? = null

        override suspend fun deleteBatch(limit: Int): Int {
            onDelete?.invoke()
            failure?.let { throw it }
            val deleted = minOf(limit, remaining)
            remaining -= deleted
            return deleted
        }
    }

    private class Layout(private val textArtifacts: File) : LegacyDeletionStorageLayout {
        override fun legacyRoots(): List<File> = emptyList()
        override fun payloadDir(): File = File(textArtifacts.parentFile, "LegacyDeletionIntents")
        override fun textArtifactDir(): File = textArtifacts
    }

    private companion object {
        const val SEED = 1
        const val PASSES = 40
    }
}
