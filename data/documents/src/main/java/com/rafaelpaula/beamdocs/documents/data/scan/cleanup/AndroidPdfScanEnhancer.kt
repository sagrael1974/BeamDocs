package com.rafaelpaula.beamdocs.documents.data.scan.cleanup

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.usePdfRenderer
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidPdfScanEnhancer @Inject constructor(
    private val documentStore: SecureDocumentStore,
    private val privacyLogger: PrivacyLogger,
    private val dispatchers: CoroutineDispatchers
) : PdfScanEnhancer {

    private val policy = CleanupPolicy()
    private val renderer = PdfCleanupRenderer(policy)

    override suspend fun enhanceScannedPdf(inputPath: String): ScanCleanupResult =
        withContext(dispatchers.io) { enhance(inputPath) }

    /**
     * The blocking cleanup itself. It is not `suspend` on purpose: nothing in it can suspend, so the
     * catch-all below cannot swallow the caller's cancellation, and a partial output is always
     * cleaned up before the result is returned.
     */
    private fun enhance(inputPath: String): ScanCleanupResult {
        val inputFile = File(inputPath)
        if (!inputFile.exists()) return skipped(ScanCleanupReason.InputOpenFailed)

        val outputFile = documentStore.createDocumentFile(
            "${inputFile.nameWithoutExtension}_cleaned.pdf"
        )

        return try {
            ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).usePdfRenderer { pdfRenderer ->
                    if (pdfRenderer.pageCount <= 0) {
                        cleanupPartial(outputFile)
                        return skipped(ScanCleanupReason.NoPages)
                    }

                    when (val renderResult = renderer.renderCleanedPdf(pdfRenderer, outputFile)) {
                        CleanupRenderResult.Success -> Unit
                        is CleanupRenderResult.Skipped -> {
                            cleanupPartial(outputFile)
                            return skipped(renderResult.reason)
                        }
                        is CleanupRenderResult.Failed -> {
                            cleanupPartial(outputFile)
                            return failed(renderResult.reason)
                        }
                    }
                }
            }

            val validation = validateCleanedOutput(outputFile, inputPath)
            if (validation != null) {
                cleanupPartial(outputFile)
                return skipped(validation)
            }

            ScanCleanupResult.Enhanced(outputFile.absolutePath)
        } catch (e: OutOfMemoryError) {
            cleanupPartial(outputFile)
            privacyLogger.error(cleanupCode("scan_cleanup_failed", ScanCleanupReason.OutOfMemory))
            ScanCleanupResult.Failed(ScanCleanupReason.OutOfMemory)
        } catch (e: Exception) {
            cleanupPartial(outputFile)
            privacyLogger.warn(cleanupCode("scan_cleanup_skipped", ScanCleanupReason.RenderFailed))
            ScanCleanupResult.Skipped(ScanCleanupReason.RenderFailed)
        }
    }

    private fun validateCleanedOutput(outputFile: File, inputPath: String): ScanCleanupReason? {
        if (!outputFile.exists() || outputFile.length() <= policy.minOutputFileBytes) {
            return ScanCleanupReason.OutputValidationFailed
        }
        return try {
            val inputPages = pageCount(inputPath)
            val outputPages = pageCount(outputFile.absolutePath)
            if (inputPages <= 0 || outputPages != inputPages) {
                ScanCleanupReason.OutputValidationFailed
            } else {
                null
            }
        } catch (_: Exception) {
            ScanCleanupReason.OutputValidationFailed
        }
    }

    private fun pageCount(path: String): Int {
        return ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).usePdfRenderer { it.pageCount }
        }
    }

    private fun cleanupPartial(file: File) {
        if (file.exists()) {
            documentStore.deleteArtifact(file.absolutePath)
        }
        if (file.exists()) {
            privacyLogger.debug(cleanupCode("scan_cleanup_failed", ScanCleanupReason.TempFileCleanupFailed))
        }
    }

    private fun skipped(reason: ScanCleanupReason): ScanCleanupResult.Skipped {
        privacyLogger.debug(cleanupCode("scan_cleanup_skipped", reason))
        return ScanCleanupResult.Skipped(reason)
    }

    private fun failed(reason: ScanCleanupReason): ScanCleanupResult.Failed {
        privacyLogger.debug(cleanupCode("scan_cleanup_failed", reason))
        return ScanCleanupResult.Failed(reason)
    }

    private fun cleanupCode(prefix: String, reason: ScanCleanupReason): SafeErrorCode =
        SafeErrorCode.of("${prefix}_${reason.name.lowercase()}")
}
