package com.rafaelpaula.beamdocs.settings.ui.content

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.GroupedRowTrailing
import com.rafaelpaula.beamdocs.settings.ui.GroupedSettingsRow
import com.rafaelpaula.beamdocs.settings.ui.groupedRowWidthFor
import com.rafaelpaula.beamdocs.settings.ui.settingsPalette

// The backup card's inner panel and its folder row (Options in B, B1), split out of BackupSectionComponents.kt.
/**
 * The save folder: its name and a tonal action at the end. The action owns the tap; when the panel
 * row has no room for it the shared row puts it under the name.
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
            besideFrom = folderRowBesideFrom(title, subtitle, actionLabel)
        ),
        last = true,
        iconDiscColor = BeamSurface.groupContainer
    )
}

/**
 * The row width from which the folder action fits beside the name: the action at its label's width
 * and the longest word of the name and of the folder line kept whole, measured in the current language
 * and font scale (B1: the Polish name fits beside the action at 412 dp, the German one does not).
 */
@Composable
private fun folderRowBesideFrom(title: String, subtitle: String, actionLabel: String): Dp {
    val measurer = rememberTextMeasurer()
    val titleStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
    val subtitleStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium)
    val actionStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
    return with(LocalDensity.current) {
        fun longestWord(text: String, style: TextStyle) =
            text.split(' ').maxOf { measurer.measure(it, style, softWrap = false).size.width }.toDp()
        val word = maxOf(longestWord(title, titleStyle), longestWord(subtitle, subtitleStyle))
        val label = measurer.measure(actionLabel, actionStyle, softWrap = false).size.width.toDp()
        val padding = ButtonDefaults.ContentPadding
        val action = label + padding.calculateLeftPadding(LayoutDirection.Ltr) + padding.calculateRightPadding(LayoutDirection.Ltr)
        groupedRowWidthFor(labelsWidth = word, trailingWidth = maxOf(action, ButtonDefaults.MinWidth))
    }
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
