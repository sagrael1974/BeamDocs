package com.rafaelpaula.beamdocs.scanner.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutput
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutputCleaner
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.usecase.CheckDocumentCreationCapacityUseCase
import com.rafaelpaula.beamdocs.scanner.usecase.CommitScannedDocumentRequest
import com.rafaelpaula.beamdocs.scanner.usecase.CreatePendingScanSessionResult
import com.rafaelpaula.beamdocs.scanner.usecase.CreatePendingScanSessionUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ScanViewModel @Inject constructor(
    private val pdfFileManager: PdfFileManager,
    private val createPendingScanSessionUseCase: CreatePendingScanSessionUseCase,
    private val proAccessManager: ProAccessManager,
    private val checkDocumentCreationCapacity: CheckDocumentCreationCapacityUseCase,
    private val analytics: AnalyticsTracker,
    private val scannerOutputCleaner: ScannerOutputCleaner
) : ViewModel() {

    private var isProUnlocked = false
    init {
        viewModelScope.launch {
            proAccessManager.isProUnlockedFlow.collect {
                isProUnlocked = it
            }
        }
    }

    private val _uiState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    private val _uiEffects = MutableSharedFlow<ScanUiEffect>(extraBufferCapacity = 1)
    val uiEffects: SharedFlow<ScanUiEffect> = _uiEffects.asSharedFlow()

    private var currentFlowId: String = ""
    private var scanRequiresSignature: Boolean = false
    private var scanInFlight: Boolean = false

    /** Start the ML Kit scanner flow. */
    fun startScan(
        requiresSignature: Boolean = false
    ) {
        if (isScanStartBlocked()) return
        currentFlowId = UUID.randomUUID().toString()
        scanRequiresSignature = requiresSignature
        scanInFlight = true
        viewModelScope.launch {
            if (!hasCreationCapacity()) {
                analytics.trackPdfSaveFailed(currentFlowId, "document_capacity_reached_preflight")
                resetScanInFlight()
                _uiState.value = ScanUiState.Error(ScanError.DocumentLimitReached)
                return@launch
            }
            analytics.trackScanStarted(currentFlowId)
            _uiState.value = ScanUiState.Scanning
            _uiEffects.emit(ScanUiEffect.LaunchScanner(pageLimit = MAX_SCANNER_PAGES))
        }
    }

    /** Handle the result returned from the ML Kit scanner Activity. */
    fun onScannerResult(result: ScannerResult) {
        viewModelScope.launch {
            when (result) {
                ScannerResult.Cancelled -> {
                    analytics.trackScanCancelled(currentFlowId)
                    resetScanInFlight()
                    _uiState.value = ScanUiState.Cancelled
                    return@launch
                }
                ScannerResult.ScannerUnavailable -> {
                    analytics.trackPdfSaveFailed(currentFlowId, "scanner_unavailable")
                    resetScanInFlight()
                    _uiState.value = ScanUiState.Error(ScanError.ScannerUnavailable)
                    return@launch
                }
                ScannerResult.ScanFailed -> {
                    analytics.trackPdfSaveFailed(currentFlowId, "scan_failed")
                    resetScanInFlight()
                    _uiState.value = ScanUiState.Error(ScanError.ScanFailed)
                    return@launch
                }
                is ScannerResult.PdfReady -> Unit
            }

            analytics.trackScanCompleted(currentFlowId)

            val defaultFileName = pdfFileManager.generateFileName(isProUnlocked)
            createReviewSession(
                requestedName = defaultFileName.removeSuffix(".pdf"),
                fallbackFileName = defaultFileName,
                uri = result.uri,
                reportedPageCount = result.pageCount,
                sourceType = SOURCE_TYPE_SCAN,
                requiresSignature = scanRequiresSignature,
                scannerOutput = result.output
            )
        }
    }

    fun importPdf(uri: OperationalUri) {
        currentFlowId = UUID.randomUUID().toString()
        scanRequiresSignature = false
        viewModelScope.launch {
            if (!hasCreationCapacity()) {
                analytics.trackPdfSaveFailed(currentFlowId, "document_capacity_reached_preflight")
                _uiState.value = ScanUiState.Error(ScanError.DocumentLimitReached)
                return@launch
            }
            createReviewSession(
                requestedName = null,
                fallbackFileName = pdfFileManager.generateFileName(isProUnlocked),
                uri = uri,
                reportedPageCount = null,
                sourceType = SOURCE_TYPE_IMPORT,
                requiresSignature = false,
                successState = { sessionId -> ScanUiState.ImportReviewSessionReady(sessionId) }
            )
        }
    }

    private suspend fun createReviewSession(
        requestedName: String?,
        fallbackFileName: String,
        uri: OperationalUri,
        reportedPageCount: Int?,
        sourceType: String,
        requiresSignature: Boolean,
        scannerOutput: ScannerOutput? = null,
        successState: (String) -> ScanUiState = { sessionId -> ScanUiState.ReviewSessionReady(sessionId) }
    ) {
        _uiState.value = ScanUiState.Saving
        analytics.trackPdfSaveStarted(currentFlowId)

        when (val result = createPendingScanSessionUseCase(
            CommitScannedDocumentRequest(
                requestedName = requestedName,
                fallbackFileName = fallbackFileName,
                uri = uri,
                reportedPageCount = reportedPageCount,
                sourceType = sourceType,
                requiresSignature = requiresSignature,
            )
        )) {
            is CreatePendingScanSessionResult.Success -> {
                analytics.trackPdfSaved(currentFlowId, result.pageCount)
                resetScanInFlight()
                _uiState.value = successState(result.sessionId)
                // The session committed its own copy, so the scanner's plaintext PDF has served its
                // purpose (SEC2i). A failed cleanup is counted by the cleaner and never undoes the
                // import; on failure below the file is the only copy and stays for the sweep.
                scannerOutput?.let { scannerOutputCleaner.discard(it) }
            }
            is CreatePendingScanSessionResult.Failure -> {
                analytics.trackPdfSaveFailed(currentFlowId, result.analyticsKey)
                resetScanInFlight()
                _uiState.value = ScanUiState.Error(result.error)
            }
        }
    }

    private fun isScanStartBlocked(): Boolean {
        return scanInFlight || _uiState.value is ScanUiState.Scanning || _uiState.value is ScanUiState.Saving
    }

    private fun resetScanInFlight() {
        scanInFlight = false
    }

    private suspend fun hasCreationCapacity(): Boolean = checkDocumentCreationCapacity().hasCapacity

    /** Reset state back to Idle (e.g. after error dialog dismiss). */
    fun resetState() {
        _uiState.value = ScanUiState.Idle
    }
}

private const val MAX_SCANNER_PAGES = 30
