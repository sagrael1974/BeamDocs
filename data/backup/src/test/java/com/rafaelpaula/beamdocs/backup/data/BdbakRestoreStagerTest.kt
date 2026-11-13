package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import javax.crypto.AEADBadTagException

class BdbakRestoreStagerTest {
    @Test
    fun stage_decryptsEntriesToStagingFilesInsteadOfMemory() {
        val archive = encryptedArchive(
            entries = listOf(
                plainEntry("doc_7_pdf", "first pdf bytes".toByteArray(), folderRef = "folder_1"),
                plainEntry("doc_8_pdf", "second pdf bytes".toByteArray())
            )
        )
        val stagingDir = stagingDir()

        val staged = stage(archive, stagingDir) as BdbakRestoreStageResult.Success

        assertEquals("1.0.0", staged.manifest.appVersion)
        assertEquals(2, staged.entries.size)
        assertEquals("folder_1", staged.entries.first().manifestEntry.folderRef)
        assertEquals("first pdf bytes", staged.entries.first().plainFile.readText())
        // Every payload lives on disk under the caller-owned staging directory.
        assertEquals(2, stagingDir.listFiles()?.size)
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
        val stagingDir = stagingDir()

        val staged = stage(
            archive = archive,
            stagingDir = stagingDir,
            password = WipeablePassword.from("wrong-password".toCharArray())
        )

        assertEquals(
            BdbakRestoreStageResult.Invalid(
                error = BdbakRestoreStageError.DECRYPTION_FAILED,
                formatError = BdbakFormatError.DECRYPTION_FAILED
            ),
            staged
        )
        assertTrue(stagingDir.listFiles().orEmpty().isEmpty())
    }

    /** BK4b: the second entry fails its tag after the first authenticated under the same key. */
    @Test
    fun stage_reportsDamageWhenALaterPdfFailsAuthenticationWithoutPartialStage() {
        val archive = encryptedArchive(
            entries = listOf(
                plainEntry("doc_7_pdf", "first pdf bytes".toByteArray()),
                plainEntry("doc_8_pdf", "second pdf bytes".toByteArray())
            )
        )
        val stagingDir = stagingDir()

        val staged = stage(archive.withTamperedEntry(index = 1), stagingDir)

        assertEquals(BdbakRestoreStageResult.Invalid(BdbakRestoreStageError.DAMAGED), staged)
        // The first entry decrypted before the second failed; nothing may survive a failed stage.
        assertTrue(stagingDir.listFiles().orEmpty().isEmpty())
    }

    /** BK4b: nothing authenticated yet, so a damaged first entry stays indistinguishable from a wrong password. */
    @Test
    fun stage_keepsDecryptionFailedWhenTheFirstEntryIsDamaged() {
        val archive = encryptedArchive(
            entries = listOf(
                plainEntry("doc_7_pdf", "first pdf bytes".toByteArray()),
                plainEntry("doc_8_pdf", "second pdf bytes".toByteArray())
            )
        )
        val stagingDir = stagingDir()

        val staged = stage(archive.withTamperedEntry(index = 0), stagingDir)

        assertEquals(
            BdbakRestoreStageResult.Invalid(
                error = BdbakRestoreStageError.DECRYPTION_FAILED,
                formatError = BdbakFormatError.DECRYPTION_FAILED
            ),
            staged
        )
        assertTrue(stagingDir.listFiles().orEmpty().isEmpty())
    }

