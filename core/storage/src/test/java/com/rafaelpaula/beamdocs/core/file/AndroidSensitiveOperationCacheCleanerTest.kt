package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.nio.file.Files

class AndroidSensitiveOperationCacheCleanerTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `app lock clears readable PDFs and preserves restore staging`() {
        val cacheRoot = temporaryFolder.newFolder("cache")
        val context = mock<Context> { on { cacheDir }.thenReturn(cacheRoot) }
        whenever(context.applicationContext).thenReturn(context)
        val staging = cacheRoot.resolve("BdbakRestoreStaging").also { it.mkdir() }
        val current = staging.resolve("0f1e2d3c-4b5a-4968-8776-655443322110-0.pdf").also { it.writeText("current") }
        val legacy = staging.resolve("entry_0.pdf").also { it.writeText("legacy") }
        val readableDir = cacheRoot.resolve("SecureDocumentRead").also { it.mkdir() }
        val readablePdf = readableDir.resolve("document.pdf").also { it.writeText("readable") }
        val restoreOwner = mock<LiveRunLeftoverOwner>()
        val cleaner = AndroidSensitiveOperationCacheCleaner(
            context, firstPagePreviewCache(context), EditingBaseStore(context), emptySet(), setOf(restoreOwner), setOf(scannerContribution), unconfined
        )

        cleaner.clearReadableCaches(includeExternalScannerCache = true)

