package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeNoException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource

/**
 * SEC2e: the startup sweep of plaintext temps a killed process left, on a real temp directory,
 * through the production owners of `:core:storage` and the coordinator that runs them.
 */
class ProcessLeftoverSweepTest {

    private val root = Files.createTempDirectory("beamdocs-leftover-sweep").toFile()
    private val privateFilesDir = File(root, "files").also { it.mkdirs() }
    private val cacheDir = File(root, "cache").also { it.mkdirs() }
    private val readableDir = File(cacheDir, "SecureDocumentRead").also { it.mkdirs() }
    private val previewDir = File(cacheDir, "FirstPagePreviewCache").also { it.mkdirs() }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun `readable PDF decrypt temps older than the boundary minus margin go, all others stay`() {
        val names = ageFamily(readableDir) { "pdf-0a1b2c3d4e5f60718293a4b5-${uuid(it)}.tmp" }

        val result = sweep(owners = setOf(ReadablePdfDecryptTempOwner()))

        assertAgedFamily(names, result)
    }

    @Test
    fun `first-page preview temps older than the boundary minus margin go, all others stay`() {
        val names = ageFamily(previewDir) { "fpe-00112233445566778899aabbccddeeff-17000000000$it.tmp" }

        val result = sweep(owners = setOf(FirstPagePreviewTempOwner()))

        assertAgedFamily(names, result)
    }

    /** Page tools R3a, AC9: every base and build temp an earlier process left in the private directory goes. */
    @Test
    fun `editing base files and temps of an earlier process go whatever their name, files of this process stay`() {
        val baseDir = File(cacheDir, EditingBaseStore.DIRECTORY)
        val names = ageFamily(baseDir) { "base-${uuid(it)}.pdf" }
        val oldTemp = file(baseDir, "base-${uuid(7)}.tmp", OLD)
        val oldOther = file(baseDir, "anything", OLD)

        val result = sweep(owners = setOf(EditingBaseLeftoverOwner()))

        assertFalse(names.getValue("old").exists())
        assertFalse(oldTemp.exists())
        assertFalse(oldOther.exists())
        (names - "old").forEach { (age, file) -> assertTrue("$age must stay", file.exists()) }
        assertEquals(ProcessLeftoverSweepResult(removed = 3, kept = 5, failed = 0), result)
    }

    @Test
    fun `OCR text read and write temps older than the boundary minus margin go, all others stay`() {
        val names = ageFamily(cacheDir) { "document_${it}_ocr_layout.bdtxt-${uuid(it)}.txt" }

        val result = sweep(owners = setOf(SecureTextArtifactTempOwner()))

        assertAgedFamily(names, result)
    }

    @Test
    fun `an old-shape OCR write temp from an earlier build is removed`() {
        val legacy = file(cacheDir, "document_12_ocr_text_snapshot.bdtxt.plain", OLD)
        val legacySuffixed = file(cacheDir, "document_12_ocr_layout_1.bdtxt.plain", OLD)

        val result = sweep(owners = setOf(SecureTextArtifactTempOwner()))

        assertFalse(legacy.exists())
        assertFalse(legacySuffixed.exists())
        assertEquals(ProcessLeftoverSweepResult(removed = 2, kept = 0, failed = 0), result)
    }

    @Test
    fun `the PDF and thumbnail families share the process age cutoff`() {
        val pdf = ageFamily(File(privateFilesDir, "Documents")) { "Scan $it.pdf" }
        val jpg = ageFamily(File(privateFilesDir, "Thumbnails")) { "Scan $it.jpg" }

        val result = sweep(owners = storageOwners())

        (listOf(pdf, jpg)).forEach { family ->
            assertFalse(family.getValue("old").exists())
            (family - "old").forEach { (age, file) -> assertTrue("$age must stay", file.exists()) }
        }
        assertEquals(ProcessLeftoverSweepResult(removed = 2, kept = 10, failed = 0), result)
    }

