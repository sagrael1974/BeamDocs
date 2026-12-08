package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
import com.rafaelpaula.beamdocs.core.ui.components.BeamSubsectionHeader
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FolderHubLibraryHeader(
    titleRes: Int,
    activeFilterCount: Int,
    onResetFilters: () -> Unit,
    onCreateFolderClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = BeamUi.space4)) {
        if (titleRes != R.string.folders_your_folders_section) {
            BeamSectionHeader(
                title = stringResource(titleRes),
                modifier = Modifier.semantics { heading() }
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            TextButton(
                onClick = onCreateFolderClick,
                modifier = Modifier.heightIn(min = BeamUi.minTouchTarget),
                colors = ButtonDefaults.textButtonColors(contentColor = BeamColors.current.primaryLabel),
                contentPadding = PaddingValues(horizontal = BeamUi.space8)
            ) {
                Icon(
                    imageVector = BeamIcons.Add,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
                Text(
                    text = stringResource(R.string.new_folder_title),
                    style = BeamType.buttonLabel,
                    modifier = Modifier.padding(start = BeamUi.space8)
                )
            }
            if (activeFilterCount > 0) {
                TextButton(
                    onClick = onResetFilters,
                    modifier = Modifier.heightIn(min = BeamUi.minTouchTarget)
                ) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.folders_active_filters_status,
                            activeFilterCount,
                            activeFilterCount
                        ),
                        style = BeamType.caption,
                        color = BeamColors.current.textSub
                    )
                }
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
