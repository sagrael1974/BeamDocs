package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionMemoryRuleEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionPreferenceDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionPreferenceEntity
import com.rafaelpaula.beamdocs.documents.data.local.FolderPreferenceDao
import com.rafaelpaula.beamdocs.documents.data.local.FolderPreferenceEntity
import com.rafaelpaula.beamdocs.documents.data.repository.CorrectionMemoryRepositoryImpl.Companion.TARGET_KIND_FOLDER
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredLearningWrite
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Writes DQ10 group B (BK2b) of a restored archive. Runs inside the transaction of
 * [RestoredWorkspaceRepositoryImpl.saveRestoredWorkspaceAtomically] with the folder map that
 * transaction resolved; a row whose folder did not resolve is skipped.
 *
 * Merge per logical key after the folder remap (rules: analysis type, issuer, title, target kind and
 * target key; correction preferences: analysis type, issuer, title, folder; folder preferences:
 * category, folder) follows [RestoredLearningMerge]. Restoring is not a use: nothing here prunes,
 * ranks or stamps the current time.
 */
@Singleton
class RestoredLearningWriter @Inject constructor(
    private val correctionDao: DocumentCorrectionPreferenceDao,
    private val folderPreferenceDao: FolderPreferenceDao
) {

    suspend fun write(learning: RestoredLearningWrite, folderIdsByRef: Map<String, Long?>) {
        learning.correctionRules.forEach { rule ->
            val targetKey = if (rule.targetKind == TARGET_KIND_FOLDER) {
                folderIdsByRef[rule.targetKey]?.toString() ?: return@forEach
            } else {
                rule.targetKey
            }
            val archived = DocumentCorrectionMemoryRuleEntity(
                ruleId = CorrectionMemoryRuleId.of(
                    rule.analysisType,
                    rule.normalizedIssuerKey,
                    rule.normalizedTitleKey,
                    rule.targetKind,
                    targetKey
                ),
                analysisType = rule.analysisType,
                normalizedIssuerKey = rule.normalizedIssuerKey,
                normalizedTitleKey = rule.normalizedTitleKey,
                targetKind = rule.targetKind,
                targetKey = targetKey,
                positiveCount = rule.positiveCount,
                negativeCount = rule.negativeCount,
                createdAt = rule.createdAt,
                lastUsedAt = rule.lastUsedAt
            )
            val local = correctionDao.findRule(
                archived.analysisType,
                archived.normalizedIssuerKey,
                archived.normalizedTitleKey,
                archived.targetKind,
                archived.targetKey
            )
            if (local == null) {
                correctionDao.insertRule(archived)
            } else {
                correctionDao.updateRule(RestoredLearningMerge.rule(local, archived))
            }
        }

        learning.correctionPreferences.forEach { preference ->
            val folderId = folderIdsByRef[preference.folderRef] ?: return@forEach
            val archived = DocumentCorrectionPreferenceEntity(
                analysisType = preference.analysisType,
                normalizedIssuerKey = preference.normalizedIssuerKey,
                normalizedTitleKey = preference.normalizedTitleKey,
                folderId = folderId,
                count = preference.count,
                createdAt = preference.createdAt,
                lastUsedAt = preference.lastUsedAt
            )
            val local = correctionDao.findPreference(
                archived.analysisType,
                archived.normalizedIssuerKey,
                archived.normalizedTitleKey,
                folderId
            )
            if (local == null) {
                correctionDao.insertPreference(archived)
            } else {
                correctionDao.updatePreference(RestoredLearningMerge.correctionPreference(local, archived))
            }
        }

        learning.folderPreferences.forEach { preference ->
            val folderId = folderIdsByRef[preference.folderRef] ?: return@forEach
            val archived = FolderPreferenceEntity(
                category = preference.category,
                folderId = folderId,
                count = preference.count,
                lastUsedAt = preference.lastUsedAt
            )
            val local = folderPreferenceDao.getPreference(preference.category, folderId)
            folderPreferenceDao.upsertPreference(
                if (local == null) archived else RestoredLearningMerge.folderPreference(local, archived)
            )
        }
    }
}

/**
 * The BK2b merge contract (owner: `BeamDocs_App_Flow.md` -> Encrypted backup, group B) for a key
 * that already exists locally: `lastUsedAt` takes the later date, `createdAt` the earlier, each
 * counter separately the larger value - never a sum, so restoring the same archive twice changes
 * nothing. The local row keeps its own id. A new row is written with the archived values unchanged.
 */
internal object RestoredLearningMerge {
    fun rule(
        local: DocumentCorrectionMemoryRuleEntity,
        archived: DocumentCorrectionMemoryRuleEntity
    ): DocumentCorrectionMemoryRuleEntity = local.copy(
        positiveCount = maxOf(local.positiveCount, archived.positiveCount),
        negativeCount = maxOf(local.negativeCount, archived.negativeCount),
        createdAt = minOf(local.createdAt, archived.createdAt),
        lastUsedAt = maxOf(local.lastUsedAt, archived.lastUsedAt)
    )

    fun correctionPreference(
        local: DocumentCorrectionPreferenceEntity,
        archived: DocumentCorrectionPreferenceEntity
    ): DocumentCorrectionPreferenceEntity = local.copy(
        count = maxOf(local.count, archived.count),
        createdAt = minOf(local.createdAt, archived.createdAt),
        lastUsedAt = maxOf(local.lastUsedAt, archived.lastUsedAt)
    )

    fun folderPreference(local: FolderPreferenceEntity, archived: FolderPreferenceEntity): FolderPreferenceEntity =
        local.copy(
            count = maxOf(local.count, archived.count),
            lastUsedAt = maxOf(local.lastUsedAt, archived.lastUsedAt)
        )
}
