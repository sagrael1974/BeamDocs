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
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionSuggestionStatus
import com.rafaelpaula.beamdocs.documents.domain.intelligence.SuggestionStrength
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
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
        val strongRuleType = analysis.recognitionSuggestedType.takeIf {
            analysis.recognitionStatus == RecognitionSuggestionStatus.SUGGESTION &&
                analysis.recognitionStrength != SuggestionStrength.LOW
        }
        val modelType = analysis.modelSuggestedType
            ?.takeIf { it != DocumentType.OTHER && analysis.modelConfidence >= MIN_MODEL_CONFIDENCE }
        val userFacingType = strongRuleType ?: modelType
            ?: return standaloneOrNoSignal(PreSaveHeaderNamePolicy.standalone(analysis), startedAt)
        val band = when {
            strongRuleType != null -> confidenceBand(analysis.confidence.overall)
            else -> PreSaveHeaderConfidenceBand.MEDIUM
        }

        val safeDate = safeDate(analysis.entities.date)
            ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(createdAtMillis))
        val safeName = PreSaveHeaderNamePolicy.candidate(analysis, userFacingType, nameLanguage)
            .takeIf(::isSafeVisibleValue)
        val folderName = userFacingType.categoryKey.takeIf { it.isNotBlank() }

        privacyLogger.debug(
            SafeErrorCode.of("presave_header_recognition_done"),
            PrivacyMetadata.of(
                "status" to PrivacySafeString.safe("ready"),
                "confidenceBand" to PrivacySafeString.safe(band.name.lowercase(Locale.US)),
                "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt)
            )
        )

        return PreSaveHeaderRecognitionResult(
            status = PreSaveHeaderRecognitionStatus.READY,
            documentType = userFacingType.name,
            categoryKey = userFacingType.categoryKey,
            safeSuggestedName = safeName,
            safeProposedFolderName = folderName,
            safeDate = safeDate,
            confidenceBand = band
        )
    }

    /**
     * A header without a type may still name the document (pre-save S2). It carries no type,
     * category, folder, date or confidence, so PostScan offers it for manual review only.
     */
    private fun standaloneOrNoSignal(name: String?, startedAt: Long): PreSaveHeaderRecognitionResult {
        val safeName = name?.takeIf(::isSafeVisibleValue) ?: return noSignal(startedAt, "weak")
        privacyLogger.debug(
            SafeErrorCode.of("presave_header_recognition_done"),
            PrivacyMetadata.of(
                "status" to PrivacySafeString.safe("standalone"),
                "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt)
            )
        )
        return PreSaveHeaderRecognitionResult(
            status = PreSaveHeaderRecognitionStatus.READY,
            safeSuggestedName = safeName
        )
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

    private fun confidenceBand(confidence: Float): PreSaveHeaderConfidenceBand = when {
        confidence >= 0.70f -> PreSaveHeaderConfidenceBand.HIGH
        confidence >= 0.40f -> PreSaveHeaderConfidenceBand.MEDIUM
        confidence > 0f -> PreSaveHeaderConfidenceBand.LOW
        else -> PreSaveHeaderConfidenceBand.NONE
    }

    private fun safeDate(value: String?): String? {
        val trimmed = value?.trim().orEmpty()
        return when {
            ISO_DATE.matches(trimmed) -> trimmed
            EURO_DATE.matches(trimmed) -> {
                val match = requireNotNull(EURO_DATE.matchEntire(trimmed))
                val (day, month, year) = match.destructured
                "$year-$month-$day"
            }
            else -> null
        }
    }

    private fun isSafeVisibleValue(value: String): Boolean {
        if (value.isBlank() || value.length > MAX_SAFE_NAME_LENGTH) return false
        val compact = value.replace(" ", "")
        return SENSITIVE_PATTERNS.none { it.containsMatchIn(value) } &&
            !LONG_IDENTIFIER.matches(compact)
    }

    private companion object {
        const val MIN_HEADER_TEXT_CHARS = 8
        const val MIN_MODEL_CONFIDENCE = 0.70f
        const val MAX_SAFE_NAME_LENGTH = 72
        val ISO_DATE = Regex("""\d{4}-\d{2}-\d{2}""")
        val EURO_DATE = Regex("""(\d{2})[./-](\d{2})[./-](\d{4})""")
        val LONG_IDENTIFIER = Regex("""[A-Za-z0-9]{14,}""")
        val SENSITIVE_PATTERNS = listOf(
            Regex("""\b[A-Z]{2}\d{2}[A-Z0-9]{10,30}\b""", RegexOption.IGNORE_CASE),
            Regex("""[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}""", RegexOption.IGNORE_CASE),
            Regex("""\b\d+[,.]\d{2}\s?(EUR|PLN|USD|GBP|€|zł)\b""", RegexOption.IGNORE_CASE),
            Regex("""\b(PESEL|SSN|IBAN|MRN|patient|pacjent)\b""", RegexOption.IGNORE_CASE)
        )
    }
}