    @Test
    fun `only direct children of the two private files directories with writer extensions are swept`() {
        val kept = listOf(
            file(File(privateFilesDir, "Documents"), "Scan.PDF", OLD),
            file(File(privateFilesDir, "Documents"), "Scan.jpg", OLD),
            file(File(privateFilesDir, "Documents"), "Scan.pdf.tmp", OLD),
            file(File(privateFilesDir, "Documents/nested"), "Scan.pdf", OLD),
            file(File(privateFilesDir, "Thumbnails"), "Scan.JPG", OLD),
            file(File(privateFilesDir, "Thumbnails"), "Scan.jpeg", OLD),
            file(File(privateFilesDir, "Thumbnails"), "Scan.pdf", OLD),
            file(File(privateFilesDir, "Thumbnails/nested.jpg"), "Scan.jpg", OLD),
            file(File(cacheDir, "Documents"), "Scan.pdf", OLD),
            file(File(cacheDir, "Thumbnails"), "Scan.jpg", OLD),
            file(File(root, "external/Documents"), "Scan.pdf", OLD),
            file(File(privateFilesDir, "SecureDocuments"), "Scan.pdf", OLD),
            file(File(privateFilesDir, "SecureThumbnails"), "Scan.jpg", OLD),
            file(privateFilesDir, "document_12_ocr_text_snapshot.bdtxt.plain", OLD)
        )

        val result = sweep(owners = storageOwners())

        kept.forEach { assertTrue("${it.name} must stay", it.exists()) }
        assertEquals(ProcessLeftoverSweepResult.NONE, result)
    }

    @Test
    fun `neither a linked owner directory nor a linked child is followed`() {
        val outside = File(root, "outside")
        val pdf = file(outside, "Scan.pdf", OLD)
        val jpg = file(outside, "Scan.jpg", OLD)
        val linkedDirectory = File(privateFilesDir, "Documents")
        val linkedChild = File(privateFilesDir, "Thumbnails/Scan.jpg")
        linkedChild.parentFile.mkdirs()

        try {
            symlink(linkedDirectory, outside)
            symlink(linkedChild, jpg)

            assertEquals(ProcessLeftoverSweepResult.NONE, sweep(owners = storageOwners()))
            assertTrue(pdf.exists())
            assertTrue(jpg.exists())
            assertTrue(Files.isSymbolicLink(linkedDirectory.toPath()))
            assertTrue(Files.isSymbolicLink(linkedChild.toPath()))
        } finally {
            Files.deleteIfExists(linkedChild.toPath())
            Files.deleteIfExists(linkedDirectory.toPath())
        }
    }

    @Test
    fun `writers avoid a busy name until the sweep unlinks it and can then reuse it`() {
        val pdf = file(File(privateFilesDir, "Documents"), "Scan.pdf", OLD)
        val jpg = file(File(privateFilesDir, "Thumbnails"), "Scan.jpg", OLD)
        val context = mock<Context>()
        whenever(context.filesDir).thenReturn(privateFilesDir)
        val manager = PdfFileManager(context, clock = SystemDefaultZoneClock)

        val result = sweep(owners = storageOwners(), deleteFile = { candidate ->
            val allocate = when (candidate) {
                pdf -> { { manager.createDocumentFile("Scan.PDF") } }
                jpg -> { { manager.createThumbnailFile("Scan.jpg") } }
                else -> error("Unexpected deletion")
            }
            val alternative = allocate()
            assertTrue("writer must avoid the busy name", candidate != alternative)
            alternative.writeText("parallel write")
            assertEquals("plaintext", candidate.readText())
            assertTrue(candidate.delete())

            assertEquals(candidate, allocate())
            candidate.writeText("new write")
            assertTrue(candidate.setLastModified(BOUNDARY))
            true
        })

        assertEquals(ProcessLeftoverSweepResult(removed = 2, kept = 0, failed = 0), result)
        assertEquals("new write", pdf.readText())
        assertEquals("new write", jpg.readText())
    }

    @Test
    fun `a clock rollback past the margin skips both private files families`() {
        val pdf = file(File(privateFilesDir, "Documents"), "Scan.pdf", OLD)
        val jpg = file(File(privateFilesDir, "Thumbnails"), "Scan.jpg", OLD)
        val clock = MutableClock(BOUNDARY)
        val boundary = ProcessStartBoundary(clock, TestTimeSource()).also { it.record() }
        clock.millis = OLD

        assertEquals(ProcessLeftoverSweepResult.NONE, sweep(owners = storageOwners(), boundary = boundary.millisOrNull()))
        assertTrue(pdf.exists())
        assertTrue(jpg.exists())
    }

