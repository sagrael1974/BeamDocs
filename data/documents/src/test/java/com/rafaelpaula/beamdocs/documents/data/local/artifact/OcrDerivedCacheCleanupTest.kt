package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.FileSystemRetiredOcrCacheArtifactStore
import com.rafaelpaula.beamdocs.core.file.TextArtifactStorageLayout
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
import kotlin.random.Random

/**
 * D1b: the derived-cache retirement removes files by name, asks for another run only after
 * progress, and hands cancellation on. Its table went with `MIGRATION_33_34` (D3 group 5). Files
 * are real files in a temporary directory; failures are injected per document.
 */
class OcrDerivedCacheCleanupTest {

    private val root = Files.createTempDirectory("beamdocs-derived-cleanup").toFile()
    private val textArtifacts = File(root, "SecureTextArtifacts").also { it.mkdirs() }
    private val files = FailingStore(FileSystemRetiredOcrCacheArtifactStore(Layout(textArtifacts)))
    private var caller: Job? = null
    private var returned = false

    @Test
    fun `a pass removes the derived files and leaves the canonical OCR files`() = runTest {
        val derived = (1L..3L).map { derivedFile(it) }
        val canonical = (1L..3L).map { canonicalFile(it) }

        val result = cleanup().runBatch(limit = 10)

        assertEquals(OcrDerivedCacheCleanupResult(3, 0, needsRetry = false), result)
        assertTrue(derived.none(File::exists))
        assertTrue(canonical.all(File::exists))
    }

    @Test
    fun `a full batch whose deletions all fail asks for no retry`() = runTest {
        (1L..5L).forEach { derivedFile(it) }
        files.failingDocuments += (1L..5L)

        val result = cleanup().runBatch(limit = 3)

        assertEquals(OcrDerivedCacheCleanupResult(0, 3, needsRetry = false), result)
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

        assertEquals(OcrDerivedCacheCleanupResult(2, 1, needsRetry = false), result)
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
    fun `a cancellation among the files reaches the caller`() = runTest {
        (1L..3L).forEach { derivedFile(it) }
        files.onDelete = { checkNotNull(caller).cancel() }

        val job = launchCaller { cleanup().runBatch(limit = 10) }

        assertTrue(job.isCancelled)
        assertFalse(returned)
    }

    private fun cleanup(random: Random = Random(SEED)) = OcrDerivedCacheCleanup(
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

    private class Layout(private val textArtifacts: File) : TextArtifactStorageLayout {
        override fun textArtifactDir(): File = textArtifacts
    }

    private companion object {
        const val SEED = 1
        const val PASSES = 40
    }
}
