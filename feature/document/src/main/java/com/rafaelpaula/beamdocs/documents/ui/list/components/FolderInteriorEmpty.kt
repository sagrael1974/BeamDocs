package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * An empty list scoped to one folder (S3-B3c): the hero (count `0`) at the top, then [message]
 * directly under it, centred horizontally (not vertically: the column scrolls, so it has no height
 * to centre in). The list hosts no `LazyColumn` when it is empty, so the hero is drawn here, at the
 * list's page margin.
 */
@Composable
internal fun FolderInteriorEmptyContent(
    interior: FolderInterior,
    horizontalPadding: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    message: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = horizontalPadding, top = BeamUi.space8, end = horizontalPadding, bottom = bottomPadding)
    ) {
        FolderInteriorHero(interior = interior)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space12),
            contentAlignment = Alignment.Center
        ) {
            message()
        }
    }
}

/**
 * An empty folder: the folder tile, title and body of an empty folder and, when [onViewAll] is not
 * `null`, its way out, a tonal pill button with `empty_folder_view_all_documents`, whose [onViewAll]
 * is the list's reset of the query, the folder, the category and the quick filter. A nested list
 * passes `null` (rule M1, [emptyListOffersReset]): no pill, Back leaves.
 */
@Composable
internal fun FolderEmptyState(
    onViewAll: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    EmptyStateBlock(
        title = stringResource(R.string.empty_folder_title),
        modifier = modifier
            .padding(vertical = BeamUi.space48)
            .testTag(FolderInteriorTestTags.EmptyFolder),
        body = emptyFolderBody(),
        art = { EmptyStateTile(icon = BeamIcons.Folder) },
        actions = onViewAll?.let { viewAll ->
            {
                EmptyStateTonalAction(
                    label = stringResource(R.string.empty_folder_view_all_documents),
                    onClick = viewAll,
                    modifier = Modifier.testTag(FolderInteriorTestTags.ViewAllButton)
                )
            }
        }
    )
}

/** The next step in an empty folder, which names the document menu's own entry. */
@Composable
internal fun emptyFolderBody(): String =
    stringResource(R.string.empty_folder_body, stringResource(R.string.detail_action_move_short))
