package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

class BdbakWorkspaceEntryRestoreTest {

    @Test
    fun workspaceEntryRoundTripsEncryptedAndStaysOutOfTheDocumentEntries() {
        val payload = BdbakWorkspacePayload(
            folders = listOf(
                BdbakWorkspaceFolder(ref = "folder_0", name = "Faktury", isPinned = true, createdAt = 900L)
            ),
            documents = listOf(
                BdbakWorkspaceDocument(
                    ref = "document_7_pdf",
                    title = "Faktura marzec.pdf",
                    createdAt = 1000L,
                    pageCount = 3,
                    fileSizeBytes = 4096L,
                    folderRef = "folder_0",
                    isFavorite = true,
                    origin = SCANNED_ORIGIN
                )
            )
        )
        val payloadBytes = BdbakWorkspacePayloadCodec.encode(payload)
        val output = ByteArrayOutputStream()

        val written = write(
            output = output,
            payloads = linkedMapOf(
                BDBAK_WORKSPACE_ENTRY_REF to (BDBAK_WORKSPACE_ENTRY_KIND to payloadBytes),
                "document_7_pdf" to ("document_pdf" to "pdf bytes".toByteArray())
            )
        )

        assertEquals(BdbakStreamWriteResult.Success(written = 2), written)
        // Titles and folder names are only in the encrypted entry, never in the plaintext head.
        assertFalse(output.toByteArray().decodeToString().contains("Faktura marzec"))
        assertFalse(output.toByteArray().decodeToString().contains("Faktury"))

        val stagingDir = Files.createTempDirectory("bdbak-workspace").toFile()
        val staged = stage(output.toByteArray(), stagingDir)
        assertEquals(listOf("document_7_pdf"), staged.documentEntries.map { it.manifestEntry.ref })
        val workspace = checkNotNull(staged.workspaceEntry)
        assertEquals(payload, BdbakWorkspacePayloadCodec.decode(workspace.plainBytes))
        // BK2c: the decrypted workspace is held in memory; only the document reaches the disk.
        val stagedFiles = stagingDir.listFiles().orEmpty()
        assertEquals(1, stagedFiles.size)
        assertFalse(stagedFiles.any { it.readBytes().decodeToString().contains("Faktura marzec") })

        staged.wipeWorkspace()
        assertTrue(workspace.plainBytes.all { it == 0.toByte() })
    }

    @Test
    fun workspaceEntryOverTheInMemoryLimitIsRefusedBeforeItIsDecrypted() {
        val output = ByteArrayOutputStream()
        write(
            output,
            linkedMapOf(
                BDBAK_WORKSPACE_ENTRY_REF to
                    (BDBAK_WORKSPACE_ENTRY_KIND to ByteArray(BdbakFormatLimits.MAX_WORKSPACE_ENTRY_BYTES + 1)),
                "document_7_pdf" to ("document_pdf" to "pdf bytes".toByteArray())
            )
        )
        val stagingDir = Files.createTempDirectory("bdbak-workspace").toFile()

        val result = BdbakRestoreStager(stagingDir).stage(ByteArrayInputStream(output.toByteArray()), password())

        assertEquals(BdbakRestoreStageResult.Invalid(BdbakRestoreStageError.WORKSPACE_TOO_LARGE), result)
        assertEquals(0, stagingDir.listFiles().orEmpty().size)
    }

    @Test
    fun archiveWithoutAWorkspaceEntryRestoresAsPdfsOnly() {
        val output = ByteArrayOutputStream()
        write(output, linkedMapOf("document_7_pdf" to ("document_pdf" to "pdf bytes".toByteArray())))

        val staged = stage(output.toByteArray())

        assertNull(staged.workspaceEntry)
        assertEquals(listOf("document_7_pdf"), staged.documentEntries.map { it.manifestEntry.ref })
    }

    @Test
    fun workspaceMetadataIsNeverReadFromAV1Archive() {
        val workspace = BdbakStagedWorkspace(
            manifestEntry = BdbakManifestEntry(
                ref = BDBAK_WORKSPACE_ENTRY_REF,
                kind = BDBAK_WORKSPACE_ENTRY_KIND,
                byteSize = 2L,
                createdAt = 1000L
            ),
            plainBytes = "{}".toByteArray()
        )

        // v1 binds only the header into the entry AAD, so its manifest can be edited undetected.
        assertNull(stageResult(formatVersion = 1, workspace = workspace).workspaceEntry)
        assertNotNull(stageResult(formatVersion = 2, workspace = workspace).workspaceEntry)
        // Either way it is never committed as a document.
        assertEquals(
            emptyList<BdbakStagedRestoreEntry>(),
            stageResult(formatVersion = 1, workspace = workspace).documentEntries
        )
    }

    private fun write(
        output: ByteArrayOutputStream,
        payloads: Map<String, Pair<String, ByteArray>>
    ): BdbakStreamWriteResult = kotlinx.coroutines.runBlocking {
        BdbakStreamingArchiveWriter().write(
            output = output,
            password = password(),
            appVersion = "1.0.0",
            createdAt = 1000L,
            plan = payloads.map { (ref, entry) ->
                BdbakEntryPlan(
                    ref = ref,
                    kind = entry.first,
                    byteSize = entry.second.size.toLong(),
                    createdAt = 1000L
                )
            },
            kdfParams = testKdfParams(),
            readPlaintext = { plan -> payloads[plan.ref]?.second?.copyOf() }
        )
    }

    private fun stage(
        archive: ByteArray,
        stagingDir: File = Files.createTempDirectory("bdbak-workspace").toFile()
    ): BdbakRestoreStageResult.Success =
        BdbakRestoreStager(stagingDir)
            .stage(ByteArrayInputStream(archive), password()) as BdbakRestoreStageResult.Success

    private fun stageResult(
        formatVersion: Int,
        workspace: BdbakStagedWorkspace
    ): BdbakRestoreStageResult.Success =
        BdbakRestoreStageResult.Success(
            header = BdbakHeader(
                formatVersion = formatVersion,
                kdfAlgorithm = BdbakEncryptedBackupCreator.KDF_ALGORITHM,
                kdfParams = testKdfParams(),
                saltBase64 = "c2FsdA==",
                archiveNonceBase64 = "bm9uY2U="
            ),
            manifest = BdbakManifest(
                appVersion = "1.0.0",
                createdAt = 1000L,
                entries = listOf(workspace.manifestEntry)
            ),
            entries = emptyList(),
            workspace = workspace
        )

    private fun password(): WipeablePassword =
        WipeablePassword.from("correct-password".toCharArray())

    private fun testKdfParams(): BdbakKdfParams =
        BdbakKdfParams(
            version = 1,
            iterations = BdbakFormatLimits.MIN_KDF_ITERATIONS,
            saltBytes = BdbakFormatLimits.MIN_SALT_BYTES
        )
}