        assertFalse(readablePdf.exists())
        assertEquals("current", current.readText())
        assertEquals("legacy", legacy.readText())
        verifyNoInteractions(restoreOwner)
    }

    @Test
    fun `clears readable document thumbnail and text artifact temp caches`() {
        val root = Files.createTempDirectory("beamdocs-sensitive-cache").toFile()
        val cacheRoot = root.resolve("cache").also { it.mkdirs() }
        val context = mock<Context> {
            on { cacheDir }.thenReturn(cacheRoot)
        }
        whenever(context.applicationContext).thenReturn(context)
        val documentCache = cacheRoot.resolve("SecureDocumentRead").also { it.mkdirs() }
        val thumbnailCache = cacheRoot.resolve("SecureThumbnailRead").also { it.mkdirs() }
        val firstPagePreviewCacheDir = cacheRoot.resolve("FirstPagePreviewCache").also { it.mkdirs() }
        val scannerCache = cacheRoot.resolve("mlkit_docscan_ui_client").also { it.mkdirs() }
        val pdf = documentCache.resolve("document.pdf").also { it.writeText("pdf") }
        val thumbnail = thumbnailCache.resolve("thumbnail.jpg").also { it.writeText("jpg") }
        val firstPagePreview = firstPagePreviewCacheDir.resolve("fpe-cache.enc").also { it.writeText("jpg") }
        val textWriteTemp = cacheRoot.resolve("document_1_ocr_layout.bdtxt.plain").also { it.writeText("ocr") }
        val textReadTemp = cacheRoot.resolve("document_1_ocr_layout.bdtxt-1234.txt").also { it.writeText("ocr") }
        val scannerTemp = scannerCache.resolve("scan-cache.tmp").also { it.writeText("scan") }
        val unrelated = cacheRoot.resolve("regular.tmp").also { it.writeText("keep") }
        val shareName = cacheRoot.resolve("ShareDisplayNames/${"a".repeat(32)}.bdname").also {
            it.parentFile?.mkdirs()
            it.writeText("encrypted")
        }

        val cleaner = AndroidSensitiveOperationCacheCleaner(
            context, firstPagePreviewCache(context), EditingBaseStore(context), emptySet(), emptySet(), setOf(scannerContribution), unconfined
        )
        val result = cleaner.clearReadableCaches(includeExternalScannerCache = true)

        assertEquals(6, result.deletedFiles)
        assertEquals(0, result.failedDeletes)
        assertFalse(pdf.exists())
        assertFalse(thumbnail.exists())
        assertFalse(firstPagePreview.exists())
        assertFalse(textWriteTemp.exists())
        assertFalse(textReadTemp.exists())
        assertFalse(scannerTemp.exists())
        assertTrue(unrelated.exists())
        // A name already handed to a recipient must outlive the intent cache wipe.
        assertTrue(shareName.exists())
    }

    @Test
    fun `keeps external scanner cache when scanner is active`() {
        val root = Files.createTempDirectory("beamdocs-sensitive-cache").toFile()
        val cacheRoot = root.resolve("cache").also { it.mkdirs() }
        val context = mock<Context> {
            on { cacheDir }.thenReturn(cacheRoot)
        }
        whenever(context.applicationContext).thenReturn(context)
        val documentCache = cacheRoot.resolve("SecureDocumentRead").also { it.mkdirs() }
        val scannerCache = cacheRoot.resolve("mlkit_docscan_ui_client").also { it.mkdirs() }
        val pdf = documentCache.resolve("document.pdf").also { it.writeText("pdf") }
        val scannerTemp = scannerCache.resolve("scan-cache.tmp").also { it.writeText("scan") }

        val cleaner = AndroidSensitiveOperationCacheCleaner(
            context, firstPagePreviewCache(context), EditingBaseStore(context), emptySet(), emptySet(), setOf(scannerContribution), unconfined
        )
        val result = cleaner.clearReadableCaches(includeExternalScannerCache = false)

        assertEquals(1, result.deletedFiles)
        assertEquals(0, result.failedDeletes)
        assertFalse(pdf.exists())
        assertTrue(scannerTemp.exists())
    }

    /** Page tools R3a, AC7: the App Lock wipe deletes every file of the derived editing base. */
    @Test
    fun `app lock wipes the derived editing base and its build temps`() {
        val cacheRoot = temporaryFolder.newFolder("cache")
        val context = mock<Context> { on { cacheDir }.thenReturn(cacheRoot) }
        whenever(context.applicationContext).thenReturn(context)
        val store = EditingBaseStore(context)
        val base = requireNotNull(store.publish(store.epoch(), store.newTempFile().also { it.writeText("base") }))
        val temp = store.newTempFile().also { it.writeText("partial") }
        val startedBeforeWipe = store.epoch()
        val cleaner = AndroidSensitiveOperationCacheCleaner(
            context, firstPagePreviewCache(context), store, emptySet(), emptySet(), setOf(scannerContribution), unconfined
        )

        val result = cleaner.clearReadableCaches(includeExternalScannerCache = false)

        assertFalse(base.exists())
        assertFalse(temp.exists())
        assertEquals(emptyList<String>(), cacheRoot.resolve(EditingBaseStore.DIRECTORY).list()?.toList())
        assertEquals(2, result.deletedFiles)
        assertEquals(0, result.failedDeletes)
        // A build that started before the wipe can no longer publish.
        assertEquals(null, store.publish(startedBeforeWipe, store.newTempFile().also { it.writeText("late") }))
        assertEquals(emptyList<String>(), cacheRoot.resolve(EditingBaseStore.DIRECTORY).list()?.toList())
    }

    /** Stands in for the `:core:scanner` contribution; `:app` pins the production one. */
    private val scannerContribution = object : ExternalScannerCache {
        override fun directoryIn(cacheDir: java.io.File) = cacheDir.resolve("mlkit_docscan_ui_client")
    }

    private val unconfined = CoroutineDispatchers(
        main = Dispatchers.Unconfined,
        io = Dispatchers.Unconfined,
        default = Dispatchers.Unconfined
    )

    private fun firstPagePreviewCache(context: Context): PdfFirstPagePreviewCache =
        PdfFirstPagePreviewCache(
            context = context,
            dispatchers = unconfined,
            privacyLogger = com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger(),
            clock = SystemDefaultZoneClock,
            cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())
        )
}