    @Test
    fun `the names the writers produce are the names their owners recognise`() {
        assertTrue(ReadablePdfCache.isDecryptTempName(ReadablePdfCache.decryptTempName(File("pdf-0a1b2c.pdf"))))
        assertTrue(FirstPagePreviewTempName.matches(FirstPagePreviewTempName.of("0a1b2c", 1_700_000_000_123L)))
        val artifactTemp = SecureTextArtifactNaming.plaintextTempName("document_7_ocr_layout.bdtxt")
        assertTrue(SecureTextArtifactNaming.isPlaintextTempName(artifactTemp))
        // The App Lock wipe predicate (`.bdtxt-*.txt`) covers the write temp without a change.
        assertTrue(artifactTemp.contains(".bdtxt-") && artifactTemp.endsWith(".txt"))
        assertTrue(artifactTemp != SecureTextArtifactNaming.plaintextTempName("document_7_ocr_layout.bdtxt"))
    }

    @Test
    fun `foreign names, live cache entries and other directories are kept and not counted`() {
        val keptFiles = listOf(
            file(cacheDir, "regular.tmp", OLD),
            file(cacheDir, "photo.png", OLD),
            file(cacheDir, "beamdocs_pdf_renderer_warmup.pdf", OLD),
            file(cacheDir, "notes-${uuid(1)}.txt", OLD),
            file(cacheDir, "document_1_ocr_layout.bdtxt", OLD),
            file(cacheDir, "document_x_ocr_layout.bdtxt-${uuid(2)}.txt", OLD),
            file(cacheDir, "document_1_ocr_layout.bdtxt-1234.txt", OLD),
            file(cacheDir, "pdf-0a1b-${uuid(3)}.tmp", OLD),
            file(File(cacheDir, "ShareDisplayNames"), "${"a".repeat(32)}.bdname", OLD),
            file(readableDir, "pdf-0a1b2c3d4e5f60718293a4b5.pdf", OLD),
            file(readableDir, "scan-${uuid(4)}.pdf", OLD),
            file(readableDir, "other-${uuid(5)}.tmp", OLD),
            file(readableDir, "pdf-0a1b2c3d4e5f60718293a4b5.tmp", OLD),
            file(previewDir, "fpe-00112233445566778899aabbccddeeff.enc", OLD),
            file(previewDir, "fpe-00112233445566778899aabbccddeeff.meta", OLD),
            file(previewDir, "scratch.tmp", OLD),
            file(File(cacheDir, "SecureThumbnailRead"), "thumb-${uuid(6)}.tmp", OLD),
            // Direct children only: no recursion into a subdirectory, even under an owner's name.
            file(File(readableDir, "nested"), "pdf-0a1b2c3d4e5f60718293a4b5-${uuid(7)}.tmp", OLD),
            file(File(cacheDir, "nested"), "document_1_ocr_layout.bdtxt-${uuid(8)}.txt", OLD)
        )
        // A directory carrying an owner's name is not a regular file.
        val directoryNamedLikeTemp = File(readableDir, "pdf-0a1b2c3d4e5f60718293a4b5-${uuid(9)}.tmp").also {
            it.mkdirs()
            it.setLastModified(OLD)
        }

        val result = sweep(owners = storageOwners())

        keptFiles.forEach { assertTrue("${it.name} must stay", it.exists()) }
        assertTrue(directoryNamedLikeTemp.isDirectory)
        assertEquals(ProcessLeftoverSweepResult.NONE, result)
    }

    @Test
    fun `a failed deletion is counted and the file stays`() {
        val leftover = file(readableDir, "pdf-0a1b2c3d4e5f60718293a4b5-${uuid(1)}.tmp", OLD)

        val result = sweep(owners = setOf(ReadablePdfDecryptTempOwner()), deleteFile = { false })

        assertTrue(leftover.exists())
        assertEquals(ProcessLeftoverSweepResult(removed = 0, kept = 0, failed = 1), result)
    }

    @Test
    fun `a deletion that throws is counted as failed`() {
        file(readableDir, "pdf-0a1b2c3d4e5f60718293a4b5-${uuid(1)}.tmp", OLD)

        val result = sweep(
            owners = setOf(ReadablePdfDecryptTempOwner()),
            deleteFile = { throw SecurityException("denied") }
        )

        assertEquals(ProcessLeftoverSweepResult(removed = 0, kept = 0, failed = 1), result)
    }

    @Test
    fun `an ordinary failure in one owner leaves the others to run`() {
        val leftover = file(readableDir, "pdf-0a1b2c3d4e5f60718293a4b5-${uuid(1)}.tmp", OLD)
        val failing = object : ProcessLeftoverOwner {
            override fun directoryIn(cacheDir: File, filesDir: File): File = throw IllegalStateException("broken owner")
            override fun isLeftoverName(fileName: String): Boolean = true
        }

        val result = sweep(owners = linkedSetOf(failing, ReadablePdfDecryptTempOwner()))

        assertFalse(leftover.exists())
        assertEquals(ProcessLeftoverSweepResult(removed = 1, kept = 0, failed = 1), result)
    }

