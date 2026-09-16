package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsImportAction
import com.rafaelpaula.beamdocs.documents.ui.list.components.TopActionPill
import com.rafaelpaula.beamdocs.documents.ui.list.components.TopActionPillAction

/** The actions stay reachable while the Home header has scrolled out of view. */
@Composable
internal fun BoxScope.HomeScrollActionPill(
    listState: LazyListState,
    horizontalPadding: Dp,
    selectionActive: Boolean,
    importAction: DocumentsImportAction,
    onSearchClick: () -> Unit
) {
    val thresholdPx = with(LocalDensity.current) { HomeActionPillScrollThreshold.toPx() }
    val headerPassed by remember(listState, thresholdPx) {
        derivedStateOf {
            hasHomeHeaderPassed(
                firstVisibleItemIndex = listState.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset,
                thresholdPx = thresholdPx
            )
        }
    }

    AnimatedVisibility(
        visible = headerPassed && !selectionActive,
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = HomeActionPillTopInset, end = horizontalPadding),
        enter = fadeIn(animationSpec = BeamMotion.fast()) +
            slideInVertically(animationSpec = BeamMotion.fast()) { -it / 2 },
        exit = fadeOut(animationSpec = BeamMotion.fast()) +
            slideOutVertically(animationSpec = BeamMotion.fast()) { -it / 2 }
    ) {
        TopActionPill(
            actions = listOf(
                TopActionPillAction(
                    icon = BeamIcons.Import,
                    contentDescription = stringResource(R.string.import_pdf),
                    enabled = importAction.enabled,
                    onClick = importAction.onClick
                ),
                TopActionPillAction(
                    icon = BeamIcons.Search,
                    contentDescription = stringResource(R.string.search_documents_pro),
                    onClick = onSearchClick
                )
            )
        )
    }
}

internal fun hasHomeHeaderPassed(
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
    thresholdPx: Float
): Boolean = firstVisibleItemIndex > 0 || firstVisibleItemScrollOffset >= thresholdPx

internal val HomeActionPillScrollThreshold = 16.dp
private val HomeActionPillTopInset = 8.dp
