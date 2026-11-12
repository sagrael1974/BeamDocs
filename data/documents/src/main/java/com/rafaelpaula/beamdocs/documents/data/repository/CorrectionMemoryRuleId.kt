package com.rafaelpaula.beamdocs.documents.data.repository

/**
 * The one site that builds a `document_correction_memory_rules.ruleId`: the five parts of the rule's
 * unique key joined with `|`, a `|` inside a part replaced by a space. Used by
 * [CorrectionMemoryRepositoryImpl] when it learns and by [RestoredLearningWriter] when a restore
 * rebuilds the id from the remapped key (an archive never carries `ruleId`).
 */
internal object CorrectionMemoryRuleId {
    fun of(
        type: String,
        issuerKey: String,
        titleKey: String,
        targetKind: String,
        targetKey: String
    ): String = listOf(type, issuerKey, titleKey, targetKind, targetKey)
        .joinToString("|") { it.replace("|", " ") }
}
