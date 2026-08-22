package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.core.ocr.NativePdfTextPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativePdfTextPolicyTest {

    @Test
    fun `accepts meaningful digital pdf text`() {
        val pageText = """
            Invoice FV/123/2026
            Seller ACME Energy GmbH
            Invoice date 14.05.2026
            Total due 123,45 EUR
            Bank transfer reference 123456
        """.trimIndent()

        assertTrue(NativePdfTextPolicy.isUsable(listOf(pageText)))
    }

    @Test
    fun `rejects very short native text so OCR can run`() {
        assertFalse(NativePdfTextPolicy.isUsable(listOf("Invoice")))
    }

    @Test
    fun `rejects mixed documents when a page has no text layer`() {
        val firstPage = """
            Insurance policy
            InterRisk policy number 892179
            Valid from 2021-08-24
            Premium total 451,20 PLN
        """.trimIndent()

        assertFalse(NativePdfTextPolicy.isUsable(listOf(firstPage, "")))
    }
}
