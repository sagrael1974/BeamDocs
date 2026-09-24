package com.rafaelpaula.beamdocs.core.file

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.security.KeyStoreException
import java.security.SecureRandom
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

class EncryptedShareDisplayNameStoreTest {

    private val cacheDir = Files.createTempDirectory("beamdocs-share-names").toFile()
    private val directory = File(cacheDir, EncryptedShareDisplayNameStore.DIRECTORY)
    private var clock = START
    private val keys = SwitchableKeyProvider()
    private val store = newStore()

    @After
    fun tearDown() {
        cacheDir.deleteRecursively()
    }

    @Test
    fun `a new instance reads a name published by another`() {
        val token = publishedToken(NAME)

        val result = newStore().read(token, SHARED_URI)

        assertEquals(NAME, (result as ShareDisplayNameReadResult.Readable).displayName)
    }

    @Test
    fun `the token query and fragment do not change the uri binding`() {
        val token = publishedToken(NAME)

        val result = store.read(token, "$SHARED_URI?t=$token&displayName=other.pdf#frag")

        assertEquals(NAME, (result as ShareDisplayNameReadResult.Readable).displayName)
    }

    @Test
    fun `every publish mints a fresh token`() {
        assertNotEquals(publishedToken(NAME), publishedToken(NAME))
    }

    @Test
    fun `validity is createdAt inclusive and expiresAt exclusive`() {
        val published = store.publish(NAME, SHARED_URI) as ShareDisplayNamePublishResult.Published
        assertEquals(START + ShareDisplayNameStore.TTL_MILLIS, published.expiresAtMillis)

        clock = START
        assertTrue(store.read(published.token, SHARED_URI) is ShareDisplayNameReadResult.Readable)
        clock = START + ShareDisplayNameStore.TTL_MILLIS - 1
        assertTrue(store.read(published.token, SHARED_URI) is ShareDisplayNameReadResult.Readable)
        clock = START + ShareDisplayNameStore.TTL_MILLIS
        assertEquals(ShareDisplayNameReadResult.Expired, store.read(published.token, SHARED_URI))
    }

    @Test
    fun `a clock set back before createdAt yields no valid name`() {
        val token = publishedToken(NAME)
        clock = START - 1

        assertEquals(ShareDisplayNameReadResult.Expired, store.read(token, SHARED_URI))
    }

    @Test
    fun `a token presented with another uri is refused`() {
        val token = publishedToken(NAME)

        assertEquals(ShareDisplayNameReadResult.UriMismatch, store.read(token, OTHER_URI))
    }

    @Test
    fun `swapped entry files are refused`() {
        val first = publishedToken(NAME)
        val second = publishedToken("zweites.pdf")
        val firstFile = entryFile(first)
        val secondFile = entryFile(second)
        val firstBytes = firstFile.readBytes()
        firstFile.writeBytes(secondFile.readBytes())
        secondFile.writeBytes(firstBytes)

        assertEquals(ShareDisplayNameReadResult.Corrupt, store.read(first, SHARED_URI))
        assertEquals(ShareDisplayNameReadResult.Corrupt, store.read(second, SHARED_URI))
    }

    @Test
    fun `malformed tokens are refused before any file access`() {
        val token = publishedToken(NAME)
        val upper = token.uppercase()
        keys.reads.set(0)

        listOf(upper, token.dropLast(1), "../$token", "$token/", "", token + "0").forEach { bad ->
            assertEquals(ShareDisplayNameReadResult.Missing, store.read(bad, SHARED_URI))
        }
        assertEquals(0, keys.reads.get())
    }

    @Test
    fun `a missing entry is reported as missing`() {
        assertEquals(ShareDisplayNameReadResult.Missing, store.read("0".repeat(32), SHARED_URI))
    }

    @Test
    fun `tampered truncated and foreign entries are corrupt`() {
        val tampered = publishedToken(NAME)
        entryFile(tampered).let { file ->
            val bytes = file.readBytes()
            bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
            file.writeBytes(bytes)
        }
        val truncated = publishedToken(NAME)
        entryFile(truncated).let { file -> file.writeBytes(file.readBytes().copyOf(20)) }
        val foreign = publishedToken(NAME)
        entryFile(foreign).writeBytes("not an envelope".toByteArray())

        listOf(tampered, truncated, foreign).forEach { token ->
            assertEquals(ShareDisplayNameReadResult.Corrupt, store.read(token, SHARED_URI))
        }
    }

    @Test
    fun `an entry under another key is corrupt`() {
        val token = publishedToken(NAME)
        keys.key = SecretKeySpec(ByteArray(32) { 7 }, "AES")

        assertEquals(ShareDisplayNameReadResult.Corrupt, store.read(token, SHARED_URI))
    }

