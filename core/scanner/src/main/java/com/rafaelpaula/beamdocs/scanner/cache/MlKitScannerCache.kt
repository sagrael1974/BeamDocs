package com.rafaelpaula.beamdocs.scanner.cache

import com.rafaelpaula.beamdocs.core.common.Constants.PDF_EXTENSION
import com.rafaelpaula.beamdocs.core.file.ExternalScannerCache
import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverOwner
import java.io.File
import javax.inject.Inject

/**
 * The directory ML Kit's document scanner writes its plaintext result PDFs into, inside `cacheDir`.
 * Its only definition (SEC2i-b): the cleaner, the leftover owner and the App Lock wipe all reach it
 * through this module.
 */
internal const val MLKIT_SCANNER_CACHE_DIR = "mlkit_docscan_ui_client"

/**
 * `mlkit_docscan_ui_client/<scan>.pdf`, the whole scan the ML Kit scanner leaves in plaintext
 * (SEC2i). [AndroidScannerOutputCleaner] removes it after a successful import or signature; this
 * owner takes what that left (import failure, cancellation after commit, a failed cleanup).
 */
class MlKitScannerOutputOwner @Inject constructor() : ProcessLeftoverOwner {
    override fun directoryIn(cacheDir: File, filesDir: File): File = File(cacheDir, MLKIT_SCANNER_CACHE_DIR)

    override fun isLeftoverName(fileName: String): Boolean = fileName.endsWith(PDF_EXTENSION, ignoreCase = true)
}

/** The ML Kit scanner directory as the App Lock wipe sees it: emptied unless a scanner is active. */
class MlKitScannerAppLockCache @Inject constructor() : ExternalScannerCache {
    override fun directoryIn(cacheDir: File): File = File(cacheDir, MLKIT_SCANNER_CACHE_DIR)
}
