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
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.scanner.cleanup.PdfScanEnhancer
import com.rafaelpaula.beamdocs.scanner.cleanup.ScanCleanupResult
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.core.billing.FeatureManager
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.ScanPageQuota
import com.rafaelpaula.beamdocs.core.billing.PurchaseManager
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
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
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ScanViewModel @Inject constructor(
    private val scannerClient: ScannerClient,
    private val pdfFileManager: PdfFileManager,
    private val documentStore: SecureDocumentStore,
    private val pdfScanEnhancer: PdfScanEnhancer,
    private val repository: DocumentsRepository,
    private val settingsRepository: DocumentSettingsRepository,
    private val purchaseManager: PurchaseManager,
    private val featureManager: FeatureManager,
    private val ocrScheduler: OcrScheduler,
    private val analytics: AnalyticsTracker,
    private val errorTracker: ErrorTracker,
    private val privacyLogger: PrivacyLogger,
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

            val defaultName = pdfFileManager.generateFileName(isProUnlocked).removeSuffix(".pdf")
            saveDocument(
                name = defaultName,
                uri = OperationalUri.from(result.uri),
                pageCount = result.pageCount,
                sourceType = SOURCE_TYPE_SCAN,
                requiresSignature = scanRequiresSignature
            )
        }
    }

    fun importPdf(uri: Uri) {
        currentFlowId = UUID.randomUUID().toString()
        scanRequiresSignature = false
        val sourceUri = OperationalUri.from(uri)
        viewModelScope.launch {
            if (!isImportablePdf(sourceUri)) {
                analytics.trackPdfSaveFailed(currentFlowId, "import_not_pdf")
                _uiState.value = ScanUiState.Error(ScanError.PdfUnreadable)
                return@launch
            }
            val displayName = resolveDisplayName(sourceUri)
                ?: pdfFileManager.generateFileName(isProUnlocked)
            saveDocument(
                name = displayName.removeSuffix(".pdf"),
                uri = sourceUri,
                pageCount = null,
                sourceType = SOURCE_TYPE_IMPORT,
                requiresSignature = false,
                successState = { id -> ScanUiState.ImportSuccess(id) }
            )
        }
    }

    private suspend fun saveDocument(
        name: String,
        uri: OperationalUri,
        pageCount: Int?,
        sourceType: String,
        requiresSignature: Boolean,
        successState: (Long) -> ScanUiState = { id -> ScanUiState.Success(id) }
    ) {
        _uiState.value = ScanUiState.Saving
        analytics.trackPdfSaveStarted(currentFlowId)

        val fileName = if (name.endsWith(".pdf")) name else "$name.pdf"
        val savedPath = try {
            documentStore.savePdf(uri, fileName)
        } catch (e: NotEnoughSpaceException) {
            analytics.trackPdfSaveFailed(currentFlowId, "no_storage")
            resetScanInFlight()
            _uiState.value = ScanUiState.Error(ScanError.NoStorage)
            return
        }

        if (savedPath == null) {
            analytics.trackPdfSaveFailed(currentFlowId, "save_io_error")
            resetScanInFlight()
            _uiState.value = ScanUiState.Error(ScanError.SaveFailed)
            return
        }

        val effectivePath = resolveEffectivePdfPath(savedPath, sourceType)

        val validation = documentStore.validatePdf(effectivePath)
        if (validation is PdfValidationResult.Invalid) {
            documentStore.deleteArtifact(effectivePath)
            if (effectivePath != savedPath) {
                documentStore.deleteArtifact(savedPath)
            }
            analytics.trackPdfSaveFailed(currentFlowId, "pdf_validation_${validation.error.analyticsKey}")
            resetScanInFlight()
            _uiState.value = ScanUiState.Error(validation.error.toScanError())
            return
        }
        val resolvedPageCount = (validation as PdfValidationResult.Valid).pageCount
        if (pageCount != null && pageCount != resolvedPageCount) {
            privacyLogger.debug(
                SafeErrorCode.of("scan_page_count_corrected"),
                PrivacyMetadata.of(
                    "reportedPages" to PrivacySafeString.count(pageCount),
                    "resolvedPages" to PrivacySafeString.count(resolvedPageCount)
                )
            )
        }
        val thumbnailPath = documentStore.generateThumbnail(effectivePath)
        val securePath = documentStore.securePdf(effectivePath)
        if (securePath == null) {
            documentStore.deleteArtifact(effectivePath)
            if (effectivePath != savedPath) {
                documentStore.deleteArtifact(savedPath)
            }
            thumbnailPath?.let(documentStore::deleteArtifact)
            analytics.trackPdfSaveFailed(currentFlowId, "secure_store_failed")
            resetScanInFlight()
            _uiState.value = ScanUiState.Error(ScanError.SaveFailed)
            return
        }
        if (effectivePath != savedPath) {
            documentStore.deleteArtifact(savedPath)
        }

        val docId = try {
            repository.saveDocument(
                fileName = fileName,
                fileUri = securePath,
                thumbnailUri = thumbnailPath,
                pageCount = resolvedPageCount,
                requiresSignature = requiresSignature,
                sourceType = sourceType,
                isPending = true
            )
        } catch (e: Exception) {
            privacyLogger.error(SafeErrorCode.of("scan_db_insert_failed"))
            errorTracker.logNonFatal(e, "db_save_failed")
            documentStore.deleteArtifact(securePath)
            thumbnailPath?.let(documentStore::deleteArtifact)
            resetScanInFlight()
            _uiState.value = ScanUiState.Error(ScanError.SaveFailed)
            return
        }

        analytics.trackPdfSaved(currentFlowId, resolvedPageCount)

        privacyLogger.debug(
            SafeErrorCode.of("scan_pending_document_created"),
            documentMetadata(docId)
        )
        resetScanInFlight()
        _uiState.value = successState(docId)

        // Enqueue background OCR
        enqueueOcrWork(docId)
    }

    private suspend fun resolveEffectivePdfPath(
        savedPath: String,
        sourceType: String
    ): String {
        if (sourceType != SOURCE_TYPE_SCAN) return savedPath
        return when (val result = pdfScanEnhancer.enhanceScannedPdf(savedPath)) {
            is ScanCleanupResult.Enhanced -> result.filePath
            is ScanCleanupResult.Failed -> {
                privacyLogger.debug(SafeErrorCode.of("scan_cleanup_fallback_${result.reason.name.lowercase()}"))
                savedPath
            }
            is ScanCleanupResult.Skipped -> {
                privacyLogger.debug(SafeErrorCode.of("scan_cleanup_skipped_${result.reason.name.lowercase()}"))
                savedPath
            }
        }
    }

    private fun resolveDisplayName(uri: OperationalUri): String? {
        return try {
            context.contentResolver.query(
                uri.unwrapForOperation(),
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )
                ?.use { cursor ->
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else null
                }
        } catch (e: Exception) {
            privacyLogger.warn(SafeErrorCode.of("import_display_name_lookup_failed"))
            null
        }
    }

    private fun isImportablePdf(uri: OperationalUri): Boolean {
        val mimeType = try {
            context.contentResolver.getType(uri.unwrapForOperation())
        } catch (e: Exception) {
            privacyLogger.debug(SafeErrorCode.of("import_mime_type_lookup_failed"))
            null
        }
        if (mimeType.equals(PDF_MIME_TYPE, ignoreCase = true)) return true

        val displayName = resolveDisplayName(uri) ?: return false
        return displayName.lowercase(Locale.ROOT).endsWith(PDF_FILE_EXTENSION)
    }

    private fun enqueueOcrWork(docId: Long) {
        viewModelScope.launch {
            try {
                repository.updateOcrStatus(docId, null, OcrStatus.PENDING)
                ocrScheduler.enqueue(docId)
            } catch (e: Exception) {
                privacyLogger.error(SafeErrorCode.of("ocr_enqueue_failed"), documentMetadata(docId))
                errorTracker.logNonFatal(e, "ocr_enqueue_failed")
                repository.updateOcrStatus(docId, null, OcrStatus.FAILED)
            }
        }
    }

    private fun documentMetadata(documentId: Long): PrivacyMetadata =
        PrivacyMetadata.of("documentRef" to DocumentRef.fromId(documentId).asMetadataValue())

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

private const val PDF_MIME_TYPE = "application/pdf"
private const val PDF_FILE_EXTENSION = ".pdf"
