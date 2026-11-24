package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutput
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutputCleaner
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutputCleanup
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import javax.inject.Inject
import javax.inject.Singleton

/** The directory ML Kit's document scanner writes its plaintext result PDFs into, inside `cacheDir`. */
internal const val MLKIT_SCANNER_CACHE_DIR = "mlkit_docscan_ui_client"

/**
 * The one deletion rule for a scanner result (SEC2i). A file goes only when both hold: it arrived
 * typed as a [ScannerOutput] (ML Kit origin, never a picked or imported file), and its canonical
 * path lies inside the canonical [MLKIT_SCANNER_CACHE_DIR]. Both sides are canonicalised, so
 * `/data/user/0` against `/data/data` still matches and `..` or a link out of the directory does
 * not. Only that one regular file is deleted, never the directory or its other files.
 *
 * The outcome is logged as one fixed code with counts; no name or path is logged.
 */
@Singleton
class AndroidScannerOutputCleaner internal constructor(
    private val cacheDir: () -> File,
    private val dispatchers: CoroutineDispatchers,
    private val privacyLogger: PrivacyLogger,
    private val deleteFile: (File) -> Boolean
) : ScannerOutputCleaner {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        dispatchers: CoroutineDispatchers,
        privacyLogger: PrivacyLogger
    ) : this({ context.cacheDir }, dispatchers, privacyLogger, File::delete)

    override suspend fun discard(output: ScannerOutput): ScannerOutputCleanup {
        val outcome = withContext(dispatchers.io) {
            try {
                discardNow(output)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ScannerOutputCleanup.FAILED
            }
        }
        privacyLogger.debug(
            SafeErrorCode.of("scanner_output_cleanup"),
            PrivacyMetadata.of(
                "removed" to PrivacySafeString.count(if (outcome == ScannerOutputCleanup.REMOVED) 1 else 0),
                "failed" to PrivacySafeString.count(if (outcome == ScannerOutputCleanup.FAILED) 1 else 0),
                "outcome" to PrivacySafeString.safe(outcome.code)
            )
        )
        return outcome
    }

    private fun discardNow(output: ScannerOutput): ScannerOutputCleanup {
        val uri = output.uri.unwrapForOperation()
        if (uri.scheme != FILE_SCHEME) return ScannerOutputCleanup.REFUSED
        val path = uri.path ?: return ScannerOutputCleanup.REFUSED
        val root = File(cacheDir(), MLKIT_SCANNER_CACHE_DIR).canonicalFile
        val file = File(path).canonicalFile
        if (!file.path.startsWith(root.path + File.separator)) return ScannerOutputCleanup.REFUSED
        val nioPath = file.toPath()
        if (!Files.exists(nioPath, LinkOption.NOFOLLOW_LINKS)) return ScannerOutputCleanup.NOT_FOUND
        if (!Files.isRegularFile(nioPath, LinkOption.NOFOLLOW_LINKS)) return ScannerOutputCleanup.REFUSED
        return if (deleteFile(file)) ScannerOutputCleanup.REMOVED else ScannerOutputCleanup.FAILED
    }

    private companion object {
        const val FILE_SCHEME = "file"
    }
}
