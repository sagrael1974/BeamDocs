package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureInkColor
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureStroke
import com.rafaelpaula.beamdocs.signatures.domain.model.StrokePoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.OutputStream

private val testDispatchers = CoroutineDispatchers(Dispatchers.Main, Dispatchers.IO, Dispatchers.Default)

private val PNG_MAGIC = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

/**
 * SEC2e3: a new signature's PNG is compressed straight into the encrypting stream, so no
 * plaintext PNG exists on disk at any moment of [SignatureRepository.saveAsDefault] or
 * [SignatureRepository.prepareTransient]. The disk is scanned from inside the compressor, while
 * the encrypting stream is being written, not only after the call returns.
 *
 * Limit: the scan covers files under the app's `cacheDir` and `filesDir`. Plaintext in RAM (the
 * bitmap, the cipher's buffers) and remnants in the filesystem journal or freed flash blocks are
 * out of reach of this test. The scan recognises a file by the PNG magic at its start, so a copy
 * wrapped in some other framing would pass it. Conscrypt's AES-GCM buffers the plaintext until the
 * stream closes, so mid-write the staging file holds the envelope header only; the scan still
 * proves no other file holds the PNG.
 */
@RunWith(AndroidJUnit4::class)
class SignaturePlaintextFreeWriteTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())

    private val signaturesDir get() = File(context.filesDir, "signatures")
    private val transientDir get() = File(context.cacheDir, "signatures-transient")
    private val defaultEnc get() = File(signaturesDir, "default_signature.enc")
    private val transientEnc get() = File(transientDir, "transient_signature.enc")

    /** Plaintext PNGs other tests of this APK left behind; only files beyond these count. */
    private lateinit var preexistingPngs: Set<File>

    @Before
    fun setUp() {
        signaturesDir.deleteRecursively()
        transientDir.deleteRecursively()
        context.cacheDir.listFiles()?.filter { it.name.startsWith("sig-") }?.forEach { it.delete() }
        preexistingPngs = plaintextPngsOnDisk().toSet()
    }

    private fun repo(compressPng: (Bitmap, OutputStream) -> Boolean = ::realCompress) =
        SignatureRepository(
            context, DrawnSignatureRenderer(), cipher, PrivacyLogger(), SignatureFileWriter(), testDispatchers, compressPng
        )

    private fun drawn(offset: Float = 0.4f) = SignatureSource.Drawn(
        DrawnSignature(
            strokes = listOf(
                SignatureStroke(
                    listOf(
                        StrokePoint(0.1f, 0.5f, 1f, 0L),
                        StrokePoint(0.5f, offset, 1f, 16L),
                        StrokePoint(0.9f, 0.5f, 1f, 32L)
                    )
                )
            ),
            aspectRatio = 2f,
            inkColor = SignatureInkColor.Black
        )
    )

    /** Every file under `cacheDir` and `filesDir` whose content starts with the PNG magic. */
    private fun plaintextPngsOnDisk(): List<File> =
        (context.cacheDir.walkTopDown() + context.filesDir.walkTopDown())
            .filter { it.isFile && startsWithPngMagic(it) }
            .toList()

    private fun newPlaintextPngs(): List<String> = (plaintextPngsOnDisk() - preexistingPngs).map { it.name }

    private fun startsWithPngMagic(file: File): Boolean = runCatching {
        FileInputStream(file).use { input ->
            val head = ByteArray(PNG_MAGIC.size)
            input.read(head) == PNG_MAGIC.size && head.contentEquals(PNG_MAGIC)
        }
    }.getOrDefault(false)

    /**
     * Runs the real compression into the encrypting stream, flushes it, then scans the disk while
     * the stream is still open. Keeps the PNG it wrote so the stored signature can be compared.
     */
    private inner class DiskProbingCompressor {
        var ran = false
        var leaksDuringWrite: List<String> = emptyList()
        var stagingSeenDuringWrite = false
        val png = ByteArrayOutputStream()

        fun compress(bitmap: Bitmap, out: OutputStream, staging: File): Boolean {
            val ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, TeeOutputStream(out, png))
            out.flush()
            ran = true
            leaksDuringWrite = newPlaintextPngs()
            stagingSeenDuringWrite = staging.isFile
            return ok
        }
    }

    private class TeeOutputStream(private val first: OutputStream, private val second: OutputStream) : OutputStream() {
        override fun write(b: Int) {
            first.write(b)
            second.write(b)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            first.write(b, off, len)
            second.write(b, off, len)
        }

        override fun flush() = first.flush()
    }

    private suspend fun stored(repository: SignatureRepository, item: SignatureItem): ByteArray? =
        repository.loadSignatureBytes(item.ref)

    @Test
    fun the_disk_scan_finds_a_planted_plaintext_png() {
        val planted = File(context.cacheDir, "planted-control.png")
        try {
            planted.writeBytes(PNG_MAGIC + ByteArray(32))
            assertEquals(listOf("planted-control.png"), newPlaintextPngs())
        } finally {
            planted.delete()
        }
        assertTrue(newPlaintextPngs().isEmpty())
    }

    @Test
    fun save_as_default_never_puts_a_plaintext_png_on_disk() = runBlocking {
        val probe = DiskProbingCompressor()
        val staging = stagingFileFor(defaultEnc)
        val repository = repo { bitmap, out -> probe.compress(bitmap, out, staging) }

        val item = repository.saveAsDefault(drawn())

        assertNotNull(item)
        assertTrue("the compressor must have run", probe.ran)
        assertEquals("no plaintext PNG while writing", emptyList<String>(), probe.leaksDuringWrite)
        assertTrue("the scan must see the staging file being written", probe.stagingSeenDuringWrite)
        assertEquals("no plaintext PNG after writing", emptyList<String>(), newPlaintextPngs())
        assertTrue(cipher.isEncrypted(defaultEnc))
        assertArrayEquals(probe.png.toByteArray(), stored(repository, item!!))
        assertFalse(staging.exists())
    }

    @Test
    fun prepare_transient_never_puts_a_plaintext_png_on_disk() = runBlocking {
        val probe = DiskProbingCompressor()
        val staging = stagingFileFor(transientEnc)
        val repository = repo { bitmap, out -> probe.compress(bitmap, out, staging) }

        val item = repository.prepareTransient(drawn())

        assertNotNull(item)
        assertTrue("the compressor must have run", probe.ran)
        assertEquals("no plaintext PNG while writing", emptyList<String>(), probe.leaksDuringWrite)
        assertTrue("the scan must see the staging file being written", probe.stagingSeenDuringWrite)
        assertEquals("no plaintext PNG after writing", emptyList<String>(), newPlaintextPngs())
        assertEquals(transientEnc.absolutePath, item!!.ref)
        assertTrue(cipher.isEncrypted(transientEnc))
        assertArrayEquals(probe.png.toByteArray(), stored(repository, item))
        assertFalse(staging.exists())
    }

    @Test
    fun a_compression_that_returns_false_keeps_the_previous_default_and_transient() = runBlocking {
        val before = repo().saveAsDefault(drawn(0.2f))!!
        val beforeDefault = repo().loadSignatureBytes(before.ref)
        val beforeTransientItem = repo().prepareTransient(drawn(0.3f))!!
        val beforeTransient = repo().loadSignatureBytes(beforeTransientItem.ref)
        val refusing = repo { _, out ->
            out.write(PNG_MAGIC)
            false
        }

        assertNull(refusing.saveAsDefault(drawn(0.8f)))
        assertNull(refusing.prepareTransient(drawn(0.8f)))

        assertArrayEquals(beforeDefault, repo().loadSignatureBytes(defaultEnc.absolutePath))
        assertArrayEquals(beforeTransient, repo().loadSignatureBytes(transientEnc.absolutePath))
        assertNoStagingLeft()
        assertEquals(emptyList<String>(), newPlaintextPngs())
    }

    @Test
    fun a_write_that_fails_midway_keeps_the_previous_default_and_leaves_nothing() = runBlocking {
        val before = repo().saveAsDefault(drawn(0.2f))!!
        val beforeDefault = repo().loadSignatureBytes(before.ref)
        val failing = repo { bitmap, out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            throw IOException("disk full")
        }

        assertNull(failing.saveAsDefault(drawn(0.8f)))

        assertArrayEquals(beforeDefault, repo().loadSignatureBytes(defaultEnc.absolutePath))
        assertNoStagingLeft()
        assertEquals(emptyList<String>(), newPlaintextPngs())
    }

    @Test
    fun a_cancellation_midway_propagates_and_keeps_the_previous_default() = runBlocking {
        val before = repo().saveAsDefault(drawn(0.2f))!!
        val beforeDefault = repo().loadSignatureBytes(before.ref)
        val cancelling = repo { bitmap, out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            throw CancellationException("cancelled mid-write")
        }

        val thrown = runCatching { cancelling.saveAsDefault(drawn(0.8f)) }.exceptionOrNull()

        assertTrue("cancellation must propagate", thrown is CancellationException)
        assertArrayEquals(beforeDefault, repo().loadSignatureBytes(defaultEnc.absolutePath))
        assertNoStagingLeft()
        assertEquals(emptyList<String>(), newPlaintextPngs())
    }

    private fun assertNoStagingLeft() {
        assertFalse(stagingFileFor(defaultEnc).exists())
        assertFalse(stagingFileFor(transientEnc).exists())
    }
}

private fun realCompress(bitmap: Bitmap, out: OutputStream): Boolean =
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
