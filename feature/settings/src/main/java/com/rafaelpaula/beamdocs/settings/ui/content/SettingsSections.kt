package com.rafaelpaula.beamdocs.settings.ui.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSwitch
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.settingsPalette
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.settings.ui.GroupedRowTrailing
import com.rafaelpaula.beamdocs.settings.ui.GroupedSettingsRow
import com.rafaelpaula.beamdocs.settings.ui.SettingsAboutBinding
import com.rafaelpaula.beamdocs.settings.ui.SettingsEntriesBinding
import com.rafaelpaula.beamdocs.settings.ui.SettingsGeneralBinding
import com.rafaelpaula.beamdocs.settings.ui.SettingsPlatformHost
import com.rafaelpaula.beamdocs.settings.ui.SettingsPrivacyBinding
import com.rafaelpaula.beamdocs.settings.ui.SettingsProBinding
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsPeriod
import com.rafaelpaula.beamdocs.settings.ui.SettingsGroup
import com.rafaelpaula.beamdocs.settings.ui.SettingsSectionCard

/**
 * Smart naming and the saved signature: what a scanned document becomes.
 *
 * The root groups draw no divider between rows (board, Options in B P2): every row is `last`, the
 * row padding separates them.
 */
@Composable
internal fun SettingsDocumentsSection(
    general: SettingsGeneralBinding,
    entries: SettingsEntriesBinding,
    onOpenNamingSheet: () -> Unit
) {
    SettingsGroup(title = stringResource(R.string.settings_documents_section)) {
        GroupedSettingsRow(
            icon = BeamIcons.Sparkle,
            title = stringResource(R.string.smart_naming_mode_title),
            trailing = GroupedRowTrailing(
                value = when (general.documentNamingMode) {
                    DocumentNamingMode.PRIVATE -> stringResource(R.string.smart_naming_mode_private)
                    DocumentNamingMode.DETAILED -> stringResource(R.string.smart_naming_mode_detailed)
                }
            ),
            last = true,
            onClick = onOpenNamingSheet
        )
        GroupedSettingsRow(
            icon = BeamIcons.Signature,
            title = stringResource(R.string.settings_my_signature),
            subtitle = if (entries.hasSavedSignature) {
                stringResource(R.string.settings_my_signature_state_saved)
            } else {
                stringResource(R.string.settings_my_signature_state_none)
            },
            last = true,
            onClick = entries.onSignatureClick
        )
    }
}

/**
 * App Lock, the screenshot permission, the way into the informational privacy screen and the way
 * into Data and Backup (its fourth row since Options in B, P2; it had a card of its own).
 *
 * The screenshot switch and its row lead to the same decision, so the policy is consulted once and
 * both affordances call the result. Only the switch owns the touch (`atEnd`).
 */
@Composable
internal fun SettingsPrivacySection(
    privacy: SettingsPrivacyBinding,
    entries: SettingsEntriesBinding,
    onScreenshotToggleRequested: (Boolean) -> Unit
) {
    SettingsGroup(title = stringResource(R.string.settings_privacy_security_section)) {
        GroupedSettingsRow(
            icon = if (privacy.appLockEnabled) BeamIcons.Lock else BeamIcons.Unlock,
            title = stringResource(R.string.app_lock_title),
            subtitle = stringResource(R.string.app_lock_desc),
            trailing = GroupedRowTrailing(
                content = {
                    BeamSwitch(
                        checked = privacy.appLockEnabled,
                        onCheckedChange = privacy.onAppLockChanged
                    )
                },
                atEnd = true
            ),
            last = true,
            onClick = { privacy.onAppLockChanged(!privacy.appLockEnabled) }
        )
        GroupedSettingsRow(
            icon = BeamIcons.Policy,
            title = stringResource(R.string.screenshots_allowed_title),
            subtitle = stringResource(R.string.screenshots_allowed_desc),
            trailing = GroupedRowTrailing(
                content = {
                    BeamSwitch(
                        checked = privacy.screenshotsAllowed,
                        onCheckedChange = onScreenshotToggleRequested
                    )
                },
                atEnd = true
            ),
            last = true,
            onClick = { onScreenshotToggleRequested(!privacy.screenshotsAllowed) }
        )
        GroupedSettingsRow(
            icon = BeamIcons.Policy,
            title = stringResource(R.string.settings_privacy_protection),
            last = true,
            onClick = privacy.onPrivacyClick
        )
        GroupedSettingsRow(
            icon = BeamIcons.Backup,
            title = stringResource(R.string.settings_data_backup),
            subtitle = stringResource(R.string.settings_data_backup_desc),
            last = true,
            onClick = entries.onBackupClick
        )
    }
}

