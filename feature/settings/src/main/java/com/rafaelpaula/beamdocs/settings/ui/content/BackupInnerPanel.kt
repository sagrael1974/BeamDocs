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
        forceExpandedText = largeFontScale(),
        last = true,
        iconDiscColor = BeamSurface.groupContainer
    )
}

/**
 * The row width from which the folder action fits beside the name: the action at its label's width,
 * the name on ONE line and the longest word of the folder line kept whole, measured in the current
 * language and font scale (B1, B3: Polish beside at 412 dp, under at 360 dp; German under at both).
 */
@Composable
private fun folderRowBesideFrom(title: String, subtitle: String, actionLabel: String): Dp {
    val actionStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
    val label = measuredTextWidth(actionLabel, actionStyle)
    val padding = ButtonDefaults.ContentPadding
    val action = label + padding.calculateLeftPadding(LayoutDirection.Ltr) + padding.calculateRightPadding(LayoutDirection.Ltr)
    return groupedRowWidthFor(
        labelsWidth = labelsWidthFor(title, subtitle, wholeTitle = true),
        trailingWidth = maxOf(action, ButtonDefaults.MinWidth)
    )
}

/**
 * The row width from which a switch row without an icon keeps its labels beside the switch: the
 * longest word of the title and of the status kept whole (B3). Below it the switch goes under them.
 */
@Composable
internal fun switchRowBesideFrom(title: String, subtitle: String): Dp = groupedRowWidthFor(
    labelsWidth = labelsWidthFor(title, subtitle, wholeTitle = false),
    trailingWidth = BeamUi.settingsSwitchWidth,
    leadingIcon = false
)

/** At large text (130 % and up) a trailing control always goes under the labels (B1-AC6). */
@Composable
internal fun largeFontScale(): Boolean =
    BeamUi.adaptivePolicyFor(width = Dp.Infinity, fontScale = LocalDensity.current.fontScale).isLargeFontScale

/** The width the grouped row's labels need: the title whole or its longest word, and the subtitle's longest word. */
@Composable
private fun labelsWidthFor(title: String, subtitle: String, wholeTitle: Boolean): Dp {
    val titleStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
    val subtitleStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium)
    val measurer = rememberTextMeasurer()
    return with(LocalDensity.current) {
        fun width(text: String, style: TextStyle) = measurer.measure(text, style, softWrap = false).size.width.toDp()
        fun longestWord(text: String, style: TextStyle) = text.split(' ').maxOf { width(it, style) }
        val titleWidth = if (wholeTitle) width(title, titleStyle) else longestWord(title, titleStyle)
        maxOf(titleWidth, longestWord(subtitle, subtitleStyle))
    }
}

@Composable
private fun measuredTextWidth(text: String, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    return with(LocalDensity.current) { measurer.measure(text, style, softWrap = false).size.width.toDp() }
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
