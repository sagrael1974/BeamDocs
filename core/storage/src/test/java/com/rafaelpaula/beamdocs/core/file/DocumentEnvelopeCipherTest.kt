package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CancellationException
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

class DocumentEnvelopeCipherTest {
    private val cipher = DocumentEnvelopeCipher(StaticKeyProvider)

    @Test
    fun `authentication failure removes unpublished plaintext for both envelope versions`() {
        val dir = tempDir("beamdocs-failed-plaintext")
        try {
            val source = dir.resolve("source.pdf").also { it.writeBytes(sampleBytes(600 * 1024)) }
            for (legacy in listOf(false, true)) {
                val encrypted = dir.resolve("secure.bdpdf")
                if (legacy) cipher.encryptV1(source, encrypted) else cipher.encrypt(source, encrypted)
                val bytes = encrypted.readBytes()
                bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
                encrypted.writeBytes(bytes)
                val output = dir.resolve("readable.pdf")
                assertTrue(runCatching { cipher.decrypt(encrypted, output) }.isFailure)
                assertFalse(output.exists())
                assertTrue(encrypted.exists())
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `encrypt writes v2 envelope that decrypts to original bytes`() {
        val dir = tempDir("beamdocs-cipher")
        val source = dir.resolve("source.pdf").also { it.writeBytes(byteArrayOf(1, 2, 3, 4, 5)) }
        val encrypted = dir.resolve("secure.bdpdf")
        val decrypted = dir.resolve("readable.pdf")

        cipher.encrypt(source, encrypted)
        cipher.decrypt(encrypted, decrypted)

        assertTrue(cipher.isEncrypted(encrypted))
        assertFalse(cipher.isEncrypted(source))
        // Production writer now emits v2 (envelope plan stage E1).
        assertEquals(DocumentEnvelopeFormat.V2, cipher.formatVersion(encrypted))
        assertArrayEquals(source.readBytes(), decrypted.readBytes())
        assertNotEquals(source.readBytes().toList(), encrypted.readBytes().toList())
    }

    @Test(expected = Exception::class)
    fun `decrypt rejects tampered ciphertext`() {
        val dir = tempDir("beamdocs-cipher-tamper")
        val source = dir.resolve("source.pdf").also { it.writeBytes(ByteArray(64) { it.toByte() }) }
        val encrypted = dir.resolve("secure.bdpdf")

        cipher.encrypt(source, encrypted)
        val bytes = encrypted.readBytes()
        bytes[bytes.lastIndex] = (bytes.last() + 1).toByte()
        encrypted.writeBytes(bytes)

        cipher.decrypt(encrypted, dir.resolve("readable.pdf"))
    }

    // --- v2 envelope ---------------------------------------------------------

    @Test
    fun `v2 encrypt writes envelope that decrypts to original bytes`() {
        val dir = tempDir("beamdocs-cipher-v2")
        val source = dir.resolve("source.pdf").also { it.writeBytes(sampleBytes(200)) }
        val encrypted = dir.resolve("secure.bdpdf")
        val decrypted = dir.resolve("readable.pdf")

        cipher.encryptV2(source, encrypted)
        cipher.decrypt(encrypted, decrypted)

        assertTrue(cipher.isEncrypted(encrypted))
        assertEquals(DocumentEnvelopeFormat.V2, cipher.formatVersion(encrypted))
        assertArrayEquals(source.readBytes(), decrypted.readBytes())
        assertNotEquals(source.readBytes().toList(), encrypted.readBytes().toList())
    }

    @Test
    fun `v2 encrypt lays out header dek and content nonces at fixed offsets`() {
        val dir = tempDir("beamdocs-cipher-v2-layout")
        val source = dir.resolve("source.pdf").also { it.writeBytes(sampleBytes(300)) }
        val encrypted = dir.resolve("secure.bdpdf")

        cipher.encryptV2(source, encrypted)
        val bytes = encrypted.readBytes()

        assertArrayEquals("BDPDF2".toByteArray(Charsets.US_ASCII), bytes.copyOfRange(0, 6))
        // header(6) + dekNonce(12) + wrappedDek(48) + contentNonce(12) + content(300) + tag(16)
        assertEquals(6 + 12 + 48 + 12 + 300 + 16, bytes.size)
    }

    @Test
    fun `formatVersion distinguishes v1 v2 plaintext and unknown`() {
        val dir = tempDir("beamdocs-cipher-fmt")
        val source = dir.resolve("s.pdf").also { it.writeBytes(sampleBytes(50)) }
        val v1 = dir.resolve("v1.bdpdf").also { cipher.encryptV1(source, it) }
        val v2 = dir.resolve("v2.bdpdf").also { cipher.encryptV2(source, it) }

        assertEquals(DocumentEnvelopeFormat.V1, cipher.formatVersion(v1))
        assertEquals(DocumentEnvelopeFormat.V2, cipher.formatVersion(v2))
        assertEquals(DocumentEnvelopeFormat.PLAINTEXT, cipher.formatVersion(source))
        assertEquals(DocumentEnvelopeFormat.UNKNOWN, cipher.formatVersion(dir.resolve("missing.pdf")))
    }

    @Test
    fun `decrypt still reads legacy v1 files`() {
        // Legacy v1 fixtures must keep decrypting after E1 flipped the writer to v2 (regression
        // guard, envelope plan §5.1.3).
        val dir = tempDir("beamdocs-cipher-v1-read")
        val source = dir.resolve("source.pdf").also { it.writeBytes(sampleBytes(128)) }
        val encrypted = dir.resolve("secure.bdpdf").also { cipher.encryptV1(source, it) }
        val decrypted = dir.resolve("readable.pdf")

        assertEquals(DocumentEnvelopeFormat.V1, cipher.formatVersion(encrypted))
        cipher.decrypt(encrypted, decrypted)
        assertArrayEquals(source.readBytes(), decrypted.readBytes())
    }

    @Test
    fun `plaintextLengthOf matches the decrypted length for v1 v2 and plaintext`() {
        // Encrypted backups declare every entry's exact plaintext size in the manifest before any
        // payload is encrypted. If this drifts from the real decrypted length, every restore fails
        // on a size mismatch — so it is pinned against an actual decryption here.
        val dir = tempDir("beamdocs-cipher-size")
        val source = dir.resolve("source.pdf").also { it.writeBytes(sampleBytes(4096)) }
        val v1 = dir.resolve("v1.bdpdf").also { cipher.encryptV1(source, it) }
        val v2 = dir.resolve("v2.bdpdf").also { cipher.encryptV2(source, it) }

        val decryptedV1 = dir.resolve("v1-readable.pdf").also { cipher.decrypt(v1, it) }
        val decryptedV2 = dir.resolve("v2-readable.pdf").also { cipher.decrypt(v2, it) }

        assertEquals(decryptedV1.length(), cipher.plaintextLengthOf(v1))
        assertEquals(decryptedV2.length(), cipher.plaintextLengthOf(v2))
        assertEquals(source.length(), cipher.plaintextLengthOf(source))
    }

    @Test
    fun `plaintextLengthOf returns null for a missing file`() {
        val dir = tempDir("beamdocs-cipher-size-missing")

        assertEquals(null, cipher.plaintextLengthOf(dir.resolve("missing.pdf")))
    }

    // --- v2 tamper tests (envelope plan §5.1.5) ------------------------------
    // Offsets: header 0, dekNonce 6, wrappedDek 18, contentNonce 66, content 78.

    @Test(expected = Exception::class)
    fun `v2 decrypt rejects tampered dekNonce`() = tamperV2Byte(offset = 6)

    @Test(expected = Exception::class)
    fun `v2 decrypt rejects tampered wrappedDek`() = tamperV2Byte(offset = 18)

    @Test(expected = Exception::class)
    fun `v2 decrypt rejects tampered contentNonce`() = tamperV2Byte(offset = 66)

    @Test(expected = Exception::class)
    fun `v2 decrypt rejects tampered content ciphertext`() = tamperV2Byte(offset = 78)

    @Test(expected = Exception::class)
    fun `v2 decrypt rejects wrap segment spliced from another file`() {
        val dir = tempDir("beamdocs-cipher-splice")
        val a = dir.resolve("a.pdf").also { it.writeBytes(sampleBytes(120, seed = 1)) }
        val b = dir.resolve("b.pdf").also { it.writeBytes(sampleBytes(120, seed = 7)) }
        val encA = dir.resolve("a.bdpdf").also { cipher.encryptV2(a, it) }
        val encB = dir.resolve("b.bdpdf").also { cipher.encryptV2(b, it) }

        val bytesA = encA.readBytes()
        val bytesB = encB.readBytes()
        // Splice A's dekNonce + wrappedDek (offsets 6..65) into B. The DEK unwraps, but the content
        // layer's AAD no longer matches B's original prefix, so content decryption must fail.
        for (i in 6 until 66) bytesB[i] = bytesA[i]
        encB.writeBytes(bytesB)

        cipher.decrypt(encB, dir.resolve("readable.pdf"))
    }

    @Test(expected = Exception::class)
    fun `v2 decrypt rejects header downgraded to v1 magic`() {
        val dir = tempDir("beamdocs-cipher-hdr")
        val source = dir.resolve("s.pdf").also { it.writeBytes(sampleBytes(120)) }
        val encrypted = dir.resolve("s.bdpdf").also { cipher.encryptV2(source, it) }

        val bytes = encrypted.readBytes()
        "BDPDF1".toByteArray(Charsets.US_ASCII).copyInto(bytes, 0)
        encrypted.writeBytes(bytes)

        cipher.decrypt(encrypted, dir.resolve("readable.pdf"))
    }

    @Test
    fun `encryptStreaming writes the same v2 envelope that decrypts to what the writer wrote`() {
        val dir = tempDir("beamdocs-cipher-streaming")
        val plaintext = sampleBytes(300)
        val encrypted = dir.resolve("secure.bdpdf")

        cipher.encryptStreaming(encrypted) { out ->
            out.write(plaintext, 0, 100)
            out.write(plaintext, 100, 200)
        }

        val bytes = encrypted.readBytes()
        assertEquals(DocumentEnvelopeFormat.V2, cipher.formatVersion(encrypted))
        assertEquals(6 + 12 + 48 + 12 + 300 + 16, bytes.size)
        assertArrayEquals(plaintext, cipher.decryptBytes(encrypted))
    }

    @Test
    fun `encryptStreaming deletes the partial output and rethrows when the writer fails`() {
        val dir = tempDir("beamdocs-cipher-streaming-fail")
        val encrypted = dir.resolve("secure.bdpdf")
        val failure = IllegalStateException("writer failed")

        val thrown = runCatching {
            cipher.encryptStreaming(encrypted) { out ->
                out.write(sampleBytes(4096))
                throw failure
            }
        }.exceptionOrNull()

        assertSame(failure, thrown)
        assertFalse("no partial envelope may remain", encrypted.exists())
    }

    @Test
    fun `encryptStreaming leaves an existing file alone when the key fails before it is opened`() {
        val dir = tempDir("beamdocs-cipher-streaming-keyfail")
        val existing = dir.resolve("secure.bdpdf").also { it.writeBytes(sampleBytes(16)) }
        val failingKey = DocumentEnvelopeCipher(object : DocumentEncryptionKeyProvider {
            override fun getOrCreateKey(): SecretKey = throw IllegalStateException("key unavailable")
        })

        assertTrue(runCatching { failingKey.encryptStreaming(existing) { it.write(1) } }.isFailure)

        assertArrayEquals(sampleBytes(16), existing.readBytes())
    }

    @Test
    fun `encryptStreaming rethrows cancellation unchanged and leaves no output`() {
        val dir = tempDir("beamdocs-cipher-streaming-cancel")
        val encrypted = dir.resolve("secure.bdpdf")
        val cancellation = CancellationException("cancelled")

        val thrown = runCatching {
            cipher.encryptStreaming(encrypted) { out ->
                out.write(sampleBytes(64))
                throw cancellation
            }
        }.exceptionOrNull()

        assertSame(cancellation, thrown)
        assertFalse(encrypted.exists())
    }

    private fun tamperV2Byte(offset: Int) {
        val dir = tempDir("beamdocs-cipher-tamper-v2-$offset")
        val source = dir.resolve("source.pdf").also { it.writeBytes(sampleBytes(200)) }
        val encrypted = dir.resolve("secure.bdpdf").also { cipher.encryptV2(source, it) }

        val bytes = encrypted.readBytes()
        bytes[offset] = (bytes[offset] + 1).toByte()
        encrypted.writeBytes(bytes)

        cipher.decrypt(encrypted, dir.resolve("readable.pdf"))
    }

    private fun tempDir(name: String): File = Files.createTempDirectory(name).toFile()

    private fun sampleBytes(size: Int, seed: Int = 0): ByteArray = ByteArray(size) { (it + seed).toByte() }

    private object StaticKeyProvider : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> index.toByte() }, "AES")

        override fun getOrCreateKey(): SecretKey = key
    }
}
