package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDropdownMenu
import com.rafaelpaula.beamdocs.core.ui.components.BeamDocsWordmark
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelSearchButton
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamBrandTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun HomeTopBar(
    onSearchClick: () -> Unit,
    selectionCount: Int = 0,
    onClearSelection: () -> Unit = {},
    showOverflowMenu: Boolean = false,
    importPdfEnabled: Boolean = true,
    onImportPdfClick: () -> Unit = {},
    onViewAllDocumentsClick: () -> Unit = {}
) {
    val selectionActive = selectionCount > 0
    var overflowExpanded by remember { mutableStateOf(false) }
    BeamTopLevelHeader(
        titleContent = {
            if (selectionActive) {
                Text(
                    text = stringResource(R.string.selection_count, selectionCount),
                    style = BeamScreenTitleStyle.copy(fontWeight = FontWeight.Bold),
                    color = BeamColors.current.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                HomeHeaderWordmark()
            }
        },
        modifier = Modifier.semantics {
            if (selectionActive) liveRegion = LiveRegionMode.Polite
        },
        subtitleContent = {
            // Preserve the two-line header geometry while the visible brand
            // wordmark lives in the former Start title position.
            Spacer(Modifier.height(20.dp))
        },
        action = {
            Row {
                if (selectionActive) {
                    IconButton(
                        onClick = onClearSelection,
                        modifier = Modifier.size(BeamUi.minTouchTarget)
                    ) {
                        Icon(
                            imageVector = BeamIcons.Close,
                            contentDescription = stringResource(R.string.cd_clear_selection)
                        )
                    }
                } else {
                    BeamTopLevelSearchButton(onClick = onSearchClick, large = true)
                    if (showOverflowMenu) {
                        Box(Modifier.size(56.dp)) {
                            IconButton(
                                onClick = { overflowExpanded = true },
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
                                    icon = BeamIcons.Document,
                                    label = stringResource(R.string.view_all),
                                    onClick = {
                                        overflowExpanded = false
                                        onViewAllDocumentsClick()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun HomeHeaderWordmark() {
    BeamDocsWordmark(
        style = BeamBrandTitleStyle.copy(
            fontWeight = FontWeight.Medium,
            fontSize = BeamScreenTitleStyle.fontSize,
            lineHeight = BeamScreenTitleStyle.lineHeight
        ),
        color = BeamColors.current.textSub
    )
}