    @Test
    fun `a cancellation in one owner propagates and stops the rest`() {
        val leftover = file(readableDir, "pdf-0a1b2c3d4e5f60718293a4b5-${uuid(1)}.tmp", OLD)
        val cancelling = object : ProcessLeftoverOwner {
            override fun directoryIn(cacheDir: File, filesDir: File): File = throw CancellationException("stopped")
            override fun isLeftoverName(fileName: String): Boolean = true
        }

        try {
            sweep(owners = linkedSetOf(cancelling, ReadablePdfDecryptTempOwner()))
            fail("the cancellation must propagate")
        } catch (expected: CancellationException) {
            // propagated
        }
        assertTrue(leftover.exists())
    }

    @Test
    fun `one failing file does not stop the rest of its family`() {
        val first = file(readableDir, "pdf-0a1b2c3d4e5f60718293a4b5-${uuid(1)}.tmp", OLD)
        val second = file(readableDir, "pdf-0a1b2c3d4e5f60718293a4b5-${uuid(2)}.tmp", OLD)
        var calls = 0

        val result = sweep(
            owners = setOf(ReadablePdfDecryptTempOwner()),
            deleteFile = { file -> if (calls++ == 0) throw SecurityException("denied") else file.delete() }
        )

        assertTrue(first.exists() xor second.exists())
        assertEquals(ProcessLeftoverSweepResult(removed = 1, kept = 0, failed = 1), result)
    }

    @Test
    fun `the process start boundary keeps the first recorded value`() {
        val clock = MutableClock(BOUNDARY)
        val elapsed = TestTimeSource()
        val boundary = ProcessStartBoundary(clock, elapsed)
        assertNull(boundary.millisOrNull())

        boundary.record()
        clock.millis = BOUNDARY + 1.hours.inWholeMilliseconds
        elapsed += 1.hours
        boundary.record()

        assertEquals(BOUNDARY, boundary.millisOrNull())
    }

    @Test
    fun `a wall clock moved back within the margin keeps the boundary, beyond it no sweep runs`() {
        val clock = MutableClock(BOUNDARY)
        val elapsed = TestTimeSource()
        val boundary = ProcessStartBoundary(clock, elapsed).also { it.record() }

        elapsed += 1.hours
        clock.millis = BOUNDARY + 1.hours.inWholeMilliseconds - 10.minutes.inWholeMilliseconds
        assertEquals(BOUNDARY, boundary.millisOrNull())

        clock.millis -= 1L
        assertNull(boundary.millisOrNull())
    }

    /**
     * One file of the family per age: older than the cutoff (removed), exactly at it, written by
     * this process after the wall clock moved back inside the margin, at the boundary, in the
     * future, and with an unreadable (0) time. All but the first are kept.
     */
    private fun ageFamily(directory: File, name: (Int) -> String): Map<String, File> =
        mapOf(
            "old" to file(directory, name(1), OLD),
            "atCutoff" to file(directory, name(2), BOUNDARY - PROCESS_LEFTOVER_MARGIN_MILLIS),
            "clockMovedBack" to file(directory, name(3), BOUNDARY - 5 * 60 * 1000L),
            "atBoundary" to file(directory, name(4), BOUNDARY),
            "future" to file(directory, name(5), BOUNDARY + 24 * 60 * 60 * 1000L),
            "unreadable" to file(directory, name(6), 0L)
        )

    private fun assertAgedFamily(files: Map<String, File>, result: ProcessLeftoverSweepResult) {
        assertFalse("old must go", files.getValue("old").exists())
        (files - "old").forEach { (age, file) -> assertTrue("$age must stay", file.exists()) }
        assertEquals(ProcessLeftoverSweepResult(removed = 1, kept = 5, failed = 0), result)
    }

