package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubShortcutItem
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubShortcutKind
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubShortcutTarget
import com.rafaelpaula.beamdocs.documents.ui.list.folders.presentation

private const val SHORTCUTS_PER_LINE = 2

/**
 * Stack at large font scales so long localized labels retain the available width.
 * Labels can grow vertically instead of being truncated.
 */
private const val SINGLE_COLUMN_FONT_SCALE = 1.5f

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FolderHubShortcutRow(
    shortcuts: List<FolderHubShortcutItem>,
    onShortcutClick: (FolderHubShortcutTarget) -> Unit
) {
    val shortcutsPerLine = if (LocalDensity.current.fontScale >= SINGLE_COLUMN_FONT_SCALE) {
        1
    } else {
        SHORTCUTS_PER_LINE
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8),
        maxItemsInEachRow = shortcutsPerLine
    ) {
        shortcuts.forEach { shortcut ->
            FolderHubShortcutTile(
                shortcut = shortcut,
                onClick = { onShortcutClick(shortcut.target) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun FolderHubShortcutTile(
    shortcut: FolderHubShortcutItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val label = stringResource(shortcut.labelRes())
    val presentation = shortcut.presentation()
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = BeamUi.minTouchTarget)
            .semantics(mergeDescendants = true) {
                contentDescription = "$label, ${presentation.semanticCount}"
            },
        color = palette.surfaceMuted,
        contentColor = palette.textSub,
        shape = RoundedCornerShape(BeamRadius.lg)
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = BeamUi.space12, vertical = BeamUi.space12)
                .clearAndSetSemantics {},
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = shortcut.icon(),
                contentDescription = null,
                tint = palette.iconSecondary,
                modifier = Modifier
                    .size(BeamUi.iconSm)
                    .clearAndSetSemantics {}
            )
            Spacer(Modifier.width(BeamUi.space8))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Text(
                    text = label,
                    style = BeamType.buttonLabel,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Text(
                    text = presentation.visibleCount.toString(),
                    style = BeamType.cardMeta,
                    color = palette.textSub
                )
            }
        }
    }
}

private fun FolderHubShortcutItem.labelRes(): Int =
    when (kind) {
        FolderHubShortcutKind.UNFILED -> R.string.folders_shortcut_unfiled_title
        FolderHubShortcutKind.REMINDERS -> R.string.folders_shortcut_reminders_title
    }

private fun FolderHubShortcutItem.icon(): ImageVector =
    when (kind) {
        FolderHubShortcutKind.UNFILED -> BeamIcons.Archive
        FolderHubShortcutKind.REMINDERS -> BeamIcons.Reminder
    }
