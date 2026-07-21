package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDropdownMenu
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags

/**
 * Stable document-list chrome. Navigation and action slots are always measured,
 * so selection changes content rather than the top bar's geometry.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DocumentsTopBar(
    title: String,
    selectionCount: Int,
    onNavigateBack: () -> Unit,
    onSearchClick: () -> Unit,
    onClearSelection: () -> Unit,
    showOverflowMenu: Boolean = false,
    importPdfEnabled: Boolean = true,
    onImportPdfClick: () -> Unit = {},
    onSortClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val selectionActive = selectionCount > 0
    var overflowExpanded by remember { mutableStateOf(false) }
    TopAppBar(
        modifier = modifier
            .fillMaxWidth()
            .testTag(DocumentListTestTags.TopBar),
        title = {
            Text(
                text = if (selectionActive) {
                    stringResource(R.string.selection_count, selectionCount)
                } else {
                    title
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics {
                    if (selectionActive) liveRegion = LiveRegionMode.Polite
                }
            )
        },
        navigationIcon = {
            // Keep one 48 dp slot in both modes; only its affordance changes.
            Box(Modifier.size(BeamUi.minTouchTarget)) {
                IconButton(
                    onClick = if (selectionActive) onClearSelection else onNavigateBack,
                    modifier = Modifier.size(BeamUi.minTouchTarget)
                ) {
                    Icon(
                        imageVector = if (selectionActive) BeamIcons.Close else BeamIcons.Back,
                        contentDescription = stringResource(
                            if (selectionActive) R.string.cd_clear_selection else R.string.back
                        )
                    )
                }
            }
        },
        actions = {
            // The search slot remains part of measurement during selection, but
            // cannot receive focus, touches or accessibility traversal.
            IconButton(
                onClick = onSearchClick,
                enabled = !selectionActive,
                modifier = Modifier
                    .size(BeamUi.minTouchTarget)
                    .alpha(if (selectionActive) 0f else 1f)
                    .semantics {
                        if (selectionActive) hideFromAccessibility()
                    }
            ) {
                Icon(
                    imageVector = BeamIcons.Search,
                    contentDescription = stringResource(R.string.search_documents_pro)
                )
            }
            if (showOverflowMenu) {
                Box(
                    Modifier
                        .size(BeamUi.minTouchTarget)
                        .alpha(if (selectionActive) 0f else 1f)
                        .semantics {
                            if (selectionActive) hideFromAccessibility()
                        }
                ) {
                    IconButton(
                        onClick = { overflowExpanded = true },
                        enabled = !selectionActive,
                        modifier = Modifier.size(BeamUi.minTouchTarget)
                    ) {
                        Icon(
                            imageVector = BeamIcons.MoreVertical,
                            contentDescription = stringResource(R.string.post_scan_more_actions)
                        )
                    }
                    BeamDropdownMenu(
                        expanded = overflowExpanded,
                        onDismissRequest = { overflowExpanded = false }
                    ) {
                        BeamMenuRow(
                            icon = BeamIcons.PdfDocument,
                            label = stringResource(R.string.import_pdf),
                            enabled = importPdfEnabled,
                            onClick = {
                                overflowExpanded = false
                                onImportPdfClick()
                            }
                        )
                        BeamMenuRow(
                            icon = BeamIcons.Filter,
                            label = stringResource(R.string.sort_title),
                            onClick = {
                                overflowExpanded = false
                                onSortClick()
                            }
                        )
                    }
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            actionIconContentColor = MaterialTheme.colorScheme.onSurface
        )
    )
}
