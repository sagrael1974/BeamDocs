package com.rafaelpaula.beamdocs.core.file

import android.os.Debug
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.MessageDigest
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Isolated synthetic storage measurement; never opens the user's app database or documents. */
@RunWith(AndroidJUnit4::class)
class DocumentEnvelopeLargeFileInstrumentedTest {
    @Test
    fun largeEnvelopeRoundTrip() {
        val sizeMb = InstrumentationRegistry.getArguments().getString("sizeMb")?.toInt() ?: 4
        require(sizeMb in 1..50)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.cacheDir, "large-envelope-${System.nanoTime()}").also { it.mkdirs() }
        try {
            val source = File(directory, "synthetic.bin")
            val chunk = ByteArray(256 * 1024) { (it % 251).toByte() }
            source.outputStream().use { output -> repeat(sizeMb * 4) { output.write(chunk) } }
            val cipher = DocumentEnvelopeCipher(object : DocumentEncryptionKeyProvider {
                override fun getOrCreateKey(): SecretKey = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")
            })
            val encrypted = File(directory, "encrypted.bdpdf")
            cipher.encrypt(source, encrypted)
            val allocatedBefore = Debug.getRuntimeStat("art.gc.bytes-allocated").toLong()
            val started = SystemClock.elapsedRealtime()
            val readable = File(directory, "readable.bin")
            cipher.decrypt(encrypted, readable)
            val elapsed = SystemClock.elapsedRealtime() - started
            val allocated = Debug.getRuntimeStat("art.gc.bytes-allocated").toLong() - allocatedBefore
            Log.i("EnvelopeMeasurement", "sizeMb=$sizeMb decryptMs=$elapsed allocatedBytes=$allocated")
            assertArrayEquals(digest(source), digest(readable))
            assertTrue("Decryption allocation must scale with payload", allocated < sizeMb * 1024L * 1024L * 20)
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun digest(file: File): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(256 * 1024)
            var count = input.read(buffer)
            while (count >= 0) {
                digest.update(buffer, 0, count)
                count = input.read(buffer)
            }
        }
        return digest.digest()
    }
}