    @Test
    fun `an oversized entry is corrupt without being decrypted`() {
        val token = publishedToken(NAME)
        // A real envelope header, so only the size check keeps the key out of it.
        entryFile(token).let { file ->
            val padding = EncryptedShareDisplayNameStore.MAX_CIPHERTEXT_BYTES.toInt() + 1 - file.length().toInt()
            file.appendBytes(ByteArray(padding))
        }
        keys.reads.set(0)

        assertEquals(ShareDisplayNameReadResult.Corrupt, store.read(token, SHARED_URI))
        assertEquals(0, keys.reads.get())
    }

    @Test
    fun `an unavailable key is not corruption and keeps the entry`() {
        val token = publishedToken(NAME)
        keys.failure = KeyStoreException("keystore_locked")

        assertEquals(ShareDisplayNameReadResult.KeyUnavailable, store.read(token, SHARED_URI))
        assertTrue(entryFile(token).exists())

        keys.failure = null
        assertTrue(store.read(token, SHARED_URI) is ShareDisplayNameReadResult.Readable)
    }

    @Test
    fun `publish with an unavailable key writes nothing`() {
        keys.failure = KeyStoreException("keystore_locked")

        assertEquals(ShareDisplayNamePublishResult.KeyUnavailable, store.publish(NAME, SHARED_URI))
        assertTrue(directory.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `an interrupted write publishes no token and leaves no file`() {
        val failing = newStore(syncFile = { throw IOException("disk_full") })

        assertEquals(ShareDisplayNamePublishResult.Failed, failing.publish(NAME, SHARED_URI))
        assertTrue(directory.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `a raw title is rejected before anything is written`() {
        listOf("", "qa-a", "a/b.pdf", "a\u0000.pdf", "x".repeat(121) + ".pdf").forEach { name ->
            assertEquals(ShareDisplayNamePublishResult.Rejected, store.publish(name, SHARED_URI))
        }
        assertFalse(directory.exists())
    }

    @Test
    fun `no plaintext title or uri reaches the disk`() {
        val title = "Rechnung Müller Łódź 🧾.pdf"
        publishedToken(title)

        val onDisk = directory.walkTopDown().filter(File::isFile).toList()
        assertEquals(1, onDisk.size)
        onDisk.forEach { file ->
            val bytes = file.readBytes()
            listOf(Charsets.UTF_8, Charsets.UTF_16LE, Charsets.UTF_16BE).forEach { charset ->
                listOf("Rechnung", "Müller", "Łódź", "provider", "secure_document_read").forEach { needle ->
                    assertFalse(bytes.containsSequence(needle.toByteArray(charset)))
                }
            }
            assertFalse(file.name.contains("Rechnung"))
        }
    }

    @Test
    fun `live entries are never evicted to make room`() {
        val full = newStore(maxEntries = 2)
        val first = (full.publish(NAME, SHARED_URI) as ShareDisplayNamePublishResult.Published).token
        clock += 1
        val second = (full.publish(NAME, SHARED_URI) as ShareDisplayNamePublishResult.Published).token

        clock += EncryptedShareDisplayNameStore.SWEEP_THROTTLE_MILLIS
        assertEquals(ShareDisplayNamePublishResult.CapacityReached, full.publish(NAME, SHARED_URI))
        assertTrue(full.read(first, SHARED_URI) is ShareDisplayNameReadResult.Readable)
        assertTrue(full.read(second, SHARED_URI) is ShareDisplayNameReadResult.Readable)

        clock = START + ShareDisplayNameStore.TTL_MILLIS + 1
        assertTrue(full.publish(NAME, SHARED_URI) is ShareDisplayNamePublishResult.Published)
        assertFalse(entryFile(first).exists())
    }

    @Test
    fun `concurrent publishers share one limit across instances`() {
        val stores = listOf(newStore(maxEntries = 5), newStore(maxEntries = 5))
        val executor = Executors.newFixedThreadPool(8)
        val start = CountDownLatch(1)
        val published = AtomicInteger()
        try {
            val jobs = (0 until 32).map { index ->
                executor.submit {
                    start.await()
                    val result = stores[index % 2].publish(NAME, SHARED_URI)
                    if (result is ShareDisplayNamePublishResult.Published) published.incrementAndGet()
                }
            }
            start.countDown()
            jobs.forEach { it.get(30, TimeUnit.SECONDS) }
        } finally {
            executor.shutdownNow()
        }

        assertEquals(5, published.get())
        assertEquals(5, directory.list().orEmpty().count { it.endsWith(".bdname") })
    }

    @Test
    fun `the first write of a process sweeps expired entries and interrupted writes`() {
        val expired = publishedToken(NAME)
        clock = START + ShareDisplayNameStore.TTL_MILLIS - 30_000L
        val live = publishedToken(NAME)
        val interrupted = File(directory, "${"a".repeat(32)}.bdname.part").also { it.writeBytes(byteArrayOf(1)) }
        val foreign = File(directory, "keep.txt").also { it.writeBytes(byteArrayOf(1)) }

        // Thirty seconds after this process last swept: only a fresh process sweeps now.
        clock = START + ShareDisplayNameStore.TTL_MILLIS
        newStore(forgetProcessState = true).publish(NAME, SHARED_URI)

        assertFalse(entryFile(expired).exists())
        assertTrue(entryFile(live).exists())
        assertFalse(interrupted.exists())
        assertTrue(foreign.exists())
    }

    @Test
    fun `writes sweep at most once a minute`() {
        val expiring = publishedToken(NAME)
        val lastSweep = START + ShareDisplayNameStore.TTL_MILLIS - 10_000L
        clock = lastSweep
        publishedToken(NAME)

        clock = START + ShareDisplayNameStore.TTL_MILLIS
        store.publish(NAME, SHARED_URI)
        assertTrue(entryFile(expiring).exists())
        assertEquals(ShareDisplayNameReadResult.Expired, store.read(expiring, SHARED_URI))

        clock = lastSweep + EncryptedShareDisplayNameStore.SWEEP_THROTTLE_MILLIS
        store.publish(NAME, SHARED_URI)
        assertFalse(entryFile(expiring).exists())
    }

    @Test
    fun `maintenance sweep removes expired entries and keeps live ones`() {
        val expired = publishedToken(NAME)
        clock = START + ShareDisplayNameStore.TTL_MILLIS
        val live = publishedToken(NAME)
        clock += 1

        store.sweepExpired()

        assertFalse(entryFile(expired).exists())
        assertTrue(entryFile(live).exists())
    }

    @Test
    fun `entries dated far ahead of a clock set back are swept`() {
        val token = publishedToken(NAME)
        clock = START - ShareDisplayNameStore.TTL_MILLIS - 1

        store.sweepExpired()

        assertFalse(entryFile(token).exists())
    }

    @Test
    fun `discard removes only its own entry and ignores malformed tokens`() {
        val first = publishedToken(NAME)
        val second = publishedToken(NAME)

        store.discard(first)
        store.discard("../${second}")

        assertEquals(ShareDisplayNameReadResult.Missing, store.read(first, SHARED_URI))
        assertTrue(store.read(second, SHARED_URI) is ShareDisplayNameReadResult.Readable)
    }

    @Test
    fun `results never print the name or the token`() {
        val published = store.publish(NAME, SHARED_URI) as ShareDisplayNamePublishResult.Published
        val read = store.read(published.token, SHARED_URI)

        assertFalse(published.toString().contains(published.token))
        assertFalse(read.toString().contains("qa-a"))
    }

    private fun publishedToken(name: String): String =
        (store.publish(name, SHARED_URI) as ShareDisplayNamePublishResult.Published).token

    private fun entryFile(token: String) = File(directory, "$token.bdname")

    /**
     * [forgetProcessState] stands in for a new process: the per-directory lock and sweep schedule
     * live in memory, keyed by path, so a sibling path to the same directory starts fresh.
     */
    private fun newStore(
        syncFile: (File) -> Unit = {},
        maxEntries: Int = EncryptedShareDisplayNameStore.MAX_ENTRIES,
        forgetProcessState: Boolean = false
    ) = EncryptedShareDisplayNameStore(
        cacheDir = if (forgetProcessState) File(cacheDir, "../${cacheDir.name}") else cacheDir,
        cipher = DocumentEnvelopeCipher(keys),
        now = { clock },
        random = SecureRandom(),
        syncFile = syncFile,
        maxEntries = maxEntries
    )

    private fun ByteArray.containsSequence(needle: ByteArray): Boolean =
        (0..size - needle.size).any { start -> needle.indices.all { this[start + it] == needle[it] } }

    private class SwitchableKeyProvider : DocumentEncryptionKeyProvider {
        var key: SecretKey = SecretKeySpec(ByteArray(32) { index -> index.toByte() }, "AES")
        var failure: Exception? = null
        val reads = AtomicInteger()

        override fun getOrCreateKey(): SecretKey {
            reads.incrementAndGet()
            failure?.let { throw it }
            return key
        }
    }

    private companion object {
        const val START = 1_700_000_000_000L
        const val NAME = "qa-a.pdf"
        const val SHARED_URI = "content://com.rafaelpaula.beamdocs.provider/secure_document_read/abc.pdf"
        const val OTHER_URI = "content://com.rafaelpaula.beamdocs.provider/secure_document_read/def.pdf"
    }
}
