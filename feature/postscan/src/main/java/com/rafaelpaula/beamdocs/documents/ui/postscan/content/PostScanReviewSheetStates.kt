package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource

/**
 * The reminder sheet's visibility and prefill. It is hoisted above the review
 * content because the screen's own chrome used to open it too; the details card
 * is its only entry point now, but the reminder draft still outlives a
 * recomposition of the body.
 */
@Stable
internal class PostScanReviewSheetStates {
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
