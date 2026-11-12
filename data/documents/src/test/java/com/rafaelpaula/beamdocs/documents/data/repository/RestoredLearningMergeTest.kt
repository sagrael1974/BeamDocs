package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionMemoryRuleEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionPreferenceEntity
import com.rafaelpaula.beamdocs.documents.data.local.FolderPreferenceEntity
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * BK2b merge contract for a logical key that already exists: later `lastUsedAt`, earlier
 * `createdAt`, each counter separately the larger value (never a sum). Fixed dates, checked exactly.
 */
class RestoredLearningMergeTest {

    @Test
    fun aRuleTakesTheMaxOfEachCounterAndTheOuterDatesWhenTheArchiveIsNewer() {
        val local = rule(positive = 2, negative = 3, createdAt = 3_000L, lastUsedAt = 4_000L)
        val archived = rule(positive = 4, negative = 1, createdAt = 2_000L, lastUsedAt = 8_000L, ruleId = "archived-id")

        val merged = RestoredLearningMerge.rule(local, archived)

        assertEquals(local.copy(positiveCount = 4, negativeCount = 3, createdAt = 2_000L, lastUsedAt = 8_000L), merged)
        assertEquals("the local row keeps its id", local.ruleId, merged.ruleId)
    }

    @Test
    fun aRuleKeepsTheLocalDatesWhenTheLocalRowIsNewerAndOlder() {
        val local = rule(positive = 2, negative = 3, createdAt = 500L, lastUsedAt = 9_000L)
        val archived = rule(positive = 4, negative = 1, createdAt = 1_000L, lastUsedAt = 5_000L)

        assertEquals(
            local.copy(positiveCount = 4, negativeCount = 3, createdAt = 500L, lastUsedAt = 9_000L),
            RestoredLearningMerge.rule(local, archived)
        )
    }

    @Test
    fun mergingTheSameArchiveTwiceChangesNothing() {
        val local = rule(positive = 2, negative = 3, createdAt = 500L, lastUsedAt = 9_000L)
        val archived = rule(positive = 4, negative = 1, createdAt = 1_000L, lastUsedAt = 5_000L)

        val once = RestoredLearningMerge.rule(local, archived)

        assertEquals(once, RestoredLearningMerge.rule(once, archived))
    }

    @Test
    fun aCorrectionPreferenceTakesTheMaxCountAndTheOuterDatesInBothDirections() {
        val local = DocumentCorrectionPreferenceEntity(
            id = 7L, analysisType = "INVOICE", normalizedIssuerKey = "SYNTHETIC ISSUER", folderId = 3L,
            count = 5, createdAt = 1_500L, lastUsedAt = 6_500L
        )

        assertEquals(
            local.copy(count = 5, createdAt = 1_100L, lastUsedAt = 6_500L),
            RestoredLearningMerge.correctionPreference(local, local.copy(id = 0L, count = 3, createdAt = 1_100L, lastUsedAt = 6_000L))
        )
        assertEquals(
            local.copy(count = 9, createdAt = 1_500L, lastUsedAt = 7_000L),
            RestoredLearningMerge.correctionPreference(local, local.copy(id = 0L, count = 9, createdAt = 2_000L, lastUsedAt = 7_000L))
        )
    }

    @Test
    fun aFolderPreferenceTakesTheMaxCountAndTheLaterLastUsedAt() {
        val local = FolderPreferenceEntity(id = 4L, category = "finance", folderId = 3L, count = 10, lastUsedAt = 7_000L)

        assertEquals(
            local.copy(count = 10, lastUsedAt = 7_500L),
            RestoredLearningMerge.folderPreference(local, local.copy(id = 0L, count = 6, lastUsedAt = 7_500L))
        )
        assertEquals(
            local.copy(count = 12, lastUsedAt = 7_000L),
            RestoredLearningMerge.folderPreference(local, local.copy(id = 0L, count = 12, lastUsedAt = 6_000L))
        )
    }

    @Test
    fun theRuleIdJoinsTheFiveKeyPartsAndNeutralisesTheSeparator() {
        assertEquals(
            "INVOICE|SYNTHETIC ISSUER|__NONE__|FOLDER|12",
            CorrectionMemoryRuleId.of("INVOICE", "SYNTHETIC ISSUER", "__NONE__", "FOLDER", "12")
        )
        assertEquals("A|B C|D|E|F", CorrectionMemoryRuleId.of("A", "B|C", "D", "E", "F"))
    }

    private fun rule(
        positive: Int,
        negative: Int,
        createdAt: Long,
        lastUsedAt: Long,
        ruleId: String = "INVOICE|SYNTHETIC ISSUER|__NONE__|FOLDER|3"
    ) = DocumentCorrectionMemoryRuleEntity(
        ruleId = ruleId,
        analysisType = "INVOICE",
        normalizedIssuerKey = "SYNTHETIC ISSUER",
        normalizedTitleKey = "__NONE__",
        targetKind = "FOLDER",
        targetKey = "3",
        positiveCount = positive,
        negativeCount = negative,
        createdAt = createdAt,
        lastUsedAt = lastUsedAt
    )
}
