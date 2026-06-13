package com.rafaelpaula.beamdocs.backup.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BdbakArchiveCodecTest {
    @Test
    fun buildAndParse_roundTripsHeaderAndRestoreSafeManifest() {
        val archive = BdbakArchiveCodec.build(
            header = header(),
            manifest = manifest(
                entries = listOf(
                    BdbakManifestEntry(
                        ref = "doc_7_pdf",
                        kind = "document_pdf",
                        byteSize = 123L,
                        createdAt = 900L,
                        folderRef = "folder_3"
                    )
                )
            )
        )

        val parsed = BdbakArchiveCodec.parse(archive) as BdbakParseResult.Success

        assertEquals("PBKDF2_HMAC_SHA256", parsed.header.kdfAlgorithm)
        assertEquals(1, parsed.manifest.entries.size)
        assertEquals("doc_7_pdf", parsed.manifest.entries.single().ref)
        assertTrue(parsed.headerAad.isNotEmpty())
        val archiveText = archive.decodeToString()
        assertFalse(archiveText.contains("/data/user/0"))
        assertFalse(archiveText.contains("content://"))
        assertFalse(archiveText.contains("raw OCR"))
    }

    @Test
    fun parse_rejectsWrongMagic() {
        val invalid = "not-a-bdbak".toByteArray()

        assertEquals(
            BdbakParseResult.Invalid(BdbakFormatError.BAD_MAGIC),
            BdbakArchiveCodec.parse(invalid)
        )
    }

    @Test
    fun parse_rejectsManifestOverLimitBeforeParsingPayload() {
        val archive = BdbakArchiveCodec.build(header(), manifest())
        val tampered = archive.copyOf()
        val manifestLengthOffset = BDBAK_MAGIC_SIZE + Int.SIZE_BYTES + headerJsonLength(archive)
        writeInt(
            bytes = tampered,
            offset = manifestLengthOffset,
            value = BdbakFormatLimits.MAX_MANIFEST_BYTES + 1
        )

        assertEquals(
            BdbakParseResult.Invalid(BdbakFormatError.MANIFEST_TOO_LARGE),
            BdbakArchiveCodec.parse(tampered)
        )
    }

    @Test
    fun build_rejectsTooManyEntries() {
        val entries = List(BdbakFormatLimits.MAX_ENTRY_COUNT + 1) { index ->
            BdbakManifestEntry(
                ref = "doc_$index",
                kind = "document_pdf",
                byteSize = 1L,
                createdAt = 100L
            )
        }

        val error = runCatching {
            BdbakArchiveCodec.build(header(), manifest(entries))
        }.exceptionOrNull()

        assertEquals(BdbakFormatError.TOO_MANY_ENTRIES.name, error?.message)
    }

    @Test
    fun build_rejectsEntryOverSizeLimit() {
        val entry = BdbakManifestEntry(
            ref = "doc_7_pdf",
            kind = "document_pdf",
            byteSize = BdbakFormatLimits.MAX_ENTRY_BYTES + 1,
            createdAt = 100L
        )

        val error = runCatching {
            BdbakArchiveCodec.build(header(), manifest(listOf(entry)))
        }.exceptionOrNull()

        assertEquals(BdbakFormatError.ENTRY_TOO_LARGE.name, error?.message)
    }

    @Test
    fun build_rejectsLongRefs() {
        val entry = BdbakManifestEntry(
            ref = "x".repeat(BdbakFormatLimits.MAX_REF_LENGTH + 1),
            kind = "document_pdf",
            byteSize = 1L,
            createdAt = 100L
        )

        val error = runCatching {
            BdbakArchiveCodec.build(header(), manifest(listOf(entry)))
        }.exceptionOrNull()

        assertEquals(BdbakFormatError.REF_TOO_LONG.name, error?.message)
    }

    private fun header(): BdbakHeader =
        BdbakHeader(
            kdfAlgorithm = "PBKDF2_HMAC_SHA256",
            kdfParams = BdbakKdfParams(
                version = 1,
                iterations = 210_000,
                saltBytes = 16
            ),
            saltBase64 = "c2FsdA==",
            archiveNonceBase64 = "bm9uY2U="
        )

    private fun manifest(entries: List<BdbakManifestEntry> = emptyList()): BdbakManifest =
        BdbakManifest(
            appVersion = "1.0.0",
            createdAt = 1000L,
            entries = entries
        )

    private fun headerJsonLength(archive: ByteArray): Int =
        java.nio.ByteBuffer.wrap(archive, BDBAK_MAGIC_SIZE, Int.SIZE_BYTES)
            .order(java.nio.ByteOrder.BIG_ENDIAN)
            .int

    private fun writeInt(bytes: ByteArray, offset: Int, value: Int) {
        val encoded = java.nio.ByteBuffer.allocate(Int.SIZE_BYTES)
            .order(java.nio.ByteOrder.BIG_ENDIAN)
            .putInt(value)
            .array()
        encoded.copyInto(bytes, destinationOffset = offset)
    }

    private companion object {
        const val BDBAK_MAGIC_SIZE = 6
    }
}
