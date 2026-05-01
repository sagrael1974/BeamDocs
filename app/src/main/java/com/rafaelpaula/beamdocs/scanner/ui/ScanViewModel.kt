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
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.billing.PurchaseManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.rafaelpaula.beamdocs.documents.data.worker.OcrWorker
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import timber.log.Timber

@HiltViewModel
class ScanViewModel @Inject constructor(
    private val scannerClient: ScannerClient,
    private val pdfFileManager: PdfFileManager,
    private val repository: DocumentsRepository,
    private val settingsRepository: SettingsRepository,
    private val purchaseManager: PurchaseManager,
    private val workManager: WorkManager,
    private val analytics: AnalyticsTracker,
    private val errorTracker: ErrorTracker
) : ViewModel() {

    private var isProUnlocked = false

    init {
        viewModelScope.launch {
            purchaseManager.isProUnlockedFlow.collect {
                isProUnlocked = it
            }
        }
    }

    private val _uiState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    private var currentFlowId: String = ""

    /** Start the ML Kit scanner flow. */
    fun startScan(activity: Activity, launcher: ActivityResultLauncher<IntentSenderRequest>) {
        currentFlowId = UUID.randomUUID().toString()
        analytics.trackScanStarted(currentFlowId)
        _uiState.value = ScanUiState.Scanning
        scannerClient.startScan(activity, launcher, isProUnlocked) { e ->
            analytics.trackPdfSaveFailed(currentFlowId, "intent_failed")
            errorTracker.logNonFatal(e, "scan_start_failed")
            _uiState.value = ScanUiState.Error("ERROR_SCAN_FAILED")
        }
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
                    _uiState.value = ScanUiState.Error("ERROR_SCAN_FAILED")
                }
                return@launch
            }

            val scanSuccess = result.getOrNull() ?: return@launch
            analytics.trackScanCompleted(currentFlowId)

            // Soft Limit Check
            if (!isProUnlocked && scanSuccess.pageCount > 1) {
                analytics.trackPdfSaveFailed(currentFlowId, "free_limit_exceeded")
                _uiState.value = ScanUiState.Error("ERROR_PRO_LIMIT")
                return@launch
            }

            val defaultName = pdfFileManager.generateFileName(isProUnlocked).removeSuffix(".pdf")

            if (isProUnlocked) {
                // PRO: Request rename before saving
                _uiState.value = ScanUiState.RenameRequest(
                    defaultName = defaultName,
                    pdfUri = scanSuccess.pdfUri,
                    pageCount = scanSuccess.pageCount
                )
            } else {
                // FREE: Save immediately
                saveDocument(defaultName, scanSuccess.pdfUri, scanSuccess.pageCount)
            }
        }
    }

    /** Called when user confirms the name in PRO rename dialog, or directly for FREE users. */
    fun confirmSave(name: String, uri: android.net.Uri, pageCount: Int) {
        viewModelScope.launch {
            saveDocument(name, uri, pageCount)
        }
    }

    private suspend fun saveDocument(name: String, uri: android.net.Uri, pageCount: Int) {
        _uiState.value = ScanUiState.Saving
        analytics.trackPdfSaveStarted(currentFlowId)

        val fileName = if (name.endsWith(".pdf")) name else "$name.pdf"
        val savedPath = try {
            pdfFileManager.savePdf(uri, fileName)
        } catch (e: NotEnoughSpaceException) {
            analytics.trackPdfSaveFailed(currentFlowId, "no_storage")
            _uiState.value = ScanUiState.Error("ERROR_NO_STORAGE")
            return
        }

        if (savedPath == null) {
            analytics.trackPdfSaveFailed(currentFlowId, "save_io_error")
            _uiState.value = ScanUiState.Error("ERROR_SAVE_FAILED")
            return
        }

        val thumbnailPath = pdfFileManager.generateThumbnail(savedPath)

        val docId = try {
            repository.saveDocument(
                fileName = fileName,
                fileUri = savedPath,
                thumbnailUri = thumbnailPath,
                pageCount = pageCount
            )
        } catch (e: Exception) {
            Timber.e(e, "Failed to save document to database")
            errorTracker.logNonFatal(e, "db_save_failed")
            _uiState.value = ScanUiState.Error("ERROR_SAVE_FAILED")
            return
        }

        analytics.trackPdfSaved(currentFlowId, pageCount)
        
        // Increment scan count for upsell logic
        settingsRepository.incrementScanCount()
        
        Timber.d("ScanViewModel: Document saved successfully with ID: $docId. Emitting Success state.")
        _uiState.value = ScanUiState.Success(documentId = docId)
        
        // Enqueue background OCR
        enqueueOcrWork(docId)
    }

    private fun enqueueOcrWork(docId: Long) {
        viewModelScope.launch {
            try {
                repository.updateOcrStatus(docId, null, OcrStatus.PENDING)
                
                val ocrWork = OneTimeWorkRequestBuilder<OcrWorker>()
                    .setInputData(workDataOf(OcrWorker.KEY_DOCUMENT_ID to docId))
                    .build()

                workManager.enqueueUniqueWork(
                    OcrWorker.getWorkName(docId),
                    androidx.work.ExistingWorkPolicy.REPLACE,
                    ocrWork
                )
            } catch (e: Exception) {
                Timber.e(e, "Failed to enqueue OCR work for document $docId")
                errorTracker.logNonFatal(e, "ocr_enqueue_failed")
            }
        }
    }

    /** Reset state back to Idle (e.g. after error dialog dismiss). */
    fun resetState() {
        _uiState.value = ScanUiState.Idle
    }
}
