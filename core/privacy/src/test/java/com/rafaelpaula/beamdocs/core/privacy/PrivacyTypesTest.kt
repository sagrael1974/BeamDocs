package com.rafaelpaula.beamdocs.core.privacy

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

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
    fun `typed metadata rejects unsafe keys instead of dropping them silently`() {
        assertThrows(IllegalArgumentException::class.java) {
            PrivacyMetadata.of("raw-uri" to PrivacySafeString.safe("present"))
        }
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

    @Test
    fun `operational uri keeps raw uri only behind explicit operation methods`() {
        val rawUri = "content://provider/private/document.pdf"
        val uri = mock<Uri> {
            on { scheme }.thenReturn("content")
        }
        whenever(uri.toString()).thenReturn(rawUri)

        val operationalUri = OperationalUri.from(uri)

        assertSame(uri, operationalUri.unwrapForOperation())
        assertEquals(rawUri, operationalUri.rawPersistablePermissionTokenForSafGrant())
        assertEquals("uri:content", operationalUri.redacted().asLogValue())
        assertEquals("uri:content", operationalUri.toString())
        assertFalse(operationalUri.toString().contains(rawUri))
    }

    @Test
    fun `persisted saf permission token redacts default string representation`() {
        val rawUri = "content://provider/private/backup-folder"
        val token = PersistedSafPermissionToken.fromRawToken(rawUri)

        requireNotNull(token)
        assertEquals(rawUri, token.rawForPermissionRelease())
        assertEquals("uri:content", token.toString())
        assertFalse(token.toString().contains(rawUri))
    }
}
