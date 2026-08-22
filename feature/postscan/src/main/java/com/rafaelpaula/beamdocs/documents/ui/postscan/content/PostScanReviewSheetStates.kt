package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource

/**
 * The two sheets the review's own chrome can open: the overflow menu reaches the
 * reminder sheet and the document info, so their visibility is hoisted above the
 * review content rather than living inside it.
 */
@Stable
internal class PostScanReviewSheetStates {
    var showDetailsSheet by mutableStateOf(false)
    var showReminderSheet by mutableStateOf(false)
        private set
    var reminderPrefillDate by mutableStateOf<String?>(null)
        private set
    var reminderSource by mutableStateOf(DocumentReminderSource.MANUAL)
        private set

    fun openReminderSheet(dueDate: String?, source: DocumentReminderSource) {
        reminderPrefillDate = dueDate
        reminderSource = source
        showReminderSheet = true
    }

    fun dismissReminderSheet() {
        showReminderSheet = false
    }
}

@Composable
internal fun rememberPostScanReviewSheetStates(): PostScanReviewSheetStates =
    remember { PostScanReviewSheetStates() }
