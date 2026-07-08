package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDocsWordmark
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamBrandTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun HomeTopBar(
    onSearchClick: () -> Unit
) {
    val palette = BeamColors.current
    BeamTopLevelHeader(
        title = stringResource(R.string.bottom_nav_home),
        subtitleContent = {
            BeamDocsWordmark(
                style = BeamBrandTitleStyle.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                ),
                color = BeamColors.current.textSub
            )
        },
        action = {
            IconButton(
                onClick = onSearchClick,
                modifier = Modifier
                    .size(BeamUi.minTouchTarget)
                    .offset(y = -HOME_SEARCH_TITLE_ALIGNMENT_OFFSET)
            ) {
                Box(
                    modifier = Modifier
                        .size(HOME_SEARCH_CONTAINER_SIZE)
                        .clip(CircleShape)
                        .background(palette.surfaceMuted),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = stringResource(R.string.search_documents_pro),
                        tint = palette.textSub,
                        modifier = Modifier.size(BeamUi.iconMd)
                    )
                }
            }
        }
    )
}

private val HOME_SEARCH_CONTAINER_SIZE = 40.dp
private val HOME_SEARCH_TITLE_ALIGNMENT_OFFSET = 12.dp
