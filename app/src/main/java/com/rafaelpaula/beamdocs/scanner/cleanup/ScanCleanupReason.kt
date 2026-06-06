package com.rafaelpaula.beamdocs.scanner.cleanup

enum class ScanCleanupReason {
    InputOpenFailed,
    PageCountInvalid,
    RendererOpenFailed,
    PageOpenFailed,
    PolicyLimitExceeded,
    RenderSizeTooSmall,
    WriteFailed,
    ValidationFailed,
    OutOfMemory,
    TempFileCleanupFailed
}
