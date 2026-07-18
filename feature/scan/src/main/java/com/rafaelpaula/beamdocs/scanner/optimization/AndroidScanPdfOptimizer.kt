package com.rafaelpaula.beamdocs.scanner.optimization

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext

@Singleton
class AndroidScanPdfOptimizer @Inject constructor(
    private val documentStore: SecureDocumentStore,
    private val policy: ScanPdfOptimizationPolicy,
    private val privacyLogger: PrivacyLogger,
    private val dispatchers: CoroutineDispatchers
) : ScanPdfOptimizer {

    override suspend fun optimizeScannedPdf(inputPath: String): ScanPdfOptimizationResult =
        withContext(dispatchers.renderer) {
            optimizeOnRenderer(inputPath)
        }

    private fun optimizeOnRenderer(inputPath: String): ScanPdfOptimizationResult {
        val inputFile = File(inputPath)
        if (!inputFile.exists() || !inputFile.isFile || !inputFile.canRead()) {
            return failed(ScanPdfOptimizationReason.InputOpenFailed)
        }

        val outputFile = documentStore.createDocumentFile(
            "${inputFile.nameWithoutExtension}${ScanPdfOptimizationPolicy.OPTIMIZED_SUFFIX}.pdf"
        )

        return try {
            ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val pageCount = renderer.pageCount
                    when (val decision = policy.shouldAttempt(inputFile, pageCount)) {
                        ScanPdfOptimizationDecision.Attempt -> Unit
                        is ScanPdfOptimizationDecision.Skip -> {
                            cleanupPartial(outputFile)
                            return skipped(decision.reason.toResultReason())
                        }
                    }

                    val renderResult = renderOptimizedPdf(renderer, outputFile)
                    if (renderResult is RenderOptimizedPdfResult.Failed) {
                        cleanupPartial(outputFile)
                        return failed(renderResult.reason)
                    }

                    val validationFailure = validateOutput(
                        inputBytes = inputFile.length(),
                        inputPageCount = pageCount,
                        expectedPageSizes = (renderResult as RenderOptimizedPdfResult.Success).pageSizes,
                        outputFile = outputFile
                    )
                    if (validationFailure != null) {
                        cleanupPartial(outputFile)
                        return skipped(validationFailure)
                    }

                    val result = ScanPdfOptimizationResult.Optimized(
                        filePath = outputFile.absolutePath,
                        originalBytes = inputFile.length(),
                        optimizedBytes = outputFile.length(),
                        pageCount = pageCount
                    )
                    logOptimized(result)
                    result
                }
            }
        } catch (_: OutOfMemoryError) {
            cleanupPartial(outputFile)
            failed(ScanPdfOptimizationReason.RenderFailed)
        } catch (_: Exception) {
            cleanupPartial(outputFile)
            skipped(ScanPdfOptimizationReason.InputOpenFailed)
        }
    }

    private fun renderOptimizedPdf(
        renderer: PdfRenderer,
        outputFile: File
    ): RenderOptimizedPdfResult {
        val startedAt = System.currentTimeMillis()
        val document = PdfDocument()
        val pageSizes = mutableListOf<ScanPdfOptimizationRenderSize>()
        return try {
            for (index in 0 until renderer.pageCount) {
                if (System.currentTimeMillis() - startedAt > policy.maxElapsedMs) {
                    return RenderOptimizedPdfResult.Failed(ScanPdfOptimizationReason.TimeBudgetExceeded)
                }
                val page = runCatching { renderer.openPage(index) }.getOrElse {
                    return RenderOptimizedPdfResult.Failed(ScanPdfOptimizationReason.RenderFailed)
                }
                page.use {
                    val renderSize = policy.renderSizeForPage(it.width, it.height)
                        ?: return RenderOptimizedPdfResult.Failed(ScanPdfOptimizationReason.RenderSizeUnavailable)
                    val pageResult = addOptimizedPage(document, it, renderSize, index + 1)
                    if (pageResult != null) return RenderOptimizedPdfResult.Failed(pageResult)
                    pageSizes += renderSize
                }
            }
            runCatching {
                outputFile.parentFile?.mkdirs()
                FileOutputStream(outputFile).use(document::writeTo)
            }.fold(
                onSuccess = { RenderOptimizedPdfResult.Success(pageSizes) },
                onFailure = { RenderOptimizedPdfResult.Failed(ScanPdfOptimizationReason.WriteFailed) }
            )
        } finally {
            document.close()
        }
    }

    private fun addOptimizedPage(
        document: PdfDocument,
        sourcePage: PdfRenderer.Page,
        renderSize: ScanPdfOptimizationRenderSize,
        pageNumber: Int
    ): ScanPdfOptimizationReason? {
        val bitmap = try {
            Bitmap.createBitmap(renderSize.width, renderSize.height, Bitmap.Config.ARGB_8888)
        } catch (_: OutOfMemoryError) {
            return ScanPdfOptimizationReason.RenderFailed
        } catch (_: Exception) {
            return ScanPdfOptimizationReason.RenderFailed
        }

        return try {
            bitmap.eraseColor(Color.WHITE)
            sourcePage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
            val pageInfo = PdfDocument.PageInfo.Builder(renderSize.width, renderSize.height, pageNumber).create()
            val outputPage = document.startPage(pageInfo)
            try {
                outputPage.canvas.drawColor(Color.WHITE)
                outputPage.canvas.drawBitmap(bitmap, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
            } finally {
                document.finishPage(outputPage)
            }
            null
        } catch (_: Exception) {
            ScanPdfOptimizationReason.RenderFailed
        } finally {
            bitmap.recycle()
        }
    }

    private fun validateOutput(
        inputBytes: Long,
        inputPageCount: Int,
        expectedPageSizes: List<ScanPdfOptimizationRenderSize>,
        outputFile: File
    ): ScanPdfOptimizationReason? {
        if (!outputFile.exists() || outputFile.length() < policy.minPdfBytes) {
            return ScanPdfOptimizationReason.OutputValidationFailed
        }
        if (outputFile.length() >= inputBytes) {
            return ScanPdfOptimizationReason.OutputValidationFailed
        }
        return try {
            ParcelFileDescriptor.open(outputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    when {
                        renderer.pageCount != inputPageCount -> ScanPdfOptimizationReason.OutputValidationFailed
                        renderer.pageCount <= 0 -> ScanPdfOptimizationReason.OutputValidationFailed
                        renderer.pageCount != expectedPageSizes.size -> ScanPdfOptimizationReason.OutputValidationFailed
                        !renderer.hasExpectedGeometry(expectedPageSizes) -> {
                            ScanPdfOptimizationReason.OutputValidationFailed
                        }
                        else -> null
                    }
                }
            }
        } catch (_: Exception) {
            ScanPdfOptimizationReason.OutputValidationFailed
        }
    }

    private fun cleanupPartial(file: File) {
        if (file.exists()) {
            documentStore.deleteArtifact(file.absolutePath)
        }
        if (file.exists()) {
            privacyLogger.debug(SafeErrorCode.of("scan_pdf_optimization_failed_temp_file_cleanup_failed"))
        }
    }

    private fun skipped(reason: ScanPdfOptimizationReason): ScanPdfOptimizationResult.Skipped {
        privacyLogger.debug(optimizationCode("scan_pdf_optimization_skipped", reason))
        return ScanPdfOptimizationResult.Skipped(reason)
    }

    private fun failed(reason: ScanPdfOptimizationReason): ScanPdfOptimizationResult.Failed {
        privacyLogger.debug(optimizationCode("scan_pdf_optimization_failed", reason))
        return ScanPdfOptimizationResult.Failed(reason)
    }

    private fun logOptimized(result: ScanPdfOptimizationResult.Optimized) {
        privacyLogger.debug(
            SafeErrorCode.of("scan_pdf_optimization_done"),
            PrivacyMetadata.of(
                "pages" to PrivacySafeString.count(result.pageCount),
                "originalKb" to PrivacySafeString.count(result.originalBytes / 1024L),
                "optimizedKb" to PrivacySafeString.count(result.optimizedBytes / 1024L),
                "targetWidthPx" to PrivacySafeString.count(policy.targetWidthPx),
                "jpegQuality" to PrivacySafeString.count(policy.jpegQuality)
            )
        )
    }

    private fun optimizationCode(prefix: String, reason: ScanPdfOptimizationReason): SafeErrorCode =
        SafeErrorCode.of("${prefix}_${reason.name.lowercase()}")

    private fun PdfRenderer.hasExpectedGeometry(
        expectedPageSizes: List<ScanPdfOptimizationRenderSize>
    ): Boolean {
        for (index in 0 until pageCount) {
            val expected = expectedPageSizes.getOrNull(index) ?: return false
            val matches = openPage(index).use { page ->
                page.width == expected.width &&
                    page.height == expected.height &&
                    expected.pixels <= policy.maxPixelsPerPage
            }
            if (!matches) return false
        }
        return true
    }

    private fun ScanPdfOptimizationSkipReason.toResultReason(): ScanPdfOptimizationReason =
        when (this) {
            ScanPdfOptimizationSkipReason.Disabled -> ScanPdfOptimizationReason.Disabled
            ScanPdfOptimizationSkipReason.InvalidPageCount -> ScanPdfOptimizationReason.InvalidPageCount
            ScanPdfOptimizationSkipReason.TooManyPages -> ScanPdfOptimizationReason.TooManyPages
            ScanPdfOptimizationSkipReason.AlreadyOptimized -> ScanPdfOptimizationReason.AlreadyOptimized
            ScanPdfOptimizationSkipReason.TooSmall -> ScanPdfOptimizationReason.TooSmall
            ScanPdfOptimizationSkipReason.TooLarge -> ScanPdfOptimizationReason.TooLarge
            ScanPdfOptimizationSkipReason.LowBytesPerPage -> ScanPdfOptimizationReason.LowBytesPerPage
        }

    private sealed interface RenderOptimizedPdfResult {
        data class Success(val pageSizes: List<ScanPdfOptimizationRenderSize>) : RenderOptimizedPdfResult
        data class Failed(val reason: ScanPdfOptimizationReason) : RenderOptimizedPdfResult
    }

    private inline fun <T> PdfRenderer.use(block: (PdfRenderer) -> T): T {
        return try {
            block(this)
        } finally {
            close()
        }
    }

    private inline fun <T> PdfRenderer.Page.use(block: (PdfRenderer.Page) -> T): T {
        return try {
            block(this)
        } finally {
            close()
        }
    }
}
