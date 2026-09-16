package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsImportAction
import com.rafaelpaula.beamdocs.documents.ui.list.components.TopActionPill
import com.rafaelpaula.beamdocs.documents.ui.list.components.TopActionPillAction

/**
 * The Home actions stay pinned where the header shows them at rest, so scrolling never
 * swaps one copy for another. The header item only reserves their space.
 */
@Composable
internal fun BoxScope.HomeScrollActionPill(
    visible: Boolean,
    horizontalPadding: Dp,
    importAction: DocumentsImportAction,
    onSearchClick: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(end = horizontalPadding)
            .heightIn(min = BeamUi.topLevelHeaderMinHeight)
            .wrapContentHeight(Alignment.CenterVertically),
        enter = fadeIn(animationSpec = BeamMotion.fast()),
        exit = fadeOut(animationSpec = BeamMotion.fast())
    ) {
        TopActionPill(actions = homeHeaderActions(importAction, onSearchClick))
    }
}

@Composable
internal fun homeHeaderActions(
    importAction: DocumentsImportAction,
    onSearchClick: () -> Unit
): List<TopActionPillAction> = listOf(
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
