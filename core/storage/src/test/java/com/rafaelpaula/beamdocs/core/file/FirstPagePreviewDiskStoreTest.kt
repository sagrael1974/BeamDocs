package com.rafaelpaula.beamdocs.core.file

import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.mock
import java.io.File
import java.io.OutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/** SEC2p: the encrypted page-0 preview store, driven through the cache delegate (criteria 1-3, 5-7). */
class FirstPagePreviewDiskStoreTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val cipher = DocumentEnvelopeCipher(StaticKeyProvider)
    private val decodedBitmap = mock<Bitmap>()
    private val decodeInputs = mutableListOf<ByteArray>()
    private var now = 1_700_000_000_000L
    private lateinit var dir: File
    private lateinit var pdf: File

    @Before
    fun setUp() {
        dir = temporaryFolder.newFolder("cache", PdfFirstPagePreviewCache.CACHE_DIR_NAME)
        pdf = temporaryFolder.newFile("document.pdf").also { it.writeBytes(ByteArray(64) { 1 }) }
    }

    @Test
    fun `a written entry is a v2 envelope whose plaintext is exactly the compressed JPEG`() = runBlocking {
        val cache = cache(compress = writing(JPEG_A))

        assertEquals(FirstPagePreviewCacheWriteResult.WRITTEN, cache.write())

        val entry = entryFile()
        assertEquals(DocumentEnvelopeFormat.V2, cipher.formatVersion(entry))
        assertFalse(entry.startsWithJpegSoi())
        assertArrayEquals(JPEG_A, cipher.decryptBytes(entry))
        assertTrue(metaFile().readText().startsWith("doc=$DOCUMENT_ID|"))
        assertEquals(setOf(entry.name, metaFile().name), dir.list()!!.toSet())
    }

    @Test
    fun `no plaintext JPEG file exists in the cache directory at any point of the write`() = runBlocking {
        val seenDuringWrite = mutableListOf<String>()
        val cache = cache(compress = { _, out ->
            out.write(JPEG_A, 0, JPEG_A.size / 2)
            out.flush()
            dir.listFiles()!!.forEach { file -> if (file.extension == "jpg" || file.startsWithJpegSoi()) seenDuringWrite += file.name }
            out.write(JPEG_A, JPEG_A.size / 2, JPEG_A.size - JPEG_A.size / 2)
            true
        })

        assertEquals(FirstPagePreviewCacheWriteResult.WRITTEN, cache.write())

        assertEquals(emptyList<String>(), seenDuringWrite)
        dir.listFiles()!!.forEach { file -> assertFalse(file.name, file.extension == "jpg" || file.startsWithJpegSoi()) }
    }

    @Test
    fun `a failed compress, encryption or publish leaves no entry, meta or temp of the slot`() = runBlocking {
        val failingCipher = DocumentEnvelopeCipher(object : DocumentEncryptionKeyProvider {
            override fun getOrCreateKey(): SecretKey = error("keystore_unavailable")
        })
        val failures = listOf(
            cache(compress = { _, out -> out.write(JPEG_A, 0, 10); false }),
            cache(store = store(cipher = failingCipher)),
            cache(store = store(moveFile = { _, _ -> false }))
        )
        failures.forEach { failing ->
            assertEquals(FirstPagePreviewCacheWriteResult.WRITTEN, cache().write())
            assertEquals(2, dir.list()!!.size)

            assertEquals(FirstPagePreviewCacheWriteResult.FAILED, failing.write())

            assertEquals(emptyList<String>(), dir.list()!!.toList())
        }
    }

    @Test
    fun `a read while the envelope is still streaming returns the previous entry and deletes nothing`() {
        val streaming = CountDownLatch(1)
        val release = CountDownLatch(1)
        var blocking = false
        // One cache, as in production: the reader and the writer share its disk lock.
        val cache = cache(compress = { _, out ->
            if (!blocking) {
                out.write(JPEG_A)
            } else {
                out.write(JPEG_B, 0, JPEG_B.size / 2)
                out.flush()
                streaming.countDown()
                release.await(5, TimeUnit.SECONDS)
                out.write(JPEG_B, JPEG_B.size / 2, JPEG_B.size - JPEG_B.size / 2)
            }
            true
        })
        val reader = cache
        val writer = cache
        runBlocking { assertEquals(FirstPagePreviewCacheWriteResult.WRITTEN, cache.write()) }
        blocking = true
        var writeResult: FirstPagePreviewCacheWriteResult? = null
        val thread = Thread { writeResult = runBlocking { writer.write() } }.also { it.start() }
        assertTrue(streaming.await(5, TimeUnit.SECONDS))

        val during = runBlocking { reader.read() }

        assertTrue(during is FirstPagePreviewBitmapResult.Available)
        assertArrayEquals(JPEG_A, decodeInputs.last())
        assertTrue(entryFile().isFile && metaFile().isFile)
        release.countDown()
        thread.join(5_000)
        assertEquals(FirstPagePreviewCacheWriteResult.WRITTEN, writeResult)
        reader.clearMemoryNow()
        assertTrue(runBlocking { reader.read() } is FirstPagePreviewBitmapResult.Available)
        assertArrayEquals(JPEG_B, decodeInputs.last())
    }

    @Test
    fun `a half pair is Missing to the reader and is not deleted by it`() = runBlocking {
        val cache = cache()
        assertEquals(FirstPagePreviewCacheWriteResult.WRITTEN, cache.write())
        val entry = entryFile()
        val meta = metaFile()
        val metaText = meta.readText()

        meta.delete()
        assertEquals(FirstPagePreviewBitmapResult.Missing, cache.read())
        assertEquals(FirstPagePreviewCacheState.Missing, cache.stateFor(DOCUMENT_ID, pdf.path, 0, WIDTH))
        assertTrue(entry.isFile)

        entry.delete()
        meta.writeText(metaText)
        assertEquals(FirstPagePreviewBitmapResult.Missing, cache.read())
        assertEquals(FirstPagePreviewCacheState.Missing, cache.stateFor(DOCUMENT_ID, pdf.path, 0, WIDTH))
        assertTrue(meta.isFile)
        assertEquals(emptyList<ByteArray>(), decodeInputs)
    }

    @Test
    fun `a valid entry decrypts in memory into the decoder and the plaintext buffer is wiped`() = runBlocking {
        val cache = cache(compress = writing(JPEG_A))
        cache.write()
        var handed: ByteArray? = null
        val reading = cache(store = store(decode = { bytes ->
            handed = bytes
            decodeInputs += bytes.copyOf()
            decodedBitmap
        }))
        now += 60_000L

        val result = reading.read()

        assertTrue(result is FirstPagePreviewBitmapResult.Available)
        result as FirstPagePreviewBitmapResult.Available
        assertSame(decodedBitmap, result.bitmap)
        assertEquals(FirstPagePreviewCacheSource.DISK, result.source)
        assertArrayEquals(JPEG_A, decodeInputs.single())
        assertTrue(handed!!.all { it == 0.toByte() })
        assertEquals(now, entryFile().lastModified())
        assertEquals(now, metaFile().lastModified())
        assertEquals(setOf(entryFile().name, metaFile().name), dir.list()!!.toSet())
    }

    @Test
    fun `a flipped ciphertext byte fails the read, deletes the pair, and the next write recreates it`() = runBlocking {
        val cache = cache()
        cache.write()
        val entry = entryFile()
        val bytes = entry.readBytes()
        bytes[bytes.size - 20] = (bytes[bytes.size - 20].toInt() xor 0x01).toByte()
        entry.writeBytes(bytes)

        assertEquals(
            FirstPagePreviewBitmapResult.Failed(FirstPagePreviewCacheFailureReason.DECODE_FAILED),
            cache.read()
        )
        assertEquals(emptyList<String>(), dir.list()!!.toList())

        assertEquals(FirstPagePreviewCacheWriteResult.WRITTEN, cache.write())
        assertArrayEquals(JPEG_A, cipher.decryptBytes(entryFile()))
        assertTrue(cache.read() is FirstPagePreviewBitmapResult.Available)
    }

    @Test
    fun `a decoder that rejects the plaintext deletes the pair`() = runBlocking {
        cache().write()

        val result = cache(store = store(decode = { null })).read()

        assertEquals(FirstPagePreviewBitmapResult.Failed(FirstPagePreviewCacheFailureReason.DECODE_FAILED), result)
        assertEquals(emptyList<String>(), dir.list()!!.toList())
    }

    @Test
    fun `the first write of a process purges legacy plaintext files by name and keeps new entries`() = runBlocking {
        cache().write()
        val slot = entryFile().name.removePrefix("fpe-").removeSuffix(".enc")
        val legacy = listOf(
            File(dir, "fpv-$slot.jpg").also { it.writeBytes(JPEG_A) },
            File(dir, "fpv-$slot.meta").also { it.writeText(metaFile().readText()) },
            File(dir, "fpv-$slot-1700000000000.tmp").also { it.writeBytes(JPEG_A) }
        )
        val inFlightTemp = File(dir, FirstPagePreviewTempName.of(slot, 1L)).also { it.writeBytes(byteArrayOf(1, 2)) }
        val freshProcess = cache()
        // Legacy files are never read as a preview, even with a matching name and fingerprint.
        entryFile().delete()
        metaFile().delete()
        assertEquals(FirstPagePreviewBitmapResult.Missing, freshProcess.read())

        assertEquals(FirstPagePreviewCacheWriteResult.WRITTEN, freshProcess.write())

        legacy.forEach { assertFalse(it.name, it.exists()) }
        assertTrue(inFlightTemp.exists())
        assertTrue(entryFile().isFile && metaFile().isFile)
        assertEquals(ProcessLeftoverSweepResult.NONE, freshProcess.purgeLegacyFiles())
        assertTrue(entryFile().isFile && metaFile().isFile)
    }

    @Test
    fun `the purge is idempotent and safe after an interrupted run`() {
        val store = store()
        File(dir, "fpv-aa.jpg").writeBytes(JPEG_A)
        File(dir, "fpv-aa.meta").writeText("doc=1")
        File(dir, "fpe-bb.enc").writeBytes(byteArrayOf(1))
        File(dir, "fpe-bb.meta").writeText("doc=2")
        File(dir, "fpv-nested").mkdirs()

        assertEquals(ProcessLeftoverSweepResult(removed = 2, kept = 0, failed = 0), store.purgeLegacyFiles())
        File(dir, "fpv-cc-123.tmp").writeBytes(JPEG_A)
        assertEquals(ProcessLeftoverSweepResult(removed = 1, kept = 0, failed = 0), store.purgeLegacyFiles())
        assertEquals(ProcessLeftoverSweepResult.NONE, store.purgeLegacyFiles())

        assertEquals(setOf("fpe-bb.enc", "fpe-bb.meta", "fpv-nested"), dir.list()!!.toSet())
    }

    @Test
    fun `the disk limit counts encrypted entries and meta and evicts the oldest first`() = runBlocking {
        val pdfs = (1..3).map { index ->
            temporaryFolder.newFile("document-$index.pdf").also { it.writeBytes(ByteArray(64) { index.toByte() }) }
        }
        val pairBytes = run {
            cache().write()
            entryFile().length() + metaFile().length()
        }
        dir.listFiles()!!.forEach(File::delete)
        val limited = cache(store = store(maxDiskBytes = pairBytes * 2 + pairBytes / 2))

        pdfs.forEachIndexed { index, file ->
            now += 10_000L
            assertEquals(FirstPagePreviewCacheWriteResult.WRITTEN, limited.write(documentId = 100L + index, pdfPath = file.path))
        }

        val remaining = dir.listFiles()!!.toList()
        val entries = remaining.filter { it.extension == "enc" }
        assertTrue(remaining.sumOf { it.length() } <= pairBytes * 2 + pairBytes / 2)
        assertEquals(2, entries.size)
        val oldest = now - 20_000L
        assertFalse(entries.any { it.lastModified() == oldest })
        assertTrue(remaining.any { it.extension == "meta" && it.readText().startsWith("doc=102|") })
        remaining.filter { it.extension == "enc" }.forEach { assertEquals(DocumentEnvelopeFormat.V2, cipher.formatVersion(it)) }
    }

    @Test
    fun `the startup sweep purges legacy previews whatever the boundary and keeps encrypted entries`() {
        val legacyEntry = File(dir, "fpv-0a1b.jpg").also { it.writeBytes(JPEG_A) }
        val legacyMeta = File(dir, "fpv-0a1b.meta").also { it.writeText("doc=1") }
        val entry = File(dir, "fpe-0a1b.enc").also { it.writeBytes(byteArrayOf(1)) }
        val meta = File(dir, "fpe-0a1b.meta").also { it.writeText("doc=1") }
        val context = mock<android.content.Context> {
            on { cacheDir }.thenReturn(dir.parentFile)
            on { filesDir }.thenReturn(temporaryFolder.newFolder("files"))
        }
        val dispatchers = com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers(
            Dispatchers.Unconfined,
            Dispatchers.Unconfined,
            Dispatchers.Unconfined
        )
        val cleaner = AndroidSensitiveOperationCacheCleaner(
            context = context,
            firstPagePreviewCache = PdfFirstPagePreviewCache(
                context,
                dispatchers,
                com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger(),
                com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock,
                cipher
            ),
            editingBaseStore = EditingBaseStore(context),
            leftoverOwners = setOf(FirstPagePreviewTempOwner()),
            liveRunOwners = emptySet(),
            externalScannerCaches = emptySet(),
            dispatchers = dispatchers,
            deleteFile = File::delete
        )

        val result = runBlocking { cleaner.sweep(processStartMillis = null) }

        assertEquals(ProcessLeftoverSweepResult(removed = 2, kept = 0, failed = 0), result)
        assertFalse(legacyEntry.exists() || legacyMeta.exists())
        assertTrue(entry.exists() && meta.exists())
    }

    @Test
    fun `entry, meta and temp names share the new prefix and differ from the legacy one`() {
        val temp = FirstPagePreviewTempName.of("0a1b", 1_700_000_000_123L)
        assertTrue(FirstPagePreviewTempName.matches(temp))
        assertTrue(temp.startsWith(FirstPagePreviewDiskStore.ENTRY_PREFIX))
        assertFalse(FirstPagePreviewTempName.matches("fpv-0a1b-1700000000123.tmp"))
        assertNotEquals(FirstPagePreviewDiskStore.ENTRY_PREFIX, FirstPagePreviewDiskStore.LEGACY_PREFIX)
    }

    private fun store(
        cipher: DocumentEnvelopeCipher = this.cipher,
        maxDiskBytes: Long = 24L * 1024L * 1024L,
        compress: (Bitmap, OutputStream) -> Boolean = writing(JPEG_A),
        decode: (ByteArray) -> Bitmap? = { bytes ->
            decodeInputs += bytes.copyOf()
            decodedBitmap
        },
        moveFile: (File, File) -> Boolean = File::renameTo
    ): FirstPagePreviewDiskStore =
        FirstPagePreviewDiskStore(dir, cipher, maxDiskBytes, { now }, compress, decode, moveFile)

    private fun cache(
        compress: (Bitmap, OutputStream) -> Boolean = writing(JPEG_A),
        store: FirstPagePreviewDiskStore = store(compress = compress)
    ): PdfFirstPagePreviewCacheDelegate =
        PdfFirstPagePreviewCacheDelegate(
            cacheDir = dir,
            cipher = cipher,
            ioDispatcher = Dispatchers.Unconfined,
            clock = { now },
            diskStore = store
        )

    private suspend fun PdfFirstPagePreviewCacheDelegate.write(
        documentId: Long = DOCUMENT_ID,
        pdfPath: String = pdf.path
    ): FirstPagePreviewCacheWriteResult =
        writeRenderedBitmap(documentId, pdfPath, 0, WIDTH, mock())

    private suspend fun PdfFirstPagePreviewCacheDelegate.read(): FirstPagePreviewBitmapResult =
        readBitmap(DOCUMENT_ID, pdf.path, 0, WIDTH)

    private fun entryFile(): File = dir.listFiles()!!.single { it.name.startsWith("fpe-") && it.extension == "enc" }

    private fun metaFile(): File = dir.listFiles()!!.single { it.name.startsWith("fpe-") && it.extension == "meta" }

    private fun File.startsWithJpegSoi(): Boolean {
        val head = inputStream().use { input -> ByteArray(3).also { input.read(it) } }
        return length() >= 3 && head.contentEquals(JPEG_SOI)
    }

    private fun writing(bytes: ByteArray): (Bitmap, OutputStream) -> Boolean = { _, out ->
        out.write(bytes)
        true
    }

    private object StaticKeyProvider : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> index.toByte() }, "AES")

        override fun getOrCreateKey(): SecretKey = key
    }

    private companion object {
        const val DOCUMENT_ID = 7L
        const val WIDTH = 1_200
        val JPEG_SOI = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
        val JPEG_A = JPEG_SOI + ByteArray(2_048) { it.toByte() }
        val JPEG_B = JPEG_SOI + ByteArray(3_072) { (it * 7).toByte() }
    }
}
