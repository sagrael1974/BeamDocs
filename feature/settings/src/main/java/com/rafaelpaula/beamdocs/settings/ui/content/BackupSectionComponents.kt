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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.components.BeamSwitch
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.GroupedRowTrailing
import com.rafaelpaula.beamdocs.settings.ui.GroupedSettingsRow
import com.rafaelpaula.beamdocs.settings.ui.SettingsPalette
import com.rafaelpaula.beamdocs.settings.ui.SettingsSectionCard
import com.rafaelpaula.beamdocs.settings.ui.components.SettingsDisclosureToggle
import com.rafaelpaula.beamdocs.settings.ui.settingsPalette

/** A section whose rows can be hidden under its title. The explanation stays visible either way. */
internal data class BackupSectionDisclosure(
    val expanded: Boolean,
    val onToggle: () -> Unit
)

/**
 * One backup section on its own card: a heading with its optional rank marker, an explanation, and
 * the rows. The card is the shared Settings group card (Options in B, B1).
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
    SettingsSectionCard {
        BackupSettingsSectionBody(title, description, recommended, sectionLabel, disclosure, palette, content)
    }
}

@Composable
private fun BackupSettingsSectionBody(
    title: String,
    description: String,
    recommended: String?,
    sectionLabel: String?,
    disclosure: BackupSectionDisclosure?,
    palette: SettingsPalette,
    content: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(vertical = BeamUi.space12)) {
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
        style = BeamType.sectionHeader,
        color = palette.text,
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
    Surface(
        shape = RoundedCornerShape(BeamRadius.compactAction),
        color = palette.primaryCont,
        contentColor = palette.onPrimaryCont
    ) {
        Text(
            text = recommended,
            modifier = Modifier.padding(horizontal = BeamUi.space10, vertical = BeamUi.space4),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            textAlign = TextAlign.Center
        )
    }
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
            color = palette.textMuted
            // No line limit: a status sentence is never cut (B1-AC6: the lost-folder status needs five lines at 200 %).
        )
    }
}

/** Filled for the one action the screen recommends, tonal for its pair, outlined for the PDF files. */
internal enum class BackupButtonKind { Filled, Tonal, Outlined }

@Composable
internal fun BackupActionButton(
    label: String,
    icon: ImageVector?,
    kind: BackupButtonKind,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = BeamUi.buttonHeight)
        .padding(horizontal = BeamUi.space20)
    val content: @Composable RowScope.() -> Unit = {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null)
        }
        Text(
            text = label,
            maxLines = 3,
            overflow = TextOverflow.Clip,
            textAlign = TextAlign.Center
        )
    }
    when (kind) {
        BackupButtonKind.Filled -> Button(onClick = onClick, enabled = enabled, modifier = modifier, content = content)
        BackupButtonKind.Tonal -> FilledTonalButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            colors = backupTonalColors(),
            content = content
        )
        BackupButtonKind.Outlined -> OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier, content = content)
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
    GroupedSettingsRow(
        icon = null,
        title = title,
        subtitle = subtitle,
        // The subtitle is a status sentence, not a hint: at 200 % the lost-folder status needs four
        // lines in every language but English, and the default three would end it in an ellipsis.
        forceExpandedText = true,
        trailing = GroupedRowTrailing(
            content = {
                BeamSwitch(
                    checked = checked,
                    onCheckedChange = onCheckedChange
                )
            }
        ),
        onClick = onClick
    )
}

/**
 * The save folder: its name and a tonal action at the end. The action owns the tap; when the row
 * has no room for it (narrow width, large text) the shared row puts it under the name.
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
            atEnd = true
        ),
        last = true,
        iconDiscColor = BeamSurface.groupContainer
    )
}

/** The inner panel of the backup card: the save folder, its note and the last backup. */
@Composable
internal fun BackupInnerPanel(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space20),
        shape = RoundedCornerShape(BeamRadius.xl),
        color = BeamSurface.groupInset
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

@Composable
private fun backupTonalColors() = settingsPalette().let { palette ->
    ButtonDefaults.filledTonalButtonColors(
        containerColor = palette.primaryCont,
        contentColor = palette.onPrimaryCont
    )
}
