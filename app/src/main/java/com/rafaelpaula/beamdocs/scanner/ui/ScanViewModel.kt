package com.rafaelpaula.beamdocs.scanner.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.file.NotEnoughSpaceException
import com.rafaelpaula.beamdocs.core.file.PdfValidationError
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.core.billing.FeatureManager
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.ScanPageQuota
import com.rafaelpaula.beamdocs.core.billing.PurchaseManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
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
    private val featureManager: FeatureManager,
    private val ocrScheduler: OcrScheduler,
    private val analytics: AnalyticsTracker,
    private val errorTracker: ErrorTracker,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private var isProUnlocked = false
    private var scanQuota = ScanPageQuota(usedPages = 0)

    init {
        viewModelScope.launch {
            purchaseManager.isProUnlockedFlow.collect {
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

    /** Start the ML Kit scanner flow. */
    fun startScan(
        activity: Activity,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        requiresSignature: Boolean = false
    ) {
        if (!isProUnlocked && scanQuota.remainingPages <= 0) {
            analytics.trackPdfSaveFailed(currentFlowId, "free_monthly_page_limit_exceeded")
            _uiState.value = ScanUiState.Error(ScanError.FreePageLimitReached)
            return
        }
        currentFlowId = UUID.randomUUID().toString()
        scanRequiresSignature = requiresSignature
        analytics.trackScanStarted(currentFlowId)
        _uiState.value = ScanUiState.Scanning
        val pageLimit = featureManager.getScanPageLimitPerSession(
            remainingPages = scanQuota.remainingPages,
            isPro = isProUnlocked
        )
        scannerClient.startScan(activity, launcher, pageLimit) { e ->
            analytics.trackPdfSaveFailed(currentFlowId, "intent_failed")
            errorTracker.logNonFatal(e, "scan_start_failed")
            _uiState.value = ScanUiState.Error(ScanError.ScannerUnavailable)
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
                    _uiState.value = ScanUiState.Error(ScanError.ScanFailed)
                }
                return@launch
            }

            val scanSuccess = result.getOrNull() ?: return@launch
            analytics.trackScanCompleted(currentFlowId)

            if (!isProUnlocked && scanSuccess.pageCount > scanQuota.remainingPages) {
                analytics.trackPdfSaveFailed(currentFlowId, "free_monthly_page_limit_exceeded")
                _uiState.value = ScanUiState.Error(ScanError.FreePageLimitReached)
                return@launch
            }

            val defaultName = pdfFileManager.generateFileName(isProUnlocked).removeSuffix(".pdf")
            saveDocument(
                name = defaultName,
                uri = scanSuccess.pdfUri,
                pageCount = scanSuccess.pageCount,
                sourceType = SOURCE_TYPE_SCAN,
                requiresSignature = scanRequiresSignature
            )
        }
    }

    fun importPdf(uri: Uri) {
        currentFlowId = UUID.randomUUID().toString()
        scanRequiresSignature = false
        viewModelScope.launch {
            val displayName = resolveDisplayName(uri)
                ?: pdfFileManager.generateFileName(isProUnlocked)
            saveDocument(
                name = displayName.removeSuffix(".pdf"),
                uri = uri,
                pageCount = null,
                sourceType = SOURCE_TYPE_IMPORT,
                requiresSignature = false,
                successState = { id -> ScanUiState.ImportSuccess(id) }
            )
        }
    }

    private suspend fun saveDocument(
        name: String,
        uri: Uri,
        pageCount: Int?,
        sourceType: String,
        requiresSignature: Boolean,
        successState: (Long) -> ScanUiState = { id -> ScanUiState.Success(id) }
    ) {
        _uiState.value = ScanUiState.Saving
        analytics.trackPdfSaveStarted(currentFlowId)

        val fileName = if (name.endsWith(".pdf")) name else "$name.pdf"
        val savedPath = try {
            pdfFileManager.savePdf(uri, fileName)
        } catch (e: NotEnoughSpaceException) {
            analytics.trackPdfSaveFailed(currentFlowId, "no_storage")
            _uiState.value = ScanUiState.Error(ScanError.NoStorage)
            return
        }

        if (savedPath == null) {
            analytics.trackPdfSaveFailed(currentFlowId, "save_io_error")
            _uiState.value = ScanUiState.Error(ScanError.SaveFailed)
            return
        }

        val validation = pdfFileManager.validatePdfFile(savedPath)
        if (validation is PdfValidationResult.Invalid) {
            pdfFileManager.deleteFile(savedPath)
            analytics.trackPdfSaveFailed(currentFlowId, "pdf_validation_${validation.error.analyticsKey}")
            _uiState.value = ScanUiState.Error(validation.error.toScanError())
            return
        }
        val resolvedPageCount = (validation as PdfValidationResult.Valid).pageCount
        if (pageCount != null && pageCount != resolvedPageCount) {
            Timber.d("ScanViewModel: ML Kit page count $pageCount corrected to $resolvedPageCount after PDF validation")
        }
        val thumbnailPath = pdfFileManager.generateThumbnail(savedPath)

        val docId = try {
            repository.saveDocument(
                fileName = fileName,
                fileUri = savedPath,
                thumbnailUri = thumbnailPath,
                pageCount = resolvedPageCount,
                requiresSignature = requiresSignature,
                sourceType = sourceType,
                isPending = true
            )
        } catch (e: Exception) {
            Timber.e(e, "Failed to save document to database")
            errorTracker.logNonFatal(e, "db_save_failed")
            _uiState.value = ScanUiState.Error(ScanError.SaveFailed)
            return
        }

        analytics.trackPdfSaved(currentFlowId, resolvedPageCount)
        
        Timber.d("ScanViewModel: Pending document created successfully with ID: $docId. Emitting Success state.")
        _uiState.value = successState(docId)
        
        // Enqueue background OCR
        enqueueOcrWork(docId)
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else null
                }
        } catch (e: Exception) {
            Timber.e(e, "Failed to resolve imported PDF display name")
            null
        }
    }

    private fun enqueueOcrWork(docId: Long) {
        viewModelScope.launch {
            try {
                repository.updateOcrStatus(docId, null, OcrStatus.PENDING)
                ocrScheduler.enqueue(docId)
            } catch (e: Exception) {
                Timber.e(e, "Failed to enqueue OCR work for document $docId")
                errorTracker.logNonFatal(e, "ocr_enqueue_failed")
                repository.updateOcrStatus(docId, null, OcrStatus.FAILED)
            }
        }
    }

    /** Reset state back to Idle (e.g. after error dialog dismiss). */
    fun resetState() {
        _uiState.value = ScanUiState.Idle
    }
}

private val PdfValidationError.analyticsKey: String
    get() = when (this) {
        PdfValidationError.FileMissing -> "file_missing"
        PdfValidationError.TooLarge -> "too_large"
        PdfValidationError.Empty -> "empty"
        PdfValidationError.TooManyPages -> "too_many_pages"
        PdfValidationError.Unreadable -> "unreadable"
    }

private fun PdfValidationError.toScanError(): ScanError {
    return when (this) {
        PdfValidationError.TooLarge -> ScanError.PdfTooLarge
        PdfValidationError.TooManyPages -> ScanError.PdfTooManyPages
        PdfValidationError.FileMissing,
        PdfValidationError.Empty,
        PdfValidationError.Unreadable -> ScanError.PdfUnreadable
    }
}
