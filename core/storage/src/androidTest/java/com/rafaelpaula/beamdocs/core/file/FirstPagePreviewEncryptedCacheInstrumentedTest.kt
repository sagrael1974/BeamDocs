package com.rafaelpaula.beamdocs.core.file

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * SEC2p on the real Android stack: a real [Bitmap] compressed into the Keystore-backed
 * [DocumentEnvelopeCipher], decrypted only into memory and decoded with [BitmapFactory].
 */
@RunWith(AndroidJUnit4::class)
class FirstPagePreviewEncryptedCacheInstrumentedTest {
    private val root = File(
        InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,
        "sec2p-${System.nanoTime()}"
    ).also { it.mkdirs() }
    private val dir = File(root, PdfFirstPagePreviewCache.CACHE_DIR_NAME)
    private val pdf = File(root, "document.pdf").also { it.writeBytes(ByteArray(64) { 1 }) }
    private val cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())
    private val bitmap = Bitmap.createBitmap(WIDTH_PX, HEIGHT_PX, Bitmap.Config.ARGB_8888).also { image ->
        for (y in 0 until HEIGHT_PX) {
            for (x in 0 until WIDTH_PX) {
                image.setPixel(x, y, Color.rgb((x * 3) % 256, (y * 5) % 256, ((x + y) * 7) % 256))
            }
        }
    }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun writtenEntryIsAV2EnvelopeOfTheCompressedJpeg_onDevice() = runBlocking {
        assertEquals(FirstPagePreviewCacheWriteResult.WRITTEN, cache().writeRenderedBitmap(7L, pdf.path, 0, TARGET_WIDTH, bitmap))

        val entry = entry()
        assertEquals(DocumentEnvelopeFormat.V2, cipher.formatVersion(entry))
        assertFalse(entry.readBytes().copyOfRange(0, 3).contentEquals(JPEG_SOI))
        assertArrayEquals(expectedJpeg(), cipher.decryptBytes(entry))
        assertEquals(setOf("enc", "meta"), dir.listFiles()!!.map { it.extension }.toSet())
        dir.listFiles()!!.forEach { file ->
            assertFalse(file.name, file.readBytes().copyOfRange(0, 3).contentEquals(JPEG_SOI))
        }
    }

    @Test
    fun readDecryptsInMemoryToTheSamePixels_onDevice() = runBlocking {
        cache().writeRenderedBitmap(7L, pdf.path, 0, TARGET_WIDTH, bitmap)

        val result = cache().readBitmap(7L, pdf.path, 0, TARGET_WIDTH)

        assertTrue(result is FirstPagePreviewBitmapResult.Available)
        result as FirstPagePreviewBitmapResult.Available
        assertEquals(FirstPagePreviewCacheSource.DISK, result.source)
        assertEquals(WIDTH_PX, result.bitmap.width)
        assertEquals(HEIGHT_PX, result.bitmap.height)
        val jpeg = expectedJpeg()
        assertTrue(result.bitmap.sameAs(BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)))
        assertEquals(setOf("enc", "meta"), dir.listFiles()!!.map { it.extension }.toSet())
    }

    @Test
    fun damagedEntryFailsAndIsDeletedThenRewritten_onDevice() = runBlocking {
        cache().writeRenderedBitmap(7L, pdf.path, 0, TARGET_WIDTH, bitmap)
        val entry = entry()
        val bytes = entry.readBytes().also { it[it.size - 20] = (it[it.size - 20].toInt() xor 0x01).toByte() }
        entry.writeBytes(bytes)

        assertEquals(
            FirstPagePreviewBitmapResult.Failed(FirstPagePreviewCacheFailureReason.DECODE_FAILED),
            cache().readBitmap(7L, pdf.path, 0, TARGET_WIDTH)
        )
        assertEquals(0, dir.listFiles()!!.size)

        assertEquals(FirstPagePreviewCacheWriteResult.WRITTEN, cache().writeRenderedBitmap(7L, pdf.path, 0, TARGET_WIDTH, bitmap))
        assertTrue(cache().readBitmap(7L, pdf.path, 0, TARGET_WIDTH) is FirstPagePreviewBitmapResult.Available)
    }

    private fun cache(): PdfFirstPagePreviewCacheDelegate =
        PdfFirstPagePreviewCacheDelegate(
            cacheDir = dir,
            cipher = cipher,
            ioDispatcher = Dispatchers.IO,
            clock = System::currentTimeMillis
        )

    private fun entry(): File = dir.listFiles()!!.single { it.extension == "enc" }

    private fun expectedJpeg(): ByteArray =
        ByteArrayOutputStream().also { out ->
            assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, FirstPagePreviewDiskStore.JPEG_QUALITY, out))
        }.toByteArray()

    private companion object {
        const val WIDTH_PX = 240
        const val HEIGHT_PX = 320
        const val TARGET_WIDTH = 240
        val JPEG_SOI = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
    }
}
