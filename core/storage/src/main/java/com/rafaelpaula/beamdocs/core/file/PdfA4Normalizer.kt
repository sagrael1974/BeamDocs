package com.rafaelpaula.beamdocs.core.file

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject

sealed interface PdfA4NormalizationResult {
    data class SuccessRasterizedA4(val pageCount: Int) : PdfA4NormalizationResult
    data class Failure(val reason: PdfA4NormalizationFailureReason) : PdfA4NormalizationResult
}

enum class PdfA4NormalizationFailureReason {
    OPEN_FAILED,
    EMPTY_DOCUMENT,
    PAGE_OPEN_FAILED,
    PAGE_RENDER_FAILED,
    PAGE_WRITE_FAILED,
    MEMORY_CAP_EXCEEDED,
    VALIDATION_FAILED,
    OUTPUT_WRITE_FAILED
}

class PdfA4Normalizer @Inject constructor(
    private val inspector: PdfPageFormatInspector
) {
    fun normalize(
        inputFile: File,
        outputFile: File,
        policy: PdfLayoutPolicy = PdfLayoutPolicy.A4PortraitFit
    ): PdfA4NormalizationResult {
        if (policy != PdfLayoutPolicy.A4PortraitFit) {
            return PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.VALIDATION_FAILED)
        }
        if (!inputFile.exists() || !inputFile.isFile || !inputFile.canRead()) {
            return PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.OPEN_FAILED)
        }

        val tempFile = createTempOutputFile(outputFile)
        var pageCount = 0
        val result = runCatching {
            ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) {
                        return@runCatching PdfA4NormalizationResult.Failure(
                            PdfA4NormalizationFailureReason.EMPTY_DOCUMENT
                        )
                    }
                    pageCount = renderer.pageCount
                    renderA4Document(renderer, tempFile)
                }
            }
        }.getOrElse {
            PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.OPEN_FAILED)
        }

        if (result is PdfA4NormalizationResult.Failure) {
            tempFile.delete()
            return result
        }

        val validation = inspector.inspect(tempFile, policy)
        if (validation == null ||
            validation.pageCount != pageCount ||
            !validation.allPagesPortraitA4
        ) {
            tempFile.delete()
            return PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.VALIDATION_FAILED)
        }

        return if (moveTempOutput(tempFile, outputFile)) {
            PdfA4NormalizationResult.SuccessRasterizedA4(pageCount)
        } else {
            tempFile.delete()
            PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.OUTPUT_WRITE_FAILED)
        }
    }

    private fun renderA4Document(
        renderer: PdfRenderer,
        outputFile: File
    ): PdfA4NormalizationResult {
        val document = PdfDocument()
        return try {
            for (index in 0 until renderer.pageCount) {
                val page = runCatching { renderer.openPage(index) }.getOrElse {
                    return PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.PAGE_OPEN_FAILED)
                }
                page.use {
                    val pageResult = addNormalizedPage(document, it, index + 1)
                    if (pageResult is PdfA4NormalizationResult.Failure) return pageResult
                }
            }
            runCatching {
                FileOutputStream(outputFile).use(document::writeTo)
            }.fold(
                onSuccess = { PdfA4NormalizationResult.SuccessRasterizedA4(renderer.pageCount) },
                onFailure = {
                    PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.PAGE_WRITE_FAILED)
                }
            )
        } finally {
            document.close()
        }
    }

    private fun addNormalizedPage(
        document: PdfDocument,
        sourcePage: PdfRenderer.Page,
        pageNumber: Int
    ): PdfA4NormalizationResult {
        val renderSize = PdfProcessingPolicy.calculateA4NormalizationRenderSize(
            pageWidthPt = sourcePage.width,
            pageHeightPt = sourcePage.height
        ) ?: return PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.MEMORY_CAP_EXCEEDED)

        val bitmap = try {
            Bitmap.createBitmap(renderSize.width, renderSize.height, Bitmap.Config.ARGB_8888)
        } catch (_: OutOfMemoryError) {
            return PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.MEMORY_CAP_EXCEEDED)
        } catch (_: Exception) {
            return PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.PAGE_RENDER_FAILED)
        }

        return try {
            bitmap.eraseColor(Color.WHITE)
            sourcePage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
            addA4Page(document, bitmap, pageNumber)
            PdfA4NormalizationResult.SuccessRasterizedA4(pageNumber)
        } catch (_: OutOfMemoryError) {
            PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.MEMORY_CAP_EXCEEDED)
        } catch (_: Exception) {
            PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.PAGE_RENDER_FAILED)
        } finally {
            bitmap.recycle()
        }
    }

    private fun addA4Page(document: PdfDocument, bitmap: Bitmap, pageNumber: Int) {
        val pageInfo = PdfDocument.PageInfo.Builder(
            PdfProcessingPolicy.A4_WIDTH_PT,
            PdfProcessingPolicy.A4_HEIGHT_PT,
            pageNumber
        ).create()
        val page = document.startPage(pageInfo)
        try {
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            val contentWidth = PdfProcessingPolicy.A4_WIDTH_PT - PdfProcessingPolicy.A4_MARGIN_PT * 2f
            val contentHeight = PdfProcessingPolicy.A4_HEIGHT_PT - PdfProcessingPolicy.A4_MARGIN_PT * 2f
            val scale = minOf(
                contentWidth / bitmap.width.toFloat(),
                contentHeight / bitmap.height.toFloat()
            )
            val drawWidth = bitmap.width * scale
            val drawHeight = bitmap.height * scale
            val left = (PdfProcessingPolicy.A4_WIDTH_PT - drawWidth) / 2f
            val top = (PdfProcessingPolicy.A4_HEIGHT_PT - drawHeight) / 2f
            canvas.drawBitmap(
                bitmap,
                null,
                RectF(left, top, left + drawWidth, top + drawHeight),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
        } finally {
            document.finishPage(page)
        }
    }

    private fun createTempOutputFile(outputFile: File): File {
        outputFile.parentFile?.mkdirs()
        return File(
            outputFile.parentFile ?: outputFile.absoluteFile.parentFile ?: File("."),
            "${outputFile.nameWithoutExtension}-${UUID.randomUUID()}.a4.tmp.pdf"
        )
    }

    private fun moveTempOutput(tempFile: File, outputFile: File): Boolean =
        runCatching {
            outputFile.parentFile?.mkdirs()
            if (outputFile.exists() && !outputFile.delete()) return false
            tempFile.renameTo(outputFile)
        }.getOrDefault(false)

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