    @Test
    fun `live-run owners are swept with the boundary and without one, the timed families only with one`() {
        val leftover = file(readableDir, "pdf-0a1b2c3d4e5f60718293a4b5-${uuid(1)}.tmp", OLD)
        val liveRuns = RecordingLiveRunOwner(ProcessLeftoverSweepResult(removed = 2, kept = 1, failed = 0))

        val withoutBoundary = sweep(setOf(ReadablePdfDecryptTempOwner()), liveRunOwners = setOf(liveRuns), boundary = null)

        assertTrue("no boundary, no timed sweep", leftover.exists())
        assertEquals(ProcessLeftoverSweepResult(removed = 2, kept = 1, failed = 0), withoutBoundary)

        val withBoundary = sweep(setOf(ReadablePdfDecryptTempOwner()), liveRunOwners = setOf(liveRuns))

        assertFalse(leftover.exists())
        assertEquals(ProcessLeftoverSweepResult(removed = 3, kept = 1, failed = 0), withBoundary)
        assertEquals(listOf(cacheDir, cacheDir), liveRuns.cacheDirs)
    }

    @Test
    fun `an ordinary failure in a live-run owner is counted and the others still run`() {
        val leftover = file(readableDir, "pdf-0a1b2c3d4e5f60718293a4b5-${uuid(1)}.tmp", OLD)
        val failing = object : LiveRunLeftoverOwner {
            override fun sweepDeadRuns(cacheDir: File): ProcessLeftoverSweepResult = throw IllegalStateException("broken")
        }
        val liveRuns = RecordingLiveRunOwner(ProcessLeftoverSweepResult(removed = 1, kept = 0, failed = 0))

        val result = sweep(setOf(ReadablePdfDecryptTempOwner()), liveRunOwners = linkedSetOf(failing, liveRuns))

        assertFalse(leftover.exists())
        assertEquals(ProcessLeftoverSweepResult(removed = 2, kept = 0, failed = 1), result)
    }

    private class RecordingLiveRunOwner(private val result: ProcessLeftoverSweepResult) : LiveRunLeftoverOwner {
        val cacheDirs = mutableListOf<File>()

        override fun sweepDeadRuns(cacheDir: File): ProcessLeftoverSweepResult {
            cacheDirs += cacheDir
            return result
        }
    }

    private fun sweep(
        owners: Set<ProcessLeftoverOwner>,
        deleteFile: (File) -> Boolean = File::delete,
        liveRunOwners: Set<LiveRunLeftoverOwner> = emptySet(),
        boundary: Long? = BOUNDARY
    ): ProcessLeftoverSweepResult {
        val context = mock<Context> { on { cacheDir }.thenReturn(cacheDir) }
        whenever(context.applicationContext).thenReturn(context)
        whenever(context.filesDir).thenReturn(privateFilesDir)
        val dispatchers = CoroutineDispatchers(Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined)
        val cleaner = AndroidSensitiveOperationCacheCleaner(
            context = context,
            firstPagePreviewCache = PdfFirstPagePreviewCache(context, dispatchers, PrivacyLogger(), SystemDefaultZoneClock, DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())),
            editingBaseStore = EditingBaseStore(context),
            leftoverOwners = owners,
            liveRunOwners = liveRunOwners,
            externalScannerCaches = emptySet(),
            dispatchers = dispatchers,
            deleteFile = deleteFile
        )
        return runBlocking { cleaner.sweep(boundary) }
    }

    private fun storageOwners(): Set<ProcessLeftoverOwner> =
        setOf(
            ReadablePdfDecryptTempOwner(),
            FirstPagePreviewTempOwner(),
            SecureTextArtifactTempOwner(),
            PlaintextPdfLeftoverOwner(),
            PlaintextThumbnailLeftoverOwner()
        )

    private fun symlink(link: File, target: File) {
        try {
            Files.createSymbolicLink(link.toPath(), target.toPath())
        } catch (e: IOException) {
            // Windows without developer mode or SeCreateSymbolicLinkPrivilege cannot create links.
            if (!System.getProperty("os.name").startsWith("Windows")) throw e
            assumeNoException(e)
        }
    }

    private fun file(directory: File, name: String, lastModified: Long): File {
        directory.mkdirs()
        return File(directory, name).also { file ->
            file.writeText("plaintext")
            assertTrue(file.setLastModified(lastModified))
        }
    }

    private class MutableClock(var millis: Long) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = Instant.ofEpochMilli(millis)
        override fun millis(): Long = millis
    }

    private fun uuid(seed: Int): String = "%08x-0000-4000-8000-%012x".format(seed, seed)

    private companion object {
        const val BOUNDARY = 1_800_000_000_000L
        const val OLD = BOUNDARY - PROCESS_LEFTOVER_MARGIN_MILLIS - 1L
    }
}
