package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubShortcutItem
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubShortcutKind
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubShortcutTarget

@Composable
internal fun FolderHubShortcutRow(
    shortcuts: List<FolderHubShortcutItem>,
    onShortcutClick: (FolderHubShortcutTarget) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalAlignment = Alignment.CenterVertically
    ) {
        shortcuts.forEach { shortcut ->
            FolderHubShortcutPill(
                shortcut = shortcut,
                onClick = { onShortcutClick(shortcut.target) },
                modifier = Modifier.widthIn(min = 132.dp, max = 172.dp)
            )
        }
    }
}

@Composable
private fun FolderHubShortcutPill(
    shortcut: FolderHubShortcutItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val label = stringResource(shortcut.labelRes())
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = BeamUi.minTouchTarget),
        color = palette.surface,
        contentColor = palette.textSub,
        shape = RoundedCornerShape(BeamRadius.pill),
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = BeamUi.space16, vertical = BeamUi.space8),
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
                style = BeamType.buttonLabel,
                fontWeight = FontWeight.SemiBold,
                color = palette.textSub,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 168.dp)
            )
            Spacer(Modifier.width(BeamUi.space8))
            FolderHubShortcutCountBadge(count = shortcut.count)
            if (shortcut.kind == FolderHubShortcutKind.REMINDERS) {
                Spacer(Modifier.width(BeamUi.space8))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(RoundedCornerShape(BeamRadius.pill))
                        .background(palette.warning)
                        .clearAndSetSemantics {}
                )
            }
        }
    }
}

@Composable
private fun FolderHubShortcutCountBadge(count: Int) {
    val palette = BeamColors.current
    Surface(
        color = palette.surfaceMuted,
        contentColor = palette.textSub,
        shape = RoundedCornerShape(BeamRadius.pill),
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
    ) {
        Text(
            text = count.coerceAtMost(99).toString(),
            style = BeamType.caption,
            fontWeight = FontWeight.SemiBold,
            color = palette.textSub,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .widthIn(min = 22.dp)
                .padding(horizontal = BeamUi.space4, vertical = 2.dp)
        )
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
