package com.rafaelpaula.beamdocs.core.di

import android.content.Context
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.AndroidSensitiveOperationCacheCleaner
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.backup.data.BackupBindingModule
import com.rafaelpaula.beamdocs.backup.data.RestoreStagingRuns
import com.rafaelpaula.beamdocs.core.file.EditingBaseLeftoverOwner
import com.rafaelpaula.beamdocs.core.file.EditingBaseStore
import com.rafaelpaula.beamdocs.core.file.ExternalScannerCache
import com.rafaelpaula.beamdocs.core.file.FirstPagePreviewTempOwner
import com.rafaelpaula.beamdocs.core.file.LiveRunLeftoverOwner
import com.rafaelpaula.beamdocs.core.file.PROCESS_LEFTOVER_MARGIN_MILLIS
import com.rafaelpaula.beamdocs.core.file.PdfFirstPagePreviewCache
import com.rafaelpaula.beamdocs.core.file.PlaintextPdfLeftoverOwner
import com.rafaelpaula.beamdocs.core.file.PlaintextThumbnailLeftoverOwner
import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverOwner
import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverSweep
import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverSweepResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfDecryptTempOwner
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactTempOwner
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.scanner.cache.AndroidScannerOutputCleaner
import com.rafaelpaula.beamdocs.scanner.cache.MlKitScannerAppLockCache
import com.rafaelpaula.beamdocs.scanner.cache.MlKitScannerOutputOwner
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutputCleaner
import com.rafaelpaula.beamdocs.signatures.data.SignaturesBindingModule
import com.rafaelpaula.beamdocs.signatures.data.SignatureWriteTempOwner
import dagger.Binds
import dagger.multibindings.IntoSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File
import java.nio.file.Files

/**
 * SEC2e: an empty owner set compiles and sweeps nothing, so the production contributions are
 * pinned here. `:app` has no Robolectric to build the Hilt graph, so this reads the modules'
 * `@Binds @IntoSet` declarations: every `:core:storage` temp family and the signature temp from
 * `:data:signatures` must be in the set, and the sweep must be the cache cleaner that runs them.
 * The signature family is swept here on a real directory, next to every other owner, because only
 * `:app` sees both the owner and the cleaner. SEC2e2: the restore staging registry of `:data:backup`
 * joins the live-run owners, and its dead runs go at the next start whatever their age.
 * SEC2i-b: the ML Kit owner, cleaner and App Lock directory come from `:core:scanner`; the App Lock
 * wipe is proven here on the production contribution, never on a directory passed in by hand.
 */
class ProcessLeftoverOwnerBindingTest {

    private val root = Files.createTempDirectory("beamdocs-leftover-owners").toFile()
    private val cacheDir = File(root, "cache").also { it.mkdirs() }

    private val privateFilesDir = File(root, "files").also { it.mkdirs() }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun `the owner set holds every core storage family, the scanner output and the signature temp`() {
        val owners = (intoSetOwners(SecureStorageModule::class.java) + intoSetOwners(SignaturesBindingModule::class.java))

        assertEquals(
            setOf(
                ReadablePdfDecryptTempOwner::class.java,
                FirstPagePreviewTempOwner::class.java,
                SecureTextArtifactTempOwner::class.java,
                PlaintextPdfLeftoverOwner::class.java,
                PlaintextThumbnailLeftoverOwner::class.java,
                EditingBaseLeftoverOwner::class.java,
                MlKitScannerOutputOwner::class.java,
                SignatureWriteTempOwner::class.java
            ),
            owners.toSet()
        )
        assertEquals("one binding per owner", 8, owners.size)
    }

    @Test
    fun `the live-run owner set holds the restore staging registry`() {
        val owners = BackupBindingModule::class.java.declaredMethods
            .filter { method ->
                method.isAnnotationPresent(Binds::class.java) &&
                    method.isAnnotationPresent(IntoSet::class.java) &&
                    method.returnType == LiveRunLeftoverOwner::class.java
            }
            .map { it.parameterTypes.single() }

        assertEquals(listOf(RestoreStagingRuns::class.java), owners)
    }

    @Test
    fun `dead restore runs go at the next start without waiting for the margin, with or without a boundary`() {
        val fresh = System.currentTimeMillis()
        val deadNew = file("BdbakRestoreStaging/0f1e2d3c-4b5a-4968-8776-655443322110-0.pdf", fresh)
        val deadOld = file("BdbakRestoreStaging/entry_0.pdf", fresh)
        val foreign = file("BdbakRestoreStaging/notes.txt", OLD)

        val first = runBlocking { cleaner().sweep(BOUNDARY) }

        assertFalse(deadNew.exists())
        assertFalse(deadOld.exists())
        assertTrue(foreign.exists())
        assertEquals(ProcessLeftoverSweepResult(removed = 2, kept = 0, failed = 0), first)

        val again = file("BdbakRestoreStaging/entry_1.pdf", fresh)
        val withoutBoundary = runBlocking { cleaner().sweep(null) }

        assertFalse("the staging sweep needs no clock", again.exists())
        assertEquals(ProcessLeftoverSweepResult(removed = 1, kept = 0, failed = 0), withoutBoundary)
    }

