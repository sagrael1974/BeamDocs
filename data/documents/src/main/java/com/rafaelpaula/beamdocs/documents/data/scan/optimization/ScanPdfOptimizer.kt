package com.rafaelpaula.beamdocs.documents.data.scan.optimization

sealed interface ScanPdfOptimizationResult {
    data class Optimized(
        val filePath: String,
        val originalBytes: Long,
        val optimizedBytes: Long,
        val pageCount: Int
    ) : ScanPdfOptimizationResult

    data class Skipped(val reason: ScanPdfOptimizationReason) : ScanPdfOptimizationResult
    data class Failed(val reason: ScanPdfOptimizationReason) : ScanPdfOptimizationResult
}

enum class ScanPdfOptimizationReason {
    Disabled,
    InvalidPageCount,
    TooManyPages,
    AlreadyOptimized,
    TooSmall,
    TooLarge,
    LowBytesPerPage,
    InputOpenFailed,
    OutputValidationFailed,
    RenderSizeUnavailable,
    RenderFailed,
    WriteFailed,
    TimeBudgetExceeded,
    TempFileCleanupFailed
}

interface ScanPdfOptimizer {
    suspend fun optimizeScannedPdf(inputPath: String): ScanPdfOptimizationResult
}
