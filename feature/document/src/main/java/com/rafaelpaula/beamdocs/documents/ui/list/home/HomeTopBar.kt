package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
                modifier = Modifier.size(BeamUi.minTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = stringResource(R.string.search_documents_pro),
                    tint = BeamColors.current.textSub,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
            }
        }
    )
}
