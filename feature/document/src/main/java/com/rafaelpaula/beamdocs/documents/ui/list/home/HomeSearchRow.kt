package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSearchBar
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun HomeSearchRow(
    onSearchClick: () -> Unit,
    onSortClick: () -> Unit,
    horizontalPadding: Dp = BeamUi.space16,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    BeamSearchBar(
        query = "",
        onQueryChange = {},
        placeholder = stringResource(R.string.search_documents_text_hint),
        onClick = onSearchClick,
        modifier = modifier.padding(horizontal = horizontalPadding),
        height = BeamUi.buttonHeight,
        cornerRadius = BeamRadius.sheet,
        iconSize = BeamUi.iconMd,
        textStyle = MaterialTheme.typography.bodyMedium,
        borderColor = BeamSurface.borderSubtle,
        trailingAction = {
            Box(
                modifier = Modifier
                    .size(BeamUi.minTouchTarget)
                    .clip(RoundedCornerShape(BeamRadius.pill))
                    .clickable(onClick = onSortClick),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(BeamUi.space32)
                        .clip(RoundedCornerShape(BeamRadius.pill))
                        .background(palette.primaryCont),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = stringResource(R.string.sort_title),
                        tint = if (palette.isDark) palette.onPrimaryCont else palette.primaryPressed,
                        modifier = Modifier.size(BeamUi.iconMd)
                    )
                }
            }
        }
    )
}
