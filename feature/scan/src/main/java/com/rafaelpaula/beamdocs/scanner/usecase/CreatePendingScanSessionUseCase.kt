package com.rafaelpaula.beamdocs.scanner.usecase

import android.content.Context
import android.provider.OpenableColumns
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.NotEnoughSpaceException
import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationResult
import com.rafaelpaula.beamdocs.core.file.PdfA4Normalizer
import com.rafaelpaula.beamdocs.core.file.PdfLayoutPolicy
import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspector
import com.rafaelpaula.beamdocs.core.file.PdfValidationError
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationPolicy
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.scanner.cleanup.PdfScanEnhancer
import com.rafaelpaula.beamdocs.scanner.cleanup.ScanCleanupResult
import com.rafaelpaula.beamdocs.scanner.optimization.ScanPdfOptimizationResult
import com.rafaelpaula.beamdocs.scanner.optimization.ScanPdfOptimizer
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

class CreatePendingScanSessionUseCase @Inject constructor(
    private val documentStore: SecureDocumentStore,
    private val pdfScanEnhancer: PdfScanEnhancer,
    private val scanPdfOptimizer: ScanPdfOptimizer,
    private val pdfA4Normalizer: PdfA4Normalizer,
    private val pdfPageFormatInspector: PdfPageFormatInspector,
    private val documentsRepository: DocumentsRepository,
    private val pendingScanSessionRepository: PendingScanSessionRepository,
    private val privacyLogger: PrivacyLogger,
    private val dispatchers: CoroutineDispatchers,
    @ApplicationContext private val context: Context
) {
    suspend operator fun invoke(request: CommitScannedDocumentRequest): CreatePendingScanSessionResult =
        withContext(dispatchers.io) {
            createOnIo(request)
        }

    private suspend fun createOnIo(request: CommitScannedDocumentRequest): CreatePendingScanSessionResult {
        val artifacts = PendingSessionArtifacts(documentStore)
        try {
            val capacityFailure = validateCreationCapacity(request)
            if (capacityFailure != null) return capacityFailure
            coroutineContext.ensureActive()

            if (request.sourceType == SOURCE_TYPE_IMPORT && !isImportablePdf(request.uri)) {
                return CreatePendingScanSessionResult.Failure(
                    error = ScanError.PdfUnreadable,
                    analyticsKey = "import_not_pdf"
                )
            }
            coroutineContext.ensureActive()

            val displayName = resolveFileName(request)
            val savedPath = try {
                documentStore.savePdf(request.uri, displayName)
            } catch (e: NotEnoughSpaceException) {
                return CreatePendingScanSessionResult.Failure(
                    error = ScanError.NoStorage,
                    analyticsKey = "no_storage"
                )
            }

            if (savedPath == null) {
                return CreatePendingScanSessionResult.Failure(
                    error = ScanError.SaveFailed,
                    analyticsKey = "save_io_error"
                )
            }
            artifacts.savedPlainPath = savedPath
            coroutineContext.ensureActive()

            val effectivePdf = resolveEffectivePdfPath(
                savedPath = savedPath,
                sourceType = request.sourceType,
                processingMode = request.processingMode
            )
            artifacts.effectivePdf = effectivePdf
            coroutineContext.ensureActive()

            val validation = documentStore.validatePdf(effectivePdf.path)
            if (validation is PdfValidationResult.Invalid) {
                artifacts.cleanupAll()
                return CreatePendingScanSessionResult.Failure(
                    error = validation.error.toScanError(),
                    analyticsKey = "pdf_validation_${validation.error.analyticsKey}"
                )
            }
            coroutineContext.ensureActive()

            val validPdf = validation as PdfValidationResult.Valid
            val resolvedPageCount = validPdf.pageCount
            logPageCountCorrection(request.reportedPageCount, resolvedPageCount)
            val sessionId = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val session = PendingScanSession(
                sessionId = sessionId,
                sourceType = request.sourceType.toPendingScanSessionSourceType(),
                stagedPdfRef = effectivePdf.path,
                displayName = displayName,
                pageCount = resolvedPageCount,
                fileSizeBytes = validPdf.sizeBytes,
                requiresSignature = request.requiresSignature,
                status = PendingScanSessionStatus.READY_FOR_REVIEW,
                createdAt = now,
                updatedAt = now
            )

            try {
                pendingScanSessionRepository.upsertSession(session)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                privacyLogger.error(SafeErrorCode.of("pending_session_db_insert_failed"))
                artifacts.cleanupAll()
                return CreatePendingScanSessionResult.Failure(
                    error = ScanError.SaveFailed,
                    analyticsKey = "pending_session_db_save_failed"
                )
            }
            artifacts.sessionCreated = true
            artifacts.cleanupObsoleteInputsAfterSessionCreated()

            return CreatePendingScanSessionResult.Success(
                sessionId = sessionId,
                pageCount = resolvedPageCount
            )
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                artifacts.cleanupAll()
            }
            throw e
        }
    }

    private suspend fun validateCreationCapacity(
        request: CommitScannedDocumentRequest
    ): CreatePendingScanSessionResult.Failure? {
        val limit = if (request.isProUnlocked) DocumentCreationLimit.Unlimited else DocumentCreationLimit.Free()
        return if (!DocumentCreationPolicy.allowsCreation(documentsRepository.getDocumentCount().first(), limit)) {
            CreatePendingScanSessionResult.Failure(
                error = ScanError.DocumentLimitReached,
                analyticsKey = "document_capacity_reached_preflight"
            )
        } else {
            null
        }
    }

    private suspend fun resolveEffectivePdfPath(
        savedPath: String,
        sourceType: String,
        processingMode: ScanProcessingMode
    ): PendingSessionEffectivePdf {
        if (sourceType != SOURCE_TYPE_SCAN) return PendingSessionEffectivePdf(path = savedPath)

        val optimizationBase = resolveScanOptimizationBase(savedPath)
        val processingBase = resolveScanProcessingBase(
            savedPath = optimizationBase.path,
            processingMode = processingMode,
            existingObsoleteArtifacts = optimizationBase.obsoletePlainArtifacts
        )
        val inspection = pdfPageFormatInspector.inspect(File(processingBase.path), PdfLayoutPolicy.A4PortraitFit)
        if (inspection?.allPagesPortraitA4 == true || processingMode == ScanProcessingMode.FAST) {
            return PendingSessionEffectivePdf(
                path = processingBase.path,
                obsoletePlainArtifacts = processingBase.obsoletePlainArtifacts
            )
        }

        val normalizedOutput = createA4OutputFile(processingBase.path)
        return when (val result = pdfA4Normalizer.normalize(
            inputFile = File(processingBase.path),
            outputFile = normalizedOutput,
            policy = PdfLayoutPolicy.A4PortraitFit
        )) {
            is PdfA4NormalizationResult.SuccessRasterizedA4 -> PendingSessionEffectivePdf(
                path = normalizedOutput.absolutePath,
                obsoletePlainArtifacts = (processingBase.obsoletePlainArtifacts + processingBase.path)
                    .filterNot { it == normalizedOutput.absolutePath }
                    .distinct()
            )
            is PdfA4NormalizationResult.Failure -> {
                normalizedOutput.takeIf { it.exists() }?.delete()
                privacyLogger.debug(
                    SafeErrorCode.of("pending_session_a4_normalization_fallback_${result.reason.name.lowercase()}")
                )
                PendingSessionEffectivePdf(
                    path = processingBase.path,
                    obsoletePlainArtifacts = processingBase.obsoletePlainArtifacts
                )
            }
        }
    }

    private suspend fun resolveScanProcessingBase(
        savedPath: String,
        processingMode: ScanProcessingMode,
        existingObsoleteArtifacts: List<String> = emptyList()
    ): PendingSessionProcessingBase {
        if (processingMode == ScanProcessingMode.FAST) {
            return PendingSessionProcessingBase(
                path = savedPath,
                obsoletePlainArtifacts = existingObsoleteArtifacts
            )
        }

        return when (val result = pdfScanEnhancer.enhanceScannedPdf(savedPath)) {
            is ScanCleanupResult.Enhanced -> PendingSessionProcessingBase(
                path = result.filePath,
                obsoletePlainArtifacts = (existingObsoleteArtifacts + savedPath)
                    .filterNot { it == result.filePath }
                    .distinct()
            )
            is ScanCleanupResult.Skipped -> {
                privacyLogger.debug(
                    SafeErrorCode.of("pending_session_cleanup_skipped_${result.reason.name.lowercase()}")
                )
                PendingSessionProcessingBase(
                    path = savedPath,
                    obsoletePlainArtifacts = existingObsoleteArtifacts
                )
            }
            is ScanCleanupResult.Failed -> {
                privacyLogger.debug(
                    SafeErrorCode.of("pending_session_cleanup_fallback_${result.reason.name.lowercase()}")
                )
                PendingSessionProcessingBase(
                    path = savedPath,
                    obsoletePlainArtifacts = existingObsoleteArtifacts
                )
            }
        }
    }

    private suspend fun resolveScanOptimizationBase(savedPath: String): PendingSessionProcessingBase {
        return when (val result = scanPdfOptimizer.optimizeScannedPdf(savedPath)) {
            is ScanPdfOptimizationResult.Optimized -> PendingSessionProcessingBase(
                path = result.filePath,
                obsoletePlainArtifacts = listOf(savedPath)
                    .filterNot { it == result.filePath }
                    .distinct()
            )
            is ScanPdfOptimizationResult.Skipped -> PendingSessionProcessingBase(path = savedPath)
            is ScanPdfOptimizationResult.Failed -> PendingSessionProcessingBase(path = savedPath)
        }
    }

    private fun createA4OutputFile(inputPath: String): File {
        val input = File(inputPath)
        val parent = input.parentFile ?: documentStore.createDocumentFile("pending-session-a4.pdf").parentFile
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
            privacyLogger.warn(SafeErrorCode.of("pending_session_import_display_name_lookup_failed"))
            null
        }
    }

    private fun isImportablePdf(uri: OperationalUri): Boolean {
        val mimeType = try {
            context.contentResolver.getType(uri.unwrapForOperation())
        } catch (e: Exception) {
            privacyLogger.debug(SafeErrorCode.of("pending_session_import_mime_type_lookup_failed"))
            null
        }
        if (mimeType.equals(PDF_MIME_TYPE, ignoreCase = true)) return true

        val displayName = resolveDisplayName(uri) ?: return false
        return displayName.lowercase(Locale.ROOT).endsWith(PDF_FILE_EXTENSION)
    }

    private fun logPageCountCorrection(reportedPageCount: Int?, resolvedPageCount: Int) {
        if (reportedPageCount != null && reportedPageCount != resolvedPageCount) {
            privacyLogger.debug(
                SafeErrorCode.of("pending_session_page_count_corrected"),
                PrivacyMetadata.of(
                    "reportedPages" to PrivacySafeString.count(reportedPageCount),
                    "resolvedPages" to PrivacySafeString.count(resolvedPageCount)
                )
            )
        }
    }

    private fun String.toPendingScanSessionSourceType(): PendingScanSessionSourceType =
        if (this == SOURCE_TYPE_IMPORT) {
            PendingScanSessionSourceType.IMPORT
        } else {
            PendingScanSessionSourceType.SCAN
        }
}

