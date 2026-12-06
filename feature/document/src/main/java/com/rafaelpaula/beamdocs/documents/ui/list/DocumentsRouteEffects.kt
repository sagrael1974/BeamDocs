package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/** Everything the route does because of where it sits, rather than because of what the user did. */
@Composable
internal fun DocumentsRouteEffects(
    entry: DocumentsRouteEntry,
    chrome: DocumentsRouteChrome,
    state: DocumentsRouteState,
    selectedIds: Set<Long>,
    viewModel: DocumentsViewModel,
    takeover: DocumentsRouteTakeover
) {
    DocumentsRouteLifecycleEffect(chrome = chrome, viewModel = viewModel)
    DocumentsRouteSelectionChromeEffect(
        chrome = chrome,
        state = state,
        selectedIds = selectedIds,
        viewModel = viewModel
    )
    DocumentsRouteEntryEffect(entry = entry, chrome = chrome, viewModel = viewModel, takeover = takeover)
    DocumentsRouteReclaimEffect(entry = entry, chrome = chrome, viewModel = viewModel, takeover = takeover)
}

/**
 * On every start the thumbnails get their repair budget back - a readable copy removed in the
 * background surfaces as a failed load, without dropping the loaded ones to placeholders - and the
 * day may have changed, so date headings re-read it. A leaving route also tells the shell its card
 * menu is gone.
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
                viewModel.onListForegrounded()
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
 * the load must not wait for a frame. Under the start-up splash the first frame is composed but not
 * shown, so the full-library prewarm waits for the reveal instead of competing with the first
 * screen.
 */
@Composable
private fun DocumentsRouteEntryEffect(
    entry: DocumentsRouteEntry,
    chrome: DocumentsRouteChrome,
    viewModel: DocumentsViewModel,
    takeover: DocumentsRouteTakeover
) {
    val topLevelMode = entry.topLevelMode
    val documentListFilter = entry.documentListFilter
    val startupReveal by rememberUpdatedState(chrome.startupReveal)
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
            snapshotFlow { startupReveal.pending }.first { pending -> !pending }
            // The first revealed frame comes first.
            withFrameNanos { }
            viewModel.prewarmFullLibraryState()
        }
    }

    LaunchedEffect(topLevelMode, documentListFilter) {
        // Back from Detail or a rotation recomposes the same surface; its query, filters and selection stay.
        claimSharedState(entry = entry, viewModel = viewModel, takeover = takeover, mark = "documents.claim")
    }
}

/**
 * Back while this route was still composed - the reversed transition before it left - brings the
 * same instance back as the current back stack entry, so its entry effect does not run again. Once
 * it is current, has taken the state over before and another surface owns the state now (also after
 * a late claim by the surface that is leaving), it claims the state again, once. A predictive Back
 * gesture makes it current only on commit, so the gesture's progress and its cancel change nothing.
 * Entry telemetry, the first-frame report and the start-up prewarm belong to the entry: not rerun.
 */
@Composable
private fun DocumentsRouteReclaimEffect(
    entry: DocumentsRouteEntry,
    chrome: DocumentsRouteChrome,
    viewModel: DocumentsViewModel,
    takeover: DocumentsRouteTakeover
) {
    val currentEntry = chrome.currentEntry
    LaunchedEffect(currentEntry, takeover, viewModel) {
        val pendingOf = viewModel.entryResetGuard.resetPendingOf(entry.surfaceKey)
        combine(currentEntry.changes, pendingOf) { _, pending -> pending }.collect { pending ->
            // The back stack is read at the claim itself: an entry that is not current never claims.
            if (pending && takeover.hasTakenOver && currentEntry.isCurrent()) {
                claimSharedState(entry = entry, viewModel = viewModel, takeover = takeover, mark = "documents.reclaim")
            }
        }
    }
}

/**
 * The one claim of the shared state, the entry's and the return's. [mark] is a debug timeline mark
 * with the surface's mode and filter keys only, written when the claim resets the state. The state is
 * reset before the guard changes owner: a surface that observes the owner and claims back at once
 * then resets after this claim, never under it.
 */
private fun claimSharedState(
    entry: DocumentsRouteEntry,
    viewModel: DocumentsViewModel,
    takeover: DocumentsRouteTakeover,
    mark: String
) {
    val documentListFilter = entry.documentListFilter
    val guard = viewModel.entryResetGuard
    if (guard.isResetPending(entry.surfaceKey)) {
        DebugTimelineLogger.mark(
            mark,
            "mode" to entry.topLevelMode.name,
            "filter" to (documentListFilter?.routeKey ?: "root")
        )
        if (documentListFilter != null) {
            viewModel.enterDocumentList(documentListFilter)
        } else {
            viewModel.enterTopLevel(entry.topLevelMode)
        }
    }
    // From here on this instance's stream follows the live filters, also while it leaves.
    takeover.onEntryClaimed()
    guard.shouldResetOnEntry(entry.surfaceKey)
}
