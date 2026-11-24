package com.rafaelpaula.beamdocs.scanner.scannerapi

import com.rafaelpaula.beamdocs.core.privacy.OperationalUri

/**
 * A PDF the ML Kit scanner wrote into the app's cache: the whole scan in plaintext. Only
 * [ScannerResult.PdfReady.output] creates one, so a picked or imported (SAF) file can never be
 * passed where a scanner output is required. The origin travels as this type, never inferred
 * from the path (SEC2i).
 */
class ScannerOutput internal constructor(val uri: OperationalUri) {
    override fun toString(): String = "ScannerOutput($uri)"
}

/**
 * Removes one [ScannerOutput] once its content is held elsewhere (the encrypted review copy, or
 * the saved/transient signature). The implementation owns the whole deletion rule; callers only
 * call it after their own success. It never throws an ordinary exception: a failed cleanup is
 * counted and leaves the file to the startup sweep, so it can never turn a success into a failure.
 */
interface ScannerOutputCleaner {
    suspend fun discard(output: ScannerOutput): ScannerOutputCleanup
}

/** What [ScannerOutputCleaner.discard] did; carries no name or path. */
enum class ScannerOutputCleanup(val code: String) {
    REMOVED("removed"),

    /** The file no longer exists (already removed, or ML Kit replaced it). */
    NOT_FOUND("not_found"),

    /** Not a file inside the scanner's own cache directory: left alone. */
    REFUSED("refused"),

    /** Deletion or inspection failed: the file stays for the startup sweep. */
    FAILED("failed")
}
