package com.rafaelpaula.beamdocs.scanner.cleanup

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidPdfScanEnhancer @Inject constructor(
    private val documentStore: SecureDocumentStore
) : PdfScanEnhancer {

    private val policy = CleanupPolicy()
    private val renderer = PdfCleanupRenderer(policy)

    override suspend fun enhanceScannedPdf(inputPath: String): ScanCleanupResult =
        withContext(Dispatchers.IO) {
            val inputFile = File(inputPath)
            if (!inputFile.exists()) return@withContext skipped(ScanCleanupReason.InputOpenFailed)

            val outputFile = documentStore.createDocumentFile(
                "${inputFile.nameWithoutExtension}_cleaned.pdf"
            )

            try {
                ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).closeAfterUse { pdfRenderer ->
                        if (pdfRenderer.pageCount <= 0) {
                            cleanupPartial(outputFile)
                            return@withContext skipped(ScanCleanupReason.NoPages)
                        }

                        when (val renderResult = renderer.renderCleanedPdf(pdfRenderer, outputFile)) {
                            CleanupRenderResult.Success -> Unit
                            is CleanupRenderResult.Skipped -> {
                                cleanupPartial(outputFile)
                                return@withContext skipped(renderResult.reason)
                            }
                            is CleanupRenderResult.Failed -> {
                                cleanupPartial(outputFile)
                                return@withContext failed(renderResult.reason)
                            }
                        }
                    }
                }

                val validation = validateCleanedOutput(outputFile, inputPath)
                if (validation != null) {
                    cleanupPartial(outputFile)
                    return@withContext skipped(validation)
                }

                ScanCleanupResult.Enhanced(outputFile.absolutePath)
            } catch (e: OutOfMemoryError) {
                cleanupPartial(outputFile)
                Timber.e(e, "scan_cleanup_failed_${ScanCleanupReason.OutOfMemory.name}")
                ScanCleanupResult.Failed(ScanCleanupReason.OutOfMemory)
            } catch (e: Exception) {
                cleanupPartial(outputFile)
                Timber.e(e, "scan_cleanup_skipped_${ScanCleanupReason.RenderFailed.name}")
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
            PdfRenderer(pfd).closeAfterUse { it.pageCount }
        }
    }

    private fun cleanupPartial(file: File) {
        if (file.exists()) {
            documentStore.deleteArtifact(file.absolutePath)
        }
        if (file.exists()) {
            Timber.d("scan_cleanup_failed_${ScanCleanupReason.TempFileCleanupFailed.name}")
        }
    }

    private fun skipped(reason: ScanCleanupReason): ScanCleanupResult.Skipped {
        Timber.d("scan_cleanup_skipped_${reason.name}")
        return ScanCleanupResult.Skipped(reason)
    }

    private fun failed(reason: ScanCleanupReason): ScanCleanupResult.Failed {
        Timber.d("scan_cleanup_failed_${reason.name}")
        return ScanCleanupResult.Failed(reason)
    }

    private inline fun <T> PdfRenderer.closeAfterUse(block: (PdfRenderer) -> T): T {
        return try {
            block(this)
        } finally {
            close()
        }
    }
}
