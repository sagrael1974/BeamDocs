package com.rafaelpaula.beamdocs.signatures.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SignatureFieldScanPolicyTest {
    @Test
    fun `zero pages scans nothing`() {
        assertEquals(emptyList<Int>(), SignatureFieldScanPolicy.pagesToScan(0))
    }

    @Test
    fun `single page scans page zero`() {
        assertEquals(listOf(0), SignatureFieldScanPolicy.pagesToScan(1))
    }

    @Test
    fun `three pages scans every page last-first`() {
        assertEquals(listOf(2, 1, 0), SignatureFieldScanPolicy.pagesToScan(3))
    }

    @Test
    fun `four pages scans the last three last-first`() {
        assertEquals(listOf(3, 2, 1), SignatureFieldScanPolicy.pagesToScan(4))
    }

    @Test
    fun `thirty pages scans the last three last-first`() {
        assertEquals(listOf(29, 28, 27), SignatureFieldScanPolicy.pagesToScan(30))
    }

    @Test
    fun `never scans more than the budget`() {
        for (pageCount in 1..200) {
            assertTrue(SignatureFieldScanPolicy.pagesToScan(pageCount).size <= SignatureFieldScanPolicy.MAX_SCAN_PAGES)
        }
    }
}
