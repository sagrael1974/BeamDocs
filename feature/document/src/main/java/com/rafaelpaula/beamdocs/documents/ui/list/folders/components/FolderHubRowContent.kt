package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubItemUiModel

@Composable
internal fun FolderHubRowContent(
    state: FolderHubRowContentState,
    onOptionsClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.folderHubRowMinHeight),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = BeamUi.space20,
                    top = BeamUi.space8,
                    end = BeamUi.space20,
                    bottom = BeamUi.space8
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FolderHubFolderIcon(
                isSystemFolder = state.isSystemFolder,
                modifier = Modifier.clearAndSetSemantics {}
            )
            Spacer(Modifier.width(BeamUi.space8))
            FolderHubRowLabels(
                state = state,
                modifier = Modifier.weight(1f)
            )
            if (!state.isSystemFolder) {
                Spacer(Modifier.width(BeamUi.space4))
                FolderHubRowOptionsButton(onOptionsClick = onOptionsClick)
            }
        }
    }
}

/** Name, inbox label and meta line of a folder row. */
@Composable
private fun FolderHubRowLabels(
    state: FolderHubRowContentState,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val folderAccentContent = palette.iconSecondary
    // Opaque token, never alpha over `onSurfaceVariant`: that pushed the meta line
    // below 4.5:1. Only counted folders reach this colour — see the subtitle below.
    val folderMetaColor = palette.textSub
    Column(modifier = modifier) {
        if (state.isSystemFolder) {
            Text(
                text = stringResource(R.string.folders_inbox_label),
                style = BeamType.caption,
                fontWeight = FontWeight.Bold,
                color = folderAccentContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(BeamUi.space4))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = state.item.name,
                style = BeamType.cardTitle,
                fontWeight = FontWeight.SemiBold,
                color = if (state.isSystemFolder) {
                    folderAccentContent
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (state.isPinned && state.showPinnedIndicator) {
                Spacer(Modifier.width(BeamUi.space8))
                FolderPinnedIndicator(
                    modifier = Modifier.clearAndSetSemantics {}
                )
            }
        }
        // Every custom folder shows its count, `0 Dokumente` included, so all
        // rows carry the same two lines and the list never reads as ragged.
        val subtitle = if (state.isSystemFolder) {
            stringResource(R.string.folders_unfiled_subtitle)
        } else {
            state.metaLabel
        }
        Spacer(Modifier.height(BeamUi.space8))
        Text(
            text = subtitle,
            style = BeamType.cardMeta,
            color = if (state.isSystemFolder) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                folderMetaColor
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Trailing slot of a folder row: the options button, the row's only way to the folder options. */
@Composable
private fun FolderHubRowOptionsButton(onOptionsClick: () -> Unit) {
    val folderOptionsLabel = stringResource(R.string.cd_folder_options)
    Box(
        modifier = Modifier.width(BeamUi.minTouchTarget),
        contentAlignment = Alignment.Center
    ) {
        IconButton(
            onClick = onOptionsClick,
            modifier = Modifier
                .size(BeamUi.minTouchTarget)
                .semantics {
                    role = Role.Button
                    contentDescription = folderOptionsLabel
                }
        ) {
            Icon(
                imageVector = BeamIcons.MoreVertical,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(BeamUi.iconMd)
            )
        }
    }
}

internal data class FolderHubRowContentState(
    val item: FolderHubItemUiModel,
    val isSystemFolder: Boolean,
    val isPinned: Boolean,
    val showPinnedIndicator: Boolean,
    val metaLabel: String
)
