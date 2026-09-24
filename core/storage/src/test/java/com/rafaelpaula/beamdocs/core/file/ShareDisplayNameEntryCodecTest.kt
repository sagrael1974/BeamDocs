package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom

class ShareDisplayNameEntryCodecTest {

    @Test
    fun `an entry survives encode and decode`() {
        val entry = entry(name = "Łódź Müller 🧾.pdf")

        val decoded = requireNotNull(ShareDisplayNameEntryCodec.decode(ShareDisplayNameEntryCodec.encode(entry)))

        assertEquals(entry.token, decoded.token)
        assertEquals(entry.displayName, decoded.displayName)
        assertEquals(entry.createdAtMillis, decoded.createdAtMillis)
        assertEquals(entry.expiresAtMillis, decoded.expiresAtMillis)
        assertArrayEquals(entry.baseUriSha256, decoded.baseUriSha256)
    }

    @Test
    fun `a longest name fits well under the ciphertext cap`() {
        val bytes = ShareDisplayNameEntryCodec.encode(entry(name = "Ł".repeat(116) + ".pdf"))

        assertTrue(bytes.size < EncryptedShareDisplayNameStore.MAX_CIPHERTEXT_BYTES / 4)
    }

    @Test
    fun `anything but one exact version-1 entry is refused`() {
        val valid = ShareDisplayNameEntryCodec.encode(entry())

        assertNull(ShareDisplayNameEntryCodec.decode(valid.copyOf(valid.size - 1)))
        assertNull(ShareDisplayNameEntryCodec.decode(valid + 0.toByte()))
        assertNull(ShareDisplayNameEntryCodec.decode(valid.copyOf().also { it[0] = 2 }))
        assertNull(ShareDisplayNameEntryCodec.decode(ByteArray(0)))
        // A lone continuation byte in place of the name's first byte is not UTF-8.
        assertNull(ShareDisplayNameEntryCodec.decode(valid.copyOf().also { it[valid.size - NAME.length] = 0x80.toByte() }))
    }

    @Test
    fun `a decoded name must still be a finished pdf name`() {
        val valid = ShareDisplayNameEntryCodec.encode(entry())
        val slashed = valid.copyOf().also { it[valid.size - NAME.length] = '/'.code.toByte() }

        assertNull(ShareDisplayNameEntryCodec.decode(slashed))
    }

    @Test
    fun `tokens are 32 lowercase hex characters and round trip through bytes`() {
        val token = ShareDisplayNameToken.generate(SecureRandom())

        assertTrue(Regex("[0-9a-f]{32}").matches(token))
        assertEquals(token, ShareDisplayNameToken.fromBytes(requireNotNull(ShareDisplayNameToken.toBytes(token))))
        assertFalse(ShareDisplayNameToken.isValid(token.uppercase()))
        assertNull(ShareDisplayNameToken.toBytes("../" + token.drop(3)))
    }

    @Test
    fun `the base uri drops query and fragment only`() {
        val base = "content://com.rafaelpaula.beamdocs.provider/secure_document_read/a%3Fb.pdf"

        assertEquals(base, ShareBaseUri.of("$base?t=abc&displayName=x.pdf#frag"))
        assertEquals(base, ShareBaseUri.of("$base#frag"))
        assertEquals(base, ShareBaseUri.of(base))
        assertArrayEquals(ShareBaseUri.sha256(base), ShareBaseUri.sha256("$base?t=1"))
    }

    @Test
    fun `entries print no name`() {
        assertFalse(entry().toString().contains("qa-a"))
    }

    private fun entry(name: String = NAME) = ShareDisplayNameEntry(
        token = "0123456789abcdef0123456789abcdef",
        displayName = name,
        createdAtMillis = 1_700_000_000_000L,
        expiresAtMillis = 1_700_000_000_000L + ShareDisplayNameStore.TTL_MILLIS,
        baseUriSha256 = ShareBaseUri.sha256("content://provider/secure_document_read/a.pdf")
    )

    private companion object {
        const val NAME = "qa-a.pdf"
    }
}
