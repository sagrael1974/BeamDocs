package com.rafaelpaula.beamdocs.documents.ui.reminders

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.ThumbnailCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardPresentation
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.HomeDocumentCard

/** Where the due-date screen can send the user. */
@Stable
internal data class ReminderScreenNavigation(
    /** Both take the card's thumbnail, which stands in for the page while Detail opens. */
    val onOpenDocument: (Long, String?) -> Unit,
    val onEditReminder: (Long, String?) -> Unit,
    val onBrowseDocuments: () -> Unit,
    val onBack: () -> Unit
)

/**
 * One due date, rendered as the same document row the rest of the library uses.
 *
 * The card's `onAction` is dispatched here rather than handed to the shared view
 * model: `DocumentsViewModel.onAction` ends in `else -> Unit` for both reminder
 * actions, which are resolved on `DocumentsRoute` instead - a route this screen
 * never passes through. Wiring the view model in would leave both menu items
 * silently doing nothing. `RemindersList` narrows the menu to exactly the two
 * actions this screen can carry out.
 */
@Composable
internal fun ReminderDocumentCard(
    document: DocumentUiModel,
    reminder: DocumentReminderUiModel,
    navigation: ReminderScreenNavigation,
    thumbnails: ThumbnailCallbacks,
    onDeleteRequested: (DocumentReminderUiModel) -> Unit,
    showSeparatorAbove: Boolean = false,
    modifier: Modifier = Modifier
) {
    HomeDocumentCard(
        document = document,
        callbacks = DocumentCardCallbacks(
            onClick = { navigation.onOpenDocument(document.id, document.thumbnailUri) },
            // Long press starts multi-select, and the selection chrome is wired per
            // route. This screen has none, so a selection would be invisible.
            onLongClick = {},
            onAction = { action ->
                when (action) {
                    is DocumentsAction.AddReminderClick ->
                        navigation.onEditReminder(action.id, action.thumbnailUri)
                    is DocumentsAction.DeleteReminderClick -> onDeleteRequested(action.reminder)
                    else -> Unit
                }
            },
            thumbnails = thumbnails
        ),
        reminder = reminder,
        presentation = DocumentCardPresentation.RemindersList,
        showSeparatorAbove = showSeparatorAbove,
        modifier = modifier
    )
}
