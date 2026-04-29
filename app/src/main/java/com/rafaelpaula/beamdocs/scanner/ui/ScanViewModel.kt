package com.rafaelpaula.beamdocs.scanner.ui

import android.app.Activity
import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.file.NotEnoughSpaceException
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ScanViewModel @Inject constructor(
    private val scannerClient: ScannerClient,
    private val pdfFileManager: PdfFileManager,
    private val repository: DocumentsRepository,
    private val analytics: AnalyticsTracker,
    private val errorTracker: ErrorTracker
) : ViewModel() {

    private val _uiState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    private var currentFlowId: String = ""

    /** Start the ML Kit scanner flow. */
    fun startScan(activity: Activity, launcher: ActivityResultLauncher<IntentSenderRequest>) {
        currentFlowId = UUID.randomUUID().toString()
        analytics.trackScanStarted(currentFlowId)
        _uiState.value = ScanUiState.Scanning
        scannerClient.startScan(activity, launcher)
    }

    /** Handle the result returned from the ML Kit scanner Activity. */
    fun handleScanResult(resultCode: Int, data: Intent?) {
        viewModelScope.launch {
            val result = scannerClient.parseResult(resultCode, data)

            result.onFailure { throwable ->
                if (throwable is ScannerClient.ScanCancelledException) {
                    analytics.trackScanCancelled(currentFlowId)
                    _uiState.value = ScanUiState.Cancelled
                } else {
                    analytics.trackPdfSaveFailed(currentFlowId, throwable.javaClass.simpleName)
                    errorTracker.logNonFatal(throwable, "scan_failed")
                    _uiState.value = ScanUiState.Error("Nie udało się zakończyć skanowania.")
                }
                return@launch
            }

            val scanSuccess = result.getOrNull() ?: return@launch
            analytics.trackScanCompleted(currentFlowId)

            // Save PDF to app storage
            _uiState.value = ScanUiState.Saving
            analytics.trackPdfSaveStarted(currentFlowId)

            val fileName = pdfFileManager.generateFileName()
            val savedPath = try {
                pdfFileManager.savePdf(scanSuccess.pdfUri, fileName)
            } catch (e: NotEnoughSpaceException) {
                analytics.trackPdfSaveFailed(currentFlowId, "no_storage")
                _uiState.value = ScanUiState.Error("ERROR_NO_STORAGE")
                return@launch
            }

            if (savedPath == null) {
                analytics.trackPdfSaveFailed(currentFlowId, "save_io_error")
                _uiState.value = ScanUiState.Error("Nie udało się zapisać dokumentu PDF.")
                return@launch
            }

            val thumbnailPath = pdfFileManager.generateThumbnail(savedPath)

            val docId = repository.saveDocument(
                fileName = fileName,
                fileUri = savedPath,
                thumbnailUri = thumbnailPath,
                pageCount = scanSuccess.pageCount
            )

            analytics.trackPdfSaved(currentFlowId, scanSuccess.pageCount)
            _uiState.value = ScanUiState.Success(documentId = docId)
        }
    }

    /** Reset state back to Idle (e.g. after error dialog dismiss). */
    fun resetState() {
        _uiState.value = ScanUiState.Idle
    }
}
