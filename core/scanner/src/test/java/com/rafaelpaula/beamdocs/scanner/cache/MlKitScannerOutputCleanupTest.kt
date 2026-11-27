package com.rafaelpaula.beamdocs.scanner.cache

import android.content.Context
import android.net.Uri
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.AndroidSensitiveOperationCacheCleaner
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EditingBaseStore
import com.rafaelpaula.beamdocs.core.file.PROCESS_LEFTOVER_MARGIN_MILLIS
import com.rafaelpaula.beamdocs.core.file.PdfFirstPagePreviewCache
import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverSweepResult
import com.rafaelpaula.beamdocs.core.file.ProcessStartBoundary
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutputCleanup
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNoException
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
import kotlin.time.TestTimeSource

/**
 * SEC2i: the ML Kit scanner's plaintext result PDF, on a real temp directory. One typed result file
 * goes after a success, never its siblings, never a file outside the canonical scanner directory;
 * whatever is left goes at a later start under the SEC2e time rule.
 */
class MlKitScannerOutputCleanupTest {

    private val root = Files.createTempDirectory("beamdocs-scanner-output").toFile()
    private val cacheDir = File(root, "cache").also { it.mkdirs() }
    private val scannerDir = File(cacheDir, "mlkit_docscan_ui_client").also { it.mkdirs() }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun `discard removes this result's file and keeps a second fresh result`() {
        val result = file(scannerDir, "scan-1.pdf")
        val second = file(scannerDir, "scan-2.pdf")

        val outcome = discard(result)

        assertEquals(ScannerOutputCleanup.REMOVED, outcome)
        assertFalse(result.exists())
        assertTrue("a second result must survive", second.exists())
        assertTrue(scannerDir.isDirectory)
    }

    @Test
    fun `both sides are canonicalised before the containment check`() {
        // The app sees `/data/user/0/<pkg>/cache`, ML Kit may report `/data/data/<pkg>/cache`.
        val aliasCacheDir = File(root, "alias/../cache")
        val result = file(scannerDir, "scan-1.pdf")

        assertEquals(ScannerOutputCleanup.REMOVED, discard(result, cacheDirSeenByApp = aliasCacheDir))
        assertFalse(result.exists())

        val reported = file(scannerDir, "scan-2.pdf")
        val reportedPath = File(scannerDir, "../mlkit_docscan_ui_client/scan-2.pdf").path
        assertEquals(ScannerOutputCleanup.REMOVED, discard(reportedPath))
        assertFalse(reported.exists())
    }

    @Test
    fun `a linked cache directory still matches the real scanner directory`() {
        val linkedCache = File(root, "user0-cache")
        symlink(linkedCache, cacheDir)
        val result = file(scannerDir, "scan-1.pdf")

        assertEquals(ScannerOutputCleanup.REMOVED, discard(result, cacheDirSeenByApp = linkedCache))
        assertFalse(result.exists())
    }

    @Test
    fun `a file outside the scanner directory is never deleted`() {
        val outside = file(cacheDir, "outside.pdf")
        val lookalike = file(File(cacheDir, "mlkit_docscan_ui_client2"), "scan.pdf")
        val escaping = File(scannerDir, "../outside.pdf").path

        assertEquals(ScannerOutputCleanup.REFUSED, discard(outside))
        assertEquals(ScannerOutputCleanup.REFUSED, discard(lookalike))
        assertEquals(ScannerOutputCleanup.REFUSED, discard(escaping))
        assertEquals(ScannerOutputCleanup.REFUSED, discard(scannerDir))
        assertTrue(outside.exists())
        assertTrue(lookalike.exists())
        assertTrue(scannerDir.isDirectory)
    }

    @Test
    fun `a link inside the scanner directory to an outside file is not followed`() {
        val outside = file(cacheDir, "outside.pdf")
        val link = File(scannerDir, "scan-link.pdf")
        symlink(link, outside)

        assertEquals(ScannerOutputCleanup.REFUSED, discard(link))
        assertTrue(outside.exists())
    }

    @Test
    fun `a non-file uri is refused without touching the scanner directory`() {
        val result = file(scannerDir, "scan-1.pdf")
        val saf = mock<Uri> {
            on { scheme }.thenReturn("content")
            on { path }.thenReturn(result.path)
        }

        assertEquals(ScannerOutputCleanup.REFUSED, discard(saf))
        assertTrue(result.exists())
    }

    @Test
    fun `a failed or throwing deletion is reported as failed and the file stays`() {
        val result = file(scannerDir, "scan-1.pdf")

        assertEquals(ScannerOutputCleanup.FAILED, discard(result, deleteFile = { false }))
        assertEquals(ScannerOutputCleanup.FAILED, discard(result, deleteFile = { throw SecurityException("denied") }))
        assertTrue(result.exists())
    }

    @Test
    fun `a missing result is reported as not found`() {
        assertEquals(ScannerOutputCleanup.NOT_FOUND, discard(File(scannerDir, "gone.pdf")))
    }

