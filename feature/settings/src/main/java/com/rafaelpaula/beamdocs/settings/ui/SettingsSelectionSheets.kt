package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheet
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BackgroundDark
import com.rafaelpaula.beamdocs.core.ui.theme.BackgroundLight
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.PrimaryDark
import com.rafaelpaula.beamdocs.core.ui.theme.PrimaryLight
import com.rafaelpaula.beamdocs.core.ui.theme.SurfaceAltDark
import com.rafaelpaula.beamdocs.core.ui.theme.SurfaceMutedLight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LanguageSelectionSheet(
    currentLanguage: String,
    onLanguageSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BeamBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = BeamUi.sheetMaxHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = BeamUi.sheetHorizontalPadding, vertical = BeamUi.sheetVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            Text(
                text = stringResource(R.string.choose_language),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = BeamUi.space8)
            )
            LanguageOption(stringResource(R.string.language_system), "system", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_en), "en", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_de), "de", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_pl), "pl", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_fr), "fr", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_es), "es", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_it), "it", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_pt), "pt", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_nl), "nl", currentLanguage, onLanguageSelected)

            Text(
                text = stringResource(R.string.language_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = BeamUi.space8, bottom = BeamUi.space20)
            )
        }
    }
}

@Composable
private fun LanguageOption(
    label: String,
    tag: String,
    currentTag: String,
    onSelected: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.inputHeight)
            .clickable { onSelected(tag) }
            .padding(horizontal = BeamUi.space4, vertical = BeamUi.space4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = tag == currentTag, onClick = { onSelected(tag) })
        Spacer(Modifier.width(BeamUi.space12))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ThemeSelectionSheet(
    currentTheme: ThemeMode,
    onThemeSelected: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    BeamBottomSheet(
        onDismissRequest = onDismiss
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = BeamUi.sheetHorizontalPadding, vertical = BeamUi.sheetVerticalPadding),
                verticalArrangement = Arrangement.spacedBy(BeamUi.sheetContentSpacing)
            ) {
                Text(
                    text = stringResource(R.string.choose_theme),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
                ) {
                    ThemePreviewCard(
                        mode = ThemeMode.SYSTEM,
                        selected = currentTheme == ThemeMode.SYSTEM,
                        title = stringResource(R.string.theme_system),
                        onClick = { onThemeSelected(ThemeMode.SYSTEM) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    ThemePreviewCard(
                        mode = ThemeMode.LIGHT,
                        selected = currentTheme == ThemeMode.LIGHT,
                        title = stringResource(R.string.theme_light),
                        onClick = { onThemeSelected(ThemeMode.LIGHT) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    ThemePreviewCard(
                        mode = ThemeMode.DARK,
                        selected = currentTheme == ThemeMode.DARK,
                        title = stringResource(R.string.theme_dark),
                        onClick = { onThemeSelected(ThemeMode.DARK) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(BeamUi.space20))
            }
        }
    }
}

@Composable
private fun ThemePreviewCard(
    mode: ThemeMode,
    selected: Boolean,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // preview-only: this miniature intentionally uses local geometry to render
    // a stable theme sample, not a reusable app surface.
    val palette = settingsPalette()
    val previewBackground = when (mode) {
        ThemeMode.DARK -> BackgroundDark
        ThemeMode.LIGHT -> BackgroundLight
        ThemeMode.SYSTEM -> MaterialTheme.colorScheme.surfaceVariant
    }
    val previewAccent = when (mode) {
        ThemeMode.DARK -> PrimaryDark
        ThemeMode.LIGHT -> PrimaryLight
        ThemeMode.SYSTEM -> MaterialTheme.colorScheme.secondary
    }
    val previewMuted = when (mode) {
        ThemeMode.DARK -> SurfaceAltDark
        ThemeMode.LIGHT -> SurfaceMutedLight
        ThemeMode.SYSTEM -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    }

    Card(
        modifier = modifier
            .heightIn(min = BeamUi.settingsRowMinHeight)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            ),
        shape = RoundedCornerShape(BeamRadius.lg),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                palette.primaryCont
            } else {
                palette.surface
            }
        ),
        border = BorderStroke(
            width = if (selected) BeamUi.borderThin else BeamUi.borderHairline,
            color = if (selected) palette.primary.copy(alpha = 0.32f) else palette.borderSoft
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(BeamUi.space12),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .size(
                        width = BeamUi.settingsThemePreviewHeight,
                        height = BeamUi.settingsThemePreviewHeight
                    ),
                shape = RoundedCornerShape(BeamRadius.md),
                color = previewBackground,
                border = BorderStroke(BeamUi.borderHairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
            ) {
                Row(
                    modifier = Modifier.padding(BeamUi.settingsThemePreviewPadding),
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.settingsThemePreviewItemSpacing),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(BeamUi.settingsThemePreviewDotSize),
                        shape = CircleShape,
                        color = previewAccent
                    ) {}
                    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.settingsThemePreviewLineSpacing)) {
                        Surface(
                            modifier = Modifier.size(
                                width = BeamUi.settingsThemePreviewLineWidthLong,
                                height = BeamUi.settingsThemePreviewLineHeight
                            ),
                            shape = RoundedCornerShape(BeamRadius.pill),
                            color = previewAccent.copy(alpha = 0.55f)
                        ) {}
                        Surface(
                            modifier = Modifier.size(
                                width = BeamUi.settingsThemePreviewLineWidthShort,
                                height = BeamUi.settingsThemePreviewLineHeight
                            ),
                            shape = RoundedCornerShape(BeamRadius.pill),
                            color = previewMuted
                        ) {}
                    }
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            ThemeSelectionIndicator(selected = selected, palette = palette)
        }
    }
}

@Composable
private fun ThemeSelectionIndicator(
    selected: Boolean,
    palette: SettingsPalette
) {
    if (selected) {
        Surface(
            modifier = Modifier.size(BeamUi.space20),
            shape = CircleShape,
            color = palette.primaryCont,
            border = BorderStroke(BeamUi.borderThin, palette.primary.copy(alpha = 0.32f))
        ) {
            Icon(
                imageVector = BeamIcons.Check,
                contentDescription = null,
                tint = palette.onPrimaryCont,
                modifier = Modifier.padding(BeamUi.space4)
            )
        }
    } else {
        Surface(
            modifier = Modifier.size(BeamUi.space20),
            shape = CircleShape,
            color = palette.surface,
            border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
        ) {}
    }
}
