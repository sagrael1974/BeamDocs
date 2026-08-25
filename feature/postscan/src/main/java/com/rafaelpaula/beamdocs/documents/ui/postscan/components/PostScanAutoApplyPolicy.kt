package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem

/**
 * Single place that decides whether PostScan may write a Smart suggestion into
 * the document without asking (F15). Name auto-apply is cheap to undo; folder
 * auto-selection is limited to picking an *existing* folder and never creates
 * one (principle 4).
 */
internal object PostScanAutoApplyPolicy {

    /**
     * Compile-time kill switch (plan §18.4 – the project has no feature-flag or
     * remote-config layer). Flipping to false degrades the screen to
     * "always show the suggestion, never write it", a fully usable state, not a
     * failure. This is a code-level revert, not an operational kill switch:
     * disabling a bad rollout still needs a release.
     */
    const val AUTO_APPLY_ENABLED = true

    /**
     * Whether the name may be auto-written.
     *
     * Decision A (plan §19): `analysisConfidence` is a category-biased discrete
     * lattice, not a calibrated probability, so this gates on legible analysis
     * components instead of a numeric threshold. Non-payment documents
     * auto-name on the same footing as invoices, provided they carry an issuer
     * and a date.
     *
     * The rule was written as "a date **or** a document number", and it is not:
     * `DocumentEntities.documentNumber` never leaves the analysis pipeline — the
     * documents table stores only `analysisType`, `analysisIssuer` and
     * `analysisDate` — so no caller can supply a number. Widening the rule means
     * persisting the number first (new column, migration), which is a separate
     * decision. Until then this is date-only, and named so.
     *
     * Note this reads full-OCR fields exclusively: a pre-save header suggestion
     * carries none of them, so a header result is offered for review and never
     * auto-applied, whatever its confidence band.
     *
     * @param nameIsLearnedTitle the name is the user's own learned title, which
     *   auto-applies regardless of the rule (principle 5).
     * @param isRecognizedType analysis produced a real type (not OTHER/none).
     * @param hasIssuer analysis found an issuer.
     * @param hasDate analysis found a date.
     */
    fun postScanShouldAutoApplyName(
        suggestion: PostScanSmartSuggestion,
        autoApplyEnabled: Boolean,
        nameIsLearnedTitle: Boolean,
        isRecognizedType: Boolean,
        hasIssuer: Boolean,
        hasDate: Boolean
    ): Boolean {
        if (!autoApplyEnabled) return false
        // No name to write. Also covers privacy suppression: a kept-private
        // suggestion has no name and must never be auto-written.
        if (suggestion.name == null) return false
        if (nameIsLearnedTitle) return true
        return isRecognizedType && hasIssuer && hasDate
    }

    /**
     * The id of an existing folder whose name matches the proposal
     * (case-insensitive), or null. Never signals folder creation: no match is a
     * plain null so the caller does nothing (principle 4).
     */
    fun postScanAutoSelectableFolderId(
        suggestion: PostScanSmartSuggestion,
        folders: List<FolderItem>
    ): Long? {
        val target = suggestion.folderName?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return folders
            .firstOrNull { it.name.trim().equals(target, ignoreCase = true) }
            ?.id
    }
}
