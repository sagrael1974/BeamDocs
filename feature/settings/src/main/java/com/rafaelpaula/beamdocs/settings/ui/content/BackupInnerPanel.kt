package com.rafaelpaula.beamdocs.settings.ui.content

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.GroupedRowTrailing
import com.rafaelpaula.beamdocs.settings.ui.GroupedSettingsRow
import com.rafaelpaula.beamdocs.settings.ui.settingsPalette

// The backup card's inner panel and its folder row (Options in B, B1), split out of BackupSectionComponents.kt.
/**
 * The save folder: its name and a tonal action at the end. The action owns the tap; when the panel
 * row has no room for it (narrower than `settingsPanelRowBesideFrom` times the font scale) the shared
 * row puts it under the name.
 */
@Composable
internal fun BackupFolderRow(
    title: String,
    subtitle: String,
    actionLabel: String,
    onClick: () -> Unit
) {
    GroupedSettingsRow(
        icon = BeamIcons.Folder,
        title = title,
        subtitle = subtitle,
        trailing = GroupedRowTrailing(
            content = {
                FilledTonalButton(
                    onClick = onClick,
                    modifier = Modifier.heightIn(min = BeamUi.minTouchTarget),
                    colors = backupTonalColors()
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 3,
                        overflow = TextOverflow.Clip,
                        textAlign = TextAlign.Center
                    )
                }
            },
            atEnd = true,
            besideFrom = BeamUi.settingsPanelRowBesideFrom
        ),
        last = true,
        iconDiscColor = BeamSurface.groupContainer
    )
}

/**
 * The inner panel of the backup card: the save folder, its note and the last backup. Its fill is the
 * page role, as on the board: one step off the card in both modes, and the row discs on it take the card fill.
 */
@Composable
internal fun BackupInnerPanel(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space20),
        shape = RoundedCornerShape(BeamRadius.xl),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.padding(vertical = BeamUi.space4), content = content)
    }
}

@Composable
internal fun BackupPanelDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = BeamUi.space12),
        thickness = BeamUi.borderHairline,
        color = settingsPalette().borderSoft
    )
}
