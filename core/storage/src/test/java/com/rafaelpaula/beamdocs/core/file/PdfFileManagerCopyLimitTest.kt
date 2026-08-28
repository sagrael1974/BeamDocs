package com.rafaelpaula.beamdocs.core.file

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PdfFileManagerCopyLimitTest {

    @Test
    fun `copies a stream exactly at the allowed size`() {
        val input = byteArrayOf(1, 2, 3, 4)
        val output = ByteArrayOutputStream()

        val copied = ByteArrayInputStream(input).copyToWithinLimit(output, maxBytes = input.size.toLong())

        assertEquals(input.size.toLong(), copied)
        assertArrayEquals(input, output.toByteArray())
    }

    @Test
    fun `rejects an unknown-size stream once it exceeds the limit`() {
        val output = ByteArrayOutputStream()

        assertThrows(PdfFileSizeLimitExceededException::class.java) {
            ByteArrayInputStream(byteArrayOf(1, 2, 3, 4)).copyToWithinLimit(output, maxBytes = 3)
        }

        assertArrayEquals(byteArrayOf(), output.toByteArray())
    }
}
