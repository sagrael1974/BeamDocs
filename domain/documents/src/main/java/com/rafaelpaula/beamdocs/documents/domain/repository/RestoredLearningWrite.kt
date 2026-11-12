package com.rafaelpaula.beamdocs.documents.domain.repository

/**
 * DQ10 group B (BK2b) as a restore hands it to [RestoredWorkspaceRepository]: Smart Organization
 * learning whose folders are still archive refs. The repository resolves each ref through the folder
 * map of the same transaction and skips a row whose folder did not resolve.
 *
 * Merge contract (owner: `BeamDocs_App_Flow.md` -> Encrypted backup, group B): a new row keeps the
 * archived dates; a row whose logical key already exists keeps the later `lastUsedAt`, the earlier
 * `createdAt` and, for each counter separately, the larger value - never a sum. Restoring is not a
 * use of a rule or preference.
 */
data class RestoredLearningWrite(
    val correctionRules: List<RestoredCorrectionRuleWrite>,
    val correctionPreferences: List<RestoredCorrectionPreferenceWrite>,
    val folderPreferences: List<RestoredFolderPreferenceWrite>
) {
    companion object {
        val NONE = RestoredLearningWrite(emptyList(), emptyList(), emptyList())
    }
}

/**
 * A correction-memory rule without `ruleId`; the repository rebuilds it from the five key parts.
 * For a FOLDER rule [targetKey] is the archive folder ref.
 */
data class RestoredCorrectionRuleWrite(
    val analysisType: String,
    val normalizedIssuerKey: String,
    val normalizedTitleKey: String,
    val targetKind: String,
    val targetKey: String,
    val positiveCount: Int,
    val negativeCount: Int,
    val createdAt: Long,
    val lastUsedAt: Long
) {
    override fun toString(): String = "RestoredCorrectionRuleWrite(redacted)"
}

data class RestoredCorrectionPreferenceWrite(
    val analysisType: String,
    val normalizedIssuerKey: String,
    val normalizedTitleKey: String,
    val folderRef: String,
    val count: Int,
    val createdAt: Long,
    val lastUsedAt: Long
) {
    override fun toString(): String = "RestoredCorrectionPreferenceWrite(redacted)"
}

/** `folder_preferences` has no `createdAt`. */
data class RestoredFolderPreferenceWrite(
    val category: String,
    val folderRef: String,
    val count: Int,
    val lastUsedAt: Long
)
