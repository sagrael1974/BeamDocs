package com.rafaelpaula.beamdocs.settings.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.core.os.LocaleListCompat
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheet
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialog
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogAction
import com.rafaelpaula.beamdocs.core.ui.components.BeamSnackbarHost
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.settings.ui.content.SettingsAboutSection
import com.rafaelpaula.beamdocs.settings.ui.content.SettingsAppearanceSection
import com.rafaelpaula.beamdocs.settings.ui.content.SettingsBackupSection
import com.rafaelpaula.beamdocs.settings.ui.content.SettingsDocumentsSection
import com.rafaelpaula.beamdocs.settings.ui.content.SettingsPrivacySection
import com.rafaelpaula.beamdocs.settings.ui.content.SettingsQaSection
import com.rafaelpaula.beamdocs.settings.ui.content.SettingsVersionCaption

/**
 * The root Settings list.
 *
 * The screen owns the list order and the overlays; each section renders itself from the slice of
 * [SettingsScreenBinding] it belongs to, so no section carries an argument list of its own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(
    binding: SettingsScreenBinding,
    snackbarHostState: SnackbarHostState,
    bottomShellHeight: Dp,
    platform: SettingsPlatformHost,
    state: SettingsScreenState = rememberSettingsScreenState()
) {
    // The switch and its row lead to the same decision, so the policy is consulted in one place.
    val onScreenshotToggleRequested: (Boolean) -> Unit = { enabled ->
        when (ScreenshotPermissionTogglePolicy.actionFor(enabled)) {
            ScreenshotPermissionToggleAction.ShowConsent -> state.screenshotConsentVisible = true
            ScreenshotPermissionToggleAction.SaveDisabled ->
                binding.privacy.onScreenshotsAllowedChanged(false)
        }
    }

    Scaffold(
        topBar = { SettingsTopBar() },
        // The list scrolls under the floating shell, so the message is lifted by the same
        // measured height the shell reports rather than landing behind Scan and the tabs.
        snackbarHost = {
            BeamSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = bottomShellHeight)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        BeamAdaptiveContent(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) { metrics ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(
                    start = metrics.screenPaddingHorizontal,
                    end = metrics.screenPaddingHorizontal,
                    top = BeamUi.space16,
                    bottom = BeamUi.topLevelContentBottomPadding(bottomShellHeight)
                ),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space20)
            ) {
                if (!binding.pro.isPro) {
                    item {
                        SettingsProCard(
                            adaptivePolicy = metrics.adaptivePolicy,
                            onUpgradeClick = binding.pro.onUpgradeClick
                        )
                    }
                }
                item {
                    SettingsDocumentsSection(
                        general = binding.general,
                        entries = binding.entries,
                        onOpenNamingSheet = { state.documentNamingSheetVisible = true }
                    )
                }
                item {
                    SettingsPrivacySection(
                        privacy = binding.privacy,
                        onScreenshotToggleRequested = onScreenshotToggleRequested
                    )
                }
                item { SettingsBackupSection(entries = binding.entries) }
                item {
                    SettingsAppearanceSection(
                        general = binding.general,
                        onOpenThemeSheet = { state.themeSheetVisible = true },
                        onOpenLanguageSheet = { state.languageSheetVisible = true }
                    )
                }
                item { SettingsAboutSection(platform = platform) }
                item {
                    Column {
                        SettingsTrustFooterLargeText()
                        SettingsVersionCaption(about = binding.about)
                    }
                }
                item { Spacer(Modifier.height(BeamUi.space12)) }
                // Debug builds can still override Pro only; screenshot permission is a user setting.
                if (binding.pro.qaOverrideAvailable) {
                    item { SettingsQaSection(pro = binding.pro) }
                }
            }
        }

        SettingsScreenOverlays(
            binding = binding,
            state = state,
            platform = platform
        )
    }
}

/**
 * The four overlays the root list can open. Each one closes itself after acting, so the screen
 * never has to reset a flag the sheet already owns.
 */
