package com.rafaelpaula.beamdocs.documents.data.staging

import android.content.ContentResolver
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
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanProcessingMode
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationFailure
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationRequest
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSourceType
import com.rafaelpaula.beamdocs.documents.data.scan.cleanup.PdfScanEnhancer
import com.rafaelpaula.beamdocs.documents.data.scan.cleanup.ScanCleanupResult
import com.rafaelpaula.beamdocs.documents.data.scan.optimization.ScanPdfOptimizationResult
import com.rafaelpaula.beamdocs.documents.data.scan.optimization.ScanPdfOptimizer
import java.io.File
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * Storage/data-owned staging pipeline. It is the only scan/import path that handles a URI,
 * filesystem locations, processing artifacts and their cleanup.
 *
 * **Dispatcher:** this class owns [CoroutineDispatchers.io] for resolver, store, validation and
 * cleanup work. The optimizer switches to its renderer dispatcher internally.
 */
@Singleton
class PendingScanArtifactPipeline @Inject constructor(
    private val contentResolver: ContentResolver,
    private val documentStore: SecureDocumentStore,
    private val pdfScanEnhancer: PdfScanEnhancer,
    private val scanPdfOptimizer: ScanPdfOptimizer,
    private val pdfA4Normalizer: PdfA4Normalizer,
    private val pdfPageFormatInspector: PdfPageFormatInspector,
    private val privacyLogger: PrivacyLogger,
    private val dispatchers: CoroutineDispatchers
) {
    suspend fun prepare(request: PendingScanSessionCreationRequest): PendingScanArtifactPipelineResult =
        withContext(dispatchers.io) {
            prepareOnIo(request)
        }

    suspend fun discard(artifact: PreparedPendingScanArtifact) {
        withContext(dispatchers.io) {
            artifact.cleanupAll(documentStore)
        }
    }

    suspend fun releaseObsoleteInputs(artifact: PreparedPendingScanArtifact) {
        withContext(dispatchers.io) {
            artifact.cleanupObsoleteInputs(documentStore)
        }
    }

    private suspend fun prepareOnIo(
        request: PendingScanSessionCreationRequest
    ): PendingScanArtifactPipelineResult {
        val artifacts = PendingSessionArtifacts()
        try {
            if (request.sourceType == PendingScanSourceType.IMPORT && !isImportablePdf(request.sourceUri)) {
                return PendingScanArtifactPipelineResult.InputRejected
            }
            coroutineContext.ensureActive()

            val displayName = resolveFileName(request)
            val savedPath = try {
                documentStore.savePdf(request.sourceUri, displayName)
            } catch (_: NotEnoughSpaceException) {
                return PendingScanArtifactPipelineResult.StorageFailure(
                    PendingScanSessionCreationFailure.NO_STORAGE
                )
            }
            if (savedPath == null) {
                return PendingScanArtifactPipelineResult.StorageFailure(
                    PendingScanSessionCreationFailure.SAVE_IO_ERROR
                )
            }
            artifacts.savedPlainPath = savedPath
            coroutineContext.ensureActive()

            val effectivePdf = resolveEffectivePdfPath(savedPath, request.sourceType, request.processingMode)
            artifacts.effectivePdf = effectivePdf
            coroutineContext.ensureActive()

            val validation = documentStore.validatePdf(effectivePdf.path)
            if (validation is PdfValidationResult.Invalid) {
                artifacts.cleanupAll(documentStore)
                return PendingScanArtifactPipelineResult.ValidationFailure(validation.error)
            }
            val validPdf = validation as PdfValidationResult.Valid
            logPageCountCorrection(request.reportedPageCount, validPdf.pageCount)

            return if (effectivePdf.usedFallback) {
                PendingScanArtifactPipelineResult.Fallback(
                    artifact = artifacts.prepared(),
                    metadata = PendingScanArtifactMetadata(
                        displayName = displayName,
                        pageCount = validPdf.pageCount,
                        fileSizeBytes = validPdf.sizeBytes
                    )
                )
            } else {
                PendingScanArtifactPipelineResult.Prepared(
                    artifact = artifacts.prepared(),
                    metadata = PendingScanArtifactMetadata(
                        displayName = displayName,
                        pageCount = validPdf.pageCount,
                        fileSizeBytes = validPdf.sizeBytes
                    )
                )
            }
        } catch (cancellation: CancellationException) {
            withContext(NonCancellable) { artifacts.cleanupAll(documentStore) }
            throw cancellation
        }
    }

    private suspend fun resolveEffectivePdfPath(
        savedPath: String,
        sourceType: PendingScanSourceType,
        processingMode: PendingScanProcessingMode
    ): PendingSessionEffectivePdf {
        if (sourceType != PendingScanSourceType.SCAN) return PendingSessionEffectivePdf(savedPath)

        val optimized = resolveScanOptimizationBase(savedPath)
        val processed = resolveScanProcessingBase(
            savedPath = optimized.path,
            processingMode = processingMode,
            existingObsoleteArtifacts = optimized.obsoletePlainArtifacts,
            usedFallback = optimized.usedFallback
        )
        val inspection = pdfPageFormatInspector.inspect(File(processed.path), PdfLayoutPolicy.A4PortraitFit)
        if (inspection?.allPagesPortraitA4 == true || processingMode == PendingScanProcessingMode.FAST) {
            return processed
        }

        val normalizedOutput = createA4OutputFile(processed.path)
        return when (val result = pdfA4Normalizer.normalize(
            inputFile = File(processed.path),
            outputFile = normalizedOutput,
            policy = PdfLayoutPolicy.A4PortraitFit
        )) {
            is PdfA4NormalizationResult.SuccessRasterizedA4 -> PendingSessionEffectivePdf(
                path = normalizedOutput.absolutePath,
                obsoletePlainArtifacts = (processed.obsoletePlainArtifacts + processed.path)
                    .filterNot { it == normalizedOutput.absolutePath }
                    .distinct(),
                usedFallback = processed.usedFallback
            )
            is PdfA4NormalizationResult.Failure -> {
                normalizedOutput.takeIf(File::exists)?.delete()
                privacyLogger.debug(
                    SafeErrorCode.of("pending_session_a4_normalization_fallback_${result.reason.name.lowercase()}")
                )
                processed.copy(usedFallback = true)
            }
        }
    }

    private suspend fun resolveScanProcessingBase(
        savedPath: String,
        processingMode: PendingScanProcessingMode,
        existingObsoleteArtifacts: List<String>,
        usedFallback: Boolean
    ): PendingSessionEffectivePdf {
        if (processingMode == PendingScanProcessingMode.FAST) {
            return PendingSessionEffectivePdf(savedPath, existingObsoleteArtifacts, usedFallback)
        }
        return when (val result = pdfScanEnhancer.enhanceScannedPdf(savedPath)) {
            is ScanCleanupResult.Enhanced -> PendingSessionEffectivePdf(
                path = result.filePath,
                obsoletePlainArtifacts = (existingObsoleteArtifacts + savedPath)
                    .filterNot { it == result.filePath }
                    .distinct(),
                usedFallback = usedFallback
            )
            is ScanCleanupResult.Skipped,
            is ScanCleanupResult.Failed -> PendingSessionEffectivePdf(
                path = savedPath,
                obsoletePlainArtifacts = existingObsoleteArtifacts,
                usedFallback = true
            )
        }
    }

    private suspend fun resolveScanOptimizationBase(savedPath: String): PendingSessionEffectivePdf =
        when (val result = scanPdfOptimizer.optimizeScannedPdf(savedPath)) {
            is ScanPdfOptimizationResult.Optimized -> PendingSessionEffectivePdf(
                path = result.filePath,
                obsoletePlainArtifacts = listOf(savedPath).filterNot { it == result.filePath }
            )
            is ScanPdfOptimizationResult.Skipped,
            is ScanPdfOptimizationResult.Failed -> PendingSessionEffectivePdf(
                path = savedPath,
                usedFallback = result is ScanPdfOptimizationResult.Failed
            )
        }

    private fun createA4OutputFile(inputPath: String): File {
        val input = File(inputPath)
        val parent = input.parentFile ?: documentStore.createDocumentFile("pending-session-a4.pdf").parentFile
        return File(parent, "${input.nameWithoutExtension}-${UUID.randomUUID()}.a4.pdf")
    }

    private fun resolveFileName(request: PendingScanSessionCreationRequest): String {
        val baseName = if (request.sourceType == PendingScanSourceType.IMPORT) {
            resolveDisplayName(request.sourceUri) ?: request.fallbackFileName
        } else {
            request.requestedName ?: request.fallbackFileName
        }
        return if (baseName.endsWith(PDF_FILE_EXTENSION, ignoreCase = true)) baseName else "$baseName$PDF_FILE_EXTENSION"
    }

    private fun isImportablePdf(uri: OperationalUri): Boolean {
        val mimeType = try {
            contentResolver.getType(uri.unwrapForOperation())
        } catch (_: Exception) {
            privacyLogger.debug(SafeErrorCode.of("pending_session_import_mime_type_lookup_failed"))
            null
        }
        if (mimeType.equals(PDF_MIME_TYPE, ignoreCase = true)) return true
        return resolveDisplayName(uri)?.lowercase(Locale.ROOT)?.endsWith(PDF_FILE_EXTENSION) == true
    }

    private fun resolveDisplayName(uri: OperationalUri): String? =
        try {
            contentResolver.query(uri.unwrapForOperation(), arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else null
                }
        } catch (_: Exception) {
            privacyLogger.warn(SafeErrorCode.of("pending_session_import_display_name_lookup_failed"))
            null
        }

    private fun logPageCountCorrection(reported: Int?, resolved: Int) {
        if (reported != null && reported != resolved) {
            privacyLogger.debug(
                SafeErrorCode.of("pending_session_page_count_corrected"),
                PrivacyMetadata.of(
                    "reportedPages" to PrivacySafeString.count(reported),
                    "resolvedPages" to PrivacySafeString.count(resolved)
                )
            )
        }
    }

    private companion object {
        const val PDF_MIME_TYPE = "application/pdf"
        const val PDF_FILE_EXTENSION = ".pdf"
    }
}