    @Test
    fun `the process leftover sweep is the cache cleaner that coordinates the owners`() {
        val sweepBindings = SecureStorageModule::class.java.declaredMethods
            .filter { it.isAnnotationPresent(Binds::class.java) && it.returnType == ProcessLeftoverSweep::class.java }
            .map { it.parameterTypes.single() }

        assertEquals(listOf(AndroidSensitiveOperationCacheCleaner::class.java), sweepBindings)
    }

    /** SEC2i: the scanner-output deletion rule has one implementation, next to its directory owner. */
    @Test
    fun `the scanner output cleaner is the scanner module implementation`() {
        val cleanerBindings = SecureStorageModule::class.java.declaredMethods
            .filter { it.isAnnotationPresent(Binds::class.java) && it.returnType == ScannerOutputCleaner::class.java }
            .map { it.parameterTypes.single() }

        assertEquals(listOf(AndroidScannerOutputCleaner::class.java), cleanerBindings)
    }

    /**
     * SEC2i-b: the App Lock wipe empties the ML Kit directory only through the scanner module's
     * contribution, and keeps it while a scanner is active. The directory is the one ML Kit writes
     * to (observed on D0), written here as a literal so a wrong contribution cannot pass.
     */
    @Test
    fun `the app lock wipe clears the scanner directory through the production contribution`() {
        val contributions = intoSet(SecureStorageModule::class.java, ExternalScannerCache::class.java)
        assertEquals(listOf(MlKitScannerAppLockCache::class.java), contributions)
        val caches = contributions.map { it.getDeclaredConstructor().newInstance() as ExternalScannerCache }.toSet()

        val scan = file("mlkit_docscan_ui_client/scan-1.pdf", OLD)
        val scannerActive = cleaner(caches).clearReadableCaches(includeExternalScannerCache = false)
        assertTrue("a scan in progress keeps its result", scan.exists())
        assertEquals(0, scannerActive.deletedFiles)

        val wiped = cleaner(caches).clearReadableCaches(includeExternalScannerCache = true)
        assertFalse(scan.exists())
        assertEquals(1, wiped.deletedFiles)
        assertEquals(0, wiped.failedDeletes)
    }

    @Test
    fun `signature write temps older than the boundary minus margin go, all others stay`() {
        val old = file("sig-write-1.png", OLD)
        val kept = listOf(
            file("sig-write-2.png", BOUNDARY - PROCESS_LEFTOVER_MARGIN_MILLIS),
            file("sig-write-3.png", BOUNDARY - 5 * 60 * 1000L),
            file("sig-write-4.png", BOUNDARY + 60 * 60 * 1000L),
            file("sig-write-5.png", 0L)
        )
        val foreign = listOf(
            file("photo.png", OLD),
            file("sig-write-abc.png", OLD),
            file("regular.tmp", OLD),
            file("beamdocs_pdf_renderer_warmup.pdf", OLD),
            file("signatures-transient/sig-write-6.png", OLD),
            file("ShareDisplayNames/${"a".repeat(32)}.bdname", OLD)
        )

        val result = runBlocking { cleaner().sweep(BOUNDARY) }

        assertFalse(old.exists())
        (kept + foreign).forEach { assertTrue("${it.name} must stay", it.exists()) }
        assertEquals(ProcessLeftoverSweepResult(removed = 1, kept = 4, failed = 0), result)
    }

    private fun cleaner(
        externalScannerCaches: Set<ExternalScannerCache> = setOf(MlKitScannerAppLockCache())
    ): AndroidSensitiveOperationCacheCleaner {
        val context = mock<Context> { on { cacheDir }.thenReturn(cacheDir) }
        whenever(context.applicationContext).thenReturn(context)
        whenever(context.filesDir).thenReturn(privateFilesDir)
        val dispatchers = CoroutineDispatchers(Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined)
        return AndroidSensitiveOperationCacheCleaner(
            context,
            PdfFirstPagePreviewCache(context, dispatchers, PrivacyLogger(), SystemDefaultZoneClock, DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())),
            EditingBaseStore(context),
            setOf(
                ReadablePdfDecryptTempOwner(),
                FirstPagePreviewTempOwner(),
                SecureTextArtifactTempOwner(),
                PlaintextPdfLeftoverOwner(),
                PlaintextThumbnailLeftoverOwner(),
                EditingBaseLeftoverOwner(),
                MlKitScannerOutputOwner(),
                SignatureWriteTempOwner()
            ),
            setOf(RestoreStagingRuns(PrivacyLogger())),
            externalScannerCaches,
            dispatchers
        )
    }

    private fun file(relativePath: String, lastModified: Long): File =
        File(cacheDir, relativePath).also { file ->
            file.parentFile?.mkdirs()
            file.writeText("plaintext")
            assertTrue(file.setLastModified(lastModified))
        }

    private fun intoSetOwners(module: Class<*>): List<Class<*>> = intoSet(module, ProcessLeftoverOwner::class.java)

    private fun intoSet(module: Class<*>, contract: Class<*>): List<Class<*>> =
        module.declaredMethods
            .filter { method ->
                method.isAnnotationPresent(Binds::class.java) &&
                    method.isAnnotationPresent(IntoSet::class.java) &&
                    method.returnType == contract
            }
            .map { it.parameterTypes.single() }

    private companion object {
        const val BOUNDARY = 1_800_000_000_000L
        const val OLD = BOUNDARY - PROCESS_LEFTOVER_MARGIN_MILLIS - 1L
    }
}