    @Test
    fun `the startup sweep takes scanner results by age measured from process start`() {
        val clock = MutableClock(PROCESS_START)
        val elapsed = TestTimeSource()
        val boundary = ProcessStartBoundary(clock, elapsed).also { it.record() }
        val cutoff = PROCESS_START - PROCESS_LEFTOVER_MARGIN_MILLIS
        val belowCutoff = file(scannerDir, "below.pdf", cutoff - 1L)
        val atCutoff = file(scannerDir, "at.pdf", cutoff)
        val aboveCutoff = file(scannerDir, "above.pdf", cutoff + 1L)
        val justBeforeStart = file(scannerDir, "before-start.pdf", PROCESS_START - 60_000L)
        val writtenThisProcess = file(scannerDir, "this-process.pdf", PROCESS_START + 30 * 60_000L)
        val foreign = file(scannerDir, "scan-cache.tmp", cutoff - 1L)
        // The sweep runs an hour into the process: its boundary is still the process start.
        clock.millis += 1.hours.inWholeMilliseconds
        elapsed += 1.hours

        val result = sweep(boundary.millisOrNull())

        assertFalse("older than the cutoff must go", belowCutoff.exists())
        listOf(atCutoff, aboveCutoff, justBeforeStart, writtenThisProcess, foreign)
            .forEach { assertTrue("${it.name} must stay", it.exists()) }
        assertEquals(ProcessLeftoverSweepResult(removed = 1, kept = 4, failed = 0), result)
        // A result written just before this process started is intact and still imports.
        assertEquals("%PDF-1.7 scan", justBeforeStart.readText())
        assertEquals(ScannerOutputCleanup.REMOVED, discard(justBeforeStart))
    }

    @Test
    fun `an import failure leaves the result for a later start past the window`() {
        val result = file(scannerDir, "scan-1.pdf", PROCESS_START - 60_000L)

        assertEquals(ProcessLeftoverSweepResult(removed = 0, kept = 1, failed = 0), sweep(PROCESS_START))
        assertTrue(result.exists())

        val laterStart = PROCESS_START + PROCESS_LEFTOVER_MARGIN_MILLIS
        assertEquals(ProcessLeftoverSweepResult(removed = 1, kept = 0, failed = 0), sweep(laterStart))
        assertFalse(result.exists())
    }

    private fun discard(
        file: File,
        cacheDirSeenByApp: File = cacheDir,
        deleteFile: (File) -> Boolean = File::delete
    ): ScannerOutputCleanup = discard(file.path, cacheDirSeenByApp, deleteFile)

    private fun discard(
        path: String,
        cacheDirSeenByApp: File = cacheDir,
        deleteFile: (File) -> Boolean = File::delete
    ): ScannerOutputCleanup {
        val uri = mock<Uri> {
            on { scheme }.thenReturn("file")
            on { this.path }.thenReturn(path)
        }
        return discard(uri, cacheDirSeenByApp, deleteFile)
    }

    private fun discard(
        uri: Uri,
        cacheDirSeenByApp: File = cacheDir,
        deleteFile: (File) -> Boolean = File::delete
    ): ScannerOutputCleanup {
        val cleaner = AndroidScannerOutputCleaner({ cacheDirSeenByApp }, dispatchers, PrivacyLogger(), deleteFile)
        val output = ScannerResult.PdfReady(OperationalUri.from(uri), pageCount = 1).output
        return runBlocking { cleaner.discard(output) }
    }

    private fun sweep(boundary: Long?): ProcessLeftoverSweepResult {
        val context = mock<Context> { on { cacheDir }.thenReturn(cacheDir) }
        whenever(context.applicationContext).thenReturn(context)
        whenever(context.filesDir).thenReturn(File(root, "files"))
        val cleaner = AndroidSensitiveOperationCacheCleaner(
            context = context,
            firstPagePreviewCache = PdfFirstPagePreviewCache(context, dispatchers, PrivacyLogger(), SystemDefaultZoneClock, DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())),
            editingBaseStore = EditingBaseStore(context),
            leftoverOwners = setOf(MlKitScannerOutputOwner()),
            liveRunOwners = emptySet(),
            externalScannerCaches = emptySet(),
            dispatchers = dispatchers
        )
        return runBlocking { cleaner.sweep(boundary) }
    }

    private fun file(directory: File, name: String, lastModified: Long = PROCESS_START): File {
        directory.mkdirs()
        return File(directory, name).also { file ->
            file.writeText("%PDF-1.7 scan")
            assertTrue(file.setLastModified(lastModified))
        }
    }

    private fun symlink(link: File, target: File) {
        try {
            Files.createSymbolicLink(link.toPath(), target.toPath())
        } catch (e: IOException) {
            // Windows without developer mode or SeCreateSymbolicLinkPrivilege cannot create links.
            if (!System.getProperty("os.name").startsWith("Windows")) throw e
            assumeNoException(e)
        }
    }

    private class MutableClock(var millis: Long) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = Instant.ofEpochMilli(millis)
        override fun millis(): Long = millis
    }

    private companion object {
        const val PROCESS_START = 1_800_000_000_000L
        val dispatchers = CoroutineDispatchers(Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined)
    }
}
