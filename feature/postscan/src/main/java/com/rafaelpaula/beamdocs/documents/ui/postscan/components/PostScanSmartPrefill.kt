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

internal sealed interface PostScanSmartFolderOption {
    data object Proposed : PostScanSmartFolderOption
    data object NoFolder : PostScanSmartFolderOption
    data class Existing(val folderId: Long) : PostScanSmartFolderOption
}

internal data class PostScanSmartSuggestionApplyPatch(
    val name: String,
    val folderId: Long?,
    val smartState: PostScanSmartSuggestionState,
    val nameApplied: Boolean,
    val nameAccepted: Boolean,
    val folderApplied: Boolean,
    val handledProposedFolderName: String?
)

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

internal fun postScanSmartFolderNameToPersist(
    acceptedSmartFolderName: String?,
    rawSuggestedFolderName: String?,
    hasAutoPrefilledFolder: Boolean,
    folderSelectionIsExplicit: Boolean,
    state: PostScanSmartSuggestionState
): String? =
    acceptedSmartFolderName?.trim()?.takeIf { it.isNotBlank() }
        ?: rawSuggestedFolderName?.trim()?.takeIf { it.isNotBlank() }?.takeIf {
            hasAutoPrefilledFolder && !folderSelectionIsExplicit
        }
        ?: rawSuggestedFolderName?.trim()?.takeIf { it.isNotBlank() }?.takeIf {
            state == PostScanSmartSuggestionState.ExplicitNoFolder
        }

internal fun postScanSmartNameApplied(
    hasAutoPrefilledName: Boolean,
    titleCorrectionIsExplicit: Boolean
): Boolean = hasAutoPrefilledName && !titleCorrectionIsExplicit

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

internal fun postScanApplySmartSuggestionPatch(
    currentName: String,
    draftName: String,
    suggestedName: String?,
    selectedFolderOption: PostScanSmartFolderOption,
    proposedFolderName: String?
): PostScanSmartSuggestionApplyPatch {
    val trimmedName = draftName.trim()
    val appliedName = trimmedName.takeIf { it.isNotBlank() } ?: currentName
    val normalizedSuggestedName = suggestedName?.trim()?.takeIf { it.isNotBlank() }
    val acceptedSuggestedName = normalizedSuggestedName != null &&
        appliedName.equals(normalizedSuggestedName, ignoreCase = false)
    val normalizedProposedFolder = proposedFolderName?.trim()?.takeIf { it.isNotBlank() }
    val folderId = when (selectedFolderOption) {
        is PostScanSmartFolderOption.Existing -> selectedFolderOption.folderId
        PostScanSmartFolderOption.NoFolder,
        PostScanSmartFolderOption.Proposed -> null
    }
    val hasFolderDecision = when (selectedFolderOption) {
        is PostScanSmartFolderOption.Existing,
        PostScanSmartFolderOption.NoFolder -> true
        PostScanSmartFolderOption.Proposed -> normalizedProposedFolder != null
    }
    val handledProposedFolderName = when (selectedFolderOption) {
        PostScanSmartFolderOption.Proposed,
        PostScanSmartFolderOption.NoFolder -> normalizedProposedFolder
        is PostScanSmartFolderOption.Existing -> null
    }
    return PostScanSmartSuggestionApplyPatch(
        name = appliedName,
        folderId = folderId,
        smartState = if (selectedFolderOption == PostScanSmartFolderOption.NoFolder) {
            PostScanSmartSuggestionState.ExplicitNoFolder
        } else {
            PostScanSmartSuggestionState.AutoApplied
        },
        nameApplied = appliedName != currentName,
        nameAccepted = acceptedSuggestedName,
        folderApplied = hasFolderDecision,
        handledProposedFolderName = handledProposedFolderName
    )
}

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
