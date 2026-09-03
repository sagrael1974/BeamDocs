package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class ReadablePdfMaterializeTimingTest {

    @Test
    fun `secure pdf materialize timing metadata avoids raw source values`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val sensitiveToken = "PrivateTitleOcrContent"
        val source = root.resolve("$sensitiveToken.pdf").also { it.writeBytes(byteArrayOf(7, 8, 9, 10)) }
        val metadata = readablePdfMaterializeTimingMetadata(
            durationMs = 12L,
            purpose = ReadablePdfPurpose.POST_SCAN_PREVIEW,
            status = "seeded",
            encrypted = true,
            fileSizeBytes = source.length(),
            pageCount = 2
        ).asLogString()

        assertTrue(metadata.contains("durationMs=12"))
        assertTrue(metadata.contains("purpose=post_scan_preview"))
        assertTrue(metadata.contains("status=seeded"))
        assertTrue(metadata.contains("fileSizeBucket=lt_64kb"))
        assertTrue(metadata.contains("pageCount=2"))
        assertFalse(metadata.contains(root.absolutePath))
        assertFalse(metadata.contains(source.name))
        assertFalse(metadata.contains(sensitiveToken))
        assertFalse(metadata.contains("content://"))
    }

    @Test
    fun `file size is reported only as a bucket, at every boundary`() {
        // The buckets are the whole privacy argument for logging a size at all: each one has to
        // cover a range wide enough that it cannot identify a document.
        assertEquals("unknown", bucketFor(null))
        assertEquals("0b", bucketFor(0L))
        assertEquals("lt_64kb", bucketFor(64L * 1024L - 1L))
        assertEquals("64kb_1mb", bucketFor(64L * 1024L))
        assertEquals("64kb_1mb", bucketFor(1024L * 1024L - 1L))
        assertEquals("1mb_10mb", bucketFor(1024L * 1024L))
        assertEquals("10mb_50mb", bucketFor(10L * 1024L * 1024L))
        assertEquals("50mb_plus", bucketFor(50L * 1024L * 1024L))
    }

    private fun bucketFor(sizeBytes: Long?): String {
        val logged = readablePdfMaterializeTimingMetadata(
            durationMs = 1L,
            purpose = ReadablePdfPurpose.POST_SCAN_PREVIEW,
            status = "decrypted",
            encrypted = true,
            fileSizeBytes = sizeBytes,
            pageCount = null
        ).asLogString()
        return logged.substringAfter("fileSizeBucket=").substringBefore(",").substringBefore(" ").trim()
    }
}
