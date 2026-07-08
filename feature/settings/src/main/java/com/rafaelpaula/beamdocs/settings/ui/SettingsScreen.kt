package com.rafaelpaula.beamdocs.settings.ui

import android.app.Activity
import android.content.pm.ApplicationInfo
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StarRate
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Translate
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.*
import androidx.core.os.LocaleListCompat
import androidx.appcompat.app.AppCompatDelegate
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOptionsFactory
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.settings.ui.components.DeleteSignatureConfirmationDialog
import com.rafaelpaula.beamdocs.settings.ui.components.MySignatureSection
import com.rafaelpaula.beamdocs.settings.ui.components.SignatureSourceSelectionSheet
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BackgroundDark
import com.rafaelpaula.beamdocs.core.ui.theme.BackgroundLight
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.OnSurfaceVariantLight
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.SurfaceAltDark
import com.rafaelpaula.beamdocs.core.ui.theme.Teal400
import com.rafaelpaula.beamdocs.core.ui.theme.Teal600
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun SettingsRoute(
    onNavigateBack: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    onNavigateToBackup: () -> Unit,
    onNavigateToSignature: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    onImportPdfClick: () -> Unit,
    onTrustedExternalActivityStarted: () -> Unit,
    screenshotsAllowedForQa: Boolean,
    onScreenshotsAllowedForQaChanged: (Boolean) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val generalState by viewModel.generalSettingsState.collectAsStateWithLifecycle()
    val proState by viewModel.debugProSettingsState.collectAsStateWithLifecycle()

    SettingsScreen(
        themeMode = generalState.themeMode,
        isPro = proState.isPro,
        currentLanguage = generalState.currentLanguage,
        documentNamingMode = generalState.documentNamingMode,
        onThemeChanged = viewModel::setThemeMode,
        onLanguageChanged = viewModel::setLanguage,
        onDocumentNamingModeChanged = viewModel::setDocumentNamingMode,
        onUpgradeClick = { onNavigateToPaywall(PaywallSource.SETTINGS) },
        onBackupClick = onNavigateToBackup,
        onSignatureClick = onNavigateToSignature,
        onPrivacyClick = onNavigateToPrivacy,
        onImportPdfClick = onImportPdfClick,
        onNavigateBack = onNavigateBack,
        onTrustedExternalActivityStarted = onTrustedExternalActivityStarted,
        screenshotsAllowedForQa = screenshotsAllowedForQa,
        onScreenshotsAllowedForQaChanged = onScreenshotsAllowedForQaChanged,
        proOverrideAvailableForQa = proState.debugOverrideAvailable,
        proOverrideEnabledForQa = proState.debugOverrideEnabled,
        onProOverrideForQaChanged = viewModel::setDebugProOverrideEnabled
    )
}

@Composable
fun BackupSettingsRoute(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val backupState by viewModel.backupSettingsState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingBackupFolderIntent by remember { mutableStateOf<BackupFolderSelectionIntent?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.ShowError -> snackbarHostState.showSnackbar(context.getString(event.messageRes))
                is SettingsEvent.ShowMessage -> snackbarHostState.showSnackbar(context.getString(event.messageRes))
                is SettingsEvent.OpenBackupFolderPicker -> pendingBackupFolderIntent = event.intent
            }
        }
    }

    BackupSettingsScreen(
        backupSettings = backupState.backupSettings,
        isBackupRunning = backupState.isBackupRunning,
        autoRestoreState = backupState.autoRestoreState,
        encryptedBackupState = backupState.encryptedBackupState,
        snackbarHostState = snackbarHostState,
        pendingBackupFolderIntent = pendingBackupFolderIntent,
        onBackupFolderPickerConsumed = { pendingBackupFolderIntent = null },
        onBackupFolderSelected = viewModel::onBackupFolderSelected,
        onAutoBackupToggleRequested = viewModel::requestAutoBackupToggle,
        onRefreshBackupFolderAccess = viewModel::refreshBackupFolderAccess,
        onBackupNow = viewModel::requestManualBackup,
        onChangeBackupFolder = viewModel::requestChangeBackupFolder,
        onAutoRestoreFromBackupFolder = viewModel::previewAutoRestoreFromBackupFolder,
        onAutoRestoreFolderSelected = viewModel::previewAutoRestore,
        onAutoRestorePreviewSelected = viewModel::selectAutoRestorePreview,
        onDismissAutoRestore = viewModel::dismissAutoRestorePreview,
        onRunAutoRestore = viewModel::runAutoRestore,
        onCreateEncryptedBackup = viewModel::createEncryptedBackup,
        onRestoreEncryptedBackup = viewModel::restoreEncryptedBackup,
        onNavigateBack = onNavigateBack
    )
}

