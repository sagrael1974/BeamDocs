package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubItemUiModel

/** Everything one folder row renders from; the row itself derives nothing else. */
@Immutable
internal data class FolderHubRowState(
    val item: FolderHubItemUiModel,
    val groupPosition: FolderGroupPosition,
    val highlighted: Boolean,
    val showPinnedIndicator: Boolean
)

/**
 * What a folder row can trigger: a tap opens the folder, and `onOptionsClick`, from the
 * trailing button only, is the row's single entry to the destructive folder menu (no
 * swipe, no long press, no selection: Rafael D3, 2026-12-17).
 */
@Stable
internal data class FolderHubRowActions(
    val onClick: () -> Unit,
    val onOptionsClick: () -> Unit
)
