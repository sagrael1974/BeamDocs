package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.components.ListSkeletonBlock

internal fun androidx.compose.foundation.lazy.LazyListScope.folderLoadingRows() {
    items(count = FolderLoadingRowCount, key = { index -> "folder_loading_$index" }) { index ->
        FolderHubLoadingRow(
            index = index,
            groupPosition = folderGroupPositionFor(index = index, count = FolderLoadingRowCount)
        )
    }
}

private const val FolderLoadingRowCount = 4

@Composable
private fun FolderHubLoadingRow(index: Int, groupPosition: FolderGroupPosition) {
    val palette = BeamColors.current
    val titleWidth = when (index % 3) {
        0 -> 0.76f
        1 -> 0.58f
        else -> 0.68f
    }
    val isLastInGroup = groupPosition == FolderGroupPosition.LAST ||
        groupPosition == FolderGroupPosition.SINGLE
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .folderGroupSurface(groupPosition)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.folderHubRowMinHeight)
                .padding(
                    horizontal = BeamUi.space20,
                    vertical = BeamUi.space8
                ),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ListSkeletonBlock(
                modifier = Modifier.size(36.dp),
                radius = BeamRadius.md
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                ListSkeletonBlock(
                    modifier = Modifier
                        .fillMaxWidth(titleWidth)
                        .height(BeamUi.space16)
                )
                ListSkeletonBlock(
                    modifier = Modifier
                        .fillMaxWidth(0.42f)
                        .height(BeamUi.space12)
                )
            }
            ListSkeletonBlock(
                modifier = Modifier
                    .width(BeamUi.minTouchTarget)
                    .height(BeamUi.minTouchTarget),
                radius = BeamRadius.pill
            )
        }
        if (!isLastInGroup) {
            HorizontalDivider(
                modifier = Modifier.padding(
                    start = BeamUi.space20 + 36.dp + BeamUi.space8
                ),
                color = palette.divider
            )
        }
    }
}
