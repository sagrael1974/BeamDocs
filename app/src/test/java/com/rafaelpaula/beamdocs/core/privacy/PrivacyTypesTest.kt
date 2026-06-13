package com.rafaelpaula.beamdocs.core.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyTypesTest {
    @Test
    fun `privacy safe string redacts default string representation`() {
        val value = PrivacySafeString.safe("scan_start_failed")

        assertEquals("scan_start_failed", value.asLogValue())
        assertEquals("[redacted]", value.toString())
    }

    @Test
    fun `unsafe metadata values are redacted before logging`() {
        val metadata = PrivacyMetadata.fromAllowlistedStrings(
            mapOf(
                "reason" to "ocr_failed",
                "rawUri" to "content://provider/private-document.pdf",
                "bad-key" to "safe"
            )
        )

        val log = metadata.asLogString()

        assertTrue(log.contains("reason=ocr_failed"))
        assertTrue(log.contains("rawUri=[redacted]"))
        assertFalse(log.contains("content://provider/private-document.pdf"))
        assertFalse(log.contains("bad-key"))
        assertEquals("[privacy-metadata]", metadata.toString())
    }

    @Test
    fun `safe error code rejects raw or message shaped values`() {
        assertEquals("scan_start_failed", SafeErrorCode.fromReasonCode("scan_start_failed").value)
        assertEquals(SafeErrorCode.UNKNOWN, SafeErrorCode.fromReasonCode("Failed /storage/emulated/0/doc.pdf"))
        assertThrows(IllegalArgumentException::class.java) {
            SafeErrorCode.of("Failed /storage/emulated/0/doc.pdf")
        }
    }

    @Test
    fun `document ref never exposes raw id through toString`() {
        val documentRef = DocumentRef.fromId(42L)

        assertEquals("present", documentRef.asMetadataValue().asLogValue())
        assertEquals("[document-ref]", documentRef.toString())
    }
}
