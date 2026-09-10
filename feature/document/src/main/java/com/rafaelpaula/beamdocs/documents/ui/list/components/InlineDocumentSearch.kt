package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.InlineSearchBinding

/** Inline search field that expands in place, padded for surfaces that own no header column. */
@Composable
internal fun InlineDocumentSearchArea(
    search: InlineSearchBinding,
    horizontalPadding: Dp
) {
    InlineDocumentSearchRow(
        search = search,
        modifier = Modifier.padding(
            start = horizontalPadding,
            top = BeamUi.space8,
            end = horizontalPadding,
            bottom = BeamUi.space8
        )
    )
}

@Composable
internal fun InlineDocumentSearchRow(
    search: InlineSearchBinding,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = search.state.expanded || search.query.isNotBlank(),
        modifier = modifier,
        enter = fadeIn(animationSpec = BeamMotion.fast()) +
            expandVertically(animationSpec = BeamMotion.fast()),
        exit = fadeOut(animationSpec = BeamMotion.fast()) +
            shrinkVertically(animationSpec = BeamMotion.fast())
    ) {
        TopLevelInlineSearchRow(
            query = search.query,
            placeholder = stringResource(R.string.search_documents_pro),
            openRequestVersion = search.state.openRequestVersion,
            onQueryChange = search.onQueryChange,
            onFocusChanged = search.onFocusChanged,
            onClose = search.onClose
        )
    }
}
