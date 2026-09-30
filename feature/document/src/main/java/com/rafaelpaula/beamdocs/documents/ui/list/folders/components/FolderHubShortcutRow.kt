package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import com.rafaelpaula.beamdocs.core.ui.components.BeamCountBadge
import com.rafaelpaula.beamdocs.core.ui.components.BeamCountBadgeVariant
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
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
    val shape = RoundedCornerShape(BeamRadius.lg)
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = BeamUi.minTouchTarget)
            .semantics(mergeDescendants = true) {
                contentDescription = "$label, ${presentation.semanticCount}"
            }
            .background(shortcutTileBrush(shortcut.kind), shape),
        color = Color.Transparent,
        contentColor = palette.textSub,
        shape = shape,
        border = BeamSurface.groupBorder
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
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = BeamType.buttonLabel,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Spacer(Modifier.width(BeamUi.space8))
            BeamCountBadge(
                count = presentation.visibleCount,
                variant = when (shortcut.kind) {
                    FolderHubShortcutKind.UNFILED -> BeamCountBadgeVariant.Secondary
                    FolderHubShortcutKind.REMINDERS -> BeamCountBadgeVariant.Primary
                }
            )
        }
    }
}

/**
 * A quiet tint that is strongest behind the icon and fades into the group
 * surface towards the trailing edge. The fill and the group outline carry the
 * separation from the canvas; the tint is only a finish. Unsortiert takes the
 * neutral blue-grey, Fristen the BeamDocs sage. Never amber: the tile exists
 * whenever reminders exist, and amber is reserved for a status that needs
 * attention.
 */
@Composable
private fun shortcutTileBrush(kind: FolderHubShortcutKind): Brush {
    val palette = BeamColors.current
    val tint = when (kind) {
        FolderHubShortcutKind.UNFILED -> palette.secondaryCont
        FolderHubShortcutKind.REMINDERS -> palette.primaryCont
    }
    val colors = listOf(tint, BeamSurface.groupContainer)
    return Brush.horizontalGradient(
        if (LocalLayoutDirection.current == LayoutDirection.Rtl) colors.reversed() else colors
    )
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
