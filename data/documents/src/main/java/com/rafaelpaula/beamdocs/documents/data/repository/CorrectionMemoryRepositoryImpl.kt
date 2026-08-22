package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionMemoryRuleEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionPreferenceDao
import com.rafaelpaula.beamdocs.documents.data.local.FolderDao
import com.rafaelpaula.beamdocs.documents.data.local.toDomain
import com.rafaelpaula.beamdocs.documents.domain.intelligence.CorrectionMemoryKeyNormalizer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.CorrectionMemorySignalFingerprint
import com.rafaelpaula.beamdocs.documents.domain.intelligence.CorrectionMemoryTitlePatternPolicy
import com.rafaelpaula.beamdocs.documents.domain.intelligence.CorrectionMemoryTypeBoost
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.NO_ISSUER_KEY
import com.rafaelpaula.beamdocs.documents.domain.intelligence.NO_TITLE_KEY
import com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryFolderSuggestion
import com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryTitleSignal
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CorrectionMemoryRepositoryImpl @Inject constructor(
    private val dao: DocumentCorrectionPreferenceDao,
    private val folderDao: FolderDao
) : CorrectionMemoryRepository {

    companion object {
        const val TARGET_KIND_FOLDER = "FOLDER"
        const val TARGET_KIND_TITLE = "TITLE"
        const val TARGET_KIND_DOCUMENT_TYPE = "DOCUMENT_TYPE"

        private const val MIN_WRITE_CONFIDENCE = 0.4f
        private const val MIN_V4_SUGGESTION_COUNT = 2
        private const val MIN_V2_FOLDER_SCORE = 70
        private const val MIN_V2_TITLE_SCORE = 70
        private const val MIN_TYPE_BOOST_SCORE = 50
        private const val MIN_SCORE_GAP = 15
        private const val PRUNE_WEAK_RULE_AGE_MS = 30L * 24L * 60L * 60L * 1000L
        private const val MAX_RULES_PER_BUCKET = 20
    }

    override suspend fun recordCorrection(
        analysisType: String?,
        issuer: String?,
        title: String?,
        targetKind: String,
        targetKey: String?,
        confidence: Float?
    ) {
        val type = CorrectionMemoryKeyNormalizer.normalizeType(analysisType)
        val issuerKey = CorrectionMemoryKeyNormalizer.normalizeIssuer(issuer)
        val titleKey = CorrectionMemoryKeyNormalizer.normalizeTitle(title)
        val safeTargetKind = targetKind.trim().uppercase()
        val safeTargetKey = targetKey?.trim()?.takeIf { it.isNotBlank() }

        if (
            type == null ||
            type == "OTHER" ||
            issuerKey == NO_ISSUER_KEY ||
            safeTargetKey == null ||
            (confidence ?: 0f) < MIN_WRITE_CONFIDENCE
        ) {
            return
        }

        val now = System.currentTimeMillis()
        val ruleId = ruleId(type, issuerKey, titleKey, safeTargetKind, safeTargetKey)
        dao.incrementRule(
            ruleId = ruleId,
            analysisType = type,
            issuerKey = issuerKey,
            titleKey = titleKey,
            targetKind = safeTargetKind,
            targetKey = safeTargetKey,
            now = now
        )
        pruneWeakRules(now)
        pruneBucket(type, issuerKey)
    }

    override suspend fun recordFolderCorrection(
        analysisType: String?,
        issuer: String?,
        folderId: Long?,
        confidence: Float?
    ) {
        val type = CorrectionMemoryKeyNormalizer.normalizeType(analysisType)
        val issuerKey = CorrectionMemoryKeyNormalizer.normalizeIssuer(issuer)

        if (
            type == null ||
            type == "OTHER" ||
            folderId == null ||
            (confidence ?: 0f) < MIN_WRITE_CONFIDENCE ||
            issuerKey == NO_ISSUER_KEY
        ) {
            return
        }

        val now = System.currentTimeMillis()
        dao.incrementPreference(
            analysisType = type,
            issuerKey = issuerKey,
            titleKey = NO_TITLE_KEY,
            folderId = folderId,
            now = now
        )
        recordCorrection(
            analysisType = type,
            issuer = issuer,
            title = null,
            targetKind = TARGET_KIND_FOLDER,
            targetKey = folderId.toString(),
            confidence = confidence
        )
    }

    override suspend fun recordTitleCorrection(
        analysisType: String?,
        issuer: String?,
        title: String?,
        confidence: Float?
    ) {
        val titleKey = CorrectionMemoryTitlePatternPolicy.targetKeyForTitle(title)
        if (titleKey == NO_TITLE_KEY) return

        recordCorrection(
            analysisType = analysisType,
            issuer = issuer,
            title = null,
            targetKind = TARGET_KIND_TITLE,
            targetKey = titleKey,
            confidence = confidence
        )
    }

    override suspend fun recordDocumentTypeCorrection(
        analysisType: String?,
        issuer: String?,
        signalFingerprint: CorrectionMemorySignalFingerprint?,
        correctedType: DocumentType?,
        confidence: Float?
    ) {
        val type = CorrectionMemoryKeyNormalizer.normalizeType(analysisType)
        val issuerKey = CorrectionMemoryKeyNormalizer.normalizeIssuer(issuer)
        if (
            type == null ||
            type == "OTHER" ||
            signalFingerprint == null ||
            correctedType == null ||
            correctedType == DocumentType.OTHER ||
            (confidence ?: 0f) < MIN_WRITE_CONFIDENCE ||
            issuerKey == NO_ISSUER_KEY
        ) {
            return
        }

        val now = System.currentTimeMillis()
        dao.deleteRulesForAnalysisExceptTarget(
            analysisType = type,
            issuerKey = issuerKey,
            titleKey = signalFingerprint.value,
            targetKind = TARGET_KIND_DOCUMENT_TYPE,
            targetKey = correctedType.name
        )
        val ruleId = ruleId(
            type = type,
            issuerKey = issuerKey,
            titleKey = signalFingerprint.value,
            targetKind = TARGET_KIND_DOCUMENT_TYPE,
            targetKey = correctedType.name
        )
        dao.incrementRule(
            ruleId = ruleId,
            analysisType = type,
            issuerKey = issuerKey,
            titleKey = signalFingerprint.value,
            targetKind = TARGET_KIND_DOCUMENT_TYPE,
            targetKey = correctedType.name,
            now = now
        )
        pruneWeakRules(now)
        pruneBucket(type, issuerKey)
    }

    override suspend fun getPreferredFolderForAnalysis(
        analysisType: String?,
        issuer: String?,
        confidence: Float?
    ): CorrectionMemoryFolderSuggestion? {
        val type = CorrectionMemoryKeyNormalizer.normalizeType(analysisType)
        val issuerKey = CorrectionMemoryKeyNormalizer.normalizeIssuer(issuer)

        if (type == null || type == "OTHER" || (confidence ?: 0f) < MIN_WRITE_CONFIDENCE || issuerKey == NO_ISSUER_KEY) {
            return null
        }

        val v2Suggestion = getV2PreferredFolder(type, issuerKey)
        if (v2Suggestion != null) return v2Suggestion

        val best = dao.getBestPreference(
            analysisType = type,
            issuerKey = issuerKey,
            titleKey = NO_TITLE_KEY,
            minCount = MIN_V4_SUGGESTION_COUNT
        ) ?: return null

        return folderDao.findFolderById(best.folderId)
            ?.toDomain()
            ?.let { CorrectionMemoryFolderSuggestion(folder = it) }
    }

    override suspend fun getTitleMemorySignal(
        analysisType: String?,
        issuer: String?,
        title: String?,
        confidence: Float?,
        analysisDate: String?,
        createdAtMillis: Long?
    ): CorrectionMemoryTitleSignal? {
        val type = CorrectionMemoryKeyNormalizer.normalizeType(analysisType)
        val issuerKey = CorrectionMemoryKeyNormalizer.normalizeIssuer(issuer)
        if (type == null || type == "OTHER" || (confidence ?: 0f) < MIN_WRITE_CONFIDENCE || issuerKey == NO_ISSUER_KEY) {
            return null
        }

        val ranked = dao.getRulesForAnalysis(
            analysisType = type,
            issuerKey = issuerKey,
            titleKey = NO_TITLE_KEY,
            targetKind = TARGET_KIND_TITLE
        ).filter { it.isUsable() }
            .map { it to it.score() }
            .sortedWith(compareByDescending<Pair<DocumentCorrectionMemoryRuleEntity, Int>> { it.second }
                .thenByDescending { it.first.lastUsedAt })

        val best = ranked.firstOrNull() ?: return null
        val secondScore = ranked.getOrNull(1)?.second ?: 0
        if (!best.isDominantTitleCandidate(secondScore)) return null

        return CorrectionMemoryTitleSignal(
            ruleId = best.first.ruleId,
            normalizedTitleKey = best.first.targetKey,
            suggestedTitle = CorrectionMemoryTitlePatternPolicy.suggestedTitleForTargetKey(
                targetKey = best.first.targetKey,
                analysisDate = analysisDate,
                createdAtMillis = createdAtMillis
            ),
            positiveCount = best.first.positiveCount,
            negativeCount = best.first.negativeCount,
            score = best.second,
            scoreGap = best.second - secondScore
        )
    }

    override suspend fun getDocumentTypeBoost(
        analysisType: String?,
        issuer: String?,
        signalFingerprint: CorrectionMemorySignalFingerprint?,
        candidateType: DocumentType?,
        confidence: Float?
    ): CorrectionMemoryTypeBoost? {
        val type = CorrectionMemoryKeyNormalizer.normalizeType(analysisType)
        val issuerKey = CorrectionMemoryKeyNormalizer.normalizeIssuer(issuer)
        if (
            type == null ||
            type == "OTHER" ||
            signalFingerprint == null ||
            candidateType == null ||
            candidateType == DocumentType.OTHER ||
            candidateType.name != type ||
            (confidence ?: 0f) < MIN_WRITE_CONFIDENCE ||
            issuerKey == NO_ISSUER_KEY
        ) {
            return null
        }

        val rules = dao.getRulesForAnalysis(
            analysisType = type,
            issuerKey = issuerKey,
            titleKey = signalFingerprint.value,
            targetKind = TARGET_KIND_DOCUMENT_TYPE
        )
        val newestTargetRule = rules
            .filter { it.isUsable() }
            .maxWithOrNull(
                compareBy<DocumentCorrectionMemoryRuleEntity> { it.lastUsedAt }
                    .thenBy { it.score() }
            )
        if (newestTargetRule?.targetKey != candidateType.name) {
            return null
        }

        val ranked = rules.filter { it.isUsable() && it.targetKey == candidateType.name }
            .map { it to it.score() }
            .sortedWith(compareByDescending<Pair<DocumentCorrectionMemoryRuleEntity, Int>> { it.second }
                .thenByDescending { it.first.lastUsedAt })

        val best = ranked.firstOrNull() ?: return null
        val secondScore = rules
            .filter {
                it.isUsable() &&
                    it.targetKey != candidateType.name &&
                    it.lastUsedAt >= best.first.lastUsedAt
            }
            .maxOfOrNull { it.score() } ?: 0

        if (best.second < MIN_TYPE_BOOST_SCORE || best.second - secondScore < MIN_SCORE_GAP) {
            return null
        }

        return CorrectionMemoryTypeBoost(
            targetType = candidateType,
            signalFingerprint = signalFingerprint,
            positiveCount = best.first.positiveCount,
            negativeCount = best.first.negativeCount,
            score = best.second,
            scoreGap = best.second - secondScore,
            sourceRuleId = best.first.ruleId
        )
    }

    override suspend fun hasCorrectionsForIssuer(issuer: String?): Boolean {
        val issuerKey = CorrectionMemoryKeyNormalizer.normalizeIssuer(issuer)
        if (issuerKey == NO_ISSUER_KEY) return false
        return dao.countRulesForIssuer(issuerKey) > 0 ||
            dao.countPreferencesForIssuer(issuerKey) > 0
    }

    override suspend fun forgetCorrectionsForIssuer(issuer: String?) {
        val issuerKey = CorrectionMemoryKeyNormalizer.normalizeIssuer(issuer)
        if (issuerKey == NO_ISSUER_KEY) return
        dao.deleteRulesForIssuer(issuerKey)
        dao.deletePreferencesForIssuer(issuerKey)
    }

    override suspend fun demoteRule(ruleId: String?, reason: String?) {
        if (ruleId.isNullOrBlank()) return
        dao.incrementRuleNegative(ruleId, System.currentTimeMillis())
    }

    override suspend fun pruneWeakRules(now: Long) {
        dao.pruneWeakRules(now - PRUNE_WEAK_RULE_AGE_MS)
    }

    private suspend fun getV2PreferredFolder(
        type: String,
        issuerKey: String
    ): CorrectionMemoryFolderSuggestion? {
        val ranked = dao.getRulesForAnalysis(
            analysisType = type,
            issuerKey = issuerKey,
            titleKey = NO_TITLE_KEY,
            targetKind = TARGET_KIND_FOLDER
        ).filter { it.isUsable() }
            .mapNotNull { rule ->
                val folderId = rule.targetKey.toLongOrNull() ?: return@mapNotNull null
                val score = rule.score()
                Triple(rule, folderId, score)
            }
            .sortedWith(compareByDescending<Triple<DocumentCorrectionMemoryRuleEntity, Long, Int>> { it.third }
                .thenByDescending { it.first.lastUsedAt })

        val best = ranked.firstOrNull() ?: return null
        val secondScore = ranked.getOrNull(1)?.third ?: 0
        if (best.third < MIN_V2_FOLDER_SCORE || best.third - secondScore < MIN_SCORE_GAP) return null

        val folder = folderDao.findFolderById(best.second)?.toDomain() ?: return null
        return CorrectionMemoryFolderSuggestion(
            folder = folder,
            sourceRuleId = best.first.ruleId
        )
    }

    private suspend fun pruneBucket(type: String, issuerKey: String) {
        val extraRuleIds = dao.getRulesForBucket(type, issuerKey)
            .sortedWith(compareByDescending<DocumentCorrectionMemoryRuleEntity> { it.positiveCount - it.negativeCount }
                .thenByDescending { it.lastUsedAt })
            .drop(MAX_RULES_PER_BUCKET)
            .filter { it.positiveCount < 5 }
            .map { it.ruleId }
        if (extraRuleIds.isNotEmpty()) {
            dao.deleteRules(extraRuleIds)
        }
    }

    private fun DocumentCorrectionMemoryRuleEntity.isUsable(): Boolean =
        positiveCount > negativeCount

    private fun DocumentCorrectionMemoryRuleEntity.score(): Int =
        (positiveCount * 25) - (negativeCount * 30)

    private fun Pair<DocumentCorrectionMemoryRuleEntity, Int>.isDominantTitleCandidate(secondScore: Int): Boolean {
        val (rule, score) = this
        return score >= MIN_V2_TITLE_SCORE &&
            score - secondScore >= MIN_SCORE_GAP &&
            rule.positiveCount > rule.negativeCount
    }

    private fun ruleId(
        type: String,
        issuerKey: String,
        titleKey: String,
        targetKind: String,
        targetKey: String
    ): String = listOf(type, issuerKey, titleKey, targetKind, targetKey)
        .joinToString("|") { it.replace("|", " ") }
}
