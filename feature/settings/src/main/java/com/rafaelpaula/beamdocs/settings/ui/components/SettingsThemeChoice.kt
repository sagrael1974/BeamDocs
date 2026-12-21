package com.rafaelpaula.beamdocs.settings.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSegmentOption
import com.rafaelpaula.beamdocs.core.ui.components.BeamSegmentWidths
import com.rafaelpaula.beamdocs.core.ui.components.BeamSegmentedSwitch
import com.rafaelpaula.beamdocs.core.ui.components.beamSegmentLabelsFit
import com.rafaelpaula.beamdocs.core.ui.components.rememberBeamSegmentLabelWidths
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.GroupedRowLeadingIcon
import com.rafaelpaula.beamdocs.settings.ui.GroupedRowPadding
import com.rafaelpaula.beamdocs.settings.ui.GroupedRowTitle
import com.rafaelpaula.beamdocs.settings.ui.groupedRowShowsIcon
import com.rafaelpaula.beamdocs.settings.ui.settingsPalette

/** Test tags of the theme choice on the Opcje root (M1). */
internal object SettingsThemeChoiceTags {
    /** The group in its switch form. */
    const val Switch = "settingsThemeSwitch"

    /** The group in its radio-row form (the labels do not fit the switch). */
    const val RadioRows = "settingsThemeRadioRows"

    fun option(mode: ThemeMode): String = "settingsThemeOption_${mode.name}"
}

private val ThemeModes = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK)

private val ThemeMode.labelRes: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.theme_system
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
    }

/**
 * The "Motyw" row of "Wygląd": the title line of a grouped row, then the three modes across the
 * card's content width. A three-part switch with segments as wide as their labels; three radio rows
 * when one label would not fit its segment on one line. The row itself is not a target; one tap on
 * an option calls [onThemeChanged] with that mode. Stateless: [themeMode] is the stored mode.
 *
 * The visible title is hidden from accessibility and the group carries its name, so a screen reader
 * hears "Motyw" once, on the group of the three options.
 */
@Composable
internal fun SettingsThemeChoiceRow(
    themeMode: ThemeMode,
    onThemeChanged: (ThemeMode) -> Unit
) {
    val title = stringResource(R.string.theme)
    val labels = ThemeModes.map { stringResource(it.labelRes) }
    val labelWidths = rememberBeamSegmentLabelWidths(labels)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(GroupedRowPadding)
    ) {
        ThemeChoiceTitleLine(title)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val group = Modifier.semantics { contentDescription = title }
            if (beamSegmentLabelsFit(labelWidths, maxWidth, BeamSegmentWidths.Proportional)) {
                BeamSegmentedSwitch(
                    options = ThemeModes.mapIndexed { index, mode ->
                        BeamSegmentOption(
                            label = labels[index],
                            selected = mode == themeMode,
                            modifier = Modifier.testTag(SettingsThemeChoiceTags.option(mode))
                        )
                    },
                    enabled = true,
                    onSelect = { index -> onThemeChanged(ThemeModes[index]) },
                    modifier = Modifier
                        .padding(top = BeamUi.space8)
                        .then(group)
                        .testTag(SettingsThemeChoiceTags.Switch),
                    widths = BeamSegmentWidths.Proportional,
                    trackColor = BeamSurface.groupTrack
                )
            } else {
                ThemeRadioRows(
                    labels = labels,
                    themeMode = themeMode,
                    onThemeChanged = onThemeChanged,
                    modifier = group.testTag(SettingsThemeChoiceTags.RadioRows)
                )
            }
        }
    }
}

/** The icon disc and the title as a grouped row draws them; the icon goes by the row's own rule. */
@Composable
private fun ThemeChoiceTitleLine(title: String) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val showIcon = groupedRowShowsIcon(
            BeamUi.adaptivePolicyFor(width = maxWidth, fontScale = LocalDensity.current.fontScale)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.settingsGroupedRowMinHeight - BeamUi.space16)
                .clearAndSetSemantics {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.settingsGroupedRowGap)
        ) {
            if (showIcon) {
                GroupedRowLeadingIcon(icon = BeamIcons.Theme)
            }
            GroupedRowTitle(title = title, maxLines = 3, modifier = Modifier.weight(1f))
        }
    }
}

/** The large-text form: one full-width radio row per mode, labels wrapping by whole words. */
@Composable
private fun ThemeRadioRows(
    labels: List<String>,
    themeMode: ThemeMode,
    onThemeChanged: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth().selectableGroup()) {
        ThemeModes.forEachIndexed { index, mode ->
            val selected = mode == themeMode
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.minTouchTarget)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onThemeChanged(mode) })
                    .testTag(SettingsThemeChoiceTags.option(mode)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                RadioButton(selected = selected, onClick = null)
                Text(
                    text = labels[index],
                    style = MaterialTheme.typography.bodyLarge,
                    color = settingsPalette().text,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
