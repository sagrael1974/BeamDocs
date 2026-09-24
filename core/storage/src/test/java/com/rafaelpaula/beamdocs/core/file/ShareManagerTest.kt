package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import kotlinx.coroutines.async
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger

class ShareManagerTest {
    private lateinit var context: Context
    private lateinit var filesDir: File
    private lateinit var cacheDir: File
    private lateinit var externalFilesDir: File
    private lateinit var shareManager: ShareManager
    private var nowMillis: Long = 1_000L

    @Before
    fun setUp() {
        val root = Files.createTempDirectory("beamdocs-share-test").toFile()
        filesDir = File(root, "files").also { it.mkdirs() }
        cacheDir = File(root, "cache").also { it.mkdirs() }
        externalFilesDir = File(root, "external").also { it.mkdirs() }
        context = mock {
            on { packageName }.thenReturn("com.rafaelpaula.beamdocs")
            on { filesDir }.thenReturn(this@ShareManagerTest.filesDir)
            on { cacheDir }.thenReturn(this@ShareManagerTest.cacheDir)
        }
        whenever(context.getExternalFilesDir(null)).thenReturn(externalFilesDir)
        shareManager = newShareManager(PlaintextTestDocumentStore)
    }

    @Test
    fun `share rejects thumbnail files even when they are readable`() {
        val thumbnail = File(filesDir, "Thumbnails/page.jpg").also {
            it.parentFile?.mkdirs()
            it.writeText("thumbnail")
        }

        assertNull(shareManager.buildShareIntent(document(thumbnail)))
    }

    @Test
    fun `share rejects pdf outside configured document roots`() {
        val outsidePdf = File(filesDir.parentFile, "outside.pdf").also {
            it.writeText("%PDF")
        }

        assertNull(shareManager.buildShareIntent(document(outsidePdf)))
    }

    @Test
    fun `share rejects non pdf inside documents root`() {
        val textFile = File(filesDir, "Documents/not-a-pdf.txt").also {
            it.parentFile?.mkdirs()
            it.writeText("not pdf")
        }

        assertNull(shareManager.buildShareIntent(document(textFile)))
    }

    @Test
    fun `prepared fast path under canonical document root is reused for share intent`() = runTest {
        val source = File(filesDir, "Documents/scan.pdf").also {
            it.parentFile?.mkdirs()
            it.writeText("%PDF")
        }
        val store = CountingDocumentStore(cacheDir = cacheDir, secure = false)
        val manager = newShareManager(store)

        val state = manager.prepareShare(document(source))
        val intent = manager.buildShareIntent(document(source), awaitPrepared = true)

        assertTrue((state as SharePreparationState.Ready).isFastPath)
        assertNotNull(intent)
        assertEquals(0, store.copyCount.get())
    }

