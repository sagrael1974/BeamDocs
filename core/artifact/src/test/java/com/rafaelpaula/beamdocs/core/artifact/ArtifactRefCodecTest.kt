package com.rafaelpaula.beamdocs.core.artifact

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtifactRefCodecTest {

    private val id = ArtifactId("3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d")

    @Test
    fun `every kind round trips`() {
        ArtifactKind.entries.forEach { kind ->
            val ref = kind.refOf(id)
            val decoded = ArtifactRefCodec.decode(ArtifactRefCodec.encode(ref))
            assertEquals(ArtifactRefDecodeResult.Decoded(ref), decoded)
        }
    }

    @Test
    fun `kind tokens are stable and distinct`() {
        assertEquals(
            listOf("dpdf", "dthumb", "dtext", "spdf"),
            ArtifactKind.entries.map(ArtifactKind::token)
        )
        assertEquals(ArtifactKind.entries.size, ArtifactKind.entries.map(ArtifactKind::token).toSet().size)
    }

    @Test
    fun `decode rejects a legacy locator without echoing it`() {
        val path = ArtifactRefCodec.decode("/data/user/0/app/files/docs/Invoice 2024.pdf")
        val uri = ArtifactRefCodec.decode("content://com.android.providers.media/Invoice")

        assertEquals(ArtifactRefDecodeResult.Rejected(ArtifactRefRejection.MALFORMED), path)
        assertEquals(ArtifactRefDecodeResult.Rejected(ArtifactRefRejection.UNKNOWN_KIND), uri)
        assertFalse(path.toString().contains("Invoice"))
        assertFalse(uri.toString().contains("Invoice"))
    }

    @Test
    fun `decode rejects empty and blank input`() {
        assertEquals(
            ArtifactRefDecodeResult.Rejected(ArtifactRefRejection.EMPTY),
            ArtifactRefCodec.decode(null)
        )
        assertEquals(
            ArtifactRefDecodeResult.Rejected(ArtifactRefRejection.EMPTY),
            ArtifactRefCodec.decode("")
        )
    }

    @Test
    fun `decode rejects malformed shapes`() {
        listOf(
            "dpdf",
            ":${id.value}",
            "dpdf:",
            "dpdf:${id.value}:extra"
        ).forEach { raw ->
            val result = ArtifactRefCodec.decode(raw)
            assertTrue(
                "expected rejection for shape ${raw.length} chars",
                result is ArtifactRefDecodeResult.Rejected
            )
        }
    }

    @Test
    fun `decode rejects a non canonical uuid`() {
        listOf(
            "dpdf:3F1A6B2C-9D4E-4A7B-8C1D-0E2F3A4B5C6D",
            "dpdf:3f1a6b2c9d4e4a7b8c1d0e2f3a4b5c6d",
            "dpdf:3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6"
        ).forEach { raw ->
            assertEquals(
                ArtifactRefDecodeResult.Rejected(ArtifactRefRejection.MALFORMED_ID),
                ArtifactRefCodec.decode(raw)
            )
        }
    }

    @Test
    fun `decode rejects a well formed ref of the wrong kind`() {
        val encoded = ArtifactRefCodec.encode(DocumentThumbnailRef(id))

        assertEquals(
            ArtifactRefDecodeResult.Rejected(ArtifactRefRejection.KIND_MISMATCH),
            ArtifactRefCodec.decode(encoded, expectedKind = ArtifactKind.DOCUMENT_PDF)
        )
        assertNull(ArtifactRefCodec.decodeOrNull(encoded, ArtifactKind.DOCUMENT_PDF))
        assertNotNull(ArtifactRefCodec.decodeOrNull(encoded, ArtifactKind.DOCUMENT_THUMBNAIL))
    }

    @Test
    fun `looksLikeRef separates ref columns from legacy paths`() {
        assertTrue(ArtifactRefCodec.looksLikeRef(ArtifactRefCodec.encode(StagedPdfRef(id))))
        assertFalse(ArtifactRefCodec.looksLikeRef("/data/user/0/app/files/staging/scan.pdf"))
        assertFalse(ArtifactRefCodec.looksLikeRef("content://com.android.providers.media/1"))
        assertFalse(ArtifactRefCodec.looksLikeRef(null))
    }

    @Test
    fun `isLegacyLocator is a non-blank value that is not shaped like a ref`() {
        assertTrue(ArtifactRefCodec.isLegacyLocator("/data/user/0/app/files/Documents/a.pdf"))
        assertTrue(ArtifactRefCodec.isLegacyLocator("file:///data/user/0/app/files/Thumbnails/a.jpg"))
        assertTrue(ArtifactRefCodec.isLegacyLocator("content://com.android.providers.media/1"))
        assertFalse(ArtifactRefCodec.isLegacyLocator(ArtifactRefCodec.encode(DocumentPdfRef(id))))
        // Shaped like a ref but not decodable: unreadable either way, so never a legacy path.
        assertFalse(ArtifactRefCodec.isLegacyLocator("dpdf:not-a-uuid"))
        assertFalse(ArtifactRefCodec.isLegacyLocator(null))
        assertFalse(ArtifactRefCodec.isLegacyLocator(""))
        assertFalse(ArtifactRefCodec.isLegacyLocator("   "))
    }

    @Test
    fun `identities are redacted in string form`() {
        assertFalse(id.toString().contains(id.value))
        assertFalse(DocumentPdfRef(id).toString().contains(id.value))
        assertEquals("DocumentPdfRef(redacted)", DocumentPdfRef(id).toString())
    }

    @Test
    fun `parseOrNull accepts only canonical identities`() {
        assertEquals(id, ArtifactId.parseOrNull(id.value))
        assertNull(ArtifactId.parseOrNull(null))
        assertNull(ArtifactId.parseOrNull("not-a-uuid"))
    }

    @Test
    fun `minted identities are canonical and distinct`() {
        val first = RandomArtifactIdFactory.newId()
        val second = RandomArtifactIdFactory.newId()

        assertTrue(ArtifactId.isCanonical(first.value))
        assertTrue(first != second)
    }
}
