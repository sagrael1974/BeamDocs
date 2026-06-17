package com.rafaelpaula.beamdocs.documents.domain.intelligence

/**
 * Privacy-safe learned signal bucket for document-type correction memory.
 *
 * The value is built only from stable signal categories, counts and typed
 * buckets. It must not include OCR snippets, issuer/vendor strings, entity
 * values, titles, file names or local paths.
 */
@JvmInline
value class CorrectionMemorySignalFingerprint(val value: String) {
    init {
        require(value.isNotBlank()) { "Correction memory fingerprint must not be blank." }
    }

    override fun toString(): String = value
}

data class CorrectionMemoryTypeBoost(
    val targetType: DocumentType,
    val signalFingerprint: CorrectionMemorySignalFingerprint,
    val positiveCount: Int,
    val negativeCount: Int,
    val score: Int,
    val scoreGap: Int,
    val sourceRuleId: String? = null
) {
    fun canBoost(selectedType: DocumentType): Boolean =
        targetType == selectedType &&
            targetType != DocumentType.OTHER &&
            positiveCount >= MIN_POSITIVE_CORRECTIONS &&
            positiveCount > negativeCount &&
            score >= MIN_BOOST_SCORE &&
            scoreGap >= MIN_SCORE_GAP

    val scoreBoost: Float
        get() = (score / SCORE_DIVISOR).coerceIn(MIN_SCORE_BOOST, MAX_SCORE_BOOST)

    val marginBoost: Float
        get() = (scoreGap / MARGIN_DIVISOR).coerceIn(MIN_MARGIN_BOOST, MAX_MARGIN_BOOST)

    private companion object {
        private const val MIN_POSITIVE_CORRECTIONS = 2
        private const val MIN_BOOST_SCORE = 50
        private const val MIN_SCORE_GAP = 15
        private const val SCORE_DIVISOR = 2f
        private const val MARGIN_DIVISOR = 2f
        private const val MIN_SCORE_BOOST = 5f
        private const val MAX_SCORE_BOOST = 18f
        private const val MIN_MARGIN_BOOST = 3f
        private const val MAX_MARGIN_BOOST = 12f
    }
}

object CorrectionMemorySignalFingerprintPolicy {

    fun from(candidateSet: DocumentCandidateSet): CorrectionMemorySignalFingerprint? {
        val selected = candidateSet.selected
        if (selected.type == DocumentType.OTHER) return null

        val evidenceBuckets = selected.evidence
            .filter { it.documentType == selected.type && it.weight > 0f }
            .groupingBy { it.evidenceType.name }
            .eachCount()
            .toSortedMap()
            .asBucketString()

        val entityBuckets = candidateSet.detectedEntities
            .map { it.type.name }
            .distinct()
            .sorted()
            .joinToString(",")
            .ifBlank { "NONE" }

        val structureBuckets = candidateSet.structuralSegments
            .map { it.type.name }
            .distinct()
            .sorted()
            .joinToString(",")
            .ifBlank { "NONE" }

        val conflictBuckets = selected.penalties
            .filter { kotlin.math.abs(it.weight) >= SmartRecognitionThresholds.STRONG_CONFLICT_WEIGHT }
            .map { it.text }
            .distinct()
            .sorted()
            .joinToString(",")
            .ifBlank { "NONE" }

        return CorrectionMemorySignalFingerprint(
            listOf(
                "TYPE=${selected.type.name}",
                "EVIDENCE=$evidenceBuckets",
                "ENTITY=$entityBuckets",
                "STRUCTURE=$structureBuckets",
                "PACK=${DocumentTypeEvidencePolicy.hasMinimumEvidencePack(selected).asFlag()}",
                "CONFLICT=$conflictBuckets"
            ).joinToString("|")
        )
    }

    private fun Map<String, Int>.asBucketString(): String =
        entries.joinToString(",") { "${it.key}:${it.value}" }
            .ifBlank { "NONE" }

    private fun Boolean.asFlag(): String = if (this) "1" else "0"
}
