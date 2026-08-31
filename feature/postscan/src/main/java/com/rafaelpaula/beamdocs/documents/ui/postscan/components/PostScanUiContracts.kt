package com.rafaelpaula.beamdocs.documents.ui.postscan.components

/**
 * What the review shows: the two values Save writes. They travel as one thing
 * rather than as repeated arguments between the review body and the rows.
 */
data class PostScanDocumentInfo(
    val name: String,
    val selectedFolderName: String?,
    val proposedFolderName: String?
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
    val canCreateProposedFolder: Boolean,
    val currentName: String,
    val selectedFolderId: Long?,
    val isAnalyzing: Boolean
)

/**
 * The sheet's three decisions. Reject carries a permanent effect (an ignored
 * fingerprint) and dismiss carries none, which is why they are separate entries
 * and not one "closed" callback.
 */
data class PostScanSmartSheetActions(
    val onConfirm: (
        name: String,
        folderId: Long?,
        nameDecision: PostScanSheetDecision,
        folderDecision: PostScanSheetDecision,
        createProposedFolder: Boolean
    ) -> Unit,
    val onReject: () -> Unit,
    val onDismiss: () -> Unit
)