@Composable
fun SignatureSettingsRoute(
    onNavigateBack: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val signatureState by viewModel.signatureSettingsState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.ShowError -> snackbarHostState.showSnackbar(context.getString(event.messageRes))
                is SettingsEvent.ShowMessage -> snackbarHostState.showSnackbar(context.getString(event.messageRes))
                is SettingsEvent.OpenBackupFolderPicker -> Unit
            }
        }
    }

    SignatureSettingsScreen(
        isPro = signatureState.isPro,
        savedSignature = signatureState.savedSignature,
        snackbarHostState = snackbarHostState,
        onDeleteSignature = viewModel::deleteSignature,
        onSignatureFromImage = viewModel::saveSignatureFromImage,
        onSignatureFromPdf = viewModel::saveSignatureFromPdf,
        onSignaturePaywallClick = { onNavigateToPaywall(PaywallSource.PDF_SIGNATURE) },
        onNavigateBack = onNavigateBack
    )
}
@Composable
fun SettingsPrivacyRoute(
    onNavigateBack: () -> Unit,
    onAppLockConfirmed: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val privacyState by viewModel.privacySettingsState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val appLockEnableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.setAppLockEnabled(true)
            onAppLockConfirmed()
        }
    }
    SettingsPrivacyScreen(
        appLockEnabled = privacyState.appLockEnabled,
        snackbarHostState = snackbarHostState,
        onAppLockChanged = { enabled ->
            if (!enabled) {
                viewModel.setAppLockEnabled(false)
                return@SettingsPrivacyScreen
            }
            if (!context.isDeviceCredentialAvailableForSettings()) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.app_lock_device_lock_required))
                }
                return@SettingsPrivacyScreen
            }
            val intent = context.createAppLockCredentialIntentForSettings()
            if (intent == null) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.app_lock_device_lock_required))
                }
            } else {
                appLockEnableLauncher.launch(intent)
            }
        },
        onNavigateBack = onNavigateBack
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    isPro: Boolean,
    currentLanguage: String,
    documentNamingMode: DocumentNamingMode,
    onThemeChanged: (ThemeMode) -> Unit,
    onLanguageChanged: (String) -> Unit,
    onDocumentNamingModeChanged: (DocumentNamingMode) -> Unit,
    onUpgradeClick: () -> Unit,
    onBackupClick: () -> Unit,
    onSignatureClick: () -> Unit,
    onPrivacyClick: () -> Unit,
    onImportPdfClick: () -> Unit,
    onNavigateBack: () -> Unit,
    onTrustedExternalActivityStarted: () -> Unit,
    screenshotsAllowedForQa: Boolean,
    onScreenshotsAllowedForQaChanged: (Boolean) -> Unit,
    proOverrideAvailableForQa: Boolean,
    proOverrideEnabledForQa: Boolean,
    onProOverrideForQaChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val showScreenshotQaToggle = remember(context) {
        context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    }
    val showProQaToggle = proOverrideAvailableForQa
    val showAnyQaToggle = showScreenshotQaToggle || showProQaToggle
    var showThemeSheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showDocumentNamingSheet by remember { mutableStateOf(false) }

    val palette = settingsPalette()

    Scaffold(
        topBar = {
            SettingsTopBar()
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
                    top = BeamUi.space12,
                    bottom = metrics.adaptivePolicy.bottomBarContentPadding
                ),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                if (!isPro) {
                    item {
                        SettingsProCard(
                            adaptivePolicy = metrics.adaptivePolicy,
                            onUpgradeClick = onUpgradeClick
                        )
                    }
                }

                item {
                    SettingsSectionCard(title = stringResource(R.string.appearance)) {
                        GroupedSettingsRow(
                            icon = Icons.Default.BrightnessMedium,
                            title = stringResource(R.string.theme),
                            subtitle = when (themeMode) {
                                ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                                ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                                ThemeMode.DARK -> stringResource(R.string.theme_dark)
                            },
                            onClick = { showThemeSheet = true }
                        )
                        GroupedSettingsRow(
                            icon = Icons.Default.Translate,
                            title = stringResource(R.string.language),
                            subtitle = when (currentLanguage) {
                                "en" -> stringResource(R.string.language_en)
                                "de" -> stringResource(R.string.language_de)
                                "pl" -> stringResource(R.string.language_pl)
                                "fr" -> stringResource(R.string.language_fr)
                                "es" -> stringResource(R.string.language_es)
                                "it" -> stringResource(R.string.language_it)
                                "pt" -> stringResource(R.string.language_pt)
                                "nl" -> stringResource(R.string.language_nl)
                                else -> stringResource(R.string.language_system)
                            },
                            last = true,
                            onClick = { showLanguageSheet = true }
                        )
                    }
                }

                item {
                    SettingsSectionCard(title = stringResource(R.string.settings_documents_section)) {
                        GroupedSettingsRow(
                            icon = Icons.Default.Description,
                            title = stringResource(R.string.settings_import_pdf_title),
                            subtitle = stringResource(R.string.settings_import_pdf_desc),
                            onClick = onImportPdfClick
                        )
                        GroupedSettingsRow(
                            icon = Icons.Default.AutoAwesome,
                            title = stringResource(R.string.smart_naming_mode_title),
                            subtitle = when (documentNamingMode) {
                                DocumentNamingMode.PRIVATE -> stringResource(R.string.smart_naming_mode_private)
                                DocumentNamingMode.DETAILED -> stringResource(R.string.smart_naming_mode_detailed)
                            },
                            onClick = { showDocumentNamingSheet = true }
                        )
                        GroupedSettingsRow(
                            icon = Icons.Default.Draw,
                            title = stringResource(R.string.settings_my_signature),
                            subtitle = stringResource(R.string.settings_my_signature_desc),
                            onClick = onSignatureClick
                        )
                        GroupedSettingsRow(
                            icon = Icons.Default.Storage,
                            title = stringResource(R.string.settings_data_backup),
                            subtitle = stringResource(R.string.settings_data_backup_desc),
                            last = true,
                            onClick = onBackupClick
                        )
                    }
                }

                item {
                    SettingsSectionCard(title = stringResource(R.string.settings_privacy_security_section)) {
                        GroupedSettingsRow(
                            icon = Icons.Default.Security,
                            title = stringResource(R.string.settings_document_protection),
                            subtitle = stringResource(R.string.privacy_summary_desc),
                            last = !showAnyQaToggle,
                            onClick = onPrivacyClick
                        )
                        if (showScreenshotQaToggle) {
                            GroupedSettingsRow(
                                icon = Icons.Default.BugReport,
                                title = stringResource(R.string.qa_screenshots_title),
                                subtitle = stringResource(R.string.qa_screenshots_desc),
                                last = !showProQaToggle,
                                trailing = {
                                    Switch(
                                        checked = screenshotsAllowedForQa,
                                        onCheckedChange = onScreenshotsAllowedForQaChanged
                                    )
                                },
                                onClick = { onScreenshotsAllowedForQaChanged(!screenshotsAllowedForQa) }
                            )
                        }
                        if (showProQaToggle) {
                            GroupedSettingsRow(
                                icon = Icons.Default.StarRate,
                                title = stringResource(R.string.qa_pro_access_title),
                                subtitle = stringResource(R.string.qa_pro_access_desc),
                                last = true,
                                trailing = {
                                    Switch(
                                        checked = proOverrideEnabledForQa,
                                        onCheckedChange = onProOverrideForQaChanged
                                    )
                                },
                                onClick = { onProOverrideForQaChanged(!proOverrideEnabledForQa) }
                            )
                        }
                    }
                }

                item {
                    SettingsSectionCard(title = stringResource(R.string.about)) {
                        GroupedSettingsRow(
                            icon = Icons.Default.Info,
                            title = stringResource(R.string.version),
                            subtitle = "1.0.0",
                            trailing = {
                                Text(
                                    text = "build 142",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            },
                        )
                        GroupedSettingsRow(
                            icon = Icons.Default.Policy,
                            title = stringResource(R.string.privacy_policy),
                            subtitle = stringResource(R.string.privacy_policy_desc),
                            trailingIcon = Icons.AutoMirrored.Filled.OpenInNew,
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://sagrael1974.github.io/beamdocs-privacy/"))
                                onTrustedExternalActivityStarted()
                                context.startActivity(intent)
                            }
                        )
                        GroupedSettingsRow(
                            icon = Icons.Default.StarRate,
                            title = stringResource(R.string.rate_app),
                            subtitle = stringResource(R.string.rate_app_desc),
                            trailingIcon = Icons.AutoMirrored.Filled.OpenInNew,
                            last = true,
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${context.packageName}"))
                                onTrustedExternalActivityStarted()
                                try {
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}"))
                                    context.startActivity(webIntent)
                                }
                            }
                        )
                    }
                }

                item {
                    SettingsTrustFooterLargeText()
                }
                item {
                    Spacer(Modifier.height(BeamUi.space12))
                }
            }
        } // close BeamAdaptiveContent

        if (showThemeSheet) {
            ThemeSelectionSheet(
                currentTheme = themeMode,
                onThemeSelected = {
                    onThemeChanged(it)
                    showThemeSheet = false
                },
                onDismiss = { showThemeSheet = false }
            )
        }

        if (showLanguageSheet) {
            LanguageSelectionSheet(
                currentLanguage = currentLanguage,
                onLanguageSelected = { lang ->
                    onLanguageChanged(lang)
                    val appLocale: LocaleListCompat = if (lang == "system") {
                        LocaleListCompat.getEmptyLocaleList()
                    } else {
                        LocaleListCompat.forLanguageTags(lang)
                    }
                    AppCompatDelegate.setApplicationLocales(appLocale)
                    (context as? Activity)?.recreate()
                    showLanguageSheet = false
                },
                onDismiss = { showLanguageSheet = false }
            )
        }

        if (showDocumentNamingSheet) {
            DocumentNamingModeSelectionSheet(
                currentMode = documentNamingMode,
                onModeSelected = { mode ->
                    onDocumentNamingModeChanged(mode)
                    showDocumentNamingSheet = false
                },
                onDismiss = { showDocumentNamingSheet = false }
            )
        }
    }
}

@Composable
private fun SettingsTopBar() {
    Surface(
        modifier = Modifier.statusBarsPadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        BeamTopLevelHeader(
            title = stringResource(R.string.settings),
            subtitle = stringResource(R.string.top_level_brand_eyebrow),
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
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
        containerColor = palette.surface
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
