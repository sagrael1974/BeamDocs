package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDocsWordmark
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamBrandTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsImportAction
import com.rafaelpaula.beamdocs.documents.ui.list.components.TopActionPill
import com.rafaelpaula.beamdocs.documents.ui.list.components.TopActionPillAction
import com.rafaelpaula.beamdocs.documents.ui.list.components.TopActionPillPresentation

/**
 * The Start header: one opaque bar under the status bar, outside the list, so the wordmark, its
 * actions and the selection count never scroll. It owns the status-bar inset of the Start screen.
 */
@Composable
internal fun HomeTopBar(
    horizontalPadding: Dp,
    selectionCount: Int,
    onClearSelection: () -> Unit,
    onSearchClick: () -> Unit,
    /** Null on the empty Start, whose welcome hero offers import itself. */
    importAction: DocumentsImportAction?
) {
    val selectionActive = selectionCount > 0
    Surface(
        modifier = Modifier
            .statusBarsPadding()
            .testTag(DocumentListTestTags.TopBar),
        color = MaterialTheme.colorScheme.background
    ) {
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
            modifier = Modifier
                .padding(horizontal = horizontalPadding)
                .semantics {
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
                    } else {
                        TopActionPill(
                            actions = homeHeaderActions(importAction, onSearchClick),
                            presentation = TopActionPillPresentation.Bare
                        )
                    }
                }
            }
        )
    }
}

@Composable
private fun homeHeaderActions(
    importAction: DocumentsImportAction?,
    onSearchClick: () -> Unit
): List<TopActionPillAction> = buildList {
    if (importAction != null) {
        add(
            TopActionPillAction(
                icon = BeamIcons.Import,
                contentDescription = stringResource(R.string.import_pdf),
                enabled = importAction.enabled,
                onClick = importAction.onClick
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