    /** BK4b: the in-memory workspace entry counts as an authenticated entry although nothing was staged. */
    @Test
    fun stage_reportsDamageWhenAPdfFailsAfterTheWorkspaceAuthenticated() {
        val workspaceBytes = "{\"synthetic\":\"workspace\"}".toByteArray()
        val archive = encryptedArchive(
            entries = listOf(
                BdbakPlainEntry(
                    ref = BDBAK_WORKSPACE_ENTRY_REF,
                    kind = BDBAK_WORKSPACE_ENTRY_KIND,
                    plainBytes = workspaceBytes,
                    createdAt = 1000L
                ),
                plainEntry("doc_7_pdf", "first pdf bytes".toByteArray())
            )
        )
        val stagingDir = stagingDir()

        val staged = stage(archive.withTamperedEntry(index = 1), stagingDir)

        assertEquals(BdbakRestoreStageResult.Invalid(BdbakRestoreStageError.DAMAGED), staged)
        // The workspace never reaches the staging directory; nothing else may either.
        assertTrue(stagingDir.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun decryptFailure_isDamageOnlyForATagFailureAfterAnAuthenticatedEntry() {
        val tag = AEADBadTagException("tag mismatch")

        assertEquals(BdbakRestoreStageError.DAMAGED, bdbakDecryptFailureError(tag, earlierEntryAuthenticated = true))
        assertEquals(BdbakRestoreStageError.DECRYPTION_FAILED, bdbakDecryptFailureError(tag, earlierEntryAuthenticated = false))
        // Any other throwable keeps today's mapping, even after a good entry.
        listOf(IllegalStateException("cipher"), OutOfMemoryError("synthetic")).forEach { other ->
            assertEquals(
                other.toString(),
                BdbakRestoreStageError.DECRYPTION_FAILED,
                bdbakDecryptFailureError(other, earlierEntryAuthenticated = true)
            )
        }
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

        val staged = stage(missingEntryArchive, stagingDir())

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

        val staged = stage(sizeMismatchArchive, stagingDir())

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
        val staged = stage("not a backup".toByteArray(), stagingDir())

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
        val archive = BdbakEncryptedBackupCreator().create(
            password = password(),
            appVersion = "1.0.0",
            createdAt = 1000L,
            entries = emptyList(),
            kdfParams = testKdfParams()
        )

        val staged = stage(archive, stagingDir())

        assertEquals(
            BdbakRestoreStageResult.Invalid(BdbakRestoreStageError.EMPTY_ARCHIVE),
            staged
        )
    }

    @Test
    fun passwordCloseWipesCharactersAfterStage() {
        val archive = encryptedArchive(entries = listOf(plainEntry("doc_7_pdf", byteArrayOf(1, 2, 3))))
        val password = password()

        val staged = BdbakRestoreStager(stagingDir()).stage(ByteArrayInputStream(archive), password)
        password.close()

        assertTrue(staged is BdbakRestoreStageResult.Success)
        assertTrue(password.isWiped())
    }

    private fun stage(
        archive: ByteArray,
        stagingDir: File,
        password: WipeablePassword = password()
    ): BdbakRestoreStageResult =
        BdbakRestoreStager(stagingDir).stage(ByteArrayInputStream(archive), password)

    /** Flips the last ciphertext byte (inside the GCM tag) of the entry at [index]. */
    private fun ByteArray.withTamperedEntry(index: Int): ByteArray {
        val parsed = BdbakArchiveCodec.parse(this) as BdbakParseResult.Success
        val entries = parsed.encryptedEntries.mapIndexed { position, entry ->
            if (position != index) {
                entry
            } else {
                entry.copy(cipherText = entry.cipherText.copyOf().also { it[it.lastIndex] = (it.last() + 1).toByte() })
            }
        }
        return BdbakArchiveCodec.build(header = parsed.header, manifest = parsed.manifest, encryptedEntries = entries)
    }

    private fun encryptedArchive(entries: List<BdbakPlainEntry>): ByteArray =
        BdbakEncryptedBackupCreator().create(
            password = password(),
            appVersion = "1.0.0",
            createdAt = 1000L,
            entries = entries,
            kdfParams = testKdfParams()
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

    private fun stagingDir(): File = Files.createTempDirectory("bdbak-staging").toFile()

    private fun testKdfParams(): BdbakKdfParams =
        BdbakKdfParams(
            version = 1,
            iterations = BdbakFormatLimits.MIN_KDF_ITERATIONS,
            saltBytes = BdbakFormatLimits.MIN_SALT_BYTES
        )
}
