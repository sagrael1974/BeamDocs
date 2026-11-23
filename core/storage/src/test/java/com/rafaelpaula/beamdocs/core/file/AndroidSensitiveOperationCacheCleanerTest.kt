package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.nio.file.Files

class AndroidSensitiveOperationCacheCleanerTest {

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
        val firstPagePreview = firstPagePreviewCacheDir.resolve("fpv-cache.jpg").also { it.writeText("jpg") }
        val textWriteTemp = cacheRoot.resolve("document_1_ocr_layout.bdtxt.plain").also { it.writeText("ocr") }
        val textReadTemp = cacheRoot.resolve("document_1_ocr_layout.bdtxt-1234.txt").also { it.writeText("ocr") }
        val scannerTemp = scannerCache.resolve("scan-cache.tmp").also { it.writeText("scan") }
        val unrelated = cacheRoot.resolve("regular.tmp").also { it.writeText("keep") }
        val shareName = cacheRoot.resolve("ShareDisplayNames/${"a".repeat(32)}.bdname").also {
            it.parentFile?.mkdirs()
            it.writeText("encrypted")
        }

        val cleaner = AndroidSensitiveOperationCacheCleaner(context, firstPagePreviewCache(context), emptySet(), emptySet(), unconfined)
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

        val cleaner = AndroidSensitiveOperationCacheCleaner(context, firstPagePreviewCache(context), emptySet(), emptySet(), unconfined)
        val result = cleaner.clearReadableCaches(includeExternalScannerCache = false)

        assertEquals(1, result.deletedFiles)
        assertEquals(0, result.failedDeletes)
        assertFalse(pdf.exists())
        assertTrue(scannerTemp.exists())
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
            clock = SystemDefaultZoneClock
        )
}
