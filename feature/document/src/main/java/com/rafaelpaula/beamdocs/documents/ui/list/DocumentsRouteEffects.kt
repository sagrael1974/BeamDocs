package com.rafaelpaula.beamdocs.documents.ui.list

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome

/** Everything the route does because of where it sits, rather than because of what the user did. */
@Composable
internal fun DocumentsRouteEffects(
    entry: DocumentsRouteEntry,
    chrome: DocumentsRouteChrome,
    state: DocumentsRouteState,
    selectedIds: Set<Long>,
    viewModel: DocumentsViewModel
) {
    DocumentsRouteLifecycleEffect(chrome = chrome, viewModel = viewModel)
    DocumentsRouteSelectionChromeEffect(
        chrome = chrome,
        state = state,
        selectedIds = selectedIds,
        viewModel = viewModel
    )
    DocumentsRouteEntryEffect(entry = entry, chrome = chrome, viewModel = viewModel)
}

/**
 * Thumbnails can be revoked while the app is in the background, so the cache is invalidated on every
 * start; the day may have changed too, so date headings re-read it. A leaving route also tells the
 * shell its card menu is gone.
 */
@Composable
private fun DocumentsRouteLifecycleEffect(
    chrome: DocumentsRouteChrome,
    viewModel: DocumentsViewModel
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                viewModel.invalidateReadableThumbnailCache()
                viewModel.refreshDateContext()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            chrome.onDocumentMenuExpandedChange(false)
        }
    }
}

/** The shell draws the bulk action bar, so selection is published to it and withdrawn on exit. */
@Composable
private fun DocumentsRouteSelectionChromeEffect(
    chrome: DocumentsRouteChrome,
    state: DocumentsRouteState,
    selectedIds: Set<Long>,
    viewModel: DocumentsViewModel
) {
    val selectionChrome = if (selectedIds.isEmpty()) {
        null
    } else {
        remember(selectedIds.size) {
            DocumentSelectionChrome(
                selectedCount = selectedIds.size,
                onClear = { viewModel.onAction(DocumentsAction.ClearSelection) },
                onMove = {
                    viewModel.onAction(DocumentsAction.BulkMoveOpened)
                    state.requestBulkMove()
                },
                onShare = { viewModel.onAction(DocumentsAction.ShareSelected) },
                onDelete = { viewModel.onAction(DocumentsAction.DeleteSelected) }
            )
        }
    }

    SideEffect {
        chrome.onSelectionChromeChanged(chrome.selectionChromeOwnerId, selectionChrome)
    }

    DisposableEffect(chrome.selectionChromeOwnerId) {
        onDispose {
            chrome.onSelectionChromeChanged(chrome.selectionChromeOwnerId, null)
        }
    }
}

/**
 * Entering a documents surface. The first-frame timeline and the state load stay in two coroutines:
 * the load must not wait for a frame.
 */
@Composable
private fun DocumentsRouteEntryEffect(
    entry: DocumentsRouteEntry,
    chrome: DocumentsRouteChrome,
    viewModel: DocumentsViewModel
) {
    val topLevelMode = entry.topLevelMode
    val documentListFilter = entry.documentListFilter
    LaunchedEffect(topLevelMode, documentListFilter) {
        if (documentListFilter == null) {
            viewModel.setTopLevelMode(topLevelMode)
        }
        viewModel.onRouteEntered(topLevelMode, documentListFilter?.routeKey)
        val marks: Array<Pair<String, Any?>> = arrayOf(
            "mode" to topLevelMode.name,
            "filter" to (documentListFilter?.routeKey ?: "root"),
            "isScanning" to chrome.isScanning,
            "isSaving" to chrome.isSaving
        )
        DebugTimelineLogger.mark("documents.enter", *marks)
        withFrameNanos { }
        DebugTimelineLogger.mark("documents.first_frame", *marks)
        viewModel.onListFirstDraw(topLevelMode, documentListFilter?.routeKey)
        chrome.onFirstFrame()
        if (topLevelMode == DocumentsTopLevelMode.Home) {
            viewModel.prewarmFullLibraryState()
        }
    }

    val environment = LocalContext.current
    val activity = remember(environment) {
        generateSequence(environment as Any) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>()
            .firstOrNull()
    }
    DisposableEffect(viewModel) {
        onDispose {
            viewModel.entryResetGuard.onSurfaceDisposed(
                changingConfigurations = activity?.isChangingConfigurations == true
            )
        }
    }
    LaunchedEffect(topLevelMode, documentListFilter) {
        // A rotation rebuilds this same entry; its query, filters and selection stay.
        if (!viewModel.entryResetGuard.shouldResetOnEntry()) return@LaunchedEffect
        if (documentListFilter != null) {
            viewModel.enterDocumentList(documentListFilter)
        } else {
            viewModel.enterTopLevel(topLevelMode)
        }
    }
}
