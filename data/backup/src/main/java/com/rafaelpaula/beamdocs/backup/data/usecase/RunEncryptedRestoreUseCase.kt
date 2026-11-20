package com.rafaelpaula.beamdocs.backup.data.usecase

import android.content.Context
import android.database.Cursor
import android.provider.OpenableColumns
import com.rafaelpaula.beamdocs.backup.data.BdbakFormatError
import com.rafaelpaula.beamdocs.backup.data.BdbakFormatLimits
import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStageError
import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStageResult
import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStager
import com.rafaelpaula.beamdocs.backup.data.BdbakSavedSignatureAccess
import com.rafaelpaula.beamdocs.backup.data.BdbakSavedSignaturePng
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreSignatureOutcome
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import kotlinx.coroutines.CancellationException
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import javax.inject.Inject

/**
 * Restores an encrypted `.bdbak` archive.
 *
 * The archive is read sequentially and each entry is decrypted straight to a staging file, so
 * neither the archive nor the decrypted library is ever held in memory. The staging directory is
 * wiped in `finally` on every path, including success and cancellation.
 *
 * [password] belongs to this call and is closed on every exit, including a caller cancelled before
 * the restore starts: `withContext` refuses such a caller before its block, so the close sits
 * outside it.
 *
 * The decrypted workspace entry never reaches the staging directory: the stager keeps it in memory
 * and it is wiped in the same `finally` (BK2c). An archived saved signature is validated before the
 * commit and written only after it succeeded, never inside or before it; a failed commit leaves the
 * device's signature untouched.
 */
class RunEncryptedRestoreUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val commitBdbakRestore: CommitBdbakRestoreUseCase,
    private val savedSignatures: BdbakSavedSignatureAccess,
    private val dispatchers: CoroutineDispatchers
) {
    suspend operator fun invoke(
        source: OperationalUri,
        password: WipeablePassword
    ): EncryptedRestoreResult = password.use { restore(source, password) }

    private suspend fun restore(
        source: OperationalUri,
        password: WipeablePassword
    ): EncryptedRestoreResult = withContext(dispatchers.io) {
        val stagingDir = File(context.cacheDir, STAGING_DIR)
        var stagedCount = 0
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

            stagingDir.wipe()
            val stageResult = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BufferedInputStream(input, STREAM_BUFFER_BYTES).use { buffered ->
                    BdbakRestoreStager(stagingDir).stage(buffered, password)
                }
            } ?: return@withContext EncryptedRestoreResult(
                restored = 0,
                failed = 0,
                error = EncryptedRestoreError.READ_FAILED
            )

            when (stageResult) {
                is BdbakRestoreStageResult.Invalid -> EncryptedRestoreResult(
                    restored = 0,
                    failed = 0,
                    error = stageResult.toEncryptedRestoreError()
                )
                is BdbakRestoreStageResult.Success -> {
                    staged = stageResult
                    stagedCount = stageResult.documentEntries.size
                    if (stagedCount == 0) {
                        // A workspace payload without documents restores nothing; saying so beats
                        // reporting a silent success.
                        EncryptedRestoreResult(
                            restored = 0,
                            failed = 0,
                            error = EncryptedRestoreError.EMPTY_ARCHIVE
                        )
                    } else {
                        val commit = commitBdbakRestore(stageResult, savedSignatures.decoder)
                        val error = when {
                            commit.invalidArchive -> EncryptedRestoreError.INVALID_ARCHIVE
                            commit.hasIssues -> EncryptedRestoreError.COMMIT_FAILED
                            else -> null
                        }
                        EncryptedRestoreResult(
                            restored = commit.restored,
                            failed = commit.failed,
                            error = error,
                            savedSignature = restoreSignatureAfterCommit(commit.savedSignature.takeIf { error == null })
                        )
                    }
                }
            }
        } catch (_: OutOfMemoryError) {
            EncryptedRestoreResult(
                restored = 0,
                failed = stagedCount,
                error = EncryptedRestoreError.ARCHIVE_TOO_LARGE
            )
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
            EncryptedRestoreResult(
                restored = 0,
                failed = stagedCount,
                error = EncryptedRestoreError.RESTORE_FAILED
            )
        } finally {
            staged?.wipeWorkspace()
            stagingDir.wipe()
        }
    }

    /** Runs after a committed restore only; the documents' outcome never depends on it. */
    private suspend fun restoreSignatureAfterCommit(png: BdbakSavedSignaturePng?): EncryptedRestoreSignatureOutcome {
        png ?: return EncryptedRestoreSignatureOutcome.NOT_IN_ARCHIVE
        return try {
            savedSignatures.restore(png)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            EncryptedRestoreSignatureOutcome.FAILED
        } finally {
            png.wipe()
        }
    }

    private fun File.wipe() {
        runCatching {
            listFiles()?.forEach { file -> file.delete() }
            delete()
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
            // Checked first: a damaged archive is never reported as a wrong password (BK4b).
            error == BdbakRestoreStageError.DAMAGED -> EncryptedRestoreError.DAMAGED_ARCHIVE
            error == BdbakRestoreStageError.DECRYPTION_FAILED ||
                formatError == BdbakFormatError.DECRYPTION_FAILED -> EncryptedRestoreError.WRONG_PASSWORD
            error == BdbakRestoreStageError.EMPTY_ARCHIVE -> EncryptedRestoreError.EMPTY_ARCHIVE
            formatError == BdbakFormatError.ARCHIVE_TOO_LARGE -> EncryptedRestoreError.ARCHIVE_TOO_LARGE
            else -> EncryptedRestoreError.INVALID_ARCHIVE
        }

    private companion object {
        const val STAGING_DIR = "BdbakRestoreStaging"
        const val STREAM_BUFFER_BYTES = 256 * 1024
    }
}
