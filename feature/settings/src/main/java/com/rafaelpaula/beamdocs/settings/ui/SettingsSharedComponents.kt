package com.rafaelpaula.beamdocs.settings.ui

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BackgroundDark
import com.rafaelpaula.beamdocs.core.ui.theme.BackgroundLight
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.PrimaryDark
import com.rafaelpaula.beamdocs.core.ui.theme.PrimaryLight
import com.rafaelpaula.beamdocs.core.ui.theme.SurfaceAltDark
import com.rafaelpaula.beamdocs.core.ui.theme.SurfaceMutedLight
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOptionsFactory
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.settings.ui.components.DeleteSignatureConfirmationDialog
import com.rafaelpaula.beamdocs.settings.ui.components.SignatureSourceSelectionSheet
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
@Composable
internal fun SettingsProCard(
    adaptivePolicy: BeamUi.AdaptivePolicy,
    onUpgradeClick: () -> Unit
) {
    val palette = settingsPalette()
    val stackCta = adaptivePolicy.isLargeFontScale ||
        adaptivePolicy.widthClass == BeamUi.WidthClass.Compact
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onUpgradeClick),
        shape = RoundedCornerShape(BeamRadius.lg),
        color = palette.surface,
        border = BorderStroke(BeamUi.borderThin, palette.proBorder)
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = BeamUi.settingsProCardPadding,
                vertical = BeamUi.space12
            ),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BeamUi.settingsProCardRowSpacing)
            ) {
                Surface(
                    modifier = Modifier.size(BeamUi.settingsProIconContainer),
                    shape = RoundedCornerShape(BeamUi.settingsProIconRadius),
                    color = palette.proCont
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = BeamIcons.Sparkle,
                            contentDescription = null,
                            tint = palette.onPro,
                            modifier = Modifier.size(BeamUi.iconLg)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                ) {
                    Text(
                        text = stringResource(R.string.premium_free),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.pro,
                        fontWeight = FontWeight.Bold,
                        maxLines = if (adaptivePolicy.allowFunctionalTextWrap) 2 else 1,
                        overflow = TextOverflow.Clip
                    )
                    Text(
                        text = stringResource(R.string.upgrade_to_pro),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.text,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Clip
                    )
                    Text(
                        text = stringResource(R.string.upgrade_to_pro_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSub,
                        maxLines = if (adaptivePolicy.isVeryLargeFontScale) 4 else 3,
                        overflow = TextOverflow.Clip
                    )
                }
                if (!stackCta) {
                    SettingsProCta(palette = palette)
                }
            }
            if (stackCta) {
                SettingsProCta(
                    palette = palette,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

    }
}

@Composable
private fun SettingsProCta(
    palette: SettingsPalette,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(BeamRadius.pill),
        color = palette.primary,
        modifier = modifier.heightIn(min = BeamUi.settingsProCtaMinHeight)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(R.string.upsell_snackbar_action),
                style = MaterialTheme.typography.labelLarge,
                color = palette.onPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Clip
            )
        }
    }
}
@Composable
internal fun SettingsSectionCard(
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = settingsPalette()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.lg),
        color = palette.surface,
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
    ) {
        Column(content = content)
    }
}

/**
 * What a grouped row shows on its trailing edge.
 *
 * These used to be four separate parameters. They belong together: they are alternatives for the
 * same slot, and whether the row itself stays clickable depends on [atEnd].
 */
internal data class GroupedRowTrailing(
    val icon: ImageVector? = null,
    val value: String? = null,
    val content: (@Composable () -> Unit)? = null,
    /** A control placed at the end owns the tap, so the row around it must not also be clickable. */
    val atEnd: Boolean = false
)

