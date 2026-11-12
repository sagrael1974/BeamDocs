package com.rafaelpaula.beamdocs.backup.domain

/**
 * DQ10 group B (BK2b): the Smart Organization learning a `.bdbak` archive carries, read in the
 * same transaction as the rest of [BackupWorkspaceSnapshot].
 *
 * Folder ids here are local ids of the exporting library; the archive writer turns them into
 * archive-local folder refs. Rows whose folder no longer exists are already left out by the
 * snapshot reader. Issuer and title keys come from document content, so every row redacts itself
 * in [toString].
 */
data class BackupLearningSnapshot(
    val correctionRules: List<BackupCorrectionRule> = emptyList(),
    val correctionPreferences: List<BackupCorrectionPreference> = emptyList(),
    val folderPreferences: List<BackupFolderPreference> = emptyList()
)

/**
 * One `document_correction_memory_rules` row without its `ruleId`, which the restore rebuilds from
 * the five key parts. For a FOLDER rule [targetKey] is the local folder id as text.
 */
data class BackupCorrectionRule(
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
    override fun toString(): String = "BackupCorrectionRule(redacted)"
}

/** One `document_correction_preferences` row without its local id. */
data class BackupCorrectionPreference(
    val analysisType: String,
    val normalizedIssuerKey: String,
    val normalizedTitleKey: String,
    val folderId: Long,
    val count: Int,
    val createdAt: Long,
    val lastUsedAt: Long
) {
    override fun toString(): String = "BackupCorrectionPreference(redacted)"
}

/** One `folder_preferences` row without its local id. The table has no `createdAt`. */
data class BackupFolderPreference(
    val category: String,
    val folderId: Long,
    val count: Int,
    val lastUsedAt: Long
)
