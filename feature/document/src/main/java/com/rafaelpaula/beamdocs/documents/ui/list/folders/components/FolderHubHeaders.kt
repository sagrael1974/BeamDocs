package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSubsectionHeader
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubShowFilter
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderUiSort

@Composable
internal fun FolderHubLibraryHeader(
    titleRes: Int,
    activeFilterCount: Int,
    onResetFilters: () -> Unit,
    sort: FolderUiSort,
    showFilters: Set<FolderHubShowFilter>,
    showSort: Boolean,
    onSortChange: (FolderUiSort) -> Unit,
    onShowFilterChange: (FolderHubShowFilter) -> Unit,
    onCreateFolderClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = BeamUi.space4),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = BeamUi.minTouchTarget),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(titleRes),
                style = BeamType.cardTitle,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            if (activeFilterCount > 0) {
                TextButton(
                    onClick = onResetFilters,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.heightIn(min = 28.dp)
                ) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.folders_active_filters_status,
                            activeFilterCount,
                            activeFilterCount
                        ),
                        style = BeamType.caption,
                        color = BeamColors.current.textSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (showSort) {
            FolderHubFilterButton(
                sort = sort,
                showFilters = showFilters,
                onSortChange = onSortChange,
                onShowFilterChange = onShowFilterChange
            )
        }
        FolderHubAddFolderButton(onClick = onCreateFolderClick)
    }
}

@Composable
private fun FolderHubAddFolderButton(
    onClick: () -> Unit
) {
    FolderHubToolButton(
        icon = BeamIcons.Add,
        contentDescription = stringResource(R.string.cd_create_folder),
        onClick = onClick
    )
}

@Composable
private fun FolderHubToolButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    // Only the Surface carries semantics — describing the wrapper too made TalkBack
    // announce the control twice. The wrapper reserves the 48dp slot;
    // minimumInteractiveComponentSize keeps the touch target 48dp around the 40dp visual.
    Box(
        modifier = Modifier.size(BeamUi.minTouchTarget),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onClick,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(BeamUi.searchIconButtonVisualSize)
                .semantics {
                    this.contentDescription = contentDescription
                    role = Role.Button
                },
            color = palette.surface,
            contentColor = palette.textSub,
            shape = RoundedCornerShape(BeamRadius.lg),
            border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
            }
        }
    }
}

@Composable
internal fun FolderHubSectionHeader(
    title: String
) {
    Text(
        text = title,
        style = BeamType.cardTitle,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget)
            .semantics { heading() }
            .padding(top = BeamUi.space8, bottom = BeamUi.space12)
    )
}

@Composable
internal fun FolderHubRootGroupHeader(
    title: String,
    topPadding: Dp = BeamUi.space8
) {
    BeamSubsectionHeader(
        title = title,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget)
            .semantics { heading() }
            .padding(top = topPadding, bottom = BeamUi.space12)
    )
}
