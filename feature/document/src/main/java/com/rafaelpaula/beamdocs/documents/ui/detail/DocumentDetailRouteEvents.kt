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
    val resources by rememberUpdatedState(LocalResources.current)
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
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

                is DocumentDetailEvent.ShowMessage ->
                    snackbarHostState.showSnackbar(resources.getString(event.messageRes))

                is DocumentDetailEvent.ShowError ->
                    snackbarHostState.showSnackbar(resources.getString(event.messageRes))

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
}