@Composable
internal fun GroupedSettingsRow(
    icon: ImageVector?,
    title: String,
    subtitle: String? = null,
    trailing: GroupedRowTrailing = GroupedRowTrailing(),
    forceExpandedText: Boolean = false,
    last: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val palette = settingsPalette()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val adaptivePolicy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        val layout = groupedRowLayoutFor(
            adaptivePolicy = adaptivePolicy,
            compactRow = maxWidth < BeamUi.settingsCompactRowBreakpoint || forceExpandedText,
            forceExpandedText = forceExpandedText,
            hasIcon = icon != null,
            trailing = trailing,
            clickable = onClick != null
        )

        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = layout.minHeight)
                    .then(
                        if (onClick != null && !trailing.atEnd) {
                            Modifier.clickable(
                                role = Role.Button,
                                onClickLabel = title,
                                onClick = onClick
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(
                        horizontal = BeamUi.space20,
                        vertical = BeamUi.settingsRowVerticalPadding
                    ),
                verticalAlignment = if (adaptivePolicy.useLargeTextRows) {
                    Alignment.Top
                } else {
                    Alignment.CenterVertically
                },
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                icon?.takeIf { layout.showLeadingIcon }?.let { leadingIcon ->
                    GroupedRowLeadingIcon(icon = leadingIcon, palette = palette)
                }
                GroupedRowLabels(
                    title = title,
                    subtitle = subtitle,
                    trailing = trailing,
                    layout = layout,
                    palette = palette,
                    modifier = Modifier.weight(1f)
                )
                if (layout.valueAtEnd) {
                    Text(
                        text = trailing.value.orEmpty(),
                        modifier = Modifier.widthIn(max = BeamUi.settingsTrailingValueMaxWidth),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted,
                        textAlign = TextAlign.End,
                        maxLines = 2,
                        overflow = TextOverflow.Clip
                    )
                }
                if (layout.trailingAtEnd) {
                    trailing.content?.invoke()
                }
                if (layout.showChevron) {
                    Icon(
                        imageVector = trailing.icon ?: BeamIcons.ChevronRight,
                        contentDescription = null,
                        tint = palette.textTertiary,
                        modifier = Modifier.size(BeamUi.iconMd)
                    )
                }
            }
            if (layout.trailingBelowRow) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = BeamUi.space20,
                            end = BeamUi.space20,
                            bottom = BeamUi.space12
                        ),
                    contentAlignment = Alignment.CenterStart
                ) {
                    trailing.content?.invoke()
                }
            }
            if (!last) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = layout.dividerStart),
                    color = palette.divider
                )
            }
        }
    }
}

/** Where each part of a grouped row goes, once the width and the font scale are known. */
private data class GroupedRowLayout(
    val minHeight: Dp,
    val titleMaxLines: Int,
    val subtitleMaxLines: Int,
    val clipSubtitle: Boolean,
    val showLeadingIcon: Boolean,
    val trailingAtEnd: Boolean,
    val trailingBelowRow: Boolean,
    val trailingInLabels: Boolean,
    val valueInLabels: Boolean,
    val valueAtEnd: Boolean,
    val showChevron: Boolean,
    val dividerStart: Dp
)

/**
 * At large font scales and on narrow widths a row stops being a single line: the trailing control
 * moves below the labels and the chevron disappears, because neither survives a wrapped title.
 */
private fun groupedRowLayoutFor(
    adaptivePolicy: BeamUi.AdaptivePolicy,
    compactRow: Boolean,
    forceExpandedText: Boolean,
    hasIcon: Boolean,
    trailing: GroupedRowTrailing,
    clickable: Boolean
): GroupedRowLayout {
    val largeRows = adaptivePolicy.useLargeTextRows
    val showLeadingIcon = hasIcon && !adaptivePolicy.isVeryLargeFontScale
    val trailingAtEnd = trailing.content != null && trailing.atEnd && !largeRows && !compactRow
    val trailingBelowRow = trailing.content != null && !trailing.atEnd && largeRows
    val valueAtEnd = trailing.value != null && !largeRows && !compactRow
    return GroupedRowLayout(
        minHeight = if (largeRows) BeamUi.largeTextRowMinHeight else BeamUi.settingsRowMinHeight,
        titleMaxLines = if (compactRow || largeRows) 3 else 2,
        subtitleMaxLines = when {
            forceExpandedText -> 5
            compactRow -> 3
            adaptivePolicy.isExtremeFontScale -> 3
            adaptivePolicy.isVeryLargeFontScale -> 3
            else -> 2
        },
        clipSubtitle = compactRow,
        showLeadingIcon = showLeadingIcon,
        trailingAtEnd = trailingAtEnd,
        trailingBelowRow = trailingBelowRow,
        trailingInLabels = trailing.content != null && !trailingAtEnd && !trailingBelowRow,
        valueInLabels = trailing.value != null && !valueAtEnd,
        valueAtEnd = valueAtEnd,
        showChevron = trailing.content == null && (trailing.icon != null || clickable) &&
            !largeRows && !compactRow,
        dividerStart = if (showLeadingIcon) {
            BeamUi.space20 + BeamUi.settingsRowIconContainer + BeamUi.space12
        } else {
            BeamUi.space20
        }
    )
}

