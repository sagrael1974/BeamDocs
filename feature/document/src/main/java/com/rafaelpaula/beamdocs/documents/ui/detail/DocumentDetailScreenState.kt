package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailReminderUiModel

/**
 * The dialogs and sheets the detail screen owns, and the reminder awaiting a
 * delete confirmation.
 *
 * These were ten separate `remember { mutableStateOf(false) }` locals in the
 * screen body. Grouping them is what lets the overlay block live in its own
 * file: as individual parameters it would take twenty, half of them setters.
 * None of the originals was keyed on the document id, so this holder is
 * remembered without a key.
 */
@Stable
internal class DocumentDetailOverlayState {
    var showDeleteDialog by mutableStateOf(false)
    var showReminderSheet by mutableStateOf(false)
    var reminderToDelete by mutableStateOf<DocumentDetailReminderUiModel?>(null)
    var showRenameDialog by mutableStateOf(false)
    var showOverflowSheet by mutableStateOf(false)
    var showMoveFolderDialog by mutableStateOf(false)
    var showDocumentTypeDialog by mutableStateOf(false)
    var showForgetCorrectionMemoryDialog by mutableStateOf(false)
    var showDocumentInfoSheet by mutableStateOf(false)
    var showSmartEditSheet by mutableStateOf(false)

    /**
     * True while any overlay is on screen. The detail Back owner stays disabled
     * then, so the overlay's own dismissal handles the gesture.
     */
    val isAnyVisible: Boolean
        get() = showDeleteDialog ||
            showReminderSheet ||
            reminderToDelete != null ||
            showRenameDialog ||
            showOverflowSheet ||
            showMoveFolderDialog ||
            showDocumentTypeDialog ||
            showForgetCorrectionMemoryDialog ||
            showDocumentInfoSheet ||
            showSmartEditSheet
}

/**
 * In-place signing state for the current document.
 *
 * Signing happens on the detail screen itself (no separate destination):
 * [signingMode] flips the bottom slot and overlays the interactive signature
 * onto the same shared PDF viewer, and [showSignatureSources] drives the
 * draw/saved/gallery/photo picker.
 *
 * Remembered with the document id as key: a new document must not inherit an
 * armed signing session. See [rememberDocumentDetailSigningState].
 */
@Stable
internal class DocumentDetailSigningState {
    var signingMode by mutableStateOf(false)
    var showSignatureSources by mutableStateOf(false)

    companion object {
        /**
         * Only [signingMode] is saved. Whether the source sheet opens is decided
         * again once the session has loaded: open exactly when there is no ink.
         */
        val Saver: Saver<DocumentDetailSigningState, Boolean> = Saver(
            save = { it.signingMode },
            restore = { saved -> DocumentDetailSigningState().apply { signingMode = saved } }
        )
    }
}

/**
 * Signing state for [documentId] that survives an activity recreated by rotation,
 * so the user stays in signing instead of being dropped back to the preview.
 */
@Composable
internal fun rememberDocumentDetailSigningState(documentId: Long): DocumentDetailSigningState =
    rememberSaveable(documentId, saver = DocumentDetailSigningState.Saver) { DocumentDetailSigningState() }
