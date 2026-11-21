package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionSeed
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionSource
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionUiState
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

/**
 * Header recognition of a pending document before it is saved.
 *
 * There are two sources for the same state. A STAGED result is recognised while the scan is still
 * being reviewed and arrives here as a [PreSaveHeaderRecognitionSeed]; a FINAL result is recognised
 * here, on demand, and is the fallback when no usable seed exists. A staged run that is still
 * running or already useful is never replaced by a final one — that is what
 * [shouldKeepStagedSeed] protects.
 *
 * A seed can arrive before the document it belongs to is on screen, so it is held until the ids
 * match. This class is unscoped, so its staged-session memory belongs to one workspace.
 */
class PreSaveHeaderRecognitionCoordinator @Inject constructor(
    private val pdfCommands: DocumentPdfCommands,
    private val errorTracker: ErrorTracker,
    private val privacyLogger: PrivacyLogger,
    private val pdfAccess: DocumentPdfAccess,
    private val clock: Clock
) {

    private val _state = MutableStateFlow(PreSaveHeaderRecognitionUiState.Idle)
    val state: StateFlow<PreSaveHeaderRecognitionUiState> = _state.asStateFlow()

    private var job: Job? = null
    private var documentId: Long? = null
    private var pendingSeed: PreSaveHeaderRecognitionSeed? = null
    private val appliedSeedSessions = mutableSetOf<String>()

    /** Runs the final recognition for [doc], unless a staged seed already covers it. */
    fun start(scope: CoroutineScope, doc: DocumentDetailUiModel) {
        if (!doc.isPending) return
        // Without a ref there is no artifact to recognise a header from; the detail route
        // already routes such a document to FileNotFound instead of this workspace.
        if (doc.pdfRef == null) return
        if (_state.value.shouldKeepStagedSeed()) return
        if (documentId == doc.id && job?.isActive == true) return

        job?.cancel()
        documentId = doc.id
        _state.value = PreSaveHeaderRecognitionUiState.Running.copy(
            source = PreSaveHeaderRecognitionSource.FINAL
        )
        privacyLogger.debug(
            SafeErrorCode.of("presave_header_final_fallback_started"),
            PrivacyMetadata.of("source" to PrivacySafeString.safe(SOURCE_FINAL))
        )
        job = scope.launch {
            val result = suspendRunCatching {
                val selected = pdfAccess.select(doc.id, DocumentPdfPurpose.SMART)
                    ?: return@suspendRunCatching PreSaveHeaderRecognitionResult(status = PreSaveHeaderRecognitionStatus.FAILED)
                pdfCommands.recognizePreSaveHeader(
                    pdfRef = selected.ref,
                    createdAtMillis = clock.millis()
                )
            }.getOrElse { error ->
                errorTracker.logNonFatal(error, "presave_header_recognition_failed")
                PreSaveHeaderRecognitionResult(status = PreSaveHeaderRecognitionStatus.FAILED)
            }
            if (documentId == doc.id) {
                _state.value = PreSaveHeaderRecognitionUiState(
                    status = result.status,
                    result = result,
                    source = PreSaveHeaderRecognitionSource.FINAL
                )
            }
        }
    }

    /** Stages [seed] and applies it as soon as its document is the one on screen. */
    fun seed(seed: PreSaveHeaderRecognitionSeed, currentDocumentId: Long?) {
        pendingSeed = seed
        applyPendingSeedIfReady(currentDocumentId)
    }

    fun applyPendingSeedIfReady(currentDocumentId: Long?) {
        val seed = pendingSeed ?: return
        if (currentDocumentId != seed.documentId) return
        if (!appliedSeedSessions.add(seed.sessionId) && seed.status == _state.value.status) {
            return
        }
        if (seed.source != PreSaveHeaderRecognitionSource.STAGED) return
        if (seed.status == PreSaveHeaderRecognitionStatus.FAILED) {
            if (_state.value.source == PreSaveHeaderRecognitionSource.STAGED) {
                _state.value = PreSaveHeaderRecognitionUiState.Idle
            }
            return
        }
        job?.cancel()
        job = null
        documentId = seed.documentId
        _state.value = PreSaveHeaderRecognitionUiState(
            status = seed.status,
            result = seed.result,
            source = seed.source
        )
        privacyLogger.debug(
            SafeErrorCode.of("presave_header_seed_applied"),
            PrivacyMetadata.of(
                "status" to PrivacySafeString.safe(seed.status.name.lowercase(Locale.US)),
                "confidenceBand" to PrivacySafeString.safe(
                    (seed.result?.confidenceBand ?: PreSaveHeaderConfidenceBand.NONE)
                        .name
                        .lowercase(Locale.US)
                ),
                "source" to PrivacySafeString.safe(SOURCE_STAGED)
            )
        )
    }

    /**
     * Stops a running recognition. [resetState] is false while saving or discarding, because the
     * screen is leaving and the last result must not flash back to idle first.
     */
    fun cancel(resetState: Boolean) {
        job?.cancel()
        job = null
        documentId = null
        if (resetState) {
            _state.value = PreSaveHeaderRecognitionUiState.Idle
        }
    }

    private fun PreSaveHeaderRecognitionUiState.shouldKeepStagedSeed(): Boolean =
        source == PreSaveHeaderRecognitionSource.STAGED &&
            (
                status == PreSaveHeaderRecognitionStatus.RUNNING ||
                    status == PreSaveHeaderRecognitionStatus.READY ||
                    status == PreSaveHeaderRecognitionStatus.NO_SIGNAL
                )

    private companion object {
        const val SOURCE_STAGED = "staged"
        const val SOURCE_FINAL = "final"
    }
}
