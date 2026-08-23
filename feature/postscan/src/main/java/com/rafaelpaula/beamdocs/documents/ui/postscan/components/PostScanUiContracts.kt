package com.rafaelpaula.beamdocs.documents.ui.postscan.components

/**
 * What the document info shows. The same four values feed the info sheet and the
 * card inside it, so they travel as one thing rather than as eight arguments
 * repeated across two signatures.
 */
data class PostScanDocumentInfo(
    val name: String,
    val selectedFolderName: String?,
    val proposedFolderName: String?,
    val dueDateValue: String?,
    val dueDateIsSuggested: Boolean
)

/** The three edits reachable from the document info. */
data class PostScanDocumentInfoActions(
    val onNameChange: (String) -> Unit,
    val onFolderClick: () -> Unit,
    val onDueDateClick: () -> Unit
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

/** What the read-only preview surfaces can do. Neither touches the draft. */
data class PostScanPreviewOverlayActions(
    val onDismissFullPreview: () -> Unit,
    val onDismissOcrTextViewer: () -> Unit,
    val onShare: () -> Unit,
    val onPrint: () -> Unit,
    val onRetryOcr: () -> Unit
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
        explicitNoFolder: Boolean,
        createProposedFolder: Boolean,
        corrected: Boolean
    ) -> Unit,
    val onReject: () -> Unit,
    val onDismiss: () -> Unit
)
