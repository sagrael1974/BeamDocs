package com.rafaelpaula.beamdocs.settings.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StarRate
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
import com.rafaelpaula.beamdocs.core.ui.theme.OnSurfaceVariantLight
import com.rafaelpaula.beamdocs.core.ui.theme.SurfaceAltDark
import com.rafaelpaula.beamdocs.core.ui.theme.Teal400
import com.rafaelpaula.beamdocs.core.ui.theme.Teal600
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOptionsFactory
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.settings.ui.components.DeleteSignatureConfirmationDialog
import com.rafaelpaula.beamdocs.settings.ui.components.MySignatureSection
import com.rafaelpaula.beamdocs.settings.ui.components.SignatureSourceSelectionSheet
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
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
        color = palette.proCont,
        border = BorderStroke(BeamUi.borderThin, palette.proBorder)
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space20),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space16)
            ) {
                Surface(
                    modifier = Modifier.size(BeamUi.settingsProIconContainer),
                    shape = RoundedCornerShape(BeamUi.settingsProIconRadius),
                    color = palette.pro
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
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
        color = palette.pro,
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
                color = palette.onPro,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Clip
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.onPro,
                modifier = Modifier.size(BeamUi.iconSm)
            )
        }
    }
}
@Composable
internal fun SettingsSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = settingsPalette()
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = palette.textMuted,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = BeamUi.space4)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(BeamRadius.lg),
            color = palette.surfaceMuted,
            border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
        ) {
            Column(content = content)
        }
    }
}

@Composable
internal fun GroupedSettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    forceExpandedText: Boolean = false,
    last: Boolean = false,
    danger: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val palette = settingsPalette()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val adaptivePolicy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        val rowMinHeight = if (adaptivePolicy.useLargeTextRows) {
            BeamUi.largeTextRowMinHeight
        } else {
            BeamUi.settingsRowMinHeight
        }
        val compactRow = maxWidth < 340.dp || forceExpandedText
        val titleMaxLines = if (compactRow || adaptivePolicy.useLargeTextRows) 3 else 2
        val subtitleMaxLines = when {
            forceExpandedText -> 5
            compactRow -> 3
            adaptivePolicy.isExtremeFontScale -> 3
            adaptivePolicy.isVeryLargeFontScale -> 3
            else -> 2
        }
        val stackTrailing = trailing != null && adaptivePolicy.useLargeTextRows
        val showChevron = (trailingIcon != null || onClick != null) &&
            !adaptivePolicy.useLargeTextRows &&
            !compactRow
        val showLeadingIcon = !adaptivePolicy.isVeryLargeFontScale

        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = rowMinHeight)
                    .then(
                        if (onClick != null) {
                            Modifier.clickable(
                                role = Role.Button,
                                onClickLabel = title,
                                onClick = onClick
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = BeamUi.space16, vertical = BeamUi.space12),
                verticalAlignment = if (adaptivePolicy.useLargeTextRows) {
                    Alignment.Top
                } else {
                    Alignment.CenterVertically
                },
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                val isProIcon = icon == Icons.Default.AutoAwesome
                if (showLeadingIcon) {
                    Surface(
                        modifier = Modifier.size(BeamUi.settingsRowIconContainer),
                        shape = RoundedCornerShape(BeamRadius.md),
                        color = when {
                            danger -> palette.dangerCont
                            isProIcon -> palette.proCont
                            else -> palette.surface
                        }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = when {
                                    danger -> palette.danger
                                    isProIcon -> palette.pro
                                    else -> palette.textMuted
                                },
                                modifier = Modifier.size(BeamUi.iconMd)
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.text,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = titleMaxLines,
                        overflow = TextOverflow.Clip
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textMuted,
                            maxLines = subtitleMaxLines,
                            overflow = if (compactRow) TextOverflow.Clip else TextOverflow.Ellipsis
                        )
                    }
                    if (trailing != null && !stackTrailing) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = BeamUi.space8),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            trailing()
                        }
                    }
                }
                when {
                    showChevron && !stackTrailing -> Icon(
                        imageVector = trailingIcon ?: Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.textTertiary,
                        modifier = Modifier.size(BeamUi.iconMd)
                    )
                }
            }
            if (stackTrailing) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = BeamUi.space16,
                            end = BeamUi.space16,
                            bottom = BeamUi.space12
                        ),
                    contentAlignment = Alignment.CenterStart
                ) {
                    trailing()
                }
            }
            if (!last) {
                HorizontalDivider(color = palette.borderSoft)
            }
        }
    }
}

