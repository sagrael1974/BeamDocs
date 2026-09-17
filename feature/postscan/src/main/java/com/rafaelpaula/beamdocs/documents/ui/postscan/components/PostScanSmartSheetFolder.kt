package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.findByProposedName

/** What the Smart sheet knows about the folder half of the review. */
internal data class PostScanSmartSheetFolderInput(
    val proposedFolderName: String?,
    val folders: List<FolderItem>,
    val selectedFolderId: Long?,
    /** The user chose `Brak folderu` in this review; the proposal must not override it. */
    val explicitNoFolder: Boolean
) {
    val proposal: String? = proposedFolderName?.trim()?.takeIf { it.isNotBlank() }

    /** An existing folder the proposal names. The sheet lists it once, as the proposal. */
    val proposedExistingFolderId: Long? = folders.findByProposedName(proposal)?.id
}

/** What "Zastosuj" writes back into the draft for the folder. */
internal data class PostScanSmartSheetFolderResult(
    val folderId: Long?,
    val decision: PostScanSheetDecision,
    /** The proposal to create first, when confirming it names no existing folder. */
    val folderToCreate: String?,
    val explicitNoFolder: Boolean
)

/** The folder picker keeps the Smart state in step with an explicit folder choice. */
internal fun postScanSmartStateAfterFolderPick(
    current: PostScanSmartSuggestionState,
    folderId: Long?,
    hasFolderProposal: Boolean
): PostScanSmartSuggestionState = when {
    current == PostScanSmartSuggestionState.Dismissed -> current
    folderId == null && hasFolderProposal -> PostScanSmartSuggestionState.ExplicitNoFolder
    folderId != null && current == PostScanSmartSuggestionState.ExplicitNoFolder ->
        PostScanSmartSuggestionState.Suggested
    else -> current
}

/** The sheet's folder result moves the Smart state the same way a picker choice does. */
internal fun PostScanSmartSheetFolderResult.nextSmartState(
    current: PostScanSmartSuggestionState
): PostScanSmartSuggestionState = when {
    current == PostScanSmartSuggestionState.Dismissed -> current
    explicitNoFolder -> PostScanSmartSuggestionState.ExplicitNoFolder
    current == PostScanSmartSuggestionState.ExplicitNoFolder -> PostScanSmartSuggestionState.Suggested
    else -> current
}

internal fun postScanSmartSheetInitialFolderOption(
    input: PostScanSmartSheetFolderInput
): PostScanSmartFolderOption = when {
    input.selectedFolderId != null && input.selectedFolderId == input.proposedExistingFolderId ->
        PostScanSmartFolderOption.Proposed
    input.selectedFolderId != null -> PostScanSmartFolderOption.Existing(input.selectedFolderId)
    input.explicitNoFolder || input.proposal == null -> PostScanSmartFolderOption.NoFolder
    else -> PostScanSmartFolderOption.Proposed
}

/**
 * "Zastosuj" is the explicit confirmation: a selected proposal is applied, the
 * existing folder it names first and a new folder only when none matches.
 * Keeping the preselected choice decides nothing new.
 */
internal fun postScanSmartSheetFolderResult(
    input: PostScanSmartSheetFolderInput,
    selected: PostScanSmartFolderOption
): PostScanSmartSheetFolderResult {
    val initial = postScanSmartSheetInitialFolderOption(input)
    return when (selected) {
        PostScanSmartFolderOption.Proposed -> PostScanSmartSheetFolderResult(
            folderId = input.proposedExistingFolderId,
            decision = PostScanSheetDecision.Confirmed,
            folderToCreate = input.proposal?.takeIf { input.proposedExistingFolderId == null },
            explicitNoFolder = false
        )
        PostScanSmartFolderOption.NoFolder -> PostScanSmartSheetFolderResult(
            folderId = null,
            decision = if (selected == initial) PostScanSheetDecision.None else PostScanSheetDecision.Corrected,
            folderToCreate = null,
            explicitNoFolder = input.proposal != null
        )
        is PostScanSmartFolderOption.Existing -> PostScanSmartSheetFolderResult(
            folderId = selected.folderId,
            decision = if (selected == initial) PostScanSheetDecision.None else PostScanSheetDecision.Corrected,
            folderToCreate = null,
            explicitNoFolder = false
        )
    }
}
