package com.rafaelpaula.beamdocs.backup.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

/** DQ10 group C (BK2c): the optional `savedSignature` field of workspace payload v3. */
class BdbakSavedSignatureCodecTest {

    @Test
    fun aSavedSignatureRoundTripsThroughTheWorkspaceEntry() {
        val payload = BdbakWorkspacePayload(savedSignature = BdbakSavedSignaturePng(testPng()))

        val decoded = BdbakWorkspacePayloadCodec.decode(BdbakWorkspacePayloadCodec.encode(payload))

        assertEquals(payload, decoded)
    }

    @Test
    fun noSignatureWritesNoFieldAndAnAbsentFieldMeansNone() {
        val bytes = BdbakWorkspacePayloadCodec.encode(BdbakWorkspacePayload())

        assertFalse(bytes.decodeToString().contains("savedSignature"))
        assertNull(requireNotNull(BdbakWorkspacePayloadCodec.decode(bytes)).savedSignature)
        assertNull(requireNotNull(decodeWithField("null")).savedSignature)
    }

    @Test
    fun aMalformedFieldFailsTheWholePayload() {
        listOf(
            "\"%%% not base64\"",
            "12",
            "{}",
            quoted("PNG?".toByteArray()),
            quoted(ByteArray(BdbakFormatLimits.MAX_SAVED_SIGNATURE_BYTES + 1)),
            quoted(testPng().copyOf(20)),
            quoted(testPng(width = BdbakFormatLimits.MAX_SAVED_SIGNATURE_SIDE_PX + 1)),
            quoted(testPng(width = 0))
        ).forEach { field -> assertNull(field.take(24), decodeWithField(field)) }
    }

    @Test
    fun theSharedCapAcceptsEveryShapeExportCanWrite() {
        assertTrue(BdbakSavedSignatureShape.accepts(testPng(width = BdbakFormatLimits.MAX_SAVED_SIGNATURE_SIDE_PX, height = 1)))
        val atCap = testPng().copyOf(BdbakFormatLimits.MAX_SAVED_SIGNATURE_BYTES)
        assertTrue("the cap itself is inside", BdbakSavedSignatureShape.accepts(atCap))
        assertNotNull(decodeWithField(quoted(atCap)))
    }

    @Test
    fun theBytesNeverReachToString() {
        val payload = BdbakWorkspacePayload(savedSignature = BdbakSavedSignaturePng(testPng()))
        val base64 = Base64.getEncoder().encodeToString(testPng())

        assertFalse(payload.toString().contains(base64.take(12)))
        assertTrue(payload.toString().contains("redacted"))
    }

    private fun quoted(bytes: ByteArray) = "\"${Base64.getEncoder().encodeToString(bytes)}\""

    private fun decodeWithField(field: String): BdbakWorkspacePayload? {
        val json = BdbakWorkspacePayloadCodec.encode(BdbakWorkspacePayload()).decodeToString()
        return BdbakWorkspacePayloadCodec.decode((json.dropLast(1) + ",\"savedSignature\":$field}").toByteArray())
    }
}
