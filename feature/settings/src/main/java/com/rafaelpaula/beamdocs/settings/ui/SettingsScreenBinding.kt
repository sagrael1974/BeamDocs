package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsHistory

/**
 * What the root Settings screen renders, grouped by the section that owns it.
 *
 * The screen used to take these as twenty-five separate parameters, which is why none of its
 * sections could be extracted without inheriting an argument list of its own.
 */
data class SettingsScreenBinding(
    val general: SettingsGeneralBinding,
    val privacy: SettingsPrivacyBinding,
    val pro: SettingsProBinding,
    val entries: SettingsEntriesBinding,
    val about: SettingsAboutBinding,
)

data class SettingsGeneralBinding(
    val themeMode: ThemeMode,
    val currentLanguage: String,
    val documentNamingMode: DocumentNamingMode,
    val onThemeChanged: (ThemeMode) -> Unit,
    val onLanguageChanged: (String) -> Unit,
    val onDocumentNamingModeChanged: (DocumentNamingMode) -> Unit,
)

data class SettingsPrivacyBinding(
    val appLockEnabled: Boolean,
    val screenshotsAllowed: Boolean,
    val onAppLockChanged: (Boolean) -> Unit,
    val onScreenshotsAllowedChanged: (Boolean) -> Unit,
    val onPrivacyClick: () -> Unit,
)

data class SettingsProBinding(
    val isPro: Boolean,
    val onUpgradeClick: () -> Unit,
    /** Debug builds can override Pro only; the screenshot permission stays a user setting. */
    val qaOverrideAvailable: Boolean,
    val qaOverrideEnabled: Boolean,
    val shadowStatsHistory: SmartNamingShadowStatsHistory? = null,
    val onQaOverrideChanged: (Boolean) -> Unit,
)

data class SettingsEntriesBinding(
    val hasSavedSignature: Boolean,
    val onSignatureClick: () -> Unit,
    val onBackupClick: () -> Unit,
)

data class SettingsAboutBinding(
    val versionName: String,
    val versionCode: Int,
)

/**
 * Which overlay the root Settings screen is showing. They are mutually exclusive in practice but
 * kept as separate flags, because each is opened by its own row and closed by its own dismiss.
 */
class SettingsScreenState {
    var themeSheetVisible by mutableStateOf(false)
    var languageSheetVisible by mutableStateOf(false)
    var documentNamingSheetVisible by mutableStateOf(false)
    var screenshotConsentVisible by mutableStateOf(false)
}

@Composable
fun rememberSettingsScreenState(): SettingsScreenState = remember { SettingsScreenState() }
