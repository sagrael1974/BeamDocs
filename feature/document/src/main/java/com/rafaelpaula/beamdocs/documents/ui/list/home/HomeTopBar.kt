package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDocsWordmark
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelSearchButton
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamBrandTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun HomeTopBar(
    onSearchClick: () -> Unit,
    selectionCount: Int = 0,
    onClearSelection: () -> Unit = {}
) {
    val selectionActive = selectionCount > 0
    BeamTopLevelHeader(
        title = if (selectionActive) {
            stringResource(R.string.selection_count, selectionCount)
        } else {
            stringResource(R.string.bottom_nav_home)
        },
        modifier = Modifier.semantics {
            if (selectionActive) liveRegion = LiveRegionMode.Polite
        },
        subtitleContent = {
            if (selectionActive) {
                // Preserve the two-line header's measured height while the
                // contextual title takes over its visible content.
                Spacer(Modifier.height(20.dp))
            } else {
                BeamDocsWordmark(
                    style = BeamBrandTitleStyle.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    ),
                    color = BeamColors.current.textSub
                )
            }
        },
        action = {
            Box(Modifier.size(56.dp)) {
                if (selectionActive) {
                    IconButton(
                        onClick = onClearSelection,
                        modifier = Modifier.size(BeamUi.minTouchTarget)
                    ) {
                        Icon(
                            imageVector = BeamIcons.Close,
                            contentDescription = stringResource(R.string.cd_clear_selection)
                        )
                    }
                } else {
                    BeamTopLevelSearchButton(onClick = onSearchClick, large = true)
                }
            }
        }
    )
}
