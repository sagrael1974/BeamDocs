package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
 * onto the same shared PDF viewer. [signingCameFromPostScan] records which
 * intent armed the session — post-scan "Save & sign" returns to the documents
 * list on success, in-detail signing swaps the viewer to the signed copy — and
 * [showSignatureSources] drives the draw/saved/gallery/photo picker.
 *
 * Remembered with the document id as key, as the three originals were: a new
 * document must not inherit an armed signing session.
 */
@Stable
internal class DocumentDetailSigningState {
    var signingMode by mutableStateOf(false)
    var signingCameFromPostScan by mutableStateOf(false)
    var showSignatureSources by mutableStateOf(false)
}
