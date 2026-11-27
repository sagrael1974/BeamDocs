package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
    private val elapsedRealtime = TestTimeSource()
    private lateinit var nameStore: RecordingShareDisplayNameStore
    private val uriText = java.util.IdentityHashMap<Uri, String>()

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
        nameStore = RecordingShareDisplayNameStore(now = { nowMillis })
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

    /** Page tools R3a, AC6: the derived editing base is never shared, whatever asks for it. */
    @Test
    fun `share, view and print refuse a pdf inside the editing base directory`() = runTest {
        val base = File(cacheDir, "${EditingBaseStore.DIRECTORY}/base-synthetic.pdf").also {
            it.parentFile?.mkdirs()
            it.writeText("%PDF")
        }

        assertNull(shareManager.buildShareIntent(document(base)))
        assertTrue(shareManager.prepareShare(document(base)) is SharePreparationState.Failed)
        assertNull(shareManager.buildViewIntentAsync(document(base)))
        assertNull(shareManager.buildPrintAdapterAsync(document(base), "Synthetic"))
        assertNull(shareManager.buildBulkShareIntentAsync(listOf(document(base))))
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
        elapsedRealtime += 61_000L.milliseconds
        assertNotNull(manager.buildShareIntent(document(source), awaitPrepared = true))

        assertEquals(2, store.copyCount.get())
    }

    @Test
    fun `the in-memory TTL is valid at exactly 60000 ms and expired at 60001 ms on the elapsed-realtime source`() = runTest {
        val source = secureSource()
        val store = CountingDocumentStore(cacheDir = cacheDir, secure = true)
        val manager = newShareManager(store)

        assertTrue(manager.prepareShare(document(source)) is SharePreparationState.Ready)
        // A wall clock set back cannot keep the prepared share alive, nor end it early.
        nowMillis -= 3_600_000L
        elapsedRealtime += 60_000L.milliseconds
        assertNotNull(manager.buildShareIntent(document(source), awaitPrepared = true))
        assertEquals(1, store.copyCount.get())

        elapsedRealtime += 1L.milliseconds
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

    @Test
    fun `share sends a token uri whose published name is the list title`() = runTest {
        val source = secureSource()
        var streamUri: Uri? = null
        val manager = newShareManager(
            store = CountingDocumentStore(cacheDir = cacheDir, secure = true),
            sendIntentFactory = { _, uri, _, _ ->
                streamUri = uri
                mock()
            }
        )

        assertNotNull(manager.buildShareIntent(document(source, displayName = "qa-a"), awaitPrepared = true))

        assertEquals(listOf("qa-a.pdf"), nameStore.publishedNames)
        val sent = uriText.getValue(requireNotNull(streamUri))
        assertTrue(sent, sent.endsWith("?bdn=${nameStore.publishedTokens.single()}"))
        assertFalse(sent, sent.contains("qa-a"))
    }

    @Test
    fun `a reused prepared share keeps its token`() = runTest {
        val source = secureSource()
        val sentUris = mutableListOf<Uri>()
        val manager = newShareManager(
            store = CountingDocumentStore(cacheDir = cacheDir, secure = true),
            sendIntentFactory = { _, uri, _, _ ->
                sentUris += uri
                mock()
            }
        )

        assertTrue(manager.prepareShare(document(source)) is SharePreparationState.Ready)
        manager.buildShareIntent(document(source), awaitPrepared = true)
        manager.buildShareIntent(document(source), awaitPrepared = false)

        assertEquals(1, nameStore.publishedTokens.size)
        assertEquals(2, sentUris.size)
        assertTrue(sentUris[0] === sentUris[1])
        assertTrue(nameStore.discardedTokens.isEmpty())
    }

    @Test
    fun `a title change publishes a new token and leaves the earlier one live`() = runTest {
        val source = secureSource()
        val manager = newShareManager(CountingDocumentStore(cacheDir = cacheDir, secure = true))

        assertNotNull(manager.buildShareIntent(document(source, displayName = "Umowa"), awaitPrepared = true))
        assertNotNull(manager.buildShareIntent(document(source, displayName = "Umowa 2"), awaitPrepared = true))

        assertEquals(listOf("Umowa.pdf", "Umowa 2.pdf"), nameStore.publishedNames)
        assertEquals(nameStore.publishedTokens.toSet(), nameStore.liveTokens)
    }

    @Test
    fun `a prepared share whose name expired is prepared again`() = runTest {
        val source = secureSource()
        val store = CountingDocumentStore(cacheDir = cacheDir, secure = true)
        val manager = newShareManager(store)
        nameStore.ttlMillis = 30_000L

        assertTrue(manager.prepareShare(document(source)) is SharePreparationState.Ready)
        // The name expires at an instant on the wall clock, whatever the elapsed-realtime source says.
        nowMillis += 30_000L
        assertNotNull(manager.buildShareIntent(document(source), awaitPrepared = true))

        assertEquals(2, nameStore.publishedTokens.size)
        assertEquals(2, store.copyCount.get())
    }

    @Test
    fun `an unavailable name store opens no share sheet`() = runTest {
        val source = secureSource()
        var sendCalls = 0
        val manager = newShareManager(
            store = CountingDocumentStore(cacheDir = cacheDir, secure = true),
            sendIntentFactory = { _, _, _, _ ->
                sendCalls += 1
                mock()
            }
        )
        nameStore.failPublishAt = 1

        assertTrue(manager.prepareShare(document(source)) is SharePreparationState.Failed)
        nameStore.failPublishAt = 2
        assertNull(manager.buildShareIntent(document(source), awaitPrepared = false))
        assertEquals(0, sendCalls)
        assertTrue(nameStore.liveTokens.isEmpty())
    }

    @Test
    fun `bulk share sends one read-only token uri per document`() = runTest {
        val sources = listOf(secureSource("a"), secureSource("b"))
        var sent: List<Uri> = emptyList()
        var grantFlags = 0
        val manager = newShareManager(
            store = CountingDocumentStore(cacheDir = cacheDir, secure = true),
            bulkShareIntentFactory = { uris, flags ->
                sent = uris.toList()
                grantFlags = flags
                mock()
            }
        )

        assertNotNull(
            manager.buildBulkShareIntentAsync(
                listOf(document(sources[0], displayName = "Faktura"), document(sources[1], displayName = "Umowa"))
            )
        )

        assertEquals(listOf("Faktura.pdf", "Umowa.pdf"), nameStore.publishedNames)
        assertEquals(
            nameStore.publishedTokens,
            sent.map { uriText.getValue(it).substringAfter("?bdn=") }
        )
        assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION, grantFlags)
        assertTrue(nameStore.discardedTokens.isEmpty())
    }

    @Test
    fun `bulk share rolls back its own names when the third name fails`() = runTest {
        val earlier = secureSource("earlier")
        val sources = listOf(secureSource("a"), secureSource("b"), secureSource("c"))
        var bulkCalls = 0
        val store = CountingDocumentStore(cacheDir = cacheDir, secure = true)
        val manager = newShareManager(
            store = store,
            bulkShareIntentFactory = { _, _ ->
                bulkCalls += 1
                mock()
            }
        )
        assertNotNull(manager.buildShareIntent(document(earlier), awaitPrepared = true))
        val earlierToken = nameStore.publishedTokens.single()
        nameStore.failPublishAt = 4

        assertNull(manager.buildBulkShareIntentAsync(sources.map { document(it) }))

        assertEquals(0, bulkCalls)
        assertEquals(nameStore.publishedTokens.drop(1), nameStore.discardedTokens)
        assertEquals(setOf(earlierToken), nameStore.liveTokens)
        assertTrue(File(cacheDir, "SecureDocumentRead/earlier-1.pdf").exists())
        sources.forEachIndexed { index, source ->
            assertTrue(File(cacheDir, "SecureDocumentRead/${source.nameWithoutExtension}-${index + 2}.pdf").exists())
        }
    }

    @Test
    fun `cancelled bulk share discards its names and rethrows`() = runTest {
        val sources = listOf(secureSource("a"), secureSource("b"), secureSource("c"))
        var bulkCalls = 0
        val manager = newShareManager(
            store = CountingDocumentStore(cacheDir = cacheDir, secure = true),
            bulkShareIntentFactory = { _, _ ->
                bulkCalls += 1
                mock()
            }
        )
        val bulk = async(start = CoroutineStart.LAZY) { manager.buildBulkShareIntentAsync(sources.map { document(it) }) }
        nameStore.onPublish = { if (nameStore.publishedNames.size == 1) bulk.cancel() }

        bulk.start()
        val thrown = runCatching { bulk.await() }.exceptionOrNull()

        assertTrue(thrown is CancellationException)
        assertEquals(0, bulkCalls)
        assertEquals(2, nameStore.publishedTokens.size)
        assertEquals(nameStore.publishedTokens, nameStore.discardedTokens)
        assertTrue(nameStore.liveTokens.isEmpty())
    }

    @Test
    fun `open-with discards its name when the intent cannot be built and print keeps it`() = runTest {
        val source = secureSource()
        val manager = newShareManager(
            store = CountingDocumentStore(cacheDir = cacheDir, secure = true),
            viewIntentFactory = { _, _ -> error("no viewer intent") }
        )

        assertNull(manager.buildViewIntentAsync(document(source)))
        assertNotNull(manager.buildPrintAdapterAsync(document(source), "Scan"))

        assertEquals(listOf(nameStore.publishedTokens.first()), nameStore.discardedTokens)
        assertEquals(setOf(nameStore.publishedTokens.last()), nameStore.liveTokens)
    }

    @Test
    fun `open-with returns null when preparing the copy throws`() = runTest {
        val manager = newShareManager(
            object : CountingDocumentStore(cacheDir = cacheDir, secure = true) {
                override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? =
                    error("copy failed")
            }
        )

        assertNull(manager.buildViewIntentAsync(document(secureSource())))
        assertTrue(nameStore.publishedNames.isEmpty())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `clearing a preparation that is still running discards its name`() = runTest {
        val source = secureSource()
        lateinit var manager: ShareManager
        manager = newShareManager(
            object : CountingDocumentStore(cacheDir = cacheDir, secure = true) {
                override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? =
                    super.createShareablePdfCopy(pdfPath, purpose).also { manager.clearPreparedShare() }
            },
            dispatcher = StandardTestDispatcher(testScheduler)
        )

        val state = async { manager.prepareShare(document(source)) }
        runCurrent()

        assertTrue(state.await() is SharePreparationState.Failed)
        assertEquals(1, nameStore.publishedTokens.size)
        assertEquals(nameStore.publishedTokens, nameStore.discardedTokens)
        assertTrue(nameStore.liveTokens.isEmpty())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `a cancelled caller of prepareShare is cancelled instead of failed`() = runTest {
        val source = secureSource()
        val manager = newShareManager(
            CountingDocumentStore(cacheDir = cacheDir, secure = true),
            dispatcher = StandardTestDispatcher(testScheduler)
        )
        var returned: SharePreparationState? = null

        val caller = launch(UnconfinedTestDispatcher(testScheduler)) { returned = manager.prepareShare(document(source)) }
        caller.cancel()
        runCurrent()

        assertNull(returned)
        assertTrue(caller.isCancelled)
    }

    private fun secureSource(name: String = "scan"): File =
        File(filesDir, "SecureDocuments/$name.bdpdf").also {
            it.parentFile?.mkdirs()
            it.writeText("encrypted-$name")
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
            shareUriFactory = PreparedShareUriFactory(
                nameStore = nameStore,
                baseUriFactory = { file -> uri("content://com.rafaelpaula.beamdocs.provider/secure_document_read/${file.name}") },
                parseUri = ::uri
            ),
            sendIntentFactory = sendIntentFactory,
            bulkShareIntentFactory = bulkShareIntentFactory,
            viewIntentFactory = viewIntentFactory,
            elapsedRealtime = elapsedRealtime
        )

    private fun uri(text: String): Uri =
        mock<Uri> { on { toString() }.thenReturn(text) }.also { uriText[it] = text }

    private object PlaintextTestDocumentStore : SecureDocumentStore {
        override fun saveTextArtifact(documentId: Long, kind: SecureTextArtifactKind, text: String): String? =
            error("text artifact call on a PDF-only test double")

        override fun readTextArtifact(ref: String?): String? = error("text artifact call on a PDF-only test double")

        override fun deleteTextArtifact(ref: String?): Boolean =
            error("text artifact call on a PDF-only test double")

        override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = null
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
        override fun createDocumentFile(fileName: String): File = File(fileName)
        override fun deleteArtifact(path: String): Boolean = true
    }

    private open class CountingDocumentStore(
        private val cacheDir: File,
        private val secure: Boolean
    ) : SecureDocumentStore {
        override fun saveTextArtifact(documentId: Long, kind: SecureTextArtifactKind, text: String): String? =
            error("text artifact call on a PDF-only test double")

        override fun readTextArtifact(ref: String?): String? = error("text artifact call on a PDF-only test double")

        override fun deleteTextArtifact(ref: String?): Boolean =
            error("text artifact call on a PDF-only test double")

        val copyCount = AtomicInteger(0)

        override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = null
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
        override fun createDocumentFile(fileName: String): File = File(fileName)
        override fun deleteArtifact(path: String): Boolean = true
    }
}
