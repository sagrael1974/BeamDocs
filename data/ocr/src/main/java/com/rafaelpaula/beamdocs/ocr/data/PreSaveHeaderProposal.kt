package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalysisResult
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionSuggestionStatus
import com.rafaelpaula.beamdocs.documents.domain.intelligence.SuggestionStrength
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * What the pre-save header offers for one analysis of the header text. Kept apart from the
 * Android recognizer so the whole mapping runs on the JVM.
 *
 * - A header with a user-facing type is [PreSaveHeaderRecognitionStatus.READY] with its type,
 *   folder category and date. The name is whatever the shared naming decision allows, and it may be
 *   absent: a missing name never withdraws the folder proposal.
 * - A header without a type is READY only with a stand-alone name (pre-save S2).
 * - Anything else is [PreSaveHeaderRecognitionStatus.NO_SIGNAL].
 */
internal object PreSaveHeaderProposal {

    fun of(
        analysis: DocumentAnalysisResult,
        createdAtMillis: Long
    ): PreSaveHeaderRecognitionResult {
        val strongRuleType = analysis.recognitionSuggestedType.takeIf {
            analysis.recognitionStatus == RecognitionSuggestionStatus.SUGGESTION &&
                analysis.recognitionStrength != SuggestionStrength.LOW
        }
        val modelType = analysis.modelSuggestedType
            ?.takeIf { it != DocumentType.OTHER && analysis.modelConfidence >= MIN_MODEL_CONFIDENCE }
        val userFacingType = strongRuleType ?: modelType
            ?: return standalone(PreSaveHeaderNamePolicy.standalone(analysis))
        val band = when {
            strongRuleType != null -> confidenceBand(analysis.confidence.overall)
            else -> PreSaveHeaderConfidenceBand.MEDIUM
        }
        return PreSaveHeaderRecognitionResult(
            status = PreSaveHeaderRecognitionStatus.READY,
            documentType = userFacingType.name,
            categoryKey = userFacingType.categoryKey,
            safeSuggestedName = PreSaveHeaderNamePolicy.candidate(analysis, userFacingType),
            safeProposedFolderName = userFacingType.categoryKey.takeIf { it.isNotBlank() },
            safeDate = safeDate(analysis.entities.date)
                ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(createdAtMillis)),
            confidenceBand = band
        )
    }

    /**
     * A header without a type may still name the document (pre-save S2). It carries no type,
     * category, folder, date or confidence, so PostScan offers it for manual review only.
     */
    private fun standalone(name: String?): PreSaveHeaderRecognitionResult =
        if (name == null) {
            PreSaveHeaderRecognitionResult(status = PreSaveHeaderRecognitionStatus.NO_SIGNAL)
        } else {
            PreSaveHeaderRecognitionResult(status = PreSaveHeaderRecognitionStatus.READY, safeSuggestedName = name)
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

    private const val MIN_MODEL_CONFIDENCE = 0.70f
    private val ISO_DATE = Regex("""\d{4}-\d{2}-\d{2}""")
    private val EURO_DATE = Regex("""(\d{2})[./-](\d{2})[./-](\d{4})""")
}
