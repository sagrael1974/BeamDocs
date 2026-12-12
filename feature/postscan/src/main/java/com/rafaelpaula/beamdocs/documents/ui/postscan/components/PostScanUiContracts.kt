package com.rafaelpaula.beamdocs.documents.ui.postscan.components

/**
 * What the review shows: the two values Save writes. They travel as one thing
 * rather than as repeated arguments between the review body and the rows. A
 * pending Smart proposal is not one of them.
 */
data class PostScanDocumentInfo(
    val name: String,
    /**
     * The folder the card draws, from the same resolved folder item as [selectedFolderName]: a UI
     * value for the card's tone and glyph, never the id Save writes.
     */
    val selectedFolderId: Long?,
    val selectedFolderName: String?
)

/** The three edits the details card offers. */
data class PostScanDocumentInfoActions(
    val onNameChange: (String) -> Unit,
    val onFolderClick: () -> Unit
)

/**
 * The folder picker and the create-folder dialog act as one pair. The Smart-state
 * bookkeeping that follows a manual pick stays with the review body - these only
 * report what the user did.
 */
data class PostScanFolderOverlayActions(
    val onPickFolder: (Long?) -> Unit,
    val onCreateFolderClick: () -> Unit,
    val onDismissFolderPicker: () -> Unit,
    val onCreateFolder: (String) -> Unit,
    val onDismissCreateFolderDialog: () -> Unit
)

/** What the Smart sheet is asked to present. */
data class PostScanSmartSheetInput(
    val suggestedName: String?,
    val proposedFolderName: String?,
    val currentName: String,
    val selectedFolderId: Long?,
    val explicitNoFolder: Boolean,
    val isAnalyzing: Boolean,
    /** The existing folder [proposedFolderName] was decided for; `null` for a new-folder proposal. */
    val proposedFolderId: Long? = null,
    val allowsNameSuggestion: Boolean = true
) {
    val initialName: String
        get() = if (allowsNameSuggestion) suggestedName?.trim()?.takeIf { it.isNotBlank() } ?: currentName
            else currentName

    fun nameResult(draftName: String): PostScanSmartSheetNameResult = when {
        !allowsNameSuggestion -> PostScanSmartSheetNameResult(currentName, PostScanSheetDecision.None)
        // A blank name keeps the current one and records no name decision (Rafael 12.12.2026).
        draftName.isBlank() -> PostScanSmartSheetNameResult(currentName, PostScanSheetDecision.None)
        draftName.trim() != initialName.trim() ->
            PostScanSmartSheetNameResult(draftName.trim(), PostScanSheetDecision.Corrected)
        else -> PostScanSmartSheetNameResult(draftName.trim(), PostScanSheetDecision.Confirmed)
    }
}

data class PostScanSmartSheetNameResult(val name: String, val decision: PostScanSheetDecision)

/**
 * The sheet's three decisions. Reject carries a permanent effect (an ignored
 * fingerprint) and dismiss carries none, which is why they are separate entries
 * and not one "closed" callback.
 */
internal data class PostScanSmartSheetActions(
    val onConfirm: (
        name: String,
        nameDecision: PostScanSheetDecision,
        folder: PostScanSmartSheetFolderResult
    ) -> Unit,
    val onReject: () -> Unit,
    val onDismiss: () -> Unit
)
