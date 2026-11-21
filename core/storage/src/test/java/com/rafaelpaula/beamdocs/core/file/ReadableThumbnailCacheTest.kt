package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

class ReadableThumbnailCacheTest {

    private val root = Files.createTempDirectory("beamdocs-thumbnail-cache").toFile()
    private val cacheDir = File(root, "cache").also { it.mkdirs() }
    private val cipher = DocumentEnvelopeCipher(StaticKeyProvider)
    private var nowMillis = 1_000_000L
    private val monotonic = TestTimeSource()
    private val cache = ReadableThumbnailCache(
        cacheDir = cacheDir,
        cipher = cipher,
        privacyLogger = PrivacyLogger(),
        ttlMillis = TTL_MILLIS,
        cleanupThrottleMillis = THROTTLE_MILLIS,
        now = { nowMillis },
        monotonic = monotonic
    )

    @Test
    fun `decrypts once and reuses the readable copy`() {
        val secure = encryptedThumbnail()

        val first = cache.readablePath(secure.absolutePath)
        val firstBytes = File(first).readBytes()
        val second = cache.readablePath(secure.absolutePath)

        assertEquals(first, second)
        assertEquals(1, readableDir().listFiles().orEmpty().size)
        assertArrayEqualsBytes(THUMBNAIL_BYTES, firstBytes)
    }

    @Test
    fun `leaves a plaintext thumbnail where it is`() {
        val plain = File(root, "plain.jpg").also { it.writeBytes(THUMBNAIL_BYTES) }

        assertEquals(plain.absolutePath, cache.readablePath(plain.absolutePath))
        assertFalse(readableDir().exists() && readableDir().listFiles().orEmpty().isNotEmpty())
    }

    @Test
    fun `a read inside the throttle window does not sweep`() {
        // The first read stamps the window; the second falls inside it. Without the throttle every
        // frame of a scrolling grid would list the cache directory.
        cache.readablePath(encryptedThumbnail().absolutePath)
        val expired = expiredJunkFile()

        monotonic += (THROTTLE_MILLIS - 1).milliseconds
        cache.readablePath(encryptedThumbnail("second").absolutePath)

        assertTrue(expired.exists())
    }

    @Test
    fun `a read after the throttle window sweeps expired copies`() {
        cache.readablePath(encryptedThumbnail().absolutePath)
        val expired = expiredJunkFile()

        monotonic += THROTTLE_MILLIS.milliseconds
        cache.readablePath(encryptedThumbnail("second").absolutePath)

        assertFalse(expired.exists())
    }

    @Test
    fun `the first read after start sweeps at once`() {
        val expired = expiredJunkFile()

        cache.readablePath(encryptedThumbnail().absolutePath)

        assertFalse("the throttle has no mark before the first sweep", expired.exists())
    }

    @Test
    fun `the throttle runs on the monotonic source, not the wall clock`() {
        cache.readablePath(encryptedThumbnail().absolutePath)
        val expired = expiredJunkFile()

        // The device clock jumps forward past the window; no monotonic time passed.
        nowMillis += THROTTLE_MILLIS * 10
        expired.setLastModified(nowMillis - TTL_MILLIS - 1)
        cache.readablePath(encryptedThumbnail("second").absolutePath)

        assertTrue(expired.exists())
    }

    @Test
    fun `file age is read from the wall clock`() {
        val expired = expiredJunkFile()
        val young = File(readableDir(), "young-junk.jpg").also { file ->
            file.writeBytes(byteArrayOf(9))
            file.setLastModified(nowMillis - TTL_MILLIS + 1_000L)
        }

        cache.cleanupExpired()

        assertFalse(expired.exists())
        assertTrue(young.exists())
    }

    @Test
    fun `cleanupExpired sweeps immediately and restarts the window`() {
        val expired = expiredJunkFile()

        cache.cleanupExpired()

        assertFalse(expired.exists())
        val second = expiredJunkFile()
        cache.readablePath(encryptedThumbnail().absolutePath)
        assertTrue("cleanupExpired must restart the throttle window", second.exists())
    }

    @Test
    fun `forgetDeletedArtifact removes the readable copy`() {
        val secure = encryptedThumbnail()
        val readable = File(cache.readablePath(secure.absolutePath))

        cache.forgetDeletedArtifact(secure)

        assertFalse(readable.exists())
    }

    @Test
    fun `an unreadable source falls back to the original path`() {
        val corrupt = File(root, "corrupt.bdthumb").also {
            it.writeBytes(encryptedThumbnail("victim").readBytes().copyOf(8))
        }

        assertEquals(corrupt.absolutePath, cache.readablePath(corrupt.absolutePath))
    }

    private fun readableDir() = File(cacheDir, "SecureThumbnailRead")

    private fun expiredJunkFile(): File =
        File(readableDir().also { it.mkdirs() }, "expired-junk.jpg").also { file ->
            file.writeBytes(byteArrayOf(9))
            file.setLastModified(nowMillis - TTL_MILLIS - 1)
        }

    private fun encryptedThumbnail(name: String = "thumb"): File {
        val plain = File(root, "$name-plain.jpg").also { it.writeBytes(THUMBNAIL_BYTES) }
        return File(root, "$name.bdthumb").also { cipher.encrypt(plain, it) }
    }

    private fun assertArrayEqualsBytes(expected: ByteArray, actual: ByteArray) {
        assertEquals(expected.toList(), actual.toList())
    }

    private object StaticKeyProvider : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> index.toByte() }, "AES")

        override fun getOrCreateKey(): SecretKey = key
    }

    private companion object {
        const val TTL_MILLIS = 10 * 60 * 1000L
        const val THROTTLE_MILLIS = 30 * 1000L
        val THUMBNAIL_BYTES = byteArrayOf(1, 3, 5, 7)
    }
}
