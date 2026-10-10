package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter

/** Announces ViewModel events: haptics, snackbars, the route's confirmations and the share sheet. */
@Composable
internal fun DocumentsRouteEventEffect(
    chrome: DocumentsRouteChrome,
    navigation: DocumentsRouteNavigation,
    state: DocumentsRouteState,
    viewModel: DocumentsViewModel,
    announcerInput: DocumentsRouteAnnouncerInput
) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(viewModel) {
        val announcer = DocumentsRouteEventAnnouncer(
            haptic = haptic,
            chrome = chrome,
            navigation = navigation,
            state = state,
            viewModel = viewModel,
            input = announcerInput
        )
        viewModel.events.collect { event -> announcer.announce(event) }
    }
}

/** The platform-facing halves of announcing: resolving strings and starting the share chooser. */
internal data class DocumentsRouteAnnouncerInput(
    val platform: DocumentsRoutePlatform,
    val share: DocumentsRouteShare
)

private class DocumentsRouteEventAnnouncer(
    private val haptic: HapticFeedback,
    private val chrome: DocumentsRouteChrome,
    private val navigation: DocumentsRouteNavigation,
    private val state: DocumentsRouteState,
    private val viewModel: DocumentsViewModel,
    private val input: DocumentsRouteAnnouncerInput
) {
    private val platform get() = input.platform

    suspend fun announce(event: DocumentsEvent) {
        when (event) {
            is DocumentsEvent.RequestDeleteConfirmation -> {
                confirm()
                state.documentsToDelete = event.ids
            }
            is DocumentsEvent.DocumentsDeleted -> {
                acknowledge()
                show(platform.quantityString(R.plurals.documents_deleted, event.count))
            }
            is DocumentsEvent.DocumentsMoved -> announceMove(event)
            is DocumentsEvent.Error -> {
                confirm()
                show(platform.string(event.messageRes))
            }
            is DocumentsEvent.NavigateToSignDocument ->
                navigation.onNavigateToSignDocument(event.documentId, event.thumbnailUri)
            is DocumentsEvent.ShareDocument ->
                input.share.shareSingle(event.document, chrome.snackbarHostState)
            is DocumentsEvent.ShareSelectedDocuments -> {
                acknowledge()
                if (input.share.shareBulk(event.documents, chrome.snackbarHostState)) {
                    viewModel.onAction(DocumentsAction.ClearSelection)
                }
            }
            is DocumentsEvent.FavoriteChanged -> {
                acknowledge()
                show(
                    platform.string(
                        if (event.isFavorite) {
                            R.string.action_add_to_favorites
                        } else {
                            R.string.action_remove_from_favorites
                        }
                    )
                )
            }
            else -> announceFolderEvent(event)
        }
    }

    private suspend fun announceFolderEvent(event: DocumentsEvent) {
        when (event) {
            is DocumentsEvent.FolderDeleted -> {
                acknowledge()
                show(
                    if (event.documentCount > 0) {
                        "${platform.string(R.string.folder_deleted)}. " +
                            "${event.documentCount} ${platform.string(R.string.documents_kept)}."
                    } else {
                        platform.string(R.string.folder_deleted)
                    }
                )
            }
            is DocumentsEvent.ShowFolderOptions -> {
                confirm()
                state.optionsFolder = event.folder to event.count
            }
            is DocumentsEvent.FolderRenamed -> {
                acknowledge()
                show(platform.string(R.string.folder_renamed))
            }
            is DocumentsEvent.FolderPinnedChanged -> {
                acknowledge()
                show(
                    platform.string(
                        if (event.pinned) R.string.folder_pinned_to_top
                        else R.string.folder_unpinned_from_top
                    )
                )
            }
            is DocumentsEvent.FolderCreated -> {
                acknowledge()
                viewModel.onAction(
                    DocumentsAction.SetFilter(
                        FolderFilter.Folder(event.folder.id, event.folder.name)
                    )
                )
                show(platform.string(R.string.new_folder_title))
            }
            is DocumentsEvent.FolderCreatedFromSearch -> {
                acknowledge()
                state.onFolderCreatedFromSearch(event.folder)
                show(
                    platform.formattedString(
                        R.string.folder_created_announcement,
                        event.folder.name
                    )
                )
            }
            else -> Unit
        }
    }

    /** The move snackbar offers to follow the documents into their new folder. */
    private suspend fun announceMove(event: DocumentsEvent.DocumentsMoved) {
        acknowledge()
        val target = event.folderName ?: platform.string(R.string.unfiled_documents)
        val result = chrome.snackbarHostState.showSnackbar(
            message = "${event.count} ${platform.string(R.string.documents_moved_to)} $target",
            actionLabel = platform.string(R.string.action_show),
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.onAction(
                DocumentsAction.SetFilter(
                    if (event.folderId == null) {
                        FolderFilter.Unfiled
                    } else {
                        FolderFilter.Folder(event.folderId, event.folderName ?: "")
                    }
                )
            )
        }
    }

    private fun confirm() = haptic.performHapticFeedback(HapticFeedbackType.LongPress)

    private fun acknowledge() = haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

    private suspend fun show(message: String) {
        chrome.snackbarHostState.showSnackbar(message)
    }
}
