package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BdbakRestoreStagerTest {
    @Test
    fun stage_validatesEncryptedArchiveIntoMemoryOnly() {
        val archive = encryptedArchive(
            entries = listOf(
                plainEntry("doc_7_pdf", "first pdf bytes".toByteArray(), folderRef = "folder_1"),
                plainEntry("doc_8_pdf", "second pdf bytes".toByteArray())
            )
        )

        val staged = BdbakRestoreStager().stage(
            archiveBytes = archive,
            password = password()
        ) as BdbakRestoreStageResult.Success

        assertEquals("1.0.0", staged.manifest.appVersion)
        assertEquals(2, staged.entries.size)
        assertEquals("folder_1", staged.entries.first().manifestEntry.folderRef)
        assertEquals("first pdf bytes", staged.entries.first().plainBytes.decodeToString())
        assertFalse(archive.decodeToString().contains("first pdf bytes"))
    }

    @Test
    fun stage_rejectsWrongPasswordWithoutPartialStage() {
        val archive = encryptedArchive(
            entries = listOf(
                plainEntry("doc_7_pdf", "first pdf bytes".toByteArray()),
                plainEntry("doc_8_pdf", "second pdf bytes".toByteArray())
            )
        )

        val staged = BdbakRestoreStager().stage(
            archiveBytes = archive,
            password = WipeablePassword.from("wrong-password".toCharArray())
        )

        assertEquals(
            BdbakRestoreStageResult.Invalid(
                error = BdbakRestoreStageError.DECRYPTION_FAILED,
                formatError = BdbakFormatError.DECRYPTION_FAILED
            ),
            staged
        )
    }

    @Test
    fun stage_rejectsTamperedCiphertextWithoutPartialStage() {
        val archive = encryptedArchive(
            entries = listOf(
                plainEntry("doc_7_pdf", "first pdf bytes".toByteArray()),
                plainEntry("doc_8_pdf", "second pdf bytes".toByteArray())
            )
        )
        val parsed = BdbakArchiveCodec.parse(archive) as BdbakParseResult.Success
        val tamperedEntry = parsed.encryptedEntries.last().let { entry ->
            entry.copy(cipherText = entry.cipherText.copyOf().also { it[it.lastIndex] = (it.last() + 1).toByte() })
        }
        val tamperedArchive = BdbakArchiveCodec.build(
            header = parsed.header,
            manifest = parsed.manifest,
            encryptedEntries = parsed.encryptedEntries.dropLast(1) + tamperedEntry
        )

        val staged = BdbakRestoreStager().stage(
            archiveBytes = tamperedArchive,
            password = password()
        )

        assertEquals(
            BdbakRestoreStageResult.Invalid(
                error = BdbakRestoreStageError.DECRYPTION_FAILED,
                formatError = BdbakFormatError.DECRYPTION_FAILED
            ),
            staged
        )
    }

    @Test
    fun stage_rejectsMissingEncryptedEntry() {
        val archive = encryptedArchive(
            entries = listOf(
                plainEntry("doc_7_pdf", "first pdf bytes".toByteArray()),
                plainEntry("doc_8_pdf", "second pdf bytes".toByteArray())
            )
        )
        val parsed = BdbakArchiveCodec.parse(archive) as BdbakParseResult.Success
        val missingEntryArchive = BdbakArchiveCodec.build(
            header = parsed.header,
            manifest = parsed.manifest,
            encryptedEntries = parsed.encryptedEntries.take(1)
        )

        val staged = BdbakRestoreStager().stage(
            archiveBytes = missingEntryArchive,
            password = password()
        )

        assertEquals(
            BdbakRestoreStageResult.Invalid(BdbakRestoreStageError.ENTRY_MISMATCH),
            staged
        )
    }

    @Test
    fun stage_rejectsTamperedSizeMetadataWithoutSuccess() {
        val archive = encryptedArchive(
            entries = listOf(
                plainEntry("doc_7_pdf", "first pdf bytes".toByteArray()),
                plainEntry("doc_8_pdf", "second pdf bytes".toByteArray())
            )
        )
        val parsed = BdbakArchiveCodec.parse(archive) as BdbakParseResult.Success
        val sizeMismatchManifest = parsed.manifest.copy(
            entries = listOf(
                parsed.manifest.entries.first(),
                parsed.manifest.entries.last().copy(byteSize = 1L)
            )
        )
        val sizeMismatchArchive = BdbakArchiveCodec.build(
            header = parsed.header,
            manifest = sizeMismatchManifest,
            encryptedEntries = parsed.encryptedEntries
        )

        val staged = BdbakRestoreStager().stage(
            archiveBytes = sizeMismatchArchive,
            password = password()
        )

        assertEquals(
            BdbakRestoreStageResult.Invalid(
                error = BdbakRestoreStageError.DECRYPTION_FAILED,
                formatError = BdbakFormatError.DECRYPTION_FAILED
            ),
            staged
        )
    }

    @Test
    fun stage_rejectsCorruptedArchiveBeforeDecrypting() {
        val staged = BdbakRestoreStager().stage(
            archiveBytes = "not a backup".toByteArray(),
            password = password()
        )

        assertEquals(
            BdbakRestoreStageResult.Invalid(
                error = BdbakRestoreStageError.PARSE_FAILED,
                formatError = BdbakFormatError.BAD_MAGIC
            ),
            staged
        )
    }

    @Test
    fun stage_rejectsEmptyArchive() {
        val parsedPassword = password()
        val archive = BdbakEncryptedBackupCreator().create(
            password = parsedPassword,
            appVersion = "1.0.0",
            createdAt = 1000L,
            entries = emptyList(),
            kdfParams = fastKdfParams()
        )

        val staged = BdbakRestoreStager().stage(
            archiveBytes = archive,
            password = password()
        )

        assertEquals(
            BdbakRestoreStageResult.Invalid(BdbakRestoreStageError.EMPTY_ARCHIVE),
            staged
        )
    }

    @Test
    fun passwordCloseWipesCharactersAfterStage() {
        val archive = encryptedArchive(entries = listOf(plainEntry("doc_7_pdf", byteArrayOf(1, 2, 3))))
        val password = password()

        val staged = BdbakRestoreStager().stage(archive, password)
        password.close()

        assertTrue(staged is BdbakRestoreStageResult.Success)
        assertTrue(password.isWiped())
    }

    private fun encryptedArchive(entries: List<BdbakPlainEntry>): ByteArray =
        BdbakEncryptedBackupCreator().create(
            password = password(),
            appVersion = "1.0.0",
            createdAt = 1000L,
            entries = entries,
            kdfParams = fastKdfParams()
        )

    private fun plainEntry(
        ref: String,
        bytes: ByteArray,
        folderRef: String? = null
    ): BdbakPlainEntry =
        BdbakPlainEntry(
            ref = ref,
            kind = "document_pdf",
            plainBytes = bytes,
            createdAt = 1000L,
            folderRef = folderRef
        )

    private fun password(): WipeablePassword =
        WipeablePassword.from("correct-password".toCharArray())

    private fun fastKdfParams(): BdbakKdfParams =
        BdbakKdfParams(version = 1, iterations = 1_000, saltBytes = 16)
}