sealed interface PendingScanArtifactPipelineResult {
    data class Prepared(
        val artifact: PreparedPendingScanArtifact,
        val metadata: PendingScanArtifactMetadata
    ) : PendingScanArtifactPipelineResult

    data class Fallback(
        val artifact: PreparedPendingScanArtifact,
        val metadata: PendingScanArtifactMetadata
    ) : PendingScanArtifactPipelineResult

    data class ValidationFailure(val error: PdfValidationError) : PendingScanArtifactPipelineResult
    data class StorageFailure(val reason: PendingScanSessionCreationFailure) : PendingScanArtifactPipelineResult
    data object InputRejected : PendingScanArtifactPipelineResult
}

data class PendingScanArtifactMetadata(
    val displayName: String,
    val pageCount: Int,
    val fileSizeBytes: Long
)

class PreparedPendingScanArtifact internal constructor(
    internal val stagedPdfPath: String,
    private val obsoletePaths: List<String>
) {
    internal fun cleanupAll(documentStore: SecureDocumentStore) {
        (listOf(stagedPdfPath) + obsoletePaths).distinct().forEach(documentStore::deleteArtifact)
    }

    internal fun cleanupObsoleteInputs(documentStore: SecureDocumentStore) {
        obsoletePaths.distinct().forEach(documentStore::deleteArtifact)
    }
}

private class PendingSessionArtifacts {
    var savedPlainPath: String? = null
    var effectivePdf: PendingSessionEffectivePdf? = null

    fun prepared(): PreparedPendingScanArtifact {
        val effective = requireNotNull(effectivePdf)
        return PreparedPendingScanArtifact(effective.path, effective.obsoletePlainArtifacts)
    }

    fun cleanupAll(documentStore: SecureDocumentStore) {
        buildList {
            savedPlainPath?.let(::add)
            effectivePdf?.path?.let(::add)
            effectivePdf?.obsoletePlainArtifacts?.let(::addAll)
        }.distinct().forEach(documentStore::deleteArtifact)
    }
}

private data class PendingSessionEffectivePdf(
    val path: String,
    val obsoletePlainArtifacts: List<String> = emptyList(),
    val usedFallback: Boolean = false
)
