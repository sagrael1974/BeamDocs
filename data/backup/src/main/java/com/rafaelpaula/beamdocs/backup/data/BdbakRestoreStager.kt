package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import java.io.File
import java.io.InputStream
import java.util.Base64
import javax.crypto.AEADBadTagException

/**
 * Decrypts an archive entry by entry and stages each payload as a file under [stagingDir].
 *
 * Staging on disk rather than in RAM is what keeps a whole-library restore inside the Android heap:
 * only one entry is decrypted at a time. The staging directory is caller-owned — it must be wiped in
 * a `finally` on every path, including success.
 *
 * The workspace entry is the exception (BK2c): it holds titles, learning rules and possibly the
 * saved signature, so it is kept in memory, bounded by [BdbakFormatLimits.MAX_WORKSPACE_ENTRY_BYTES],
 * and never reaches the staging directory. The owner of the result wipes it through
 * [BdbakRestoreStageResult.Success.wipeWorkspace].
 *
 * A failed decrypt is a wrong password unless an earlier entry already authenticated under the same
 * key (BK4b, [bdbakDecryptFailureError]); the first entry failing stays ambiguous.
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
        var workspace: BdbakStagedWorkspace? = null
        var earlierEntryAuthenticated = false
        fun invalid(error: BdbakRestoreStageError, formatError: BdbakFormatError? = null): BdbakRestoreStageResult.Invalid {
            staged.deleteStagedFiles()
            workspace?.wipe()
            return BdbakRestoreStageResult.Invalid(error, formatError)
        }
        BdbakArchiveCipher.derive(password, salt, head.header.kdfParams).use { cipher ->
            while (true) {
                val encrypted = when (val result = reader.readNextEntry()) {
                    is BdbakEntryReadResult.Success -> result.entry
                    is BdbakEntryReadResult.Invalid -> {
                        return invalid(BdbakRestoreStageError.PARSE_FAILED, result.error)
                    }
                    BdbakEntryReadResult.End -> break
                }
                val manifestEntry = head.manifest.entries.first { it.ref == encrypted.ref }
                val isWorkspace = manifestEntry.isWorkspacePayload()
                if (isWorkspace && (workspace != null || manifestEntry.byteSize > BdbakFormatLimits.MAX_WORKSPACE_ENTRY_BYTES)) {
                    return invalid(BdbakRestoreStageError.WORKSPACE_TOO_LARGE)
                }
                val plainBytes = runCatching {
                    cipher.decrypt(
                        nonce = encrypted.nonce,
                        aad = head.aadFor(manifestEntry),
                        cipherText = encrypted.cipherText
                    )
                }.getOrElse { failure ->
                    return when (bdbakDecryptFailureError(failure, earlierEntryAuthenticated)) {
                        BdbakRestoreStageError.DAMAGED -> invalid(BdbakRestoreStageError.DAMAGED)
                        else -> invalid(BdbakRestoreStageError.DECRYPTION_FAILED, BdbakFormatError.DECRYPTION_FAILED)
                    }
                }
                earlierEntryAuthenticated = true
                if (isWorkspace) {
                    if (plainBytes.size.toLong() != manifestEntry.byteSize) {
                        plainBytes.fill(0)
                        return invalid(BdbakRestoreStageError.SIZE_MISMATCH)
                    }
                    workspace = BdbakStagedWorkspace(manifestEntry, plainBytes)
                    continue
                }
                try {
                    if (plainBytes.size.toLong() != manifestEntry.byteSize) {
                        return invalid(BdbakRestoreStageError.SIZE_MISMATCH)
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

        if (staged.size + (if (workspace == null) 0 else 1) != head.manifest.entries.size) {
            return invalid(BdbakRestoreStageError.ENTRY_MISMATCH)
        }

        return BdbakRestoreStageResult.Success(
            header = head.header,
            manifest = head.manifest,
            entries = staged,
            workspace = workspace
        )
    }

    private fun BdbakManifestEntry.isWorkspacePayload(): Boolean =
        ref == BDBAK_WORKSPACE_ENTRY_REF && kind == BDBAK_WORKSPACE_ENTRY_KIND

    private fun List<BdbakStagedRestoreEntry>.deleteStagedFiles() {
        forEach { entry -> runCatching { entry.plainFile.delete() } }
    }
}

internal sealed interface BdbakRestoreStageResult {
    /**
     * [entries] are the staged files, never the workspace payload; [workspace] is that payload,
     * decrypted in memory, whatever the format version ([workspaceEntry] decides whether to trust it).
     */
    data class Success(
        val header: BdbakHeader,
        val manifest: BdbakManifest,
        val entries: List<BdbakStagedRestoreEntry>,
        val workspace: BdbakStagedWorkspace? = null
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
        val workspaceEntry: BdbakStagedWorkspace?
            get() = workspace.takeIf { header.formatVersion >= BDBAK_WORKSPACE_MIN_FORMAT_VERSION }

        /** Zeroes the in-memory workspace payload; the owner of this result calls it on every path. */
        fun wipeWorkspace() {
            workspace?.wipe()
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

/** The decrypted workspace payload, held in memory only (BK2c). Its bytes never reach `toString()`. */
internal class BdbakStagedWorkspace(
    val manifestEntry: BdbakManifestEntry,
    val plainBytes: ByteArray
) {
    fun wipe() = plainBytes.fill(0)

    override fun toString(): String = "BdbakStagedWorkspace(redacted)"
}

/**
 * BK4b: the stage error for a failed entry decrypt. The archive derives one key and decrypts its
 * entries in order, so a GCM tag failure after an entry (the in-memory workspace included) already
 * authenticated under that key proves damage, not a wrong password. Any other throwable, and any
 * failure of the first entry, keeps [BdbakRestoreStageError.DECRYPTION_FAILED].
 */
internal fun bdbakDecryptFailureError(
    failure: Throwable,
    earlierEntryAuthenticated: Boolean
): BdbakRestoreStageError =
    if (failure is AEADBadTagException && earlierEntryAuthenticated) {
        BdbakRestoreStageError.DAMAGED
    } else {
        BdbakRestoreStageError.DECRYPTION_FAILED
    }

internal enum class BdbakRestoreStageError {
    PARSE_FAILED,
    EMPTY_ARCHIVE,
    ENTRY_MISMATCH,
    DECRYPTION_FAILED,

    /** An entry failed authentication after an earlier one authenticated: the archive is damaged. */
    DAMAGED,
    SIZE_MISMATCH,

    /** The workspace entry declares more than its in-memory bound, or appears twice. */
    WORKSPACE_TOO_LARGE
}
