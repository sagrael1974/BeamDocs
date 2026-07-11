package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDocsWordmark
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelSearchButton
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamBrandTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors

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
            BeamTopLevelSearchButton(onClick = onSearchClick)
        }
    )
}
