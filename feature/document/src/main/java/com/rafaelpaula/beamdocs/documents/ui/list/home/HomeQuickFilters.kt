package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.HomeViewCounts
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter

private sealed interface HomeChipData {
    val label: String

    data class QuickFilterChip(
        override val label: String,
        val filter: QuickFilter?
    ) : HomeChipData

    data class FolderChip(
        override val label: String,
        val folder: FolderItem
    ) : HomeChipData

    data class ActionChip(
        override val label: String,
        val action: HomeChipAction
    ) : HomeChipData
}

private enum class HomeChipAction {
    Unfiled,
    NewFolder
}

@Composable
internal fun HomeQuickFilters(
    counts: HomeViewCounts,
    activeFilter: QuickFilter?,
    onFilterSelected: (QuickFilter?) -> Unit,
    folders: List<FolderItem> = emptyList(),
    unfiledCount: Int = 0,
    onUnfiledClick: (() -> Unit)? = null,
    onFolderClick: ((FolderItem) -> Unit)? = null,
    onNewFolderClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = BeamUi.compactPadding)
) {
    val chips = buildList {
        add(HomeChipData.QuickFilterChip(stringResource(R.string.all_documents), null))
        if (counts.toSign > 0) {
            add(HomeChipData.QuickFilterChip(stringResource(R.string.pending_signature_filter), QuickFilter.ToSign))
        }
        if (unfiledCount > 0 && onUnfiledClick != null) {
            add(HomeChipData.ActionChip(stringResource(R.string.unfiled_documents), HomeChipAction.Unfiled))
        }
        folders.forEach { folder ->
            add(HomeChipData.FolderChip(folder.name, folder))
        }
        if (onNewFolderClick != null) {
            add(HomeChipData.ActionChip(stringResource(R.string.add_folder_chip), HomeChipAction.NewFolder))
        }
    }

    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        contentPadding = contentPadding
    ) {
        items(chips) { item ->
            val isSelected = item is HomeChipData.QuickFilterChip && activeFilter == item.filter
            HomeNavChip(
                label = item.label,
                selected = isSelected,
                onClick = {
                    when (item) {
                        is HomeChipData.QuickFilterChip -> onFilterSelected(item.filter)
                        is HomeChipData.FolderChip -> onFolderClick?.invoke(item.folder)
                        is HomeChipData.ActionChip -> when (item.action) {
                            HomeChipAction.Unfiled -> onUnfiledClick?.invoke()
                            HomeChipAction.NewFolder -> onNewFolderClick?.invoke()
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun HomeNavChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    val containerColor = if (selected) {
        palette.primaryCont
    } else {
        BeamSurface.surfaceRaised
    }
    val contentColor = if (selected) {
        selectedContentColor(palette)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = if (selected) {
        palette.primary.copy(alpha = 0.32f)
    } else {
        BeamSurface.borderSubtle
    }

    Box(
        modifier = Modifier.height(BeamUi.minTouchTarget),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .height(BeamUi.chipHeight)
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(BeamRadius.pill),
            color = containerColor,
            contentColor = contentColor,
            border = BorderStroke(BeamUi.borderThin, borderColor)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = BeamUi.space12),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = BeamType.buttonLabel,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun selectedContentColor(palette: BeamPalette) =
    if (palette.isDark) palette.onPrimaryCont else palette.primaryPressed
