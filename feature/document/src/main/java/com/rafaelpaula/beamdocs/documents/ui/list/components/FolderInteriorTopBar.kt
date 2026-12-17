package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeaderFrame
import com.rafaelpaula.beamdocs.core.ui.components.TopActionPill
import com.rafaelpaula.beamdocs.core.ui.components.TopActionPillAction
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRootControls
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListActions

/**
 * The bar of a list scoped to one folder (S3-B3c; P8, P13, Q-c1): round Back at the start, round
 * Search and the round overflow (`Importuj PDF`, `Sortuj`; shown by [DocumentsListActions.overflowVisible])
 * at the end, drawn as the Dokumenty root header draws its buttons ([TopActionPill]). The folder
 * name stands between them only while the hero is off screen ([heroOnScreen] false). Selection
 * keeps its count and Close; Search and the overflow keep their place but cannot be reached.
 * [onSearchClick] `null` draws no Search button (a folder list with nothing to search, rule M2).
 * Nested `Wszystkie` and `Ostatnie` keep [DocumentsTopBar].
 */
@Composable
internal fun FolderInteriorTopBar(
    folderName: String,
    heroOnScreen: Boolean,
    selectionCount: Int,
    actions: DocumentsListActions,
    onNavigateBack: () -> Unit,
    onSearchClick: (() -> Unit)?,
    onClearSelection: () -> Unit,
    searchFocusReturn: SearchFocusReturn
) {
    val selectionActive = selectionCount > 0
    BeamTopLevelHeaderFrame(modifier = Modifier.testTag(DocumentListTestTags.TopBar)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(FolderInteriorTestTags.Bar)
                .heightIn(min = BeamRootControls.roundButtonSize)
                .padding(start = BeamUi.space16, end = BeamUi.space16, bottom = BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamRootControls.headerGap)
        ) {
            TopActionPill(
                actions = listOf(
                    TopActionPillAction(
                        icon = if (selectionActive) BeamIcons.Close else BeamIcons.Back,
                        contentDescription = stringResource(
                            if (selectionActive) R.string.cd_clear_selection else R.string.back
                        ),
                        onClick = if (selectionActive) onClearSelection else onNavigateBack
                    )
                )
            )
            val title = when {
                selectionActive -> stringResource(R.string.selection_count, selectionCount)
                heroOnScreen -> null
                else -> folderName
            }
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(FolderInteriorTestTags.BarTitle)
                        .semantics { if (selectionActive) liveRegion = LiveRegionMode.Polite }
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            FolderInteriorBarActions(
                selectionActive = selectionActive,
                actions = actions,
                onSearchClick = onSearchClick,
                searchFocusReturn = searchFocusReturn
            )
        }
    }
}

/** Search and the overflow; while selecting they stay measured but cannot be focused, tapped or read. */
@Composable
private fun FolderInteriorBarActions(
    selectionActive: Boolean,
    actions: DocumentsListActions,
    onSearchClick: (() -> Unit)?,
    searchFocusReturn: SearchFocusReturn
) {
    var overflowExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .alpha(if (selectionActive) 0f else 1f)
            .semantics { if (selectionActive) hideFromAccessibility() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamRootControls.headerGap)
    ) {
        if (onSearchClick != null) {
            val searchFocusRequester = rememberSearchOpenerFocusRequester(searchFocusReturn)
            Box(modifier = Modifier.focusRequester(searchFocusRequester)) {
                TopActionPill(
                    actions = listOf(
                        TopActionPillAction(
                            icon = BeamIcons.Search,
                            contentDescription = stringResource(R.string.search_documents_pro),
                            enabled = !selectionActive,
                            onClick = onSearchClick
                        )
                    )
                )
            }
        }
        if (actions.overflowVisible) {
            Box {
                TopActionPill(
                    actions = listOf(
                        TopActionPillAction(
                            icon = BeamIcons.MoreVertical,
                            contentDescription = stringResource(R.string.post_scan_more_actions),
                            enabled = !selectionActive,
                            onClick = { overflowExpanded = true }
                        )
                    )
                )
                DocumentsOverflowMenu(
                    expanded = overflowExpanded && !selectionActive,
                    actions = actions,
                    onDismissRequest = { overflowExpanded = false }
                )
            }
        }
    }
}
