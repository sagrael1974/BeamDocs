package com.rafaelpaula.beamdocs.documents.ui.postscan.components

/**
 * Result of the user undoing a Smart auto-prefill, treated as a form patch.
 *
 * Only the fields Smart actually filled are reverted to their baseline; any
 * field the user changed by hand (or that Smart never touched) is left exactly
 * as it is. In particular a name-only auto-prefill must not reset the folder,
 * and the patch never clears a category.
 */
internal data class PostScanUndoPatch(
    val name: String,
    val folderId: Long?,
    val clearProposedFolder: Boolean
)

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
    clearProposedFolder = folderAutoFilled
)
