package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeaderFrame
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsImportAction

/**
 * The Start header: one opaque bar under the status bar, outside the list, so the title, the
 * `Dodaj plik` action, the search field and the selection count never scroll. It owns the
 * status-bar inset of the Start screen. The title row sits at [HomeStartInsets.title], the search
 * field at [HomeStartInsets.content] (D1 of step 2 slice 2.2).
 *
 * In selection the count and Clear replace the title and the action; the field stays in place,
 * disabled, so the list below does not jump.
 */
@Composable
internal fun HomeTopBar(
    horizontalPadding: Dp,
    selectionCount: Int,
    onClearSelection: () -> Unit,
    /**
     * Null on the empty Start, and on the loading Start unless its last result had documents
     * (UI System, Start loading): there is nothing known to search yet.
     */
    onSearchClick: (() -> Unit)?,
    /**
     * Null on the empty Start, whose welcome hero offers import itself, and while Start loads,
     * also under the search overlay while a query loads.
     */
    importAction: DocumentsImportAction?
) {
    val selectionActive = selectionCount > 0
    val insets = homeStartInsets(horizontalPadding)
    BeamTopLevelHeaderFrame(modifier = Modifier.testTag(DocumentListTestTags.TopBar)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = insets.title, end = insets.content, top = HomeStartGap)
                    .semantics { if (selectionActive) liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically
            ) {
                // At least the action's height, so the title does not move when the action arrives.
                Box(
                    modifier = Modifier.weight(1f).heightIn(min = BeamUi.minTouchTarget),
                    contentAlignment = Alignment.CenterStart
                ) {
                    // The Start title keeps its place (invisible) under the count, so the header
                    // has one height in and out of selection and the field below never jumps.
                    StartTitle(visible = !selectionActive)
                    if (selectionActive) SelectionTitle(selectionCount)
                }
                when {
                    selectionActive -> IconButton(
                        onClick = onClearSelection,
                        modifier = Modifier.size(BeamUi.minTouchTarget)
                    ) {
                        Icon(
                            imageVector = BeamIcons.Close,
                            contentDescription = stringResource(R.string.cd_clear_selection)
                        )
                    }
                    importAction != null -> HomeAddFileButton(importAction)
                }
            }
            if (onSearchClick != null) {
                HomeSearchField(
                    enabled = !selectionActive,
                    onClick = onSearchClick,
                    modifier = Modifier.padding(
                        start = insets.content,
                        end = insets.content,
                        top = HomeStartGap
                    )
                )
            }
        }
    }
}

@Composable
private fun StartTitle(visible: Boolean) {
    Text(
        text = stringResource(R.string.bottom_nav_home),
        modifier = if (visible) {
            Modifier.semantics { heading() }
        } else {
            Modifier.alpha(0f).clearAndSetSemantics {}
        },
        style = BeamType.screenTitle,
        color = BeamColors.current.text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun SelectionTitle(selectionCount: Int) {
    Text(
        text = stringResource(R.string.selection_count, selectionCount),
        style = BeamScreenTitleStyle.copy(fontWeight = FontWeight.Bold),
        color = BeamColors.current.text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/** The tonal 48 dp square that runs the same import as before, with the same [DocumentsImportAction.enabled]. */
@Composable
private fun HomeAddFileButton(importAction: DocumentsImportAction) {
    val palette = BeamColors.current
    val label = stringResource(R.string.home_add_file)
    Surface(
        onClick = importAction.onClick,
        enabled = importAction.enabled,
        modifier = Modifier
            .size(BeamUi.minTouchTarget)
            .semantics { contentDescription = label },
        shape = MaterialTheme.shapes.large,
        color = palette.primaryCont,
        contentColor = palette.onPrimaryCont
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = BeamIcons.Import,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconLg)
            )
        }
    }
}

/** The board's 14 dp between the title row, the search field and the bento (the header top is 8 + 14). */
internal val HomeStartGap = BeamUi.space6 + BeamUi.space8

/** Where Start's titles and its content start (D1): titles at least 20 dp in, content at the screen padding. */
internal data class HomeStartInsets(val title: Dp, val content: Dp)

internal fun homeStartInsets(screenPadding: Dp): HomeStartInsets =
    HomeStartInsets(title = maxOf(screenPadding, BeamUi.space20), content = screenPadding)
