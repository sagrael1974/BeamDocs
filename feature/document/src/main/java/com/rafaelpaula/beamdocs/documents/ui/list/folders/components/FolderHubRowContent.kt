package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubItemUiModel

private const val FolderRowOptionsVisibleAlpha = 0.25f

@Composable
private fun FolderSelectionIndicator(
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val containerColor by animateColorAsState(
        targetValue = if (selected) palette.primary else Color.Transparent,
        animationSpec = BeamMotion.fast(),
        label = "folder_selection_indicator_container"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) palette.primary else palette.borderSoft,
        animationSpec = BeamMotion.fast(),
        label = "folder_selection_indicator_border"
    )
    Surface(
        modifier = modifier.size(24.dp),
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = RoundedCornerShape(BeamRadius.pill),
        border = BorderStroke(BeamUi.borderHairline, borderColor)
    ) {
        if (selected) {
            Icon(
                imageVector = BeamIcons.Check,
                contentDescription = null,
                modifier = Modifier
                    .padding(BeamUi.space4)
                    .clearAndSetSemantics {}
            )
        }
    }
}

@Composable
internal fun FolderHubRowContent(
    state: FolderHubRowContentState,
    onOptionsClick: () -> Unit
) {
    val trailingRevealReserve = if (state.isSystemFolder) {
        0.dp
    } else {
        BeamUi.folderRevealWidth * state.revealProgress
    }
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
                    end = BeamUi.space20 + trailingRevealReserve,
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
                FolderHubRowTrailingAction(
                    selected = state.selected,
                    optionsAlpha = state.optionsAlpha,
                    onOptionsClick = onOptionsClick
                )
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
        // An empty folder shows no meta line: `Leer` / `Pusty` repeated down the
        // list carries no information at list scale. The state stays available
        // non-visually through the row's content description, which still spells
        // out `metaLabel`. The line is reserved rather than dropped, because a
        // row that loses it becomes shorter than its counted neighbours and the
        // list reads as ragged.
        val subtitle = when {
            state.isSystemFolder -> stringResource(R.string.folders_unfiled_subtitle)
            state.item.documentCount > 0 -> state.metaLabel
            else -> null
        }
        Spacer(Modifier.height(BeamUi.space8))
        Text(
            text = subtitle.orEmpty(),
            style = BeamType.cardMeta,
            color = if (state.isSystemFolder) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                folderMetaColor
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (subtitle == null) {
                Modifier.clearAndSetSemantics {}
            } else {
                Modifier
            }
        )
    }
}

/**
 * Trailing slot of a folder row: the selection tick while selecting, otherwise
 * the options button, which fades out as the swipe reveal takes its place.
 */
@Composable
private fun FolderHubRowTrailingAction(
    selected: Boolean,
    optionsAlpha: Float,
    onOptionsClick: () -> Unit
) {
    val folderOptionsLabel = stringResource(R.string.cd_folder_options)
    val optionsEnabled = optionsAlpha > FolderRowOptionsVisibleAlpha
    Box(
        modifier = Modifier.width(BeamUi.minTouchTarget),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            FolderSelectionIndicator(
                selected = true,
                modifier = Modifier.clearAndSetSemantics {}
            )
        } else {
            val optionsSemanticsModifier = if (optionsEnabled) {
                Modifier.semantics {
                    role = Role.Button
                    contentDescription = folderOptionsLabel
                }
            } else {
                Modifier.clearAndSetSemantics {}
            }
            IconButton(
                onClick = onOptionsClick,
                enabled = optionsEnabled,
                modifier = Modifier
                    .size(BeamUi.minTouchTarget)
                    .graphicsLayer { alpha = optionsAlpha }
                    .then(optionsSemanticsModifier)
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
}

internal data class FolderHubRowContentState(
    val item: FolderHubItemUiModel,
    val isSystemFolder: Boolean,
    val isPinned: Boolean,
    val showPinnedIndicator: Boolean,
    val metaLabel: String,
    val selected: Boolean,
    val revealProgress: Float,
    val optionsAlpha: Float
)