@Composable
private fun SignatureSettingsRow(
    savedSignature: SignatureItem?,
    onAddClick: () -> Unit,
    onReplaceClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    if (savedSignature == null) {
        GroupedSettingsRow(
            icon = Icons.Default.Draw,
            title = stringResource(R.string.paywall_pro_feature_signatures),
            subtitle = stringResource(R.string.settings_my_signature_desc),
            last = true,
            trailing = { SettingsSmallAction(label = stringResource(R.string.settings_add_signature), onClick = onAddClick) },
            onClick = onAddClick
        )
    } else {
        GroupedSettingsRow(
            icon = Icons.Default.Draw,
            title = stringResource(R.string.settings_signature_saved_local),
            subtitle = stringResource(R.string.premium_status_saved_locally),
            trailing = { SettingsSmallAction(label = stringResource(R.string.settings_replace_signature), onClick = onReplaceClick) },
            onClick = onReplaceClick
        )
        GroupedSettingsRow(
            icon = Icons.Default.Lock,
            title = stringResource(R.string.settings_delete_signature),
            subtitle = stringResource(R.string.settings_delete_signature_confirm_body),
            danger = true,
            last = true,
            onClick = onDeleteClick
        )
    }
}

@Composable
internal fun SettingsSmallAction(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val palette = settingsPalette()
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(BeamRadius.pill),
        color = if (enabled) palette.primary else MaterialTheme.colorScheme.surfaceVariant,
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
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = if (enabled) palette.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(BeamUi.iconMd)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) palette.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
private fun SettingsTrustFooter() {
    val palette = settingsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = BeamUi.space12),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Security,
            contentDescription = null,
            tint = palette.textTertiary,
            modifier = Modifier.size(BeamUi.iconSm)
        )
        Spacer(Modifier.width(BeamUi.space8))
        Text(
            text = stringResource(R.string.privacy_local_only) + " Â· " + stringResource(R.string.privacy_no_cloud),
            style = MaterialTheme.typography.labelSmall,
            color = palette.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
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
        val footerText = stringResource(R.string.privacy_local_only) + " Â· " + stringResource(R.string.privacy_no_cloud)
        if (adaptivePolicy.useLargeTextRows) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = BeamUi.space12),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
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
                    imageVector = Icons.Default.Security,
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
    val previewBackground = when (mode) {
        ThemeMode.DARK -> BackgroundDark
        ThemeMode.LIGHT -> BackgroundLight
        ThemeMode.SYSTEM -> MaterialTheme.colorScheme.surfaceVariant
    }
    val previewAccent = when (mode) {
        ThemeMode.DARK -> Teal400
        ThemeMode.LIGHT -> Teal600
        ThemeMode.SYSTEM -> MaterialTheme.colorScheme.secondary
    }
    val previewMuted = when (mode) {
        ThemeMode.DARK -> SurfaceAltDark
        ThemeMode.LIGHT -> OnSurfaceVariantLight.copy(alpha = 0.35f)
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
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (selected) BeamUi.borderThin else BeamUi.borderHairline,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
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
            ThemeSelectionIndicator(selected = selected)
        }
    }
}

@Composable
private fun ThemeSelectionIndicator(selected: Boolean) {
    if (selected) {
        Surface(
            modifier = Modifier.size(BeamUi.space20),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(BeamUi.space4)
            )
        }
    } else {
        Surface(
            modifier = Modifier.size(BeamUi.space20),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(BeamUi.borderThin, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {}
    }
}
