package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
fun BeamBottomSheetDragHandle(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .padding(
                top = BeamUi.sheetDragHandleTopPadding,
                bottom = BeamUi.sheetDragHandleBottomPadding
            )
            .size(
                width = BeamUi.sheetDragHandleWidth,
                height = BeamUi.sheetDragHandleHeight
            )
            .background(
                color = BeamColors.current.outlineStrong,
                shape = RoundedCornerShape(BeamRadius.pill)
            )
    )
}
