package com.rafaelpaula.beamdocs.documents.domain.intelligence

import javax.inject.Inject
import kotlin.math.ln

/**
 * Stable numeric contract for the future document-type model.
 *
 * The vector intentionally contains only aggregate signals. It must not expose
 * raw OCR text, entity values, issuer names, amounts, IBANs or file names.
 */
class DocumentTypeModelFeatureExtractor @Inject constructor() {

    fun extract(
        text: OcrDocumentText,
        candidateSet: DocumentCandidateSet
    ): FloatArray {
        val features = ArrayList<Float>(DocumentTypeModelConfig.FEATURE_LENGTH)
        val labels = DocumentTypeModelConfig.labels
        val classification = candidateSet.classification

        val candidatesByType = candidateSet.candidates.associateBy { it.type }
        labels.forEach { type ->
            features += normalizedScore(candidatesByType[type]?.score ?: 0f)
        }

        labels.forEach { type ->
            features += if (candidateSet.selected.type == type) 1f else 0f
        }

        labels.forEach { type ->
            features += if (classification.secondBestType == type) 1f else 0f
        }

        OcrTextEntityType.entries.forEach { type ->
            features += normalizedCount(candidateSet.detectedEntities.count { it.type == type })
        }

        MODEL_EVIDENCE_TYPES.forEach { type ->
            features += normalizedCount(candidateSet.candidates.sumOf { candidate ->
                candidate.evidence.count { it.evidenceType == type }
            })
        }

        features += normalizedCount(candidateSet.candidates.sumOf { it.penalties.size })
        features += normalizedPenaltyWeight(candidateSet.candidates.sumOf { candidate ->
            candidate.penalties.sumOf { it.weight.toDouble() }
        }.toFloat())
        features += candidateSet.selected.confidence.coerceIn(0f, 1f)
        features += normalizedScore((classification.score - classification.secondBestScore).coerceAtLeast(0f))
        features += normalizedLength(text.extractionReady.length)
        features += normalizedCount(text.lines.size)
        features += normalizedCount(candidateSet.detectedEntities.size)

        check(features.size == DocumentTypeModelConfig.FEATURE_LENGTH) {
            "Unexpected ${DocumentTypeModelConfig.FEATURE_VERSION} length: ${features.size}"
        }
        return features.toFloatArray()
    }

    private fun normalizedScore(score: Float): Float =
        (score / MAX_SCORE).coerceIn(0f, 1f)

    private fun normalizedCount(count: Int): Float =
        (ln(count.toFloat() + 1f) / ln(MAX_COUNT_LOG_BASE)).coerceIn(0f, 1f)

    private fun normalizedPenaltyWeight(weight: Float): Float =
        (weight / MAX_PENALTY_WEIGHT).coerceIn(-1f, 0f)

    private fun normalizedLength(length: Int): Float =
        (ln(length.toFloat() + 1f) / ln(MAX_LENGTH_LOG_BASE)).coerceIn(0f, 1f)

    private companion object {
        private const val MAX_SCORE = 24f
        private const val MAX_COUNT_LOG_BASE = 16f
        private const val MAX_PENALTY_WEIGHT = 12f
        private const val MAX_LENGTH_LOG_BASE = 20_000f
        private val MODEL_EVIDENCE_TYPES = listOf(
            EvidenceType.KEYWORD,
            EvidenceType.PHRASE,
            EvidenceType.REGEX,
            EvidenceType.ISSUER_MATCH,
            EvidenceType.ENTITY,
            EvidenceType.IGNORED
        )
    }
}
