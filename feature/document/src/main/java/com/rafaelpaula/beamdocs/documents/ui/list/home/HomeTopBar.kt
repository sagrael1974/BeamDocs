package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDocsWordmark
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamBrandTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.components.TopActionPill
import com.rafaelpaula.beamdocs.documents.ui.list.components.TopActionPillAction

@Composable
internal fun HomeTopBar(
    onSearchClick: () -> Unit,
    selectionCount: Int = 0,
    onClearSelection: () -> Unit = {},
    /** Actions drawn by a pinned overlay; the header only reserves their space. */
    pinnedActions: List<TopActionPillAction>? = null,
    showImportAction: Boolean = false,
    importPdfEnabled: Boolean = true,
    onImportPdfClick: () -> Unit = {}
) {
    val selectionActive = selectionCount > 0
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
                } else if (pinnedActions != null) {
                    PinnedActionsPlaceholder(pinnedActions)
                } else {
                    TopActionPill(
                        actions = buildList {
                            if (showImportAction) {
                                add(
                                    TopActionPillAction(
                                        icon = BeamIcons.Import,
                                        contentDescription = stringResource(R.string.import_pdf),
                                        enabled = importPdfEnabled,
                                        onClick = onImportPdfClick
                                    )
                                )
                            }
                            add(
                                TopActionPillAction(
                                    icon = BeamIcons.Search,
                                    contentDescription = stringResource(R.string.search_documents_pro),
                                    onClick = onSearchClick
                                )
                            )
                        }
                    )
                }
            }
        }
    )
}

@Composable
private fun PinnedActionsPlaceholder(actions: List<TopActionPillAction>) {
    Box(modifier = Modifier.alpha(0f).clearAndSetSemantics {}) {
        TopActionPill(actions = actions.map { it.copy(enabled = false) })
    }
}

@Composable
private fun HomeHeaderWordmark() {
    BeamDocsWordmark(
        style = BeamBrandTitleStyle.copy(
            fontWeight = FontWeight.Medium,
            fontSize = 24.sp,
            lineHeight = 30.sp
        ),
        color = BeamColors.current.textSub
    )
}
