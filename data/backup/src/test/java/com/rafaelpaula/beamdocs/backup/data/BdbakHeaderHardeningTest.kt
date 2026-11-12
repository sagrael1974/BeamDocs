package com.rafaelpaula.beamdocs.backup.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

/**
 * A crafted crypto header must be rejected at parse time, before any key derivation. An unbounded
 * iteration count alone is enough to hang the app without decrypting a single byte.
 */
class BdbakHeaderHardeningTest {
    @Test
    fun parse_rejectsOutOfRangeIterationCount() {
        assertRejected(header().copy(kdfParams = kdfParams().copy(iterations = Int.MAX_VALUE)))
        assertRejected(header().copy(kdfParams = kdfParams().copy(iterations = 1)))
    }

    @Test
    fun parse_rejectsUnsupportedKdfAlgorithm() {
        assertRejected(header().copy(kdfAlgorithm = "PBKDF2_HMAC_SHA1"))
    }

    @Test
    fun archivesAreV4WhichAV1ToV3ReaderRefusesAndAFutureVersionIsRefusedHere() {
        assertEquals(4, BDBAK_FORMAT_VERSION)
        // Readers before R3 accept 1..2 and readers before BK2a 1..3, so an archive carrying DQ10
        // group A never restores there with that group silently dropped.
        assertTrue(BDBAK_FORMAT_VERSION !in 1..3)
        (1..4).forEach { version ->
            assertTrue("v$version", parse(header().copy(formatVersion = version)) is BdbakParseResult.Success)
        }
        assertEquals(
            BdbakParseResult.Invalid(BdbakFormatError.UNSUPPORTED_VERSION),
            parse(header().copy(formatVersion = 5))
        )
    }

    @Test
    fun parse_rejectsUnsupportedKdfParamsVersion() {
        assertEquals(
            BdbakParseResult.Invalid(BdbakFormatError.UNSUPPORTED_VERSION),
            parse(header().copy(kdfParams = kdfParams().copy(version = 2)))
        )
    }

    @Test
    fun parse_rejectsSaltLengthDisagreeingWithHeader() {
        assertRejected(header().copy(saltBase64 = base64(ByteArray(8))))
        assertRejected(header().copy(kdfParams = kdfParams().copy(saltBytes = 4)))
    }

    @Test
    fun parse_rejectsArchiveNonceThatIsNotTwelveBytes() {
        assertRejected(header().copy(archiveNonceBase64 = base64(ByteArray(5))))
        assertRejected(header().copy(archiveNonceBase64 = "not base64 at all"))
    }

    @Test
    fun parse_acceptsHeaderInsideTheSupportedBand() {
        val result = parse(header())

        assertEquals(
            BdbakEncryptedBackupCreator.KDF_ALGORITHM,
            (result as BdbakParseResult.Success).header.kdfAlgorithm
        )
    }

    private fun assertRejected(header: BdbakHeader) {
        assertEquals(
            BdbakParseResult.Invalid(BdbakFormatError.INVALID_HEADER),
            parse(header)
        )
    }

    /**
     * Builds through the writer and reads back through the parser, so the rejection is proven on the
     * read path — the one a hostile file actually takes.
     */
    private fun parse(header: BdbakHeader): BdbakParseResult {
        val manifest = BdbakManifest(appVersion = "1.0.0", createdAt = 1000L, entries = emptyList())
        val encoded = BdbakArchiveCodec.encodeHead(header(), manifest)
        val validHead = (encoded as BdbakEncodeHeadResult.Success).head
        val craftedHeaderBytes = headerJson(header).toByteArray(Charsets.UTF_8)
        val output = java.io.ByteArrayOutputStream()
        BdbakArchiveStreamWriter(output).writeHead(
            BdbakEncodedHead(craftedHeaderBytes, validHead.manifestBytes),
            entryCount = 0
        )
        return BdbakArchiveCodec.parse(output.toByteArray())
    }

    private fun headerJson(header: BdbakHeader): String =
        """
        {
          "formatVersion": ${header.formatVersion},
          "kdfAlgorithm": "${header.kdfAlgorithm}",
          "kdfParams": {
            "version": ${header.kdfParams.version},
            "iterations": ${header.kdfParams.iterations},
            "saltBytes": ${header.kdfParams.saltBytes}
          },
          "saltBase64": "${header.saltBase64}",
          "archiveNonceBase64": "${header.archiveNonceBase64}"
        }
        """.trimIndent()

    private fun header(): BdbakHeader =
        BdbakHeader(
            kdfAlgorithm = BdbakEncryptedBackupCreator.KDF_ALGORITHM,
            kdfParams = kdfParams(),
            saltBase64 = base64(ByteArray(16) { it.toByte() }),
            archiveNonceBase64 = base64(ByteArray(12) { it.toByte() })
        )

    private fun kdfParams(): BdbakKdfParams =
        BdbakKdfParams(version = 1, iterations = 210_000, saltBytes = 16)

    private fun base64(bytes: ByteArray): String =
        Base64.getEncoder().encodeToString(bytes)
}
