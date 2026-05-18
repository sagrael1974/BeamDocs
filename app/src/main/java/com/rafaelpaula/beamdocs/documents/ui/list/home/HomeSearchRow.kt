package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSearchBar
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun HomeSearchRow(
    onSearchClick: () -> Unit,
    onSortClick: () -> Unit,
    horizontalPadding: Dp = BeamUi.space16,
    modifier: Modifier = Modifier
) {
    BeamSearchBar(
        query = "",
        onQueryChange = {},
        placeholder = stringResource(R.string.search_documents_text_hint),
        onClick = onSearchClick,
        modifier = modifier.padding(horizontal = horizontalPadding),
        height = BeamUi.minTouchTarget,
        iconSize = BeamUi.iconMd,
        textStyle = BeamType.buttonLabel,
        trailingAction = {
            IconButton(onClick = onSortClick) {
                Icon(
                    imageVector = Icons.Default.FilterList,
                    contentDescription = stringResource(R.string.sort_title),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
            }
        }
    )
}
