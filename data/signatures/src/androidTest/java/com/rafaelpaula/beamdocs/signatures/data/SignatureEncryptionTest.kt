package com.rafaelpaula.beamdocs.signatures.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureInkColor
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureStroke
import com.rafaelpaula.beamdocs.signatures.domain.model.StrokePoint
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * S6: signatures must be encrypted at rest, migrated from the old plaintext file, and
 * leave no readable image on disk outside an operation. Uses the real Keystore-backed
 * envelope, so it runs on device.
 */
@RunWith(AndroidJUnit4::class)
class SignatureEncryptionTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())
    private lateinit var repo: SignatureRepository

    private val signaturesDir get() = File(context.filesDir, "signatures")
    private val defaultEnc get() = File(signaturesDir, "default_signature.enc")
    private val legacyPng get() = File(signaturesDir, "default_signature.png")

    @Before
    fun setUp() {
        signaturesDir.deleteRecursively()
        File(context.cacheDir, "signatures-transient").deleteRecursively()
        cacheSignatureTemps().forEach { it.delete() }
        repo = SignatureRepository(context, DrawnSignatureRenderer(), cipher, PrivacyLogger())
    }

    private fun drawn() = SignatureSource.Drawn(
        DrawnSignature(
            strokes = listOf(
                SignatureStroke(
                    listOf(
                        StrokePoint(0.1f, 0.5f, 1f, 0L),
                        StrokePoint(0.5f, 0.4f, 1f, 16L),
                        StrokePoint(0.9f, 0.5f, 1f, 32L)
                    )
                )
            ),
            aspectRatio = 2f,
            inkColor = SignatureInkColor.Black
        )
    )

    private fun cacheSignatureTemps(): List<File> =
        context.cacheDir.listFiles()?.filter { it.name.startsWith("sig-") }.orEmpty()

    @Test
    fun saved_default_is_encrypted_at_rest_and_readable_via_repo() = runBlocking {
        val item = repo.saveAsDefault(drawn())
        assertNotNull(item)

        assertTrue("default artifact should exist", defaultEnc.exists())
        assertTrue("stored file must be encrypted", cipher.isEncrypted(defaultEnc))
        // The raw bytes on disk must NOT be a readable PNG.
        val raw = defaultEnc.readBytes()
        assertFalse("stored file must not be a plain PNG", raw.size >= 4 && raw[0] == 0x89.toByte() && raw[1] == 'P'.code.toByte())

        // Reading through the repo yields decodable PNG bytes.
        val bytes = repo.loadSignatureBytes(item!!.ref)
        assertNotNull(bytes)
        assertEquals(0x89.toByte(), bytes!![0])
        assertEquals('P'.code.toByte(), bytes[1])
    }

    @Test
    fun reading_and_writing_leave_no_plaintext_in_cache() = runBlocking {
        val item = repo.saveAsDefault(drawn())!!
        repo.loadSignatureBytes(item.ref)
        assertTrue("no sig-* plaintext temp should linger in cache", cacheSignatureTemps().isEmpty())
    }

    @Test
    fun legacy_plaintext_default_is_migrated_and_wiped() = runBlocking {
        signaturesDir.mkdirs()
        val original = byteArrayOf(9, 8, 7, 6, 5, 4, 3, 2, 1)
        legacyPng.writeBytes(original)

        val item = repo.getDefaultSignature()

        assertNotNull("migrated default should be reported", item)
        assertFalse("legacy plaintext must be gone", legacyPng.exists())
        assertTrue("encrypted default must exist", defaultEnc.exists())
        assertTrue(cipher.isEncrypted(defaultEnc))
        assertArrayEquals("migrated bytes must round-trip", original, repo.loadSignatureBytes(item!!.ref))
    }

    @Test
    fun delete_removes_the_signature_from_disk() = runBlocking {
        val item = repo.saveAsDefault(drawn())!!
        assertTrue(defaultEnc.exists())

        repo.deleteDefaultSignature()

        assertFalse("no signature file may remain after delete", defaultEnc.exists())
        assertNull(repo.getDefaultSignature())
        assertNull(repo.loadSignatureBytes(item.ref))
    }

    private fun assertEquals(expected: Byte, actual: Byte) =
        org.junit.Assert.assertEquals(expected.toLong(), actual.toLong())
}