@Composable
private fun GroupedRowLeadingIcon(icon: ImageVector, palette: SettingsPalette) {
    val isProIcon = icon == BeamIcons.Sparkle
    Surface(
        modifier = Modifier.size(BeamUi.settingsRowIconContainer),
        shape = RoundedCornerShape(BeamRadius.md),
        color = if (isProIcon) palette.proCont else palette.surfaceVar
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isProIcon) palette.pro else palette.iconSecondary,
                modifier = Modifier.size(BeamUi.iconLg)
            )
        }
    }
}

@Composable
private fun GroupedRowLabels(
    title: String,
    subtitle: String?,
    trailing: GroupedRowTrailing,
    layout: GroupedRowLayout,
    palette: SettingsPalette,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            maxLines = layout.titleMaxLines,
            overflow = TextOverflow.Clip
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted,
                maxLines = layout.subtitleMaxLines,
                overflow = if (layout.clipSubtitle) TextOverflow.Clip else TextOverflow.Ellipsis
            )
        }
        if (layout.valueInLabels) {
            Text(
                text = trailing.value.orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Clip
            )
        }
        if (layout.trailingInLabels) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = BeamUi.space8),
                contentAlignment = Alignment.CenterStart
            ) {
                trailing.content?.invoke()
            }
        }
    }
}

/**
 * Content, not a control. Explanatory blocks must not borrow the navigation-row shape: no ripple,
 * no [Role.Button], no chevron and no divider. TalkBack reads title and body as one node, and the
 * body is never truncated, so large font scales stay readable.
 */
@Composable
internal fun InformationalSettingsRow(
    icon: ImageVector,
    title: String,
    body: String
) {
    val palette = settingsPalette()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val adaptivePolicy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = BeamUi.space12)
                .semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                if (!adaptivePolicy.isVeryLargeFontScale) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = palette.iconSecondary,
                        modifier = Modifier.size(BeamUi.iconLg)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted
            )
        }
    }
}

@Composable
internal fun SettingsSmallAction(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val palette = settingsPalette()
    val disabledContentColor = palette.textMuted
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(BeamRadius.pill),
        color = if (enabled) palette.primary else palette.surfaceVar,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space16, vertical = BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = BeamIcons.Add,
                contentDescription = null,
                tint = if (enabled) palette.onPrimary else disabledContentColor,
                modifier = Modifier.size(BeamUi.iconMd)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) palette.onPrimary else disabledContentColor,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
internal fun SettingsTrustFooterLargeText() {
    val palette = settingsPalette()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val adaptivePolicy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        // One localized sentence: the old runtime concatenation produced calques and a separator
        // no locale could adapt.
        val footerText = stringResource(R.string.privacy_trust_footer)
        if (adaptivePolicy.useLargeTextRows) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = BeamUi.space12),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                Icon(
                    imageVector = BeamIcons.Lock,
                    contentDescription = null,
                    tint = palette.textTertiary,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
                Text(
                    text = footerText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textTertiary,
                    textAlign = TextAlign.Center,
                    maxLines = adaptivePolicy.supportingMaxLines,
                    overflow = TextOverflow.Clip
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = BeamUi.space12),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = BeamIcons.Lock,
                    contentDescription = null,
                    tint = palette.textTertiary,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
                Spacer(Modifier.width(BeamUi.space8))
                Text(
                    text = footerText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LanguageSelectionSheet(
    currentLanguage: String,
    onLanguageSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
        containerColor = BeamSurface.surfaceFloating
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
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
        containerColor = BeamSurface.surfaceFloating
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