/** Theme and language: how the app looks and speaks. */
@Composable
internal fun SettingsAppearanceSection(
    general: SettingsGeneralBinding,
    onOpenThemeSheet: () -> Unit,
    onOpenLanguageSheet: () -> Unit
) {
    SettingsGroup(title = stringResource(R.string.appearance)) {
        GroupedSettingsRow(
            icon = BeamIcons.Theme,
            title = stringResource(R.string.theme),
            trailing = GroupedRowTrailing(
                value = when (general.themeMode) {
                    ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                    ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                    ThemeMode.DARK -> stringResource(R.string.theme_dark)
                }
            ),
            last = true,
            onClick = onOpenThemeSheet
        )
        GroupedSettingsRow(
            icon = BeamIcons.Language,
            title = stringResource(R.string.language),
            trailing = GroupedRowTrailing(
                value = stringResource(languageLabelOf(general.currentLanguage))
            ),
            last = true,
            onClick = onOpenLanguageSheet
        )
    }
}

/** The two external destinations. The build line is not a setting and sits under the footer. */
@Composable
internal fun SettingsAboutSection(platform: SettingsPlatformHost) {
    SettingsGroup(title = stringResource(R.string.about)) {
        GroupedSettingsRow(
            icon = BeamIcons.Document,
            title = stringResource(R.string.privacy_policy),
            trailing = GroupedRowTrailing(icon = BeamIcons.External),
            last = true,
            onClick = platform.openPrivacyPolicy
        )
        GroupedSettingsRow(
            icon = BeamIcons.Favorite,
            title = stringResource(R.string.rate_app),
            trailing = GroupedRowTrailing(icon = BeamIcons.External),
            last = true,
            onClick = platform.openStoreListing
        )
    }
}

/**
 * The build line under the trust footer: secondary information, not a row that competes with the
 * settings. Label and value stay two localized texts, so no locale inherits another's word order,
 * and TalkBack reads them as one line.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsVersionCaption(about: SettingsAboutBinding) {
    val palette = settingsPalette()
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space4, Alignment.CenterHorizontally)
    ) {
        Text(
            text = stringResource(R.string.version),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Normal,
            color = palette.textSub
        )
        Text(
            text = stringResource(R.string.version_with_build, about.versionName, about.versionCode),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Normal,
            color = palette.textSub
        )
    }
}

/** Only rendered where the Pro override exists, which is debug builds. */
@Composable
internal fun SettingsQaSection(pro: SettingsProBinding) {
    SettingsSectionCard {
        GroupedSettingsRow(
            icon = BeamIcons.Favorite,
            title = stringResource(R.string.qa_pro_access_title),
            subtitle = stringResource(R.string.qa_pro_access_desc),
            last = pro.shadowStatsHistory == null,
            trailing = GroupedRowTrailing(
                content = {
                    BeamSwitch(
                        checked = pro.qaOverrideEnabled,
                        onCheckedChange = pro.onQaOverrideChanged
                    )
                },
                atEnd = true
            ),
            onClick = { pro.onQaOverrideChanged(!pro.qaOverrideEnabled) }
        )
        pro.shadowStatsHistory?.let { history ->
            GroupedSettingsRow(
                icon = BeamIcons.Info,
                title = history.current.schemaLabel,
                subtitle = history.current.debugPeriodLabel(),
                last = history.archived.isEmpty(),
                onClick = {}
            )
            history.archived.forEachIndexed { index, period ->
                GroupedSettingsRow(
                    icon = BeamIcons.Info,
                    title = period.schemaLabel,
                    subtitle = period.debugPeriodLabel(),
                    last = index == history.archived.lastIndex,
                    onClick = {}
                )
            }
        }
    }
}

private fun SmartNamingShadowStatsPeriod.debugPeriodLabel(): String =
    "v$statsSchemaVersion · $collectionStartedAtEpochMillis"

/** The language tag the user picked, mapped to its own name; anything unknown reads as system. */
internal fun languageLabelOf(languageTag: String): Int = when (languageTag) {
    "en" -> R.string.language_en
    "de" -> R.string.language_de
    "pl" -> R.string.language_pl
    "fr" -> R.string.language_fr
    "es" -> R.string.language_es
    "it" -> R.string.language_it
    "pt" -> R.string.language_pt
    "nl" -> R.string.language_nl
    else -> R.string.language_system
}
