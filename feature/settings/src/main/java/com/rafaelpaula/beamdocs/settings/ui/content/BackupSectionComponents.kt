package com.rafaelpaula.beamdocs.settings.ui.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.GroupedRowTrailing
import com.rafaelpaula.beamdocs.settings.ui.GroupedSettingsRow
import com.rafaelpaula.beamdocs.settings.ui.SettingsPalette
import com.rafaelpaula.beamdocs.settings.ui.components.SettingsDisclosureToggle
import com.rafaelpaula.beamdocs.settings.ui.settingsPalette

/** A section whose rows can be hidden under its title. The explanation stays visible either way. */
internal data class BackupSectionDisclosure(
    val expanded: Boolean,
    val onToggle: () -> Unit
)

/**
 * One backup section: a heading with its optional rank marker, an explanation, and the rows.
 *
 * At large font scales the recommended marker stacks under the title instead of competing with it
 * for the same line, because neither the Polish nor the German marker fits beside a wrapped title.
 * With a [disclosure] the title itself becomes the toggle; what the rows show in each state is the
 * caller's decision.
 */
@Composable
internal fun BackupSettingsSection(
    title: String,
    description: String,
    recommended: String? = null,
    sectionLabel: String? = null,
    disclosure: BackupSectionDisclosure? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = settingsPalette()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val adaptivePolicy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        val stackRecommended = recommended != null && adaptivePolicy.useLargeTextRows
        Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space10)) {
            if (sectionLabel != null) {
                BackupSectionLabel(label = sectionLabel, palette = palette)
            }
            if (disclosure != null) {
                SettingsDisclosureToggle(
                    expanded = disclosure.expanded,
                    onToggle = disclosure.onToggle,
                    // The toggle insets its label by space4, so the title lines up with the rows.
                    modifier = Modifier.padding(horizontal = BeamUi.space16)
                ) {
                    BackupSectionTitle(title = title, palette = palette, modifier = Modifier.weight(1f))
                }
            } else if (stackRecommended) {
                Column(
                    modifier = Modifier.padding(horizontal = BeamUi.space20),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                ) {
                    BackupSectionTitle(title = title, palette = palette)
                    BackupSectionRecommended(recommended = recommended, palette = palette)
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = BeamUi.space20),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
                ) {
                    BackupSectionTitle(
                        title = title,
                        palette = palette,
                        modifier = Modifier.weight(1f)
                    )
                    if (recommended != null) {
                        BackupSectionRecommended(recommended = recommended, palette = palette)
                    }
                }
            }
            Text(
                text = description,
                modifier = Modifier.padding(horizontal = BeamUi.space20),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space8),
                content = content
            )
        }
    }
}

@Composable
private fun BackupSectionTitle(
    title: String,
    palette: SettingsPalette,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        modifier = modifier,
        style = MaterialTheme.typography.titleSmall,
        color = palette.textSub,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun BackupSectionLabel(
    label: String,
    palette: SettingsPalette
) {
    Text(
        text = label,
        modifier = Modifier.padding(horizontal = BeamUi.space20),
        style = MaterialTheme.typography.labelMedium,
        color = palette.textTertiary,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Clip
    )
}

@Composable
private fun BackupSectionRecommended(
    recommended: String,
    palette: SettingsPalette
) {
    Text(
        text = recommended,
        style = MaterialTheme.typography.labelMedium,
        color = palette.primaryLabel,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        textAlign = TextAlign.End
    )
}

/** A read-only line: what the last run of this flow did. Never a control, so never clickable. */
@Composable
internal fun BackupStatusRow(
    title: String,
    subtitle: String
) {
    val palette = settingsPalette()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space20, vertical = BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Clip
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textMuted,
            maxLines = 4,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
internal fun BackupActionButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean = true,
    outlined: Boolean = false,
    onClick: () -> Unit
) {
    val modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = BeamUi.buttonHeight)
        .padding(horizontal = BeamUi.space20)
    val content: @Composable RowScope.() -> Unit = {
        Icon(imageVector = icon, contentDescription = null)
        Text(
            text = label,
            maxLines = 3,
            overflow = TextOverflow.Clip,
            textAlign = TextAlign.Center
        )
    }
    if (outlined) {
        OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier, content = content)
    } else {
        Button(onClick = onClick, enabled = enabled, modifier = modifier, content = content)
    }
}

@Composable
internal fun BackupToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    val palette = settingsPalette()
    GroupedSettingsRow(
        icon = null,
        title = title,
        subtitle = subtitle,
        // The subtitle is a status sentence, not a hint: at 200 % the lost-folder status needs four
        // lines in every language but English, and the default three would end it in an ellipsis.
        forceExpandedText = true,
        trailing = GroupedRowTrailing(
            content = {
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onPrimary,
                        checkedTrackColor = palette.primary,
                        uncheckedThumbColor = palette.textMuted,
                        uncheckedTrackColor = palette.surfaceVar,
                        uncheckedBorderColor = palette.borderSoft
                    )
                )
            }
        ),
        onClick = onClick
    )
}

@Composable
internal fun BackupFolderRow(
    title: String,
    subtitle: String,
    actionLabel: String,
    last: Boolean = false,
    onClick: () -> Unit
) {
    val palette = settingsPalette()
    GroupedSettingsRow(
        icon = null,
        title = title,
        subtitle = subtitle,
        trailing = GroupedRowTrailing(
            content = {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primaryLabel,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        ),
        last = last,
        onClick = onClick
    )
}
