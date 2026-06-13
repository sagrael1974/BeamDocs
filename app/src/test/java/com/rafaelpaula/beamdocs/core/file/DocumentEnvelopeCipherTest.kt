package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

class DocumentEnvelopeCipherTest {
    private val cipher = DocumentEnvelopeCipher(StaticKeyProvider)

    @Test
    fun `encrypt writes envelope that decrypts to original bytes`() {
        val dir = Files.createTempDirectory("beamdocs-cipher").toFile()
        val source = dir.resolve("source.pdf").also { it.writeBytes(byteArrayOf(1, 2, 3, 4, 5)) }
        val encrypted = dir.resolve("secure.bdpdf")
        val decrypted = dir.resolve("readable.pdf")

        cipher.encrypt(source, encrypted)
        cipher.decrypt(encrypted, decrypted)

        assertTrue(cipher.isEncrypted(encrypted))
        assertFalse(cipher.isEncrypted(source))
        assertArrayEquals(source.readBytes(), decrypted.readBytes())
        assertNotEquals(source.readBytes().toList(), encrypted.readBytes().toList())
    }

    @Test(expected = Exception::class)
    fun `decrypt rejects tampered ciphertext`() {
        val dir = Files.createTempDirectory("beamdocs-cipher-tamper").toFile()
        val source = dir.resolve("source.pdf").also { it.writeBytes(ByteArray(64) { it.toByte() }) }
        val encrypted = dir.resolve("secure.bdpdf")

        cipher.encrypt(source, encrypted)
        val bytes = encrypted.readBytes()
        bytes[bytes.lastIndex] = (bytes.last() + 1).toByte()
        encrypted.writeBytes(bytes)

        cipher.decrypt(encrypted, dir.resolve("readable.pdf"))
    }

    private object StaticKeyProvider : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> index.toByte() }, "AES")

        override fun getOrCreateKey(): SecretKey = key
    }
}
