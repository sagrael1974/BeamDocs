package com.rafaelpaula.beamdocs.documents.ui.postscan.components

/**
 * Result of the user undoing a Smart auto-prefill, treated as a form patch.
 *
 * Only the fields Smart actually filled are reverted to their baseline; any
 * field the user changed by hand (or that Smart never touched) is left exactly
 * as it is. Undo also clears any still-visible proposed folder, because the
 * user is undoing the whole visible Smart suggestion for this review session.
 * The patch never clears a category.
 */
internal data class PostScanUndoPatch(
    val name: String,
    val folderId: Long?,
    val clearProposedFolder: Boolean
)

internal data class PostScanDocumentInfoFolderPresentation(
    val selectedFolderName: String?,
    val proposedFolderName: String?
) {
    val hasProposedFolder: Boolean
        get() = selectedFolderName == null && proposedFolderName != null
}

internal enum class PostScanSmartSuggestionState {
    None,
    Suggested,
    AutoApplied,
    Dismissed,
    ExplicitNoFolder
}

internal enum class PostScanSmartStripRole {
    Hidden,
    ReviewSuggestion,
    AutoPrefillUndo
}

internal fun postScanSmartStateForSuggestionAvailability(
    current: PostScanSmartSuggestionState,
    hasVisibleSuggestion: Boolean
): PostScanSmartSuggestionState = when {
    current == PostScanSmartSuggestionState.Dismissed -> current
    current == PostScanSmartSuggestionState.ExplicitNoFolder -> current
    current == PostScanSmartSuggestionState.AutoApplied -> current
    hasVisibleSuggestion -> PostScanSmartSuggestionState.Suggested
    else -> PostScanSmartSuggestionState.None
}

internal fun postScanAllowsSmartStrip(state: PostScanSmartSuggestionState): Boolean =
    state != PostScanSmartSuggestionState.Dismissed

internal fun postScanSmartStripRole(
    state: PostScanSmartSuggestionState,
    hasAutoPrefillUndo: Boolean,
    hasReviewSuggestion: Boolean
): PostScanSmartStripRole = when {
    hasAutoPrefillUndo -> PostScanSmartStripRole.AutoPrefillUndo
    !postScanAllowsSmartStrip(state) -> PostScanSmartStripRole.Hidden
    hasReviewSuggestion -> PostScanSmartStripRole.ReviewSuggestion
    else -> PostScanSmartStripRole.Hidden
}

internal fun postScanAllowsProposedFolder(state: PostScanSmartSuggestionState): Boolean =
    state != PostScanSmartSuggestionState.Dismissed &&
        state != PostScanSmartSuggestionState.ExplicitNoFolder

internal fun postScanSaveProposedFolderName(
    state: PostScanSmartSuggestionState,
    selectedFolderId: Long?,
    proposedFolderName: String?
): String? = proposedFolderName
    ?.takeIf { selectedFolderId == null }
    ?.takeIf { postScanAllowsProposedFolder(state) }

internal fun postScanDocumentInfoFolderPresentation(
    state: PostScanSmartSuggestionState,
    selectedFolderName: String?,
    proposedFolderName: String?
): PostScanDocumentInfoFolderPresentation =
    PostScanDocumentInfoFolderPresentation(
        selectedFolderName = selectedFolderName,
        proposedFolderName = proposedFolderName
            ?.takeIf { selectedFolderName == null }
            ?.takeIf { postScanAllowsProposedFolder(state) }
    )

internal fun postScanShouldAutoApplyFolder(
    hasAutoPrefilledFolder: Boolean,
    folderSelectionIsExplicit: Boolean,
    suggestedFolderName: String?
): Boolean =
    !hasAutoPrefilledFolder &&
        !folderSelectionIsExplicit &&
        !suggestedFolderName.isNullOrBlank()

/**
 * Builds the [PostScanUndoPatch] for the current form.
 *
 * @param nameAutoFilled whether Smart set the name.
 * @param folderAutoFilled whether Smart set the folder.
 * @param currentName the name in the form right now (kept when not auto-filled).
 * @param currentFolderId the folder in the form right now (kept when not auto-filled).
 * @param baselineName the name to restore when Smart had set it.
 * @param baselineFolderId the folder to restore when Smart had set it.
 */
internal fun postScanUndoPatch(
    nameAutoFilled: Boolean,
    folderAutoFilled: Boolean,
    currentName: String,
    currentFolderId: Long?,
    baselineName: String,
    baselineFolderId: Long?
): PostScanUndoPatch = PostScanUndoPatch(
    name = if (nameAutoFilled) baselineName else currentName,
    folderId = if (folderAutoFilled) baselineFolderId else currentFolderId,
    clearProposedFolder = nameAutoFilled || folderAutoFilled
)
