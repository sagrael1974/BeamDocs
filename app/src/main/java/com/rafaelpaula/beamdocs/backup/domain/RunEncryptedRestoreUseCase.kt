package com.rafaelpaula.beamdocs.backup.domain

import android.content.Context
import android.database.Cursor
import android.provider.OpenableColumns
import com.rafaelpaula.beamdocs.backup.data.BdbakFormatError
import com.rafaelpaula.beamdocs.backup.data.BdbakFormatLimits
import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStageError
import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStageResult
import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStager
import com.rafaelpaula.beamdocs.backup.data.WipeablePassword
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import javax.inject.Inject

class RunEncryptedRestoreUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val commitBdbakRestore: CommitBdbakRestoreUseCase
) {
    internal suspend operator fun invoke(
        source: OperationalUri,
        password: WipeablePassword
    ): EncryptedRestoreResult = withContext(Dispatchers.IO) {
        var staged: BdbakRestoreStageResult.Success? = null
        try {
            val sourceUri = source.unwrapForOperation()
            val archiveSize = querySize(sourceUri = source)
            if (archiveSize != null && archiveSize > BdbakFormatLimits.MAX_ARCHIVE_BYTES) {
                return@withContext EncryptedRestoreResult(
                    restored = 0,
                    failed = 0,
                    error = EncryptedRestoreError.ARCHIVE_TOO_LARGE
                )
            }

            val archiveRead = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                input.readBdbakArchiveBytes()
            } ?: return@withContext EncryptedRestoreResult(
                restored = 0,
                failed = 0,
                error = EncryptedRestoreError.READ_FAILED
            )
            val archiveBytes = when (archiveRead) {
                is ArchiveReadResult.Success -> archiveRead.bytes
                ArchiveReadResult.TooLarge -> {
                    return@withContext EncryptedRestoreResult(
                        restored = 0,
                        failed = 0,
                        error = EncryptedRestoreError.ARCHIVE_TOO_LARGE
                    )
                }
            }
            if (archiveBytes.size.toLong() > BdbakFormatLimits.MAX_ARCHIVE_BYTES) {
                return@withContext EncryptedRestoreResult(
                    restored = 0,
                    failed = 0,
                    error = EncryptedRestoreError.ARCHIVE_TOO_LARGE
                )
            }

            when (val stageResult = BdbakRestoreStager().stage(archiveBytes, password)) {
                is BdbakRestoreStageResult.Invalid -> EncryptedRestoreResult(
                    restored = 0,
                    failed = 0,
                    error = stageResult.toEncryptedRestoreError()
                )
                is BdbakRestoreStageResult.Success -> {
                    staged = stageResult
                    val commit = commitBdbakRestore(stageResult)
                    EncryptedRestoreResult(
                        restored = commit.restored,
                        failed = commit.failed,
                        error = if (commit.hasIssues) EncryptedRestoreError.COMMIT_FAILED else null
                    )
                }
            }
        } catch (_: Exception) {
            EncryptedRestoreResult(
                restored = 0,
                failed = staged?.entries?.size ?: 0,
                error = EncryptedRestoreError.RESTORE_FAILED
            )
        } finally {
            staged?.entries?.forEach { it.plainBytes.fill(0) }
            password.close()
        }
    }

    private fun querySize(sourceUri: OperationalUri): Long? =
        context.contentResolver.query(
            sourceUri.unwrapForOperation(),
            arrayOf(OpenableColumns.SIZE),
            null,
            null,
            null
        )?.useSizeColumn()

    private fun Cursor.useSizeColumn(): Long? =
        if (moveToFirst()) {
            getColumnIndex(OpenableColumns.SIZE)
                .takeIf { it >= 0 }
                ?.let(::getLong)
                ?.takeIf { it >= 0L }
        } else {
            null
        }

    private fun BdbakRestoreStageResult.Invalid.toEncryptedRestoreError(): EncryptedRestoreError =
        when {
            error == BdbakRestoreStageError.DECRYPTION_FAILED ||
                formatError == BdbakFormatError.DECRYPTION_FAILED -> EncryptedRestoreError.WRONG_PASSWORD
            error == BdbakRestoreStageError.EMPTY_ARCHIVE -> EncryptedRestoreError.EMPTY_ARCHIVE
            else -> EncryptedRestoreError.INVALID_ARCHIVE
        }
}

internal fun InputStream.readBdbakArchiveBytes(
    maxBytes: Long = BdbakFormatLimits.MAX_ARCHIVE_BYTES
): ArchiveReadResult {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = read(buffer)
            if (read == -1) break
            total += read.toLong()
            if (total > maxBytes) return ArchiveReadResult.TooLarge
            output.write(buffer, 0, read)
        }
        return ArchiveReadResult.Success(output.toByteArray())
}

internal sealed interface ArchiveReadResult {
    data class Success(val bytes: ByteArray) : ArchiveReadResult
    data object TooLarge : ArchiveReadResult
}

internal data class EncryptedRestoreResult(
    val restored: Int,
    val failed: Int,
    val error: EncryptedRestoreError?
) {
    val hasIssues: Boolean = failed > 0 || error != null
}

internal enum class EncryptedRestoreError {
    READ_FAILED,
    ARCHIVE_TOO_LARGE,
    INVALID_ARCHIVE,
    WRONG_PASSWORD,
    EMPTY_ARCHIVE,
    COMMIT_FAILED,
    RESTORE_FAILED
}
