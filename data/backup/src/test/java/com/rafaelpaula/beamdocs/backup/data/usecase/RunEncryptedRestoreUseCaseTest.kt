package com.rafaelpaula.beamdocs.backup.data.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Test
import java.io.InputStream

class RunEncryptedRestoreUseCaseTest {
    @Test
    fun readBdbakArchiveBytes_stopsWhenUnknownSizeStreamExceedsLimit() {
        val input = CountingInputStream(bytesToServe = 5)

        val result = input.readBdbakArchiveBytes(maxBytes = 3)

        assertEquals(ArchiveReadResult.TooLarge, result)
        assertEquals(4, input.bytesRead)
    }

    @Test
    fun readBdbakArchiveBytes_returnsBytesWithinLimit() {
        val input = CountingInputStream(bytesToServe = 3)

        val result = input.readBdbakArchiveBytes(maxBytes = 3)

        val success = result as ArchiveReadResult.Success
        assertArrayEquals(byteArrayOf(1, 1, 1), success.bytes)
        assertEquals(3, input.bytesRead)
    }

    private class CountingInputStream(
        private val bytesToServe: Int
    ) : InputStream() {
        var bytesRead: Int = 0
            private set

        override fun read(): Int {
            if (bytesRead >= bytesToServe) return -1
            bytesRead += 1
            return 1
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (bytesRead >= bytesToServe) return -1
            buffer[offset] = 1
            bytesRead += 1
            return 1
        }
    }
}
