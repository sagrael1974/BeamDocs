package com.rafaelpaula.beamdocs.documents.data.scan.cleanup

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
