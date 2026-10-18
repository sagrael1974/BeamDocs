package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import java.io.File
import java.io.InputStream
import java.util.Base64

/**
 * Decrypts an archive entry by entry and stages each payload as a file under [stagingDir].
 *
 * Staging on disk rather than in RAM is what keeps a whole-library restore inside the Android heap:
 * only one entry is decrypted at a time. The staging directory is caller-owned — it must be wiped in
 * a `finally` on every path, including success.
 */
internal class BdbakRestoreStager(
    private val stagingDir: File
) {
    fun stage(
        input: InputStream,
        password: WipeablePassword
    ): BdbakRestoreStageResult {
        val reader = BdbakArchiveStreamReader(input)
        val head = when (val result = reader.readHead()) {
            is BdbakHeadReadResult.Success -> result.head
            is BdbakHeadReadResult.Invalid -> {
                return BdbakRestoreStageResult.Invalid(
                    BdbakRestoreStageError.PARSE_FAILED,
                    result.error
                )
            }
        }

        if (head.manifest.entries.isEmpty()) {
            return BdbakRestoreStageResult.Invalid(BdbakRestoreStageError.EMPTY_ARCHIVE)
        }
        if (head.entryCount != head.manifest.entries.size) {
            return BdbakRestoreStageResult.Invalid(BdbakRestoreStageError.ENTRY_MISMATCH)
        }

        val salt = runCatching { Base64.getDecoder().decode(head.header.saltBase64) }
            .getOrElse {
                return BdbakRestoreStageResult.Invalid(
                    BdbakRestoreStageError.PARSE_FAILED,
                    BdbakFormatError.INVALID_HEADER
                )
            }

        stagingDir.mkdirs()
        val staged = mutableListOf<BdbakStagedRestoreEntry>()
        BdbakArchiveCipher.derive(password, salt, head.header.kdfParams).use { cipher ->
            while (true) {
                val encrypted = when (val result = reader.readNextEntry()) {
                    is BdbakEntryReadResult.Success -> result.entry
                    is BdbakEntryReadResult.Invalid -> {
                        staged.deleteStagedFiles()
                        return BdbakRestoreStageResult.Invalid(
                            BdbakRestoreStageError.PARSE_FAILED,
                            result.error
                        )
                    }
                    BdbakEntryReadResult.End -> break
                }
                val manifestEntry = head.manifest.entries.first { it.ref == encrypted.ref }
                val plainBytes = runCatching {
                    cipher.decrypt(
                        nonce = encrypted.nonce,
                        aad = head.aadFor(manifestEntry),
                        cipherText = encrypted.cipherText
                    )
                }.getOrElse {
                    staged.deleteStagedFiles()
                    return BdbakRestoreStageResult.Invalid(
                        BdbakRestoreStageError.DECRYPTION_FAILED,
                        BdbakFormatError.DECRYPTION_FAILED
                    )
                }
                try {
                    if (plainBytes.size.toLong() != manifestEntry.byteSize) {
                        staged.deleteStagedFiles()
                        return BdbakRestoreStageResult.Invalid(BdbakRestoreStageError.SIZE_MISMATCH)
                    }
                    val stagedFile = File(stagingDir, "entry_${staged.size}.pdf")
                    stagedFile.writeBytes(plainBytes)
                    staged += BdbakStagedRestoreEntry(
                        manifestEntry = manifestEntry,
                        plainFile = stagedFile
                    )
                } finally {
                    plainBytes.fill(0)
                }
            }
        }

        if (staged.size != head.manifest.entries.size) {
            staged.deleteStagedFiles()
            return BdbakRestoreStageResult.Invalid(BdbakRestoreStageError.ENTRY_MISMATCH)
        }

        return BdbakRestoreStageResult.Success(
            header = head.header,
            manifest = head.manifest,
            entries = staged
        )
    }

    private fun List<BdbakStagedRestoreEntry>.deleteStagedFiles() {
        forEach { entry -> runCatching { entry.plainFile.delete() } }
    }
}

internal sealed interface BdbakRestoreStageResult {
    data class Success(
        val header: BdbakHeader,
        val manifest: BdbakManifest,
        val entries: List<BdbakStagedRestoreEntry>
    ) : BdbakRestoreStageResult {
        /**
         * One entry per document: its current PDF. The workspace payload is JSON, not a PDF, and
         * would fail PDF validation and abort the whole restore if it reached the commit step. From
         * v3 on, the source, elements and signature entries of an edited document are not documents
         * of their own either; before v3 every other entry is a PDF.
         */
        val documentEntries: List<BdbakStagedRestoreEntry>
            get() = if (header.formatVersion >= BDBAK_REVISION_MIN_FORMAT_VERSION) {
                entries.filter { it.manifestEntry.kind == BDBAK_DOCUMENT_PDF_KIND }
            } else {
                entries.filterNot { entry ->
                    entry.manifestEntry.ref == BDBAK_WORKSPACE_ENTRY_REF ||
                        entry.manifestEntry.kind == BDBAK_WORKSPACE_ENTRY_KIND
                }
            }

        /**
         * The workspace payload, or `null` when the archive has none — the fallback for archives
         * written before this entry existed, which restore as PDFs only.
         *
         * Never read from a v1 archive: for `formatVersion == 1` the entry AAD covers the header
         * only, so a v1 manifest can be edited without breaking decryption.
         */
        val workspaceEntry: BdbakStagedRestoreEntry?
            get() = if (header.formatVersion >= BDBAK_WORKSPACE_MIN_FORMAT_VERSION) {
                entries.firstOrNull { entry ->
                    entry.manifestEntry.ref == BDBAK_WORKSPACE_ENTRY_REF &&
                        entry.manifestEntry.kind == BDBAK_WORKSPACE_ENTRY_KIND
                }
            } else {
                null
            }
    }

    data class Invalid(
        val error: BdbakRestoreStageError,
        val formatError: BdbakFormatError? = null
    ) : BdbakRestoreStageResult
}

internal data class BdbakStagedRestoreEntry(
    val manifestEntry: BdbakManifestEntry,
    val plainFile: File
)

internal enum class BdbakRestoreStageError {
    PARSE_FAILED,
    EMPTY_ARCHIVE,
    ENTRY_MISMATCH,
    DECRYPTION_FAILED,
    SIZE_MISMATCH
}