sealed interface CreatePendingScanSessionResult {
    data class Success(
        val sessionId: String,
        val pageCount: Int
    ) : CreatePendingScanSessionResult

    data class Failure(
        val error: ScanError,
        val analyticsKey: String
    ) : CreatePendingScanSessionResult
}

private class PendingSessionArtifacts(
    private val documentStore: SecureDocumentStore
) {
    var savedPlainPath: String? = null
    var effectivePdf: PendingSessionEffectivePdf? = null
    var sessionCreated: Boolean = false

    fun cleanupAll() {
        val paths = buildList {
            savedPlainPath?.let(::add)
            effectivePdf?.path?.let(::add)
            effectivePdf?.obsoletePlainArtifacts?.let(::addAll)
        }
        paths.distinct().forEach(documentStore::deleteArtifact)
    }

    fun cleanupObsoleteInputsAfterSessionCreated() {
        if (!sessionCreated) return
        effectivePdf?.obsoletePlainArtifacts
            ?.distinct()
            ?.forEach(documentStore::deleteArtifact)
    }
}

private data class PendingSessionEffectivePdf(
    val path: String,
    val obsoletePlainArtifacts: List<String> = emptyList()
)

private data class PendingSessionProcessingBase(
    val path: String,
    val obsoletePlainArtifacts: List<String> = emptyList()
)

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
