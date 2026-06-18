package com.rafaelpaula.beamdocs.scanner.usecase

import android.content.Context
import android.provider.OpenableColumns
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.file.NotEnoughSpaceException
import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationResult
import com.rafaelpaula.beamdocs.core.file.PdfA4Normalizer
import com.rafaelpaula.beamdocs.core.file.PdfLayoutPolicy
import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspector
import com.rafaelpaula.beamdocs.core.file.PdfValidationError
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.scanner.cleanup.PdfScanEnhancer
import com.rafaelpaula.beamdocs.scanner.cleanup.ScanCleanupResult
import com.rafaelpaula.beamdocs.scanner.ui.ScanError
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

class CommitScannedDocumentUseCase @Inject constructor(
    private val documentStore: SecureDocumentStore,
    private val pdfScanEnhancer: PdfScanEnhancer,
    private val pdfA4Normalizer: PdfA4Normalizer,
    private val pdfPageFormatInspector: PdfPageFormatInspector,
    private val repository: DocumentsRepository,
    private val settingsRepository: DocumentSettingsRepository,
    private val ocrScheduler: OcrScheduler,
    private val errorTracker: ErrorTracker,
    private val privacyLogger: PrivacyLogger,
    private val dispatchers: CoroutineDispatchers,
    @ApplicationContext private val context: Context
) {
    suspend operator fun invoke(request: CommitScannedDocumentRequest): CommitScannedDocumentResult =
        withContext(dispatchers.io) {
            commitOnIo(request)
        }

    private suspend fun commitOnIo(request: CommitScannedDocumentRequest): CommitScannedDocumentResult {
        val commitStartedAt = System.currentTimeMillis()
        val draftArtifacts = DraftCommitArtifacts(documentStore)
        try {
            val quotaStartedAt = System.currentTimeMillis()
            val quotaFailure = validateQuota(request)
            logCommitStepTiming(quotaStartedAt, request.sourceType, "quota", status = if (quotaFailure == null) "ready" else "blocked")
            if (quotaFailure != null) return quotaFailure
            coroutineContext.ensureActive()

            val importValidationStartedAt = System.currentTimeMillis()
            if (request.sourceType == SOURCE_TYPE_IMPORT && !isImportablePdf(request.uri)) {
                logCommitStepTiming(importValidationStartedAt, request.sourceType, "import_validation", status = "failed")
                return CommitScannedDocumentResult.Failure(
                    error = ScanError.PdfUnreadable,
                    analyticsKey = "import_not_pdf"
                )
            }
            logCommitStepTiming(importValidationStartedAt, request.sourceType, "import_validation", status = "ready")
            coroutineContext.ensureActive()

            val namingStartedAt = System.currentTimeMillis()
            val fileName = resolveFileName(request)
            logCommitStepTiming(namingStartedAt, request.sourceType, "resolve_name", status = "ready")
            val saveStartedAt = System.currentTimeMillis()
            val savedPath = try {
                documentStore.savePdf(request.uri, fileName)
            } catch (e: NotEnoughSpaceException) {
                logCommitStepTiming(saveStartedAt, request.sourceType, "save_pdf", status = "no_storage")
                return CommitScannedDocumentResult.Failure(
                    error = ScanError.NoStorage,
                    analyticsKey = "no_storage"
                )
            }

            if (savedPath == null) {
                logCommitStepTiming(saveStartedAt, request.sourceType, "save_pdf", status = "failed")
                return CommitScannedDocumentResult.Failure(
                    error = ScanError.SaveFailed,
                    analyticsKey = "save_io_error"
                )
            }
            logCommitStepTiming(saveStartedAt, request.sourceType, "save_pdf", status = "ready")
            draftArtifacts.savedPlainPath = savedPath
            coroutineContext.ensureActive()

            val effectiveStartedAt = System.currentTimeMillis()
            val effectivePdf = resolveEffectivePdfPath(
                savedPath = savedPath,
                sourceType = request.sourceType,
                processingMode = request.processingMode
            )
            logCommitStepTiming(effectiveStartedAt, request.sourceType, "effective_pdf", status = "ready")
            draftArtifacts.effectivePdf = effectivePdf
            coroutineContext.ensureActive()
            val validationStartedAt = System.currentTimeMillis()
            val validation = documentStore.validatePdf(effectivePdf.path)
            if (validation is PdfValidationResult.Invalid) {
                draftArtifacts.cleanupBeforeRoomRow()
                logCommitStepTiming(validationStartedAt, request.sourceType, "validate_pdf", status = "failed")
                return CommitScannedDocumentResult.Failure(
                    error = validation.error.toScanError(),
                    analyticsKey = "pdf_validation_${validation.error.analyticsKey}"
                )
            }
            logCommitStepTiming(validationStartedAt, request.sourceType, "validate_pdf", status = "ready")
            coroutineContext.ensureActive()

            val resolvedPageCount = (validation as PdfValidationResult.Valid).pageCount
            val reportedPageCount = request.reportedPageCount
            if (reportedPageCount != null && reportedPageCount != resolvedPageCount) {
                privacyLogger.debug(
                    SafeErrorCode.of("scan_page_count_corrected"),
                    PrivacyMetadata.of(
                        "reportedPages" to PrivacySafeString.count(reportedPageCount),
                        "resolvedPages" to PrivacySafeString.count(resolvedPageCount)
                    )
                )
            }

            val thumbnailStartedAt = System.currentTimeMillis()
            val thumbnailPath = documentStore.generateThumbnail(effectivePdf.path)
            logCommitStepTiming(
                thumbnailStartedAt,
                request.sourceType,
                "generate_thumbnail",
                status = if (thumbnailPath == null) "missing" else "ready"
            )
            draftArtifacts.thumbnailPath = thumbnailPath
            coroutineContext.ensureActive()
            val secureStartedAt = System.currentTimeMillis()
            val securePath = documentStore.securePdf(effectivePdf.path)
            draftArtifacts.securePdfPath = securePath
            if (securePath == null) {
                draftArtifacts.cleanupBeforeRoomRow()
                logCommitStepTiming(secureStartedAt, request.sourceType, "secure_pdf", status = "failed")
                return CommitScannedDocumentResult.Failure(
                    error = ScanError.SaveFailed,
                    analyticsKey = "secure_store_failed"
                )
            }
            logCommitStepTiming(secureStartedAt, request.sourceType, "secure_pdf", status = "ready")
            coroutineContext.ensureActive()

            val cleanupStartedAt = System.currentTimeMillis()
            effectivePdf.plainArtifactsToDeleteAfterSecure.forEach(documentStore::deleteArtifact)
            logCommitStepTiming(cleanupStartedAt, request.sourceType, "cleanup_plain_artifacts", status = "ready")
            coroutineContext.ensureActive()

            val dbStartedAt = System.currentTimeMillis()
            val documentId = try {
                repository.saveDocument(
                    fileName = fileName,
                    fileUri = securePath,
                    thumbnailUri = thumbnailPath,
                    pageCount = resolvedPageCount,
                    requiresSignature = request.requiresSignature,
                    sourceType = request.sourceType,
                    isPending = true
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                privacyLogger.error(SafeErrorCode.of("scan_db_insert_failed"))
                errorTracker.logNonFatal(e, "db_save_failed")
                draftArtifacts.cleanupBeforeRoomRow()
                logCommitStepTiming(dbStartedAt, request.sourceType, "db_insert", status = "failed")
                return CommitScannedDocumentResult.Failure(
                    error = ScanError.SaveFailed,
                    analyticsKey = "db_save_failed"
                )
            }
            logCommitStepTiming(dbStartedAt, request.sourceType, "db_insert", status = "ready")
            draftArtifacts.documentId = documentId

            privacyLogger.debug(
                SafeErrorCode.of("scan_pending_document_created"),
                documentMetadata(documentId)
            )
            val ocrStartedAt = System.currentTimeMillis()
            enqueueOcrWork(documentId)
            logCommitStepTiming(ocrStartedAt, request.sourceType, "enqueue_ocr", status = "ready")

            return CommitScannedDocumentResult.Success(
                documentId = documentId,
                pageCount = resolvedPageCount
            ).also {
                logCommitTotalTiming(commitStartedAt, request.sourceType, status = "success", pageCount = resolvedPageCount)
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                draftArtifacts.cleanupBeforeRoomRow()
            }
            logCommitTotalTiming(commitStartedAt, request.sourceType, status = "cancelled", pageCount = 0)
            throw e
        }
    }

    private suspend fun validateQuota(
        request: CommitScannedDocumentRequest
    ): CommitScannedDocumentResult.Failure? {
        if (request.sourceType != SOURCE_TYPE_SCAN || request.isProUnlocked) return null

        val remainingPages = settingsRepository.scanPageQuotaFlow.first().remainingPages
        val requestedPages = request.reportedPageCount ?: return if (remainingPages <= 0) {
            CommitScannedDocumentResult.Failure(
                error = ScanError.FreePageLimitReached,
                analyticsKey = "free_monthly_page_limit_exceeded"
            )
        } else {
            null
        }

        return if (requestedPages > remainingPages) {
            CommitScannedDocumentResult.Failure(
                error = ScanError.FreePageLimitReached,
                analyticsKey = "free_monthly_page_limit_exceeded"
            )
        } else {
            null
        }
    }

    private suspend fun resolveEffectivePdfPath(
        savedPath: String,
        sourceType: String,
        processingMode: ScanProcessingMode
    ): EffectivePdfPath {
        if (sourceType != SOURCE_TYPE_SCAN) return EffectivePdfPath(path = savedPath)

        val processingBase = resolveScanProcessingBase(
            savedPath = savedPath,
            sourceType = sourceType,
            processingMode = processingMode
        )
        val inspectionStartedAt = System.currentTimeMillis()
        val inspection = pdfPageFormatInspector.inspect(File(processingBase.path), PdfLayoutPolicy.A4PortraitFit)
        if (inspection?.allPagesPortraitA4 == true) {
            logCommitStepTiming(inspectionStartedAt, sourceType, "scan_a4_inspection", status = "portrait_a4")
            return EffectivePdfPath(
                path = processingBase.path,
                plainArtifactsToDeleteAfterSecure = processingBase.plainArtifactsToDeleteAfterSecure
            )
        }
        logCommitStepTiming(
            inspectionStartedAt,
            sourceType,
            "scan_a4_inspection",
            status = if (inspection == null) "unavailable" else "needs_normalization"
        )
        if (processingMode == ScanProcessingMode.FAST) {
            logCommitStepTiming(System.currentTimeMillis(), sourceType, "scan_a4_normalization", status = "fast_deferred")
            return EffectivePdfPath(
                path = processingBase.path,
                plainArtifactsToDeleteAfterSecure = processingBase.plainArtifactsToDeleteAfterSecure
            )
        }

        val normalizedOutput = createA4OutputFile(processingBase.path)
        val normalizationStartedAt = System.currentTimeMillis()
        return when (val result = pdfA4Normalizer.normalize(
            inputFile = File(processingBase.path),
            outputFile = normalizedOutput,
            policy = PdfLayoutPolicy.A4PortraitFit
        )) {
            is PdfA4NormalizationResult.SuccessRasterizedA4 -> {
                logCommitStepTiming(normalizationStartedAt, sourceType, "scan_a4_normalization", status = "ready")
                EffectivePdfPath(
                    path = normalizedOutput.absolutePath,
                    plainArtifactsToDeleteAfterSecure = (processingBase.plainArtifactsToDeleteAfterSecure + processingBase.path)
                        .filterNot { it == normalizedOutput.absolutePath }
                        .distinct()
                )
            }
            is PdfA4NormalizationResult.Failure -> {
                normalizedOutput.takeIf { it.exists() }?.delete()
                privacyLogger.debug(
                    SafeErrorCode.of("scan_a4_normalization_fallback_${result.reason.name.lowercase()}")
                )
                logCommitStepTiming(normalizationStartedAt, sourceType, "scan_a4_normalization", status = "fallback")
                EffectivePdfPath(
                    path = processingBase.path,
                    plainArtifactsToDeleteAfterSecure = processingBase.plainArtifactsToDeleteAfterSecure
                )
            }
        }
    }

    private suspend fun resolveScanProcessingBase(
        savedPath: String,
        sourceType: String,
        processingMode: ScanProcessingMode
    ): ScanProcessingBase {
        if (processingMode == ScanProcessingMode.FAST) {
            logCommitStepTiming(System.currentTimeMillis(), sourceType, "scan_cleanup", status = "fast_skipped")
            return ScanProcessingBase(path = savedPath)
        }

        val cleanupStartedAt = System.currentTimeMillis()
        return when (val result = pdfScanEnhancer.enhanceScannedPdf(savedPath)) {
            is ScanCleanupResult.Enhanced -> {
                logCommitStepTiming(cleanupStartedAt, sourceType, "scan_cleanup", status = "enhanced")
                ScanProcessingBase(
                    path = result.filePath,
                    plainArtifactsToDeleteAfterSecure = listOf(savedPath)
                        .filterNot { it == result.filePath }
                        .distinct()
                )
            }
            is ScanCleanupResult.Skipped -> {
                privacyLogger.debug(
                    SafeErrorCode.of("scan_cleanup_skipped_${result.reason.name.lowercase()}")
                )
                logCommitStepTiming(cleanupStartedAt, sourceType, "scan_cleanup", status = "skipped")
                ScanProcessingBase(path = savedPath)
            }
            is ScanCleanupResult.Failed -> {
                privacyLogger.debug(
                    SafeErrorCode.of("scan_cleanup_fallback_${result.reason.name.lowercase()}")
                )
                logCommitStepTiming(cleanupStartedAt, sourceType, "scan_cleanup", status = "fallback")
                ScanProcessingBase(path = savedPath)
            }
        }
    }

    private fun createA4OutputFile(inputPath: String): File {
        val input = File(inputPath)
        val parent = input.parentFile ?: documentStore.createDocumentFile("a4-normalized.pdf").parentFile
        return File(parent, "${input.nameWithoutExtension}-${UUID.randomUUID()}.a4.pdf")
    }

    private fun resolveFileName(request: CommitScannedDocumentRequest): String {
        val baseName = if (request.sourceType == SOURCE_TYPE_IMPORT) {
            resolveDisplayName(request.uri) ?: request.fallbackFileName
        } else {
            request.requestedName ?: request.fallbackFileName
        }
        return if (baseName.endsWith(PDF_FILE_EXTENSION, ignoreCase = true)) {
            baseName
        } else {
            "$baseName$PDF_FILE_EXTENSION"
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
            )?.use { cursor ->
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

    private suspend fun enqueueOcrWork(documentId: Long) {
        try {
            repository.updateOcrStatus(documentId, null, OcrStatus.PENDING)
            ocrScheduler.enqueue(documentId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            privacyLogger.error(SafeErrorCode.of("ocr_enqueue_failed"), documentMetadata(documentId))
            errorTracker.logNonFatal(e, "ocr_enqueue_failed")
            runCatching {
                repository.updateOcrStatus(documentId, null, OcrStatus.FAILED)
            }
        }
    }

    private fun documentMetadata(documentId: Long): PrivacyMetadata =
        PrivacyMetadata.of("documentRef" to DocumentRef.fromId(documentId).asMetadataValue())

    private fun logCommitStepTiming(
        startedAt: Long,
        sourceType: String,
        step: String,
        status: String
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("scan_commit_step_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt),
                "sourceType" to PrivacySafeString.safe(sourceType),
                "step" to PrivacySafeString.safe(step),
                "status" to PrivacySafeString.safe(status)
            )
        )
    }

    private fun logCommitTotalTiming(
        startedAt: Long,
        sourceType: String,
        status: String,
        pageCount: Int
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("scan_commit_total_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt),
                "sourceType" to PrivacySafeString.safe(sourceType),
                "status" to PrivacySafeString.safe(status),
                "pageCount" to PrivacySafeString.count(pageCount)
            )
        )
    }
}

private class DraftCommitArtifacts(
    private val documentStore: SecureDocumentStore
) {
    var savedPlainPath: String? = null
    var effectivePdf: EffectivePdfPath? = null
    var thumbnailPath: String? = null
    var securePdfPath: String? = null
    var documentId: Long? = null

    fun cleanupBeforeRoomRow() {
        if (documentId != null) return

        val paths = buildList {
            savedPlainPath?.let(::add)
            effectivePdf?.path?.let(::add)
            effectivePdf?.plainArtifactsToDeleteAfterSecure?.let(::addAll)
            thumbnailPath?.let(::add)
            securePdfPath?.let(::add)
        }

        paths.distinct().forEach(documentStore::deleteArtifact)
    }
}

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

sealed interface CommitScannedDocumentResult {
    data class Success(
        val documentId: Long,
        val pageCount: Int
    ) : CommitScannedDocumentResult

    data class Failure(
        val error: ScanError,
        val analyticsKey: String
    ) : CommitScannedDocumentResult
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

private data class EffectivePdfPath(
    val path: String,
    val plainArtifactsToDeleteAfterSecure: List<String> = emptyList()
)

private data class ScanProcessingBase(
    val path: String,
    val plainArtifactsToDeleteAfterSecure: List<String> = emptyList()
)
