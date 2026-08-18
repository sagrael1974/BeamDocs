package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubItemUiModel

/** Everything one folder row renders from; the row itself derives nothing else. */
@Immutable
internal data class FolderHubRowState(
    val item: FolderHubItemUiModel,
    val groupPosition: FolderGroupPosition,
    val selected: Boolean,
    val highlighted: Boolean,
    val selectionMode: Boolean,
    val swipeOpen: Boolean,
    val showPinnedIndicator: Boolean
)

/**
 * What a folder row can trigger. `onOptionsClick` is the single entry to the
 * destructive folder menu, reached from the swipe surface and the trailing
 * button alike.
 */
@Stable
internal data class FolderHubRowActions(
    val onSwipeOpenChange: (Boolean) -> Unit,
    val onClick: () -> Unit,
    val onLongClick: () -> Unit,
    val onOptionsClick: () -> Unit
)
