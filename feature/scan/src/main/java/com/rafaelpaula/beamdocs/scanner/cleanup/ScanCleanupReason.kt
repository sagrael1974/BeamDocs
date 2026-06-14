package com.rafaelpaula.beamdocs.scanner.cleanup

enum class ScanCleanupReason {
    InputOpenFailed,
    RenderFailed,
    WriteFailed,
    QualityGuardFailed,
    OutputValidationFailed,
    BitmapTooLarge,
    NoPages,
    OutOfMemory,
    TempFileCleanupFailed
}
