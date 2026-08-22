package com.rafaelpaula.beamdocs.core.file

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertArrayEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * On-device (Conscrypt) counterpart to the JVM tamper cases in `DocumentEnvelopeCipherTest`.
 *
 * The v2 content layer decrypts through [javax.crypto.CipherInputStream], whose propagation of a GCM
 * authentication-tag failure at EOF is provider-dependent (the OpenJDK/libcore implementation has
 * historically swallowed `BadPaddingException`). The JVM unit tests therefore validate tamper
 * rejection only for the desktop provider. This test runs the same content-layer tamper on the real
 * Android runtime, so a regression to silent truncated plaintext would fail here. See the envelope
 * plan security review.
 *
 * The content payload is deliberately larger than the cipher's 256 KB streaming buffer so the tag is
 * verified during a genuine multi-read `doFinal`, not a single-shot decrypt.
 */
@RunWith(AndroidJUnit4::class)
class DocumentEnvelopeCipherTamperInstrumentedTest {
    private val cipher = DocumentEnvelopeCipher(StaticKeyProvider)
    private val dir: File by lazy {
        File(
            InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,
            "cipher-tamper-${System.nanoTime()}"
        ).also { it.mkdirs() }
    }

    @Test(expected = Exception::class)
    fun decrypt_rejectsTamperedContentCiphertext_onDevice() = assertTamperRejected(offset = 78)

    @Test(expected = Exception::class)
    fun decrypt_rejectsTamperedContentNonce_onDevice() = assertTamperRejected(offset = 66)

    @Test
    fun decrypt_roundTripsUntamperedContent_onDevice() {
        val source = File(dir, "source.pdf").also { it.writeBytes(sampleBytes(CONTENT_SIZE)) }
        val encrypted = File(dir, "secure.bdpdf").also { cipher.encrypt(source, it) }
        val decrypted = File(dir, "readable.pdf")

        cipher.decrypt(encrypted, decrypted)

        assertArrayEquals(source.readBytes(), decrypted.readBytes())
    }

    private fun assertTamperRejected(offset: Int) {
        val source = File(dir, "source-$offset.pdf").also { it.writeBytes(sampleBytes(CONTENT_SIZE)) }
        val encrypted = File(dir, "secure-$offset.bdpdf").also { cipher.encrypt(source, it) }

        val bytes = encrypted.readBytes()
        bytes[offset] = (bytes[offset] + 1).toByte()
        encrypted.writeBytes(bytes)

        cipher.decrypt(encrypted, File(dir, "readable-$offset.pdf"))
    }

    private fun sampleBytes(size: Int): ByteArray = ByteArray(size) { (it and 0xFF).toByte() }

    private object StaticKeyProvider : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> index.toByte() }, "AES")
        override fun getOrCreateKey(): SecretKey = key
    }

    private companion object {
        // Larger than DocumentEnvelopeCipher.IO_BUFFER_BYTES (256 KB) to force real streaming.
        const val CONTENT_SIZE = 300 * 1024
    }
}
