package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubRhythm

internal fun androidx.compose.foundation.lazy.LazyListScope.folderLoadingRows() {
    items(count = 4, key = { index -> "folder_loading_$index" }) { index ->
        FolderHubLoadingRow(index = index)
    }
}

@Composable
private fun FolderHubLoadingRow(index: Int) {
    val palette = BeamColors.current
    val titleWidth = when (index % 3) {
        0 -> 0.76f
        1 -> 0.58f
        else -> 0.68f
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = FolderHubRhythm.folderRowGap),
        color = Color.Transparent,
        contentColor = palette.text,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(
            BeamUi.borderHairline,
            palette.borderSoft.copy(alpha = if (palette.isDark) 0.30f else 0.26f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = FolderHubRhythm.folderRowMinHeight)
                .padding(
                    horizontal = FolderHubRhythm.cardHorizontalPadding,
                    vertical = FolderHubRhythm.folderRowVerticalPadding
                ),
            horizontalArrangement = Arrangement.spacedBy(FolderHubRhythm.headerToContentGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FolderHubSkeletonBlock(
                modifier = Modifier.size(36.dp),
                radius = BeamRadius.md
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(FolderHubRhythm.closeGap)
            ) {
                FolderHubSkeletonBlock(
                    modifier = Modifier
                        .fillMaxWidth(titleWidth)
                        .height(BeamUi.space16)
                )
                FolderHubSkeletonBlock(
                    modifier = Modifier
                        .fillMaxWidth(0.42f)
                        .height(BeamUi.space12)
                )
            }
            FolderHubSkeletonBlock(
                modifier = Modifier
                    .width(FolderHubRhythm.folderTrailingWidth)
                    .height(BeamUi.minTouchTarget),
                radius = BeamRadius.pill
            )
        }
    }
}

@Composable
private fun FolderHubSkeletonBlock(
    modifier: Modifier,
    radius: Dp = BeamRadius.sm
) {
    val palette = BeamColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(radius))
            .background(palette.surfaceMuted.copy(alpha = if (palette.isDark) 0.48f else 0.82f))
    )
}
