package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class EncryptedDocumentPayloadStoreTest {
    @get:Rule val directory = TemporaryFolder()
    private val storage = mock<SecureDocumentStore>()
    private val cipher = DocumentEnvelopeCipher(object : DocumentEncryptionKeyProvider {
        override fun getOrCreateKey(): SecretKey = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")
    })
    private val subject = EncryptedDocumentPayloadStore(storage, cipher)

    @Test fun `roundtrip is encrypted without plaintext files or overwriting committed bytes`() {
        val file = target()
        val bytes = "sensitive field content".toByteArray()
        assertTrue(subject.write(KEY, bytes))
        assertTrue(cipher.isEncrypted(file))
        assertArrayEquals(bytes, subject.read(KEY))
        assertFalse(file.readText(Charsets.ISO_8859_1).contains("sensitive"))
        assertFalse(subject.write(KEY, "replacement".toByteArray()))
        assertArrayEquals(bytes, subject.read(KEY))
        assertEquals(listOf(file), directory.root.listFiles()!!.toList())
    }

    @Test fun `missing plaintext malformed and tampered artifacts fail closed`() {
        val file = target()
        assertNull(subject.read(KEY))
        file.writeText("legacy inline payload")
        assertNull(subject.read(KEY))
        file.delete()
        assertTrue(subject.write(KEY, byteArrayOf(1, 2, 3)))
        val encrypted = file.readBytes()
        file.writeBytes(encrypted.apply { this[lastIndex] = (this[lastIndex].toInt() xor 1).toByte() })
        assertNull(subject.read(KEY))
        file.writeBytes(encrypted.copyOf(10))
        assertNull(subject.read(KEY))
        assertEquals(listOf(file), directory.root.listFiles()!!.toList())
    }

    @Test fun `bounds and unresolved keys reject writes and oversized reads`() {
        val file = target()
        assertFalse(subject.write(KEY, byteArrayOf()))
        assertFalse(subject.write(KEY, ByteArray(EncryptedDocumentPayloadStore.MAX_BYTES + 1)))
        assertFalse(subject.write("unknown", byteArrayOf(1)))
        file.writeBytes(ByteArray(EncryptedDocumentPayloadStore.MAX_BYTES + 257))
        assertNull(subject.read(KEY))
    }

    @Test fun `signature snapshots use the image kind and their own bound`() {
        val snapshot = File(directory.root, "signature.bdthumb").also {
            whenever(storage.artifactPath(KEY, ArtifactKind.DOCUMENT_THUMBNAIL)).thenReturn(it.absolutePath)
        }
        val kind = EncryptedPayloadKind.SIGNATURE_SNAPSHOT
        val png = ByteArray(EncryptedDocumentPayloadStore.MAX_BYTES * 4) { it.toByte() }
        assertTrue(subject.write(KEY, kind, png))
        assertTrue(cipher.isEncrypted(snapshot))
        assertArrayEquals(png, subject.read(KEY, kind))
        // The editing kind resolves its own storage location and never reads the image.
        assertNull(subject.read(KEY))
        snapshot.delete()
        assertFalse(subject.write(KEY, kind, ByteArray(kind.maxBytes + 1)))
        assertFalse(snapshot.exists())
    }

    @Test fun `encryption failure removes staging and never publishes a file`() {
        val file = target()
        val brokenCipher = DocumentEnvelopeCipher(object : DocumentEncryptionKeyProvider {
            override fun getOrCreateKey(): SecretKey = error("key unavailable")
        })
        assertFalse(EncryptedDocumentPayloadStore(storage, brokenCipher).write(KEY, byteArrayOf(1)))
        assertFalse(file.exists())
        assertTrue(directory.root.listFiles()!!.isEmpty())
    }

    @Test fun `concurrent writers publish exactly one immutable payload for a reserved key`() {
        target()
        val executor = Executors.newFixedThreadPool(8)
        val ready = CountDownLatch(8)
        val start = CountDownLatch(1)
        try {
            val writers = (1..8).map { value -> executor.submit<Pair<Int, Boolean>> {
                ready.countDown()
                check(start.await(5, TimeUnit.SECONDS))
                value to subject.write(KEY, byteArrayOf(value.toByte()))
            } }
            assertTrue(ready.await(5, TimeUnit.SECONDS))
            start.countDown()
            val results = writers.map { it.get(5, TimeUnit.SECONDS) }
            val winner = results.single { it.second }.first
            assertArrayEquals(byteArrayOf(winner.toByte()), subject.read(KEY))
            assertEquals(1, directory.root.listFiles()!!.size)
        } finally {
            start.countDown()
            executor.shutdownNow()
        }
    }

    private fun target(): File = File(directory.root, "payload.bdtxt").also {
        whenever(storage.artifactPath(KEY, ArtifactKind.DOCUMENT_TEXT_ARTIFACT)).thenReturn(it.absolutePath)
    }

    private companion object { const val KEY = "opaque-registry-key" }
}
