package com.rafaelpaula.beamdocs.documents.ui.list

import android.content.Intent
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.contract.toShareableDocument
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import kotlinx.coroutines.launch

/**
 * The two platform capabilities the route needs outside composition: resolving user-facing strings
 * and starting the share chooser. Captured in composition so no feature type has to own the Android
 * environment, and so the event announcer can be exercised without it.
 */
@Stable
internal class DocumentsRoutePlatform(
    val string: (Int) -> String,
    val formattedString: (Int, Any) -> String,
    val quantityString: (Int, Int) -> String,
    val startChooser: (Intent) -> Boolean
)

@Composable
internal fun rememberDocumentsRoutePlatform(): DocumentsRoutePlatform {
    val environment = LocalContext.current
    return remember(environment) {
        DocumentsRoutePlatform(
            string = { messageRes -> environment.getString(messageRes) },
            formattedString = { messageRes, argument -> environment.getString(messageRes, argument) },
            quantityString = { pluralRes, count ->
                environment.resources.getQuantityString(pluralRes, count, count)
            },
            startChooser = { intent ->
                try {
                    environment.startActivity(Intent.createChooser(intent, null))
                    true
                } catch (e: Exception) {
                    // No app can take the document, or the chooser cannot be shown at all: from
                    // here the two are indistinguishable to the user.
                    false
                }
            }
        )
    }
}

/**
 * Turns screen actions into navigation, shell callbacks or ViewModel work. Actions the ViewModel
 * owns fall through to it unchanged; the route only intercepts what it alone can answer.
 */
@Composable
internal fun rememberDocumentsRouteActionHandler(
    chrome: DocumentsRouteChrome,
    navigation: DocumentsRouteNavigation,
    viewModel: DocumentsViewModel,
    share: DocumentsRouteShare
): (DocumentsAction) -> Unit {
    val haptic = LocalHapticFeedback.current
    val routeScope = rememberCoroutineScope()
    return { action ->
        when (action) {
            is DocumentsAction.SortClick -> Unit
            is DocumentsAction.ToggleSelection -> {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.onAction(action)
            }
            is DocumentsAction.ChangeSortOrder -> viewModel.setSortOrder(action.order)
            is DocumentsAction.ScanClick -> chrome.onScanClick()
            is DocumentsAction.ImportPdfClick -> chrome.onImportPdfClick()
            is DocumentsAction.DocumentClick -> {
                DebugTimelineLogger.mark(
                    "home.document_open",
                    "documentId" to action.document.id
                )
                navigation.onNavigateToDetail(action.document.id, action.document.thumbnailUri)
            }
            is DocumentsAction.AddReminderClick -> navigation.onNavigateToDocumentReminder(action.id)
            is DocumentsAction.ViewAllRemindersClick -> navigation.onNavigateToReminders()
            is DocumentsAction.SettingsClick -> navigation.onNavigateToSettings()
            is DocumentsAction.ViewAllDocumentsClick ->
                navigation.onNavigateToDocumentList(DocumentListFilter.ALL)
            is DocumentsAction.OpenDocumentListFilter ->
                navigation.onNavigateToDocumentList(action.filter)
            is DocumentsAction.DeleteClick -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.onAction(action)
            }
            is DocumentsAction.ShareClick -> routeScope.launch {
                share.shareSingle(action.document, chrome.snackbarHostState)
            }
            is DocumentsAction.SearchQueryChanged -> viewModel.setSearchQuery(action.query)
            else -> viewModel.onAction(action)
        }
        Unit
    }
}

/**
 * The one share path of the documents list. Single and bulk share differ only in how the intent is
 * built; both fall back to the same message when nothing can take the documents.
 */
internal class DocumentsRouteShare(
    private val platform: DocumentsRoutePlatform,
    private val shareManager: ShareManager
) {
    suspend fun shareSingle(
        document: DocumentUiModel,
        snackbarHostState: SnackbarHostState
    ): Boolean =
        startChooserOrNotify(
            intent = shareManager.buildShareIntent(
                document.toShareableItem().toShareableDocument(),
                awaitPrepared = false
            ),
            snackbarHostState = snackbarHostState
        )

    suspend fun shareBulk(
        documents: List<DocumentItem>,
        snackbarHostState: SnackbarHostState
    ): Boolean =
        startChooserOrNotify(
            intent = shareManager.buildBulkShareIntentAsync(
                documents.map { it.toShareableDocument() }
            ),
            snackbarHostState = snackbarHostState
        )

    private suspend fun startChooserOrNotify(
        intent: Intent?,
        snackbarHostState: SnackbarHostState
    ): Boolean {
        if (intent != null && platform.startChooser(intent)) {
            return true
        }
        snackbarHostState.showSnackbar(platform.string(R.string.error_share_no_app))
        return false
    }
}

@Composable
internal fun rememberDocumentsRouteShare(
    platform: DocumentsRoutePlatform,
    shareManager: ShareManager
): DocumentsRouteShare = remember(platform, shareManager) {
    DocumentsRouteShare(platform = platform, shareManager = shareManager)
}

/** The share path works on domain documents; the list only holds their presentation model. */
private fun DocumentUiModel.toShareableItem(): DocumentItem =
    DocumentItem(
        id = id,
        fileName = fileName,
        fileUri = fileUri,
        thumbnailUri = thumbnailUri,
        thumbnailRef = thumbnailRef,
        createdAt = 0L,
        pageCount = pageCount
    )
