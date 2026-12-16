package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.handleOpen
import com.rafaelpaula.beamdocs.documents.ui.contract.handlePrint
import com.rafaelpaula.beamdocs.documents.ui.contract.handleShare
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationHost
import com.rafaelpaula.beamdocs.documents.ui.contract.showReminderSavedSnackbar
import com.rafaelpaula.beamdocs.documents.ui.viewer.traceViewerSection
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * One-shot events of the detail view model: navigation, the three Android
 * hand-offs (share, open, print) and the messages the snackbar shows.
 */
@Composable
internal fun DocumentDetailEvents(
    documentId: Long,
    viewModel: DocumentDetailViewModel,
    navigation: DocumentDetailRouteNavigation,
    snackbarHostState: SnackbarHostState,
    shareManager: ShareManager,
    reminderNotificationHost: ReminderNotificationHost,
    onPreparingShareChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    DetailEventCollector(events = viewModel.events, snackbarHostState = snackbarHostState) { event ->
        when (event) {
            is DocumentDetailEvent.NavigateBack ->
                traceViewerSection("DocumentDetail.Exit") {
                    viewModel.workspaceTelemetry.onDetailBackTap(documentId)
                    // The page stays rendered while Detail slides out, so
                    // the viewer is released when the route's content is
                    // disposed at the end of the slide, not here.
                    navigation.onNavigateBack()
                }

            is DocumentDetailEvent.ShareDocument ->
                try {
                    onPreparingShareChanged(true)
                    handleShare(context, event.uiModel, viewModel, shareManager, awaitPrepared = true)
                } finally {
                    onPreparingShareChanged(false)
                }

            is DocumentDetailEvent.OpenDocument ->
                handleOpen(context, event.uiModel, viewModel, shareManager)

            is DocumentDetailEvent.PrintDocument ->
                handlePrint(context, event.uiModel, viewModel, shareManager)

            is DocumentDetailEvent.NavigateToPaywall ->
                navigation.onNavigateToPaywall(event.source)

            // Shown by DetailEventCollector.
            is DocumentDetailEvent.ShowMessage,
            is DocumentDetailEvent.ShowError -> Unit

            is DocumentDetailEvent.SmartSuggestionApplied ->
                Unit

            is DocumentDetailEvent.PostScanReviewSaved ->
                navigation.onNavigateToDocuments()

            is DocumentDetailEvent.PostScanReviewDiscarded ->
                navigation.onNavigateToDocuments()

            is DocumentDetailEvent.FolderCreated -> Unit
            is DocumentDetailEvent.ReminderSaved -> showReminderSavedSnackbar(
                context = context,
                snackbarHostState = snackbarHostState,
                notification = event.notification,
                host = reminderNotificationHost
            )
        }
    }
}

/**
 * Collects Detail's one-shot [events] for as long as the route is composed, shows the two message
 * events and hands every other event to [onEvent].
 *
 * A [DocumentDetailEvent.ShowMessage] snackbar runs in its own child of the collecting effect
 * (`podglad-b-favourite`, F30): the collector never waits for it, so a Back tapped while "Oznaczono
 * jako ważny" is visible leaves at once instead of queueing behind the snackbar, and the snackbar is
 * cancelled with the route. [DocumentDetailEvent.ShowError] is still shown inside the collector, as
 * before.
 */
@Composable
internal fun DetailEventCollector(
    events: Flow<DocumentDetailEvent>,
    snackbarHostState: SnackbarHostState,
    onEvent: suspend (DocumentDetailEvent) -> Unit
) {
    val resources by rememberUpdatedState(LocalResources.current)
    val handle by rememberUpdatedState(onEvent)
    LaunchedEffect(Unit) {
        events.collect { event ->
            when (event) {
                is DocumentDetailEvent.ShowMessage -> {
                    val message = resources.getString(event.messageRes)
                    // Undispatched: it joins the snackbar queue now, so a message sent after it
                    // (an error shown inline below) still comes after it.
                    launch(start = CoroutineStart.UNDISPATCHED) { snackbarHostState.showSnackbar(message) }
                }

                is DocumentDetailEvent.ShowError ->
                    snackbarHostState.showSnackbar(resources.getString(event.messageRes))

                else -> handle(event)
            }
        }
    }
}
