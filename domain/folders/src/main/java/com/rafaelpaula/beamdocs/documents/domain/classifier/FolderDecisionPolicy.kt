package com.rafaelpaula.beamdocs.documents.domain.classifier

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem

/** The one Smart Organization folder decision for a document without a folder. */
sealed interface FolderDecision {
    /** An existing folder; [source] says which rule chose it. */
    data class ExistingFolder(val folder: FolderItem, val source: Source) : FolderDecision

    /** No existing folder fits; the category may propose a new one after the user confirms. */
    data class ProposedCategory(val categoryKey: String) : FolderDecision

    /** Several folders fit equally. Nothing is picked and no duplicate is proposed. */
    data object Ambiguous : FolderDecision

    data object None : FolderDecision

    enum class Source { MEMORY, CATEGORY_PREFERENCE, ALIAS }
}

/** The alias lookup result shared by the decision and the accept path. */
sealed interface AliasMatch {
    data class Unique(val folder: FolderItem) : AliasMatch
    data object Ambiguous : AliasMatch
    data object None : AliasMatch
}

/**
 * Decides the folder Smart Organization suggests, in one order: qualified correction memory,
 * then the user's category preference, then a single alias match, then a new-folder proposal at
 * high confidence. The result never depends on folder list order, and a remembered or preferred
 * folder counts only while it still exists.
 */
object FolderDecisionPolicy {

    fun decide(
        categoryKey: String?,
        confidence: FolderSuggestionConfidence,
        folders: List<FolderItem>,
        memoryFolder: FolderItem? = null,
        preferredFolder: FolderItem? = null
    ): FolderDecision {
        val allowed = FolderSuggestionPolicy.computeFolderSuggestion(categoryKey, confidence)
            as? FolderSuggestion.Allowed
            ?: return FolderDecision.None
        folders.existing(memoryFolder)
            ?.let { return FolderDecision.ExistingFolder(it, FolderDecision.Source.MEMORY) }
        folders.existing(preferredFolder)
            ?.let { return FolderDecision.ExistingFolder(it, FolderDecision.Source.CATEGORY_PREFERENCE) }
        return when (val match = matchAlias(allowed.categoryKey, folders)) {
            is AliasMatch.Unique -> FolderDecision.ExistingFolder(match.folder, FolderDecision.Source.ALIAS)
            AliasMatch.Ambiguous -> FolderDecision.Ambiguous
            AliasMatch.None -> when (
                val proposal = FolderSuggestionPolicy.computeNewFolderProposal(allowed.categoryKey, confidence)
            ) {
                is FolderSuggestion.Allowed -> FolderDecision.ProposedCategory(proposal.categoryKey)
                FolderSuggestion.None -> FolderDecision.None
            }
        }
    }

    /** The folders whose name is an alias of [categoryKey]; more than one is [AliasMatch.Ambiguous]. */
    fun matchAlias(categoryKey: String, folders: List<FolderItem>): AliasMatch {
        val matching = folders.filter { CategoryFolderAliases.matches(categoryKey, it.name) }
        return when (matching.size) {
            0 -> AliasMatch.None
            1 -> AliasMatch.Unique(matching.single())
            else -> AliasMatch.Ambiguous
        }
    }

    private fun List<FolderItem>.existing(folder: FolderItem?): FolderItem? =
        folder?.let { candidate -> firstOrNull { it.id == candidate.id } }
}
