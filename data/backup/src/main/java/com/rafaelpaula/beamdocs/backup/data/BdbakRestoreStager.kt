package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword

internal class BdbakRestoreStager(
    private val encryptedBackupCreator: BdbakEncryptedBackupCreator = BdbakEncryptedBackupCreator()
) {
    fun stage(
        archiveBytes: ByteArray,
        password: WipeablePassword
    ): BdbakRestoreStageResult {
        val parsed = when (val result = BdbakArchiveCodec.parse(archiveBytes)) {
            is BdbakParseResult.Success -> result
            is BdbakParseResult.Invalid -> {
                return BdbakRestoreStageResult.Invalid(
                    BdbakRestoreStageError.PARSE_FAILED,
                    result.error
                )
            }
        }

        if (parsed.manifest.entries.isEmpty()) {
            return BdbakRestoreStageResult.Invalid(BdbakRestoreStageError.EMPTY_ARCHIVE)
        }
        if (parsed.encryptedEntries.size != parsed.manifest.entries.size) {
            return BdbakRestoreStageResult.Invalid(BdbakRestoreStageError.ENTRY_MISMATCH)
        }

        val encryptedRefs = parsed.encryptedEntries.map { it.ref }.toSet()
        if (parsed.manifest.entries.any { it.ref !in encryptedRefs }) {
            return BdbakRestoreStageResult.Invalid(BdbakRestoreStageError.ENTRY_MISMATCH)
        }

        val stagedEntries = mutableListOf<BdbakStagedRestoreEntry>()
        parsed.manifest.entries.forEach { manifestEntry ->
            val decrypted = encryptedBackupCreator.decryptEntry(
                password = password,
                parsed = parsed,
                ref = manifestEntry.ref
            )
            val plainBytes = when (decrypted) {
                is BdbakEntryDecryptResult.Success -> decrypted.plainBytes
                is BdbakEntryDecryptResult.Invalid -> {
                    stagedEntries.wipePlainBytes()
                    return BdbakRestoreStageResult.Invalid(
                        BdbakRestoreStageError.DECRYPTION_FAILED,
                        decrypted.error
                    )
                }
            }
            if (plainBytes.size.toLong() != manifestEntry.byteSize) {
                plainBytes.fill(0)
                stagedEntries.wipePlainBytes()
                return BdbakRestoreStageResult.Invalid(BdbakRestoreStageError.SIZE_MISMATCH)
            }
            stagedEntries += BdbakStagedRestoreEntry(
                manifestEntry = manifestEntry,
                plainBytes = plainBytes
            )
        }

        return BdbakRestoreStageResult.Success(
            header = parsed.header,
            manifest = parsed.manifest,
            entries = stagedEntries
        )
    }

    private fun List<BdbakStagedRestoreEntry>.wipePlainBytes() {
        forEach { it.plainBytes.fill(0) }
    }
}

internal sealed interface BdbakRestoreStageResult {
    data class Success(
        val header: BdbakHeader,
        val manifest: BdbakManifest,
        val entries: List<BdbakStagedRestoreEntry>
    ) : BdbakRestoreStageResult

    data class Invalid(
        val error: BdbakRestoreStageError,
        val formatError: BdbakFormatError? = null
    ) : BdbakRestoreStageResult
}

internal data class BdbakStagedRestoreEntry(
    val manifestEntry: BdbakManifestEntry,
    val plainBytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BdbakStagedRestoreEntry) return false
        return manifestEntry == other.manifestEntry &&
            plainBytes.contentEquals(other.plainBytes)
    }

    override fun hashCode(): Int {
        var result = manifestEntry.hashCode()
        result = 31 * result + plainBytes.contentHashCode()
        return result
    }
}

internal enum class BdbakRestoreStageError {
    PARSE_FAILED,
    EMPTY_ARCHIVE,
    ENTRY_MISMATCH,
    DECRYPTION_FAILED,
    SIZE_MISMATCH
}
