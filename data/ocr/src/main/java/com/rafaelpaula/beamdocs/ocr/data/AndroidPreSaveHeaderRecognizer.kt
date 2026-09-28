package com.rafaelpaula.beamdocs.ocr.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.file.DocumentArtifactStore
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.usePage
import com.rafaelpaula.beamdocs.core.file.usePdfRenderer
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentIntelligenceAnalyzer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalysisRequest
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidPreSaveHeaderRecognizer @Inject constructor(
    private val artifactStore: DocumentArtifactStore,
    private val analyzer: DocumentIntelligenceAnalyzer,
    private val textCleaner: TextCleaner,
    private val settingsRepository: SettingsRepository,
    private val privacyLogger: PrivacyLogger
) : PreSaveHeaderRecognizer {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    override suspend fun prewarm(): Unit = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        val bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(Color.WHITE)
            recognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
            privacyLogger.debug(
                SafeErrorCode.of("presave_header_recognizer_prewarm_done"),
                PrivacyMetadata.of("durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt))
            )
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (_: Exception) {
            privacyLogger.warn(
                SafeErrorCode.of("presave_header_recognizer_prewarm_failed"),
                PrivacyMetadata.of("durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt))
            )
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * The readable copy is owned by [artifactStore]: it exists for the duration of the block and is
     * cleaned up afterwards, so this recogniser never sees a path and never resolves absence itself.
     * The render and ML Kit work runs on [Dispatchers.IO].
     */
    override suspend fun recognize(
        ref: ArtifactRef,
        createdAtMillis: Long
    ): PreSaveHeaderRecognitionResult = PreSaveHeaderReadOutcome.of {
        artifactStore.withReadableArtifact(ref, ReadablePdfPurpose.OCR) { readablePdf ->
            recognizeReadablePdf(readablePdf, createdAtMillis)
        }
    }

    /**
     * Reads the header of [pdfFile]'s first page. Internal only so the image smoke can run the
     * real pre-save path on a generated PDF; production reaches it through [recognize].
     */
    internal suspend fun recognizeReadablePdf(
        pdfFile: File,
        createdAtMillis: Long
    ): PreSaveHeaderRecognitionResult = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).usePdfRenderer { renderer ->
                    if (renderer.pageCount <= 0) return@withContext noSignal(startedAt, "empty")
                    coroutineContext.ensureActive()
                    renderer.openPage(0).usePage { page ->
                        val spec = PreSaveHeaderRenderPolicy.calculate(page.width, page.height)
                        val bitmap = renderHeader(page, spec)
                        try {
                            coroutineContext.ensureActive()
                            val text = recognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
                            val extraction = PreSaveHeaderPageFrame.extraction(
                                text = text.text,
                                cropBlocks = MlKitTextBlockMapper.toExtractedBlocks(text, PreSaveHeaderPageFrame.PAGE_INDEX),
                                spec = spec,
                                pageWidth = page.width,
                                pageHeight = page.height
                            )
                            return@withContext analyzeHeaderText(extraction, createdAtMillis, startedAt)
                        } finally {
                            bitmap.recycle()
                        }
                    }
                }
            }
        }.getOrElse { error ->
            if (error is kotlinx.coroutines.CancellationException) throw error
            privacyLogger.warn(
                SafeErrorCode.of("presave_header_recognition_failed"),
                PrivacyMetadata.of("status" to PrivacySafeString.safe("failed"))
            )
            PreSaveHeaderRecognitionResult(status = PreSaveHeaderRecognitionStatus.FAILED)
        }
    }

    private fun renderHeader(
        page: PdfRenderer.Page,
        spec: PreSaveHeaderRenderPolicy.RenderSpec
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(spec.width, spec.height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawColor(Color.WHITE)
        val matrix = Matrix().apply {
            postScale(spec.scale, spec.scale)
            postTranslate(-spec.sourceClip.left * spec.scale, -spec.sourceClip.top * spec.scale)
        }
        val destination = Rect(0, 0, spec.width, spec.height)
        page.render(bitmap, destination, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        return bitmap
    }

    private suspend fun analyzeHeaderText(
        extraction: OcrExtractionResult,
        createdAtMillis: Long,
        startedAt: Long
    ): PreSaveHeaderRecognitionResult {
        val rawText = extraction.text.trim()
        if (rawText.length < MIN_HEADER_TEXT_CHARS) return noSignal(startedAt, "short")

        val nameLanguage = DocumentNameLanguageResolver.resolve(settingsRepository.languageFlow.first())
        val analysis = analyzer.analyze(
            DocumentAnalysisRequest(
                ocrText = OcrStructuredDocumentText.of(extraction, textCleaner).documentText,
                createdAtMillis = createdAtMillis,
                nameLanguage = nameLanguage
            )
        )
        val result = PreSaveHeaderProposal.of(analysis, createdAtMillis)
        if (result.status != PreSaveHeaderRecognitionStatus.READY) return noSignal(startedAt, "weak")
        val status = if (result.documentType == null) "standalone" else "ready"
        privacyLogger.debug(
            SafeErrorCode.of("presave_header_recognition_done"),
            PrivacyMetadata.of(
                "status" to PrivacySafeString.safe(status),
                "confidenceBand" to PrivacySafeString.safe(result.confidenceBand.name.lowercase(Locale.US)),
                "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt)
            )
        )
        return result
    }

    private fun noSignal(startedAt: Long, reason: String): PreSaveHeaderRecognitionResult {
        privacyLogger.debug(
            SafeErrorCode.of("presave_header_recognition_no_signal"),
            PrivacyMetadata.of(
                "status" to PrivacySafeString.safe(reason),
                "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt)
            )
        )
        return PreSaveHeaderRecognitionResult(status = PreSaveHeaderRecognitionStatus.NO_SIGNAL)
    }

    private companion object {
        const val MIN_HEADER_TEXT_CHARS = 8
    }
}
