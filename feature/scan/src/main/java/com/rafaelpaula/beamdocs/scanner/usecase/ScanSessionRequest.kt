package com.rafaelpaula.beamdocs.scanner.usecase

import com.rafaelpaula.beamdocs.core.privacy.OperationalUri

/**
 * Input for staging a scan or import.
 *
 * Named after `CommitScannedDocumentUseCase`, which used to consume it and has
 * since been deleted as dead code. The live consumer is
 * [CreatePendingScanSessionUseCase], which creates a pending *session* – the
 * document row is written later by `FinalizePendingScanSessionUseCase`.
 */
data class CommitScannedDocumentRequest(
    val requestedName: String?,
    val fallbackFileName: String,
    val uri: OperationalUri,
    val reportedPageCount: Int?,
    val sourceType: String,
    val requiresSignature: Boolean,
    val isProUnlocked: Boolean,
    val processingMode: ScanProcessingMode = ScanProcessingMode.FAST
)

enum class ScanProcessingMode {
    FAST,
    HIGH_QUALITY
}
