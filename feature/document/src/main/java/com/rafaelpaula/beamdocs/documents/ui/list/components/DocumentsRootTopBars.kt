package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun FoldersRootTopBar(
    onSearchClick: () -> Unit,
    showFilterAction: Boolean,
    filterAdjusted: Boolean,
    onFilterClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .statusBarsPadding()
            .padding(top = BeamUi.space8),
        color = MaterialTheme.colorScheme.background
    ) {
        FoldersSummaryTopBarContent(
            onSearchClick = onSearchClick,
            showFilterAction = showFilterAction,
            filterAdjusted = filterAdjusted,
            onFilterClick = onFilterClick
        )
    }
}

@Composable
private fun FoldersSummaryTopBarContent(
    onSearchClick: () -> Unit,
    showFilterAction: Boolean,
    filterAdjusted: Boolean,
    onFilterClick: () -> Unit
) {
    val searchLabel = stringResource(R.string.folder_search_placeholder)
    val filterLabel = stringResource(R.string.folder_filter_sort)
    val filterActiveState = stringResource(R.string.folder_filter_state_active)
    BeamTopLevelHeader(
        title = stringResource(R.string.folders_organize_screen_title),
        modifier = Modifier
            .padding(
                start = BeamUi.space16,
                end = BeamUi.space16
            ),
        action = {
            TopActionPill(
                actions = buildList {
                    add(
                        TopActionPillAction(
                            icon = BeamIcons.Search,
                            contentDescription = searchLabel,
                            onClick = onSearchClick
                        )
                    )
                    if (showFilterAction) {
                        add(
                            TopActionPillAction(
                                icon = BeamIcons.Tune,
                                contentDescription = filterLabel,
                                showActiveDot = filterAdjusted,
                                stateDescription = filterActiveState.takeIf { filterAdjusted },
                                onClick = onFilterClick
                            )
                        )
                    }
                }
            )
        }
    )
}

@Composable
internal fun FavoritesRootTopBar(
    scrolled: Boolean,
    onSearchClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .statusBarsPadding()
            .padding(top = BeamUi.space8),
        color = MaterialTheme.colorScheme.background
    ) {
        BeamTopLevelHeader(
            title = stringResource(R.string.favorites),
            scrolled = scrolled,
            modifier = Modifier.padding(
                start = BeamUi.space16,
                end = BeamUi.space16
            ),
            action = {
                TopActionPill(
                    actions = listOf(
                        TopActionPillAction(
                            icon = BeamIcons.Search,
                            contentDescription = stringResource(R.string.search_documents_pro),
                            onClick = onSearchClick
                        )
                    )
                )
            }
        )
    }
}

@Composable
internal fun SearchTopAppBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    onClose: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val palette = BeamColors.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Surface(
        modifier = Modifier.statusBarsPadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = BeamUi.space8,
                    top = BeamUi.space8,
                    end = BeamUi.space16,
                    bottom = BeamUi.space8
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(BeamUi.minTouchTarget)) {
                Icon(
                    imageVector = BeamIcons.Back,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
            }
            Spacer(Modifier.width(BeamUi.space8))
            SearchTopAppBarField(
                query = query,
                placeholder = placeholder,
                palette = palette,
                focusRequester = focusRequester,
                onQueryChange = onQueryChange,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SearchTopAppBarField(
    query: String,
    placeholder: String,
    palette: BeamPalette,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(BeamUi.minTouchTarget)
            .clip(RoundedCornerShape(BeamRadius.pill))
            .background(palette.surfaceMuted)
            .padding(start = BeamUi.space16, end = BeamUi.space4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = BeamIcons.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(BeamUi.iconMd)
        )
        Spacer(Modifier.width(BeamUi.space12))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester),
            singleLine = true,
            textStyle = BeamType.buttonLabel.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = BeamType.buttonLabel,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerTextField()
                }
            }
        )
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut()
        ) {
            IconButton(
                onClick = { onQueryChange("") },
                modifier = Modifier.size(BeamUi.minTouchTarget)
            ) {
                Icon(
                    imageVector = BeamIcons.Close,
                    contentDescription = stringResource(R.string.cd_search_clear),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
            }
        }
    }
}
