package com.rafaelpaula.beamdocs.core.file

import java.io.File

/**
 * A cache directory an external scanner library writes plaintext into (SEC2i-b). The scanner module
 * contributes it into a set; [AndroidSensitiveOperationCacheCleaner.clearReadableCaches] empties it on
 * the App Lock wipe unless a scanner is active. Storage never names the directory itself.
 */
interface ExternalScannerCache {
    fun directoryIn(cacheDir: File): File
}
