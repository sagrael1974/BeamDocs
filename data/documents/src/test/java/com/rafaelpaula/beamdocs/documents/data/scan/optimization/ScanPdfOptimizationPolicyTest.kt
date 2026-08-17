package com.rafaelpaula.beamdocs.documents.data.scan.optimization

import java.io.File
import java.io.RandomAccessFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanPdfOptimizationPolicyTest {

    @Test
    fun `disabled policy never attempts optimization`() {
        val policy = ScanPdfOptimizationPolicy(enabled = false)

        val decision = policy.shouldAttempt(fileWithSize("scan.pdf", sizeBytes = 10_000_000), pageCount = 2)

        assertEquals(
            ScanPdfOptimizationDecision.Skip(ScanPdfOptimizationSkipReason.Disabled),
            decision
        )
    }

    @Test
    fun `policy attempts only large scanned pdf candidates`() {
        val policy = ScanPdfOptimizationPolicy(enabled = true)

        val decision = policy.shouldAttempt(fileWithSize("scan.pdf", sizeBytes = 5_000_000), pageCount = 2)

        assertEquals(ScanPdfOptimizationDecision.Attempt, decision)
    }

    @Test
    fun `policy skips already optimized input to avoid recompression loop`() {
        val policy = ScanPdfOptimizationPolicy(enabled = true)

        val decision = policy.shouldAttempt(fileWithSize("scan_optimized.pdf", sizeBytes = 5_000_000), pageCount = 2)

        assertEquals(
            ScanPdfOptimizationDecision.Skip(ScanPdfOptimizationSkipReason.AlreadyOptimized),
            decision
        )
    }

    @Test
    fun `render size respects max pixel budget`() {
        val policy = ScanPdfOptimizationPolicy(
            enabled = true,
            targetWidthPx = 1_700,
            maxPixelsPerPage = 2_000_000
        )

        val size = policy.renderSizeForPage(pageWidth = 1_000, pageHeight = 2_000)

        assertTrue(size != null)
        assertTrue(size!!.pixels <= 2_000_000)
    }

    private fun fileWithSize(name: String, sizeBytes: Long): File {
        val file = File("build/test-scan-pdf-optimization-policy/$name")
        file.parentFile?.mkdirs()
        RandomAccessFile(file, "rw").use { it.setLength(sizeBytes) }
        return file
    }
}
