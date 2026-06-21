package com.rafaelpaula.beamdocs.scanner.ui

import android.app.Activity
import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.core.billing.FeatureManager
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.ScanPageQuota
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.scanner.usecase.CommitScannedDocumentRequest
import com.rafaelpaula.beamdocs.scanner.usecase.CreatePendingScanSessionResult
import com.rafaelpaula.beamdocs.scanner.usecase.CreatePendingScanSessionUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ScanViewModel @Inject constructor(
    private val scannerClient: ScannerClient,
    private val pdfFileManager: PdfFileManager,
    private val createPendingScanSessionUseCase: CreatePendingScanSessionUseCase,
    private val settingsRepository: DocumentSettingsRepository,
    private val proAccessManager: ProAccessManager,
    private val featureManager: FeatureManager,
    private val analytics: AnalyticsTracker,
    private val errorTracker: ErrorTracker
) : ViewModel() {

    private var isProUnlocked = false
    private var scanQuota = ScanPageQuota(usedPages = 0)

    init {
        viewModelScope.launch {
            proAccessManager.isProUnlockedFlow.collect {
                isProUnlocked = it
            }
        }
        viewModelScope.launch {
            settingsRepository.scanPageQuotaFlow.collect {
                scanQuota = it
            }
        }
    }

    val scanPageQuota: StateFlow<ScanPageQuota> = settingsRepository.scanPageQuotaFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ScanPageQuota(usedPages = 0))

    private val _uiState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    private var currentFlowId: String = ""
    private var scanRequiresSignature: Boolean = false
    private var scanInFlight: Boolean = false

    /** Start the ML Kit scanner flow. */
    fun startScan(
        activity: Activity,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        requiresSignature: Boolean = false
    ) {
        if (isScanStartBlocked()) return
        if (!isProUnlocked && scanQuota.remainingPages <= 0) {
            analytics.trackPdfSaveFailed(currentFlowId, "free_monthly_page_limit_exceeded")
            _uiState.value = ScanUiState.Error(ScanError.FreePageLimitReached)
            return
        }
        currentFlowId = UUID.randomUUID().toString()
        scanRequiresSignature = requiresSignature
        scanInFlight = true
        analytics.trackScanStarted(currentFlowId)
        _uiState.value = ScanUiState.Scanning
        val pageLimit = featureManager.getScanPageLimitPerSession(
            remainingPages = scanQuota.remainingPages,
            isPro = isProUnlocked
        )
        scannerClient.startScan(activity, launcher, pageLimit) { _, e ->
            analytics.trackPdfSaveFailed(currentFlowId, "intent_failed")
            errorTracker.logNonFatal(e, "scan_start_failed")
            resetScanInFlight()
            _uiState.value = ScanUiState.Error(ScanError.ScannerUnavailable)
        }
    }

    /** Handle the result returned from the ML Kit scanner Activity. */
    fun handleScanResult(resultCode: Int, data: Intent?) {
        viewModelScope.launch {
            val result = scannerClient.parseResult(resultCode, data)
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

            if (!isProUnlocked && result.pageCount > scanQuota.remainingPages) {
                analytics.trackPdfSaveFailed(currentFlowId, "free_monthly_page_limit_exceeded")
                resetScanInFlight()
                _uiState.value = ScanUiState.Error(ScanError.FreePageLimitReached)
                return@launch
            }

            val defaultFileName = pdfFileManager.generateFileName(isProUnlocked)
            createReviewSession(
                requestedName = defaultFileName.removeSuffix(".pdf"),
                fallbackFileName = defaultFileName,
                uri = OperationalUri.from(result.uri),
                reportedPageCount = result.pageCount,
                sourceType = SOURCE_TYPE_SCAN,
                requiresSignature = scanRequiresSignature
            )
        }
    }

    fun importPdf(uri: OperationalUri) {
        currentFlowId = UUID.randomUUID().toString()
        scanRequiresSignature = false
        viewModelScope.launch {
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
                isProUnlocked = isProUnlocked
            )
        )) {
            is CreatePendingScanSessionResult.Success -> {
                analytics.trackPdfSaved(currentFlowId, result.pageCount)
                resetScanInFlight()
                _uiState.value = successState(result.sessionId)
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

    /** Reset state back to Idle (e.g. after error dialog dismiss). */
    fun resetState() {
        _uiState.value = ScanUiState.Idle
    }
}
