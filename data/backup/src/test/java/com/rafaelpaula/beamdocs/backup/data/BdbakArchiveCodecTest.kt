package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BdbakArchiveCodecTest {
    @Test
    fun defaultKdfParams_useCalibratedIterationRange() {
        val params = BdbakEncryptedBackupCreator.defaultKdfParams()

        assertEquals(1, params.version)
        assertEquals(16, params.saltBytes)
        assertTrue(params.iterations in 120_000..600_000)
    }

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

    @Test
    fun encryptedCreator_encryptsEntriesWithUniqueNoncesAndNoPlainPayloadLeak() {
        val password = WipeablePassword.from("correct horse battery staple".toCharArray())
        val archive = BdbakEncryptedBackupCreator().create(
            password = password,
            appVersion = "1.0.0",
            createdAt = 1000L,
            entries = listOf(
                plainEntry("doc_7_pdf", "private pdf bytes".toByteArray()),
                plainEntry("doc_8_pdf", "second private pdf bytes".toByteArray())
            ),
            kdfParams = fastKdfParams()
        )

        val parsed = BdbakArchiveCodec.parse(archive) as BdbakParseResult.Success

        assertEquals(2, parsed.encryptedEntries.size)
        assertNotEquals(
            parsed.encryptedEntries[0].nonce.toList(),
            parsed.encryptedEntries[1].nonce.toList()
        )
        assertFalse(archive.decodeToString().contains("private pdf bytes"))
        val decrypted = BdbakEncryptedBackupCreator().decryptEntry(
            password = WipeablePassword.from("correct horse battery staple".toCharArray()),
            parsed = parsed,
            ref = "doc_7_pdf"
        )
        assertEquals(
            BdbakEntryDecryptResult.Success("private pdf bytes".toByteArray()),
            decrypted
        )
    }

    @Test
    fun encryptedCreator_rejectsWrongPassword() {
        val archive = BdbakEncryptedBackupCreator().create(
            password = WipeablePassword.from("right-password".toCharArray()),
            appVersion = "1.0.0",
            createdAt = 1000L,
            entries = listOf(plainEntry("doc_7_pdf", "private pdf bytes".toByteArray())),
            kdfParams = fastKdfParams()
        )
        val parsed = BdbakArchiveCodec.parse(archive) as BdbakParseResult.Success

        val decrypted = BdbakEncryptedBackupCreator().decryptEntry(
            password = WipeablePassword.from("wrong-password".toCharArray()),
            parsed = parsed,
            ref = "doc_7_pdf"
        )

        assertEquals(
            BdbakEntryDecryptResult.Invalid(BdbakFormatError.DECRYPTION_FAILED),
            decrypted
        )
    }

    @Test
    fun encryptedCreator_detectsTamperedCiphertext() {
        val archive = BdbakEncryptedBackupCreator().create(
            password = WipeablePassword.from("right-password".toCharArray()),
            appVersion = "1.0.0",
            createdAt = 1000L,
            entries = listOf(plainEntry("doc_7_pdf", "private pdf bytes".toByteArray())),
            kdfParams = fastKdfParams()
        )
        val parsed = BdbakArchiveCodec.parse(archive) as BdbakParseResult.Success
        val tamperedEntry = parsed.encryptedEntries.single().let { entry ->
            entry.copy(cipherText = entry.cipherText.copyOf().also { it[it.lastIndex] = (it.last() + 1).toByte() })
        }
        val tamperedParsed = parsed.copy(encryptedEntries = listOf(tamperedEntry))

        val decrypted = BdbakEncryptedBackupCreator().decryptEntry(
            password = WipeablePassword.from("right-password".toCharArray()),
            parsed = tamperedParsed,
            ref = "doc_7_pdf"
        )

        assertEquals(
            BdbakEntryDecryptResult.Invalid(BdbakFormatError.DECRYPTION_FAILED),
            decrypted
        )
    }

    @Test
    fun encryptedCreator_v2DetectsTamperedManifestEntryMetadata() {
        val archive = BdbakEncryptedBackupCreator().create(
            password = WipeablePassword.from("right-password".toCharArray()),
            appVersion = "1.0.0",
            createdAt = 1000L,
            entries = listOf(
                BdbakPlainEntry(
                    ref = "doc_7_pdf",
                    kind = "document_pdf",
                    plainBytes = "private pdf bytes".toByteArray(),
                    createdAt = 1000L,
                    folderRef = "folder_1"
                )
            ),
            kdfParams = fastKdfParams()
        )
        val parsed = BdbakArchiveCodec.parse(archive) as BdbakParseResult.Success
        val tamperedParsed = parsed.copy(
            manifest = parsed.manifest.copy(
                entries = listOf(
                    parsed.manifest.entries.single().copy(
                        kind = "other_kind",
                        createdAt = 2000L,
                        folderRef = "folder_2"
                    )
                )
            )
        )

        val decrypted = BdbakEncryptedBackupCreator().decryptEntry(
            password = WipeablePassword.from("right-password".toCharArray()),
            parsed = tamperedParsed,
            ref = "doc_7_pdf"
        )

        assertEquals(
            BdbakEntryDecryptResult.Invalid(BdbakFormatError.DECRYPTION_FAILED),
            decrypted
        )
    }

    @Test
    fun encryptedCreator_v1RestoreCompatibilityKeepsHeaderOnlyAad() {
        val header = header().copy(formatVersion = 1)
        val manifest = manifest(
            listOf(BdbakManifestEntry("doc_7_pdf", "document_pdf", byteSize = 3L, createdAt = 100L))
        )
        val parsed = BdbakArchiveCodec.parse(BdbakArchiveCodec.build(header, manifest)) as BdbakParseResult.Success

        assertEquals(1, parsed.header.formatVersion)
        assertEquals(parsed.headerAad.toList(), parsed.aadFor(parsed.manifest.entries.single()).toList())
    }

    @Test
    fun build_rejectsNonceReuseAcrossEncryptedEntries() {
        val reusedNonce = ByteArray(12) { 7 }
        val manifest = manifest(
            listOf(
                BdbakManifestEntry("doc_7_pdf", "document_pdf", byteSize = 1L, createdAt = 100L),
                BdbakManifestEntry("doc_8_pdf", "document_pdf", byteSize = 1L, createdAt = 100L)
            )
        )

        val error = runCatching {
            BdbakArchiveCodec.build(
                header = header(),
                manifest = manifest,
                encryptedEntries = listOf(
                    BdbakEncryptedEntryPayload("doc_7_pdf", reusedNonce, byteArrayOf(1)),
                    BdbakEncryptedEntryPayload("doc_8_pdf", reusedNonce, byteArrayOf(2))
                )
            )
        }.exceptionOrNull()

        assertEquals(BdbakFormatError.NONCE_REUSE.name, error?.message)
    }

    @Test
    fun wipeablePassword_closesAndWipesInternalCopy() {
        val original = "secret".toCharArray()
        val password = WipeablePassword.from(original)
        original.fill('x')

        assertEquals("secret", password.useCopy().concatToString())

        password.close()

        assertTrue(password.isWiped())
    }

    private fun header(): BdbakHeader =
        BdbakHeader(
            kdfAlgorithm = "PBKDF2_HMAC_SHA256",
            kdfParams = BdbakKdfParams(
                version = 1,
                iterations = 210_000,
                saltBytes = 16
            ),
            saltBase64 = base64(ByteArray(16) { it.toByte() }),
            archiveNonceBase64 = base64(ByteArray(12) { it.toByte() })
        )

    private fun base64(bytes: ByteArray): String =
        java.util.Base64.getEncoder().encodeToString(bytes)

    private fun manifest(entries: List<BdbakManifestEntry> = emptyList()): BdbakManifest =
        BdbakManifest(
            appVersion = "1.0.0",
            createdAt = 1000L,
            entries = entries
        )

    private fun plainEntry(ref: String, bytes: ByteArray): BdbakPlainEntry =
        BdbakPlainEntry(
            ref = ref,
            kind = "document_pdf",
            plainBytes = bytes,
            createdAt = 1000L
        )

    // The lowest work factor the format accepts. Anything below is rejected as an invalid header,
    // so tests cannot opt out of the hardened range.
    private fun fastKdfParams(): BdbakKdfParams =
        BdbakKdfParams(
            version = 1,
            iterations = BdbakFormatLimits.MIN_KDF_ITERATIONS,
            saltBytes = BdbakFormatLimits.MIN_SALT_BYTES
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