@Composable
private fun SettingsScreenOverlays(
    binding: SettingsScreenBinding,
    state: SettingsScreenState,
    platform: SettingsPlatformHost
) {
    if (state.themeSheetVisible) {
        ThemeSelectionSheet(
            currentTheme = binding.general.themeMode,
            onThemeSelected = {
                binding.general.onThemeChanged(it)
                state.themeSheetVisible = false
            },
            onDismiss = { state.themeSheetVisible = false }
        )
    }
    if (state.languageSheetVisible) {
        LanguageSelectionSheet(
            currentLanguage = binding.general.currentLanguage,
            onLanguageSelected = { lang ->
                binding.general.onLanguageChanged(lang)
                val appLocale: LocaleListCompat = if (lang == "system") {
                    LocaleListCompat.getEmptyLocaleList()
                } else {
                    LocaleListCompat.forLanguageTags(lang)
                }
                // setApplicationLocales restarts the activity itself. Restarting it a second
                // time here only doubled the gap the user sees as a black blink.
                AppCompatDelegate.setApplicationLocales(appLocale)
                state.languageSheetVisible = false
            },
            onDismiss = { state.languageSheetVisible = false }
        )
    }
    if (state.documentNamingSheetVisible) {
        DocumentNamingModeSelectionSheet(
            currentMode = binding.general.documentNamingMode,
            onModeSelected = { mode ->
                binding.general.onDocumentNamingModeChanged(mode)
                state.documentNamingSheetVisible = false
            },
            onDismiss = { state.documentNamingSheetVisible = false }
        )
    }
    if (state.screenshotConsentVisible) {
        ScreenshotPermissionConsentDialog(
            onConfirm = {
                binding.privacy.onScreenshotsAllowedChanged(true)
                state.screenshotConsentVisible = false
            },
            onDismiss = { state.screenshotConsentVisible = false }
        )
    }
}

@Composable
private fun ScreenshotPermissionConsentDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    BeamDialog(
        title = stringResource(R.string.screenshots_allowed_dialog_title),
        onDismissRequest = onDismiss,
        message = stringResource(R.string.screenshots_allowed_dialog_message),
        confirm = BeamDialogAction(
            label = stringResource(R.string.screenshots_allowed_dialog_confirm),
            onClick = onConfirm
        )
    )
}

@Composable
private fun SettingsTopBar() {
    Surface(
        modifier = Modifier
            .statusBarsPadding()
            .padding(top = BeamUi.space8),
        color = MaterialTheme.colorScheme.background
    ) {
        BeamTopLevelHeader(
            title = stringResource(R.string.settings),
            modifier = Modifier.padding(
                start = BeamUi.space16,
                end = BeamUi.space16
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DocumentNamingModeSelectionSheet(
    currentMode: DocumentNamingMode,
    onModeSelected: (DocumentNamingMode) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = settingsPalette()
    BeamBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = BeamUi.sheetHorizontalPadding, vertical = BeamUi.sheetVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Text(
                text = stringResource(R.string.smart_naming_mode_choose),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            DocumentNamingModeOption(
                title = stringResource(R.string.smart_naming_mode_private),
                body = stringResource(R.string.smart_naming_mode_private_desc),
                selected = currentMode == DocumentNamingMode.PRIVATE,
                onClick = { onModeSelected(DocumentNamingMode.PRIVATE) }
            )
            DocumentNamingModeOption(
                title = stringResource(R.string.smart_naming_mode_detailed),
                body = stringResource(R.string.smart_naming_mode_detailed_desc),
                selected = currentMode == DocumentNamingMode.DETAILED,
                onClick = { onModeSelected(DocumentNamingMode.DETAILED) }
            )
            Text(
                text = stringResource(R.string.smart_naming_mode_note),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSub,
                modifier = Modifier.padding(top = BeamUi.space8, bottom = BeamUi.space20)
            )
        }
    }
}

@Composable
private fun DocumentNamingModeOption(
    title: String,
    body: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = settingsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = BeamUi.space4, vertical = BeamUi.space8),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSub
            )
        }
    }
}