    @Test
    fun `share intent grants read permission only`() = runTest {
        val source = File(filesDir, "Documents/scan.pdf").also {
            it.parentFile?.mkdirs()
            it.writeText("%PDF")
        }
        var grantFlags = 0
        val intent = newShareManager(
            store = CountingDocumentStore(cacheDir = cacheDir, secure = false),
            sendIntentFactory = { _, _, _, flags ->
                grantFlags = flags
                mock()
            }
        )
            .buildShareIntent(document(source), awaitPrepared = true)

        assertNotNull(intent)
        assertTrue(grantFlags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertFalse(grantFlags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION != 0)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `view intent async materializes secure copy on dispatcher and grants read only`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val source = File(filesDir, "SecureDocuments/scan.bdpdf").also {
            it.parentFile?.mkdirs()
            it.writeText("encrypted-v1")
        }
        val store = CountingDocumentStore(cacheDir = cacheDir, secure = true)
        var grantFlags = 0
        val manager = newShareManager(
            store = store,
            dispatcher = dispatcher,
            viewIntentFactory = { _, flags ->
                grantFlags = flags
                mock()
            }
        )

        val deferred = async { manager.buildViewIntentAsync(document(source)) }

        assertFalse(deferred.isCompleted)
        assertEquals(0, store.copyCount.get())

        runCurrent()
        val intent = deferred.await()

        assertNotNull(intent)
        assertEquals(1, store.copyCount.get())
        assertTrue(grantFlags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertFalse(grantFlags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION != 0)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `print adapter async materializes secure copy on dispatcher`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val source = File(filesDir, "SecureDocuments/scan.bdpdf").also {
            it.parentFile?.mkdirs()
            it.writeText("encrypted-v1")
        }
        val store = CountingDocumentStore(cacheDir = cacheDir, secure = true)
        val manager = newShareManager(store, dispatcher)

        val deferred = async { manager.buildPrintAdapterAsync(document(source), "Scan") }

        assertFalse(deferred.isCompleted)
        assertEquals(0, store.copyCount.get())

        runCurrent()

        assertNotNull(deferred.await())
        assertEquals(1, store.copyCount.get())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `bulk share async materializes secure copies on dispatcher and grants read only`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val source = File(filesDir, "SecureDocuments/scan.bdpdf").also {
            it.parentFile?.mkdirs()
            it.writeText("encrypted-v1")
        }
        val store = CountingDocumentStore(cacheDir = cacheDir, secure = true)
        var grantFlags = 0
        var uriCount = 0
        val manager = newShareManager(
            store = store,
            dispatcher = dispatcher,
            bulkShareIntentFactory = { uris, flags ->
                uriCount = uris.size
                grantFlags = flags
                mock()
            }
        )

        val deferred = async { manager.buildBulkShareIntentAsync(listOf(document(source))) }

        assertFalse(deferred.isCompleted)
        assertEquals(0, store.copyCount.get())

        runCurrent()
        val intent = deferred.await()

        assertNotNull(intent)
        assertEquals(1, store.copyCount.get())
        assertEquals(1, uriCount)
        assertTrue(grantFlags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertFalse(grantFlags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION != 0)
    }

    @Test
    fun `bulk share async returns null when every file is invalid`() = runTest {
        val outsidePdf = File(filesDir.parentFile, "outside.pdf").also {
            it.writeText("%PDF")
        }

        assertNull(shareManager.buildBulkShareIntentAsync(listOf(document(outsidePdf))))
    }

    @Test
    fun `expired prepared copy is materialized again`() = runTest {
        val source = File(filesDir, "SecureDocuments/scan.bdpdf").also {
            it.parentFile?.mkdirs()
            it.writeText("encrypted-v1")
        }
        val store = CountingDocumentStore(cacheDir = cacheDir, secure = true)
        val manager = newShareManager(store)

        assertTrue(manager.prepareShare(document(source)) is SharePreparationState.Ready)
        nowMillis += 61_000L
        assertNotNull(manager.buildShareIntent(document(source), awaitPrepared = true))

        assertEquals(2, store.copyCount.get())
    }

    @Test
    fun `fingerprint mismatch is materialized again`() = runTest {
        val source = File(filesDir, "SecureDocuments/scan.bdpdf").also {
            it.parentFile?.mkdirs()
            it.writeText("encrypted-v1")
        }
        val store = CountingDocumentStore(cacheDir = cacheDir, secure = true)
        val manager = newShareManager(store)

        assertTrue(manager.prepareShare(document(source)) is SharePreparationState.Ready)
        source.writeText("encrypted-v2-with-new-content")
        assertNotNull(manager.buildShareIntent(document(source), awaitPrepared = true))

        assertEquals(2, store.copyCount.get())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `single flight preparation shares one materialization`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val source = File(filesDir, "SecureDocuments/scan.bdpdf").also {
            it.parentFile?.mkdirs()
            it.writeText("encrypted-v1")
        }
        val store = CountingDocumentStore(cacheDir = cacheDir, secure = true)
        val manager = newShareManager(store, dispatcher)

        val first = async { manager.prepareShare(document(source)) }
        val second = async { manager.prepareShare(document(source)) }
        runCurrent()

        assertTrue(first.await() is SharePreparationState.Ready)
        assertTrue(second.await() is SharePreparationState.Ready)
        assertEquals(1, store.copyCount.get())
    }

    @Test
    fun `failed prepare can retry and does not block another document`() = runTest {
        val firstSource = File(filesDir, "SecureDocuments/missing.bdpdf")
        val secondSource = File(filesDir, "SecureDocuments/scan.bdpdf").also {
            it.parentFile?.mkdirs()
            it.writeText("encrypted-v1")
        }
        val store = CountingDocumentStore(cacheDir = cacheDir, secure = true)
        val manager = newShareManager(store)

        assertTrue(manager.prepareShare(document(firstSource)) is SharePreparationState.Failed)
        assertTrue(manager.prepareShare(document(secondSource)) is SharePreparationState.Ready)
        assertTrue(manager.prepareShare(document(firstSource)) is SharePreparationState.Failed)

        assertEquals(1, store.copyCount.get())
    }

    @Test
    fun `copy outside canonical provider roots is rejected`() = runTest {
        val source = File(filesDir, "SecureDocuments/scan.bdpdf").also {
            it.parentFile?.mkdirs()
            it.writeText("encrypted-v1")
        }
        val outside = File(filesDir.parentFile, "outside.pdf")
        val manager = newShareManager(
            object : CountingDocumentStore(cacheDir = cacheDir, secure = true) {
                override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File {
                    copyCount.incrementAndGet()
                    outside.writeText("%PDF")
                    return outside
                }
            }
        )

        assertTrue(manager.prepareShare(document(source)) is SharePreparationState.Failed)
        assertNull(manager.buildShareIntent(document(source), awaitPrepared = true))
    }

    @Test
    fun `a title change invalidates the prepared copy even when both titles sanitize alike`() = runTest {
        val source = File(filesDir, "SecureDocuments/scan.bdpdf").also {
            it.parentFile?.mkdirs()
            it.writeText("encrypted-v1")
        }
        val store = CountingDocumentStore(cacheDir = cacheDir, secure = true)
        val manager = newShareManager(store)
        val before = document(source, displayName = "Umowa/Aneks")
        val after = document(source, displayName = "Umowa Aneks")

        assertEquals(PdfExportFileNamePolicy.fileName(before.displayName), PdfExportFileNamePolicy.fileName(after.displayName))
        assertTrue(manager.prepareShare(before) is SharePreparationState.Ready)
        assertNotNull(manager.buildShareIntent(after, awaitPrepared = true))

        assertEquals(2, store.copyCount.get())
    }

    @Test
    fun `share contract toString carries no title or path`() {
        val source = File(filesDir, "Documents/Umowa Kowalski.pdf")
        val document = document(source, displayName = "Umowa Kowalski")

        listOf(document.toString(), ShareDocumentKey.from(document).toString()).forEach { text ->
            assertFalse(text, text.contains("Kowalski"))
            assertFalse(text, text.contains(filesDir.absolutePath))
        }
    }

    private fun document(file: File, displayName: String = file.nameWithoutExtension): ShareableDocument =
        ShareableDocument(
            id = 42L,
            fileName = file.name,
            displayName = displayName,
            pdfPath = file.absolutePath
        )

    private fun newShareManager(
        store: SecureDocumentStore,
        dispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Unconfined,
        sendIntentFactory: (
            mimeType: String,
            streamUri: Uri,
            subject: String,
            grantFlags: Int
        ) -> Intent = { _, _, _, _ ->
            mock()
        },
        bulkShareIntentFactory: (
            streamUris: ArrayList<Uri>,
            grantFlags: Int
        ) -> Intent = { _, _ ->
            mock()
        },
        viewIntentFactory: (
            streamUri: Uri,
            grantFlags: Int
        ) -> Intent = { _, _ ->
            mock()
        }
    ): ShareManager =
        ShareManager(
            context = context,
            documentStore = store,
            ioDispatcher = dispatcher,
            clock = { nowMillis },
            contentUriFactory = { mock<Uri>() },
            sendIntentFactory = sendIntentFactory,
            bulkShareIntentFactory = bulkShareIntentFactory,
            viewIntentFactory = viewIntentFactory
        )

    private object PlaintextTestDocumentStore : SecureDocumentStore {
        override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = null
        override fun securePdf(plainPdfPath: String): String? = plainPdfPath
        override fun <T> withReadablePdf(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: (File) -> T
        ): T? = File(pdfPath).let(block)
        override suspend fun <T> withReadablePdfSuspending(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: suspend (File) -> T
        ): T? = block(File(pdfPath))
        override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? = File(pdfPath)
        override fun isSecurePath(path: String): Boolean = false
        override fun exists(path: String): Boolean = File(path).exists()
        override fun validatePdf(pdfPath: String): PdfValidationResult =
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = File(pdfPath).length())
        override fun generateThumbnail(pdfPath: String): String? = null
        override fun renamePdf(currentPath: String, newName: String): String? = currentPath
        override fun createDocumentFile(fileName: String): File = File(fileName)
        override fun deleteArtifact(path: String) = Unit
    }

    private open class CountingDocumentStore(
        private val cacheDir: File,
        private val secure: Boolean
    ) : SecureDocumentStore {
        val copyCount = AtomicInteger(0)

        override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = null
        override fun securePdf(plainPdfPath: String): String? = plainPdfPath
        override fun <T> withReadablePdf(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: (File) -> T
        ): T? = File(pdfPath).takeIf { it.exists() }?.let(block)
        override suspend fun <T> withReadablePdfSuspending(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: suspend (File) -> T
        ): T? = File(pdfPath).takeIf { it.exists() }?.let { block(it) }
        override open fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? {
            copyCount.incrementAndGet()
            val source = File(pdfPath).takeIf { it.exists() && it.isFile && it.canRead() } ?: return null
            val target = File(cacheDir, "SecureDocumentRead/${source.nameWithoutExtension}-${copyCount.get()}.pdf")
            target.parentFile?.mkdirs()
            source.copyTo(target, overwrite = true)
            return target
        }
        override fun isSecurePath(path: String): Boolean = secure
        override fun exists(path: String): Boolean = File(path).exists()
        override fun validatePdf(pdfPath: String): PdfValidationResult =
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = File(pdfPath).length())
        override fun generateThumbnail(pdfPath: String): String? = null
        override fun renamePdf(currentPath: String, newName: String): String? = currentPath
        override fun createDocumentFile(fileName: String): File = File(fileName)
        override fun deleteArtifact(path: String) = Unit
    }
}
