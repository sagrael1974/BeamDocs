package com.rafaelpaula.beamdocs.settings.ui

import android.app.Activity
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
import androidx.compose.material.icons.filled.Add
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
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()

    SettingsScreen(
        themeMode = themeMode,
        isPro = isPro,
        currentLanguage = language,
        onThemeChanged = viewModel::setThemeMode,
        onLanguageChanged = viewModel::setLanguage,
        onProStatusChanged = viewModel::setProStatus,
        onUpgradeClick = { onNavigateToPaywall(PaywallSource.SETTINGS) },
        onBackupClick = onNavigateToBackup,
        onSignatureClick = onNavigateToSignature,
        onPrivacyClick = onNavigateToPrivacy,
        onNavigateBack = onNavigateBack
    )
}

@Composable
fun BackupSettingsRoute(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val backupSettings by viewModel.backupSettings.collectAsStateWithLifecycle()
    val isBackupRunning by viewModel.isBackupRunning.collectAsStateWithLifecycle()
    val autoRestoreState by viewModel.autoRestoreState.collectAsStateWithLifecycle()
    val encryptedBackupState by viewModel.encryptedBackupState.collectAsStateWithLifecycle()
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
        backupSettings = backupSettings,
        isBackupRunning = isBackupRunning,
        autoRestoreState = autoRestoreState,
        encryptedBackupState = encryptedBackupState,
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
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val savedSignature by viewModel.savedSignature.collectAsStateWithLifecycle()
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
        isPro = isPro,
        savedSignature = savedSignature,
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
    val appLockEnabled by viewModel.appLockEnabled.collectAsStateWithLifecycle()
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
        appLockEnabled = appLockEnabled,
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
    onThemeChanged: (ThemeMode) -> Unit,
    onLanguageChanged: (String) -> Unit,
    onProStatusChanged: (Boolean) -> Unit,
    onUpgradeClick: () -> Unit,
    onBackupClick: () -> Unit,
    onSignatureClick: () -> Unit,
    onPrivacyClick: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    var showThemeSheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var versionTapCount by remember { mutableIntStateOf(0) }

    val palette = settingsPalette()

    Scaffold(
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
                    top = metrics.screenPaddingHorizontal,
                    bottom = metrics.adaptivePolicy.bottomBarContentPadding
                ),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                item {
                    BeamTopLevelHeader(
                        title = stringResource(R.string.settings),
                        summary = null
                    )
                }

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
                            last = true,
                            onClick = onPrivacyClick
                        )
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
                            onClick = {
                                versionTapCount++
                                if (versionTapCount >= 5) {
                                    onProStatusChanged(!isPro)
                                    versionTapCount = 0
                                }
                            }
                        )
                        GroupedSettingsRow(
                            icon = Icons.Default.Policy,
                            title = stringResource(R.string.privacy_policy),
                            subtitle = stringResource(R.string.privacy_policy_desc),
                            trailingIcon = Icons.AutoMirrored.Filled.OpenInNew,
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://sagrael1974.github.io/beamdocs-privacy/"))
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
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupSettingsScreen(
    backupSettings: BackupSettings,
    isBackupRunning: Boolean,
    autoRestoreState: AutoRestoreUiState,
    encryptedBackupState: EncryptedBackupUiState,
    snackbarHostState: SnackbarHostState,
    pendingBackupFolderIntent: BackupFolderSelectionIntent?,
    onBackupFolderPickerConsumed: () -> Unit,
    onBackupFolderSelected: (OperationalUri, Int, String?, BackupFolderSelectionIntent) -> Unit,
    onAutoBackupToggleRequested: (Boolean) -> Unit,
    onRefreshBackupFolderAccess: () -> Unit,
    onBackupNow: () -> Unit,
    onChangeBackupFolder: () -> Unit,
    onAutoRestoreFromBackupFolder: () -> Unit,
    onAutoRestoreFolderSelected: (OperationalUri, Int, String?) -> Unit,
    onAutoRestorePreviewSelected: (com.rafaelpaula.beamdocs.backup.data.AutoRestoreSelectedRef) -> Unit,
    onDismissAutoRestore: () -> Unit,
    onRunAutoRestore: () -> Unit,
    onCreateEncryptedBackup: (OperationalUri, CharArray) -> Unit,
    onRestoreEncryptedBackup: (OperationalUri, CharArray) -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var activeBackupFolderIntent by remember { mutableStateOf<BackupFolderSelectionIntent?>(null) }
    var pendingEncryptedBackupDestination by remember { mutableStateOf<OperationalUri?>(null) }
    var pendingEncryptedRestoreSource by remember { mutableStateOf<OperationalUri?>(null) }
    val palette = settingsPalette()

    val backupFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val selectionIntent = activeBackupFolderIntent ?: BackupFolderSelectionIntent.Neutral
        activeBackupFolderIntent = null
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        val resultFlags = result.data?.flags ?: 0
        val persistableFlags = resultFlags and (
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
        val safeFlags = if (persistableFlags == 0) {
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        } else {
            persistableFlags
        }
        val permissionPersisted = runCatching {
            context.contentResolver.takePersistableUriPermission(uri, safeFlags)
        }.isSuccess
        if (permissionPersisted) {
            onBackupFolderSelected(
                OperationalUri.from(uri),
                safeFlags,
                resolveBackupFolderDisplayName(context, uri),
                selectionIntent
            )
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.backup_failed))
            }
        }
    }
    val restoreFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        val resultFlags = result.data?.flags ?: 0
        val persistableFlags = resultFlags and (
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
        val safeFlags = if (persistableFlags == 0) {
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        } else {
            persistableFlags
        }
        val permissionPersisted = runCatching {
            context.contentResolver.takePersistableUriPermission(uri, safeFlags)
        }.isSuccess
        if (permissionPersisted) {
            onAutoRestoreFolderSelected(
                OperationalUri.from(uri),
                safeFlags,
                resolveBackupFolderDisplayName(context, uri)
            )
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.restore_auto_failed))
            }
        }
    }
    val encryptedBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            pendingEncryptedBackupDestination = OperationalUri.from(uri)
        }
    }
    val encryptedRestoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingEncryptedRestoreSource = OperationalUri.from(uri)
        }
    }

    LaunchedEffect(pendingBackupFolderIntent) {
        val intent = pendingBackupFolderIntent ?: return@LaunchedEffect
        activeBackupFolderIntent = intent
        onBackupFolderPickerConsumed()
        backupFolderLauncher.launch(createBackupFolderPickerIntent())
    }
    val chooseBackupFolder = {
        activeBackupFolderIntent = BackupFolderSelectionIntent.Neutral
        backupFolderLauncher.launch(createBackupFolderPickerIntent())
    }
    val openRestorePreview = {
        if (backupSettings.treeUri != null &&
            backupSettings.folderAccessState == BackupFolderAccessState.AVAILABLE
        ) {
            onAutoRestoreFromBackupFolder()
        } else {
            restoreFolderLauncher.launch(createBackupFolderPickerIntent())
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_data_backup)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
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
                    bottom = metrics.adaptivePolicy.bottomBarContentPadding
                ),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space20)
            ) {
                item {
                    BackupStatusCard(
                        backupSettings = backupSettings,
                        isBackupRunning = isBackupRunning,
                        onBackupNow = onBackupNow
                    )
                }
                item {
                    SettingsSectionCard(title = stringResource(R.string.backup_auto_title)) {
                        BackupToggleRow(
                            title = stringResource(R.string.backup_auto_enable_title),
                            subtitle = autoBackupSubtitle(backupSettings),
                            checked = backupSettings.autoBackupEnabled,
                            onCheckedChange = onAutoBackupToggleRequested,
                            onClick = {
                                onAutoBackupToggleRequested(!backupSettings.autoBackupEnabled)
                            }
                        )
                        BackupFolderRow(
                            title = stringResource(R.string.backup_folder_title),
                            subtitle = backupFolderDisplayName(backupSettings),
                            actionLabel = backupChangeFolderLabel(backupSettings),
                            last = true,
                            onClick = {
                                if (backupSettings.treeUri == null) {
                                    chooseBackupFolder()
                                } else {
                                    onChangeBackupFolder()
                                }
                            }
                        )
                    }
                }
                item {
                    SettingsSectionCard(title = stringResource(R.string.encrypted_backup_title)) {
                        EncryptedBackupRow(
                            isCreating = encryptedBackupState.isCreating,
                            isRestoring = encryptedBackupState.isRestoring,
                            onCreate = {
                                encryptedBackupLauncher.launch(defaultBdbakFileName())
                            },
                            onRestore = {
                                encryptedRestoreLauncher.launch(
                                    arrayOf(
                                        "application/octet-stream",
                                        "application/x-bdbak",
                                        "*/*"
                                    )
                                )
                            }
                        )
                    }
                }
                item {
                    SettingsSectionCard(title = stringResource(R.string.restore_auto_title)) {
                        GroupedSettingsRow(
                            icon = Icons.Default.Restore,
                            title = stringResource(R.string.restore_auto_title),
                            subtitle = stringResource(R.string.restore_auto_desc),
                            forceExpandedText = true,
                            trailing = {
                                SettingsSmallAction(
                                    label = stringResource(R.string.restore_auto_choose_folder),
                                    onClick = openRestorePreview
                                )
                            },
                            last = true,
                            onClick = openRestorePreview
                        )
                    }
                }
                item {
                    BackupSafetyNote()
                }
            }
        }

        if (autoRestoreState.isLoading || autoRestoreState.previews.isNotEmpty()) {
            AutoRestorePreviewSheet(
                state = autoRestoreState,
                onSelected = onAutoRestorePreviewSelected,
                onRunRestore = onRunAutoRestore,
                onDismiss = onDismissAutoRestore
            )
        }
        pendingEncryptedBackupDestination?.let { destination ->
            EncryptedBackupPasswordDialog(
                title = stringResource(R.string.encrypted_backup_password_title),
                body = stringResource(R.string.encrypted_backup_password_body),
                confirmLabel = stringResource(R.string.encrypted_backup_create_action),
                isRunning = encryptedBackupState.isCreating,
                onConfirm = { password ->
                    pendingEncryptedBackupDestination = null
                    onCreateEncryptedBackup(destination, password)
                },
                onDismiss = { pendingEncryptedBackupDestination = null }
            )
        }
        pendingEncryptedRestoreSource?.let { source ->
            EncryptedBackupPasswordDialog(
                title = stringResource(R.string.encrypted_restore_password_title),
                body = stringResource(R.string.encrypted_restore_password_body),
                confirmLabel = stringResource(R.string.encrypted_restore_action),
                isRunning = encryptedBackupState.isRestoring,
                onConfirm = { password ->
                    pendingEncryptedRestoreSource = null
                    onRestoreEncryptedBackup(source, password)
                },
                onDismiss = { pendingEncryptedRestoreSource = null }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignatureSettingsScreen(
    isPro: Boolean,
    savedSignature: SignatureItem?,
    snackbarHostState: SnackbarHostState,
    onDeleteSignature: () -> Unit,
    onSignatureFromImage: (OperationalUri) -> Unit,
    onSignatureFromPdf: (OperationalUri) -> Unit,
    onSignaturePaywallClick: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val palette = settingsPalette()
    var showSignatureSourceSheet by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    val scannerClient = remember { ScannerClient(ScannerOptionsFactory()) }
    val scanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        when (val scanResult = scannerClient.parseResult(result.resultCode, result.data)) {
            is ScannerResult.PdfReady -> onSignatureFromPdf(OperationalUri.from(scanResult.uri))
            else -> Unit
        }
        showSignatureSourceSheet = false
    }
    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onSignatureFromImage(OperationalUri.from(uri))
        showSignatureSourceSheet = false
    }
    val requestSignatureSource = {
        if (isPro) {
            showSignatureSourceSheet = true
        } else {
            onSignaturePaywallClick()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_my_signature)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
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
                    bottom = metrics.adaptivePolicy.bottomBarContentPadding
                ),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space20)
            ) {
                item {
                    SettingsSectionCard(title = stringResource(R.string.settings_signature_section_title)) {
                        MySignatureSection(
                            savedSignature = savedSignature,
                            onAddClick = requestSignatureSource,
                            onReplaceClick = requestSignatureSource,
                            onDeleteClick = { showDeleteConfirmation = true }
                        )
                    }
                }
                item {
                    SignatureTrustCard()
                }
            }
        }

        if (showSignatureSourceSheet) {
            SignatureSourceSelectionSheet(
                onScan = {
                    val activity = context as? Activity ?: return@SignatureSourceSelectionSheet
                    scannerClient.startScan(
                        activity = activity,
                        launcher = scanLauncher,
                        pageLimit = 1,
                        onFailure = { _, _ -> }
                    )
                },
                onPick = { imageLauncher.launch("image/*") },
                onDismiss = { showSignatureSourceSheet = false }
            )
        }

        if (showDeleteConfirmation) {
            DeleteSignatureConfirmationDialog(
                onConfirm = onDeleteSignature,
                onDismiss = { showDeleteConfirmation = false }
            )
        }
    }
}
@Composable
private fun SettingsProCard(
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
private fun SettingsSectionCard(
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
private fun GroupedSettingsRow(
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
private fun DataBackupSettingsRows(
    backupSettings: BackupSettings,
    isBackupRunning: Boolean,
    onAutoBackupToggleRequested: (Boolean) -> Unit,
    onBackupNow: () -> Unit,
    onChangeFolder: () -> Unit,
    onRefreshAccess: () -> Unit,
    onRestoreAutoBackup: () -> Unit
) {
    GroupedSettingsRow(
        icon = Icons.Default.Storage,
        title = stringResource(R.string.backup_warning_title),
        subtitle = stringResource(R.string.backup_warning_desc),
        onClick = onRefreshAccess
    )
    GroupedSettingsRow(
        icon = Icons.Default.Security,
        title = stringResource(R.string.backup_auto_title),
        subtitle = autoBackupSubtitle(backupSettings),
        trailing = {
            BackupRowActions(
                showChangeFolder = backupSettings.treeUri != null,
                changeFolderLabel = backupChangeFolderLabel(backupSettings),
                onChangeFolder = onChangeFolder
            ) {
                Switch(
                    checked = backupSettings.autoBackupEnabled,
                    onCheckedChange = onAutoBackupToggleRequested
                )
            }
        },
        onClick = {
            onAutoBackupToggleRequested(!backupSettings.autoBackupEnabled)
        }
    )
    GroupedSettingsRow(
        icon = Icons.Default.Lock,
        title = stringResource(R.string.backup_now),
        subtitle = manualBackupSubtitle(backupSettings),
        trailing = {
            BackupRowActions(
                showChangeFolder = backupSettings.treeUri != null,
                changeFolderLabel = backupChangeFolderLabel(backupSettings),
                onChangeFolder = onChangeFolder
            ) {
                SettingsSmallAction(
                    label = if (isBackupRunning) {
                        stringResource(R.string.backup_running)
                    } else {
                        stringResource(R.string.backup_now_action)
                    },
                    onClick = {
                        if (!isBackupRunning) onBackupNow()
                    }
                )
            }
        },
        onClick = {
            if (!isBackupRunning) onBackupNow()
        }
    )
    GroupedSettingsRow(
        icon = Icons.Default.Restore,
        title = stringResource(R.string.restore_auto_title),
        subtitle = stringResource(R.string.restore_auto_desc),
        trailing = {
            SettingsSmallAction(
                label = stringResource(R.string.restore_auto_choose_folder),
                onClick = onRestoreAutoBackup
            )
        },
        last = true,
        onClick = onRestoreAutoBackup
    )
}

@Composable
private fun BackupStatusCard(
    backupSettings: BackupSettings,
    isBackupRunning: Boolean,
    onBackupNow: () -> Unit
) {
    val palette = settingsPalette()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.xl),
        color = palette.primaryCont,
        border = BorderStroke(BeamUi.borderThin, palette.outlineStrong)
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space20),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space16)
            ) {
                Surface(
                    modifier = Modifier.size(BeamUi.settingsProIconContainer),
                    shape = RoundedCornerShape(BeamUi.settingsProIconRadius),
                    color = palette.primary
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = palette.onPrimary,
                            modifier = Modifier.size(BeamUi.iconLg)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                ) {
                    Text(
                        text = stringResource(R.string.backup_status_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Clip
                    )
                    Text(
                        text = manualBackupSubtitle(backupSettings),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 4,
                        overflow = TextOverflow.Clip
                    )
                }
            }
            SettingsSmallAction(
                label = if (isBackupRunning) {
                    stringResource(R.string.backup_running)
                } else {
                    stringResource(R.string.backup_now_action)
                },
                onClick = {
                    if (!isBackupRunning) onBackupNow()
                }
            )
        }
    }
}

@Composable
private fun EncryptedBackupRow(
    isCreating: Boolean,
    isRestoring: Boolean,
    onCreate: () -> Unit,
    onRestore: () -> Unit
) {
    val isBusy = isCreating || isRestoring
    GroupedSettingsRow(
        icon = Icons.Default.Lock,
        title = stringResource(R.string.encrypted_backup_title),
        subtitle = if (isCreating) {
            stringResource(R.string.encrypted_backup_creating)
        } else if (isRestoring) {
            stringResource(R.string.encrypted_restore_running)
        } else {
            stringResource(R.string.encrypted_backup_desc)
        },
        forceExpandedText = true,
        trailing = {
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
                SettingsSmallAction(
                    label = stringResource(R.string.encrypted_backup_create_action),
                    enabled = !isBusy,
                    onClick = onCreate
                )
                SettingsSmallAction(
                    label = stringResource(R.string.encrypted_restore_action),
                    enabled = !isBusy,
                    onClick = onRestore
                )
            }
        },
        last = true,
        onClick = if (isBusy) null else onCreate
    )
}

@Composable
private fun EncryptedBackupPasswordDialog(
    title: String,
    body: String,
    confirmLabel: String,
    isRunning: Boolean,
    onConfirm: (CharArray) -> Unit,
    onDismiss: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    val canConfirm = password.length >= MIN_BDBAK_PASSWORD_LENGTH && !isRunning
    AlertDialog(
        onDismissRequest = {
            if (!isRunning) {
                password = ""
                onDismiss()
            }
        },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space12)) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.encrypted_backup_password_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !isRunning,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.encrypted_backup_password_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = settingsPalette().textSub
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = canConfirm,
                onClick = {
                    val chars = password.toCharArray()
                    password = ""
                    onConfirm(chars)
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isRunning,
                onClick = {
                    password = ""
                    onDismiss()
                }
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

private fun defaultBdbakFileName(): String =
    "beamdocs-${System.currentTimeMillis()}.bdbak"

private const val MIN_BDBAK_PASSWORD_LENGTH = 8

@Composable
private fun BackupToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    val palette = settingsPalette()
    BackupPlainRow(
        title = title,
        subtitle = subtitle,
        trailing = {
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
        },
        onClick = onClick
    )
}

@Composable
private fun BackupFolderRow(
    title: String,
    subtitle: String,
    actionLabel: String,
    last: Boolean,
    onClick: () -> Unit
) {
    val palette = settingsPalette()
    BackupPlainRow(
        title = title,
        subtitle = subtitle,
        trailing = {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = palette.primary,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        last = last,
        onClick = onClick
    )
}

@Composable
private fun BackupPlainRow(
    title: String,
    subtitle: String,
    trailing: @Composable () -> Unit,
    last: Boolean = false,
    onClick: () -> Unit
) {
    val palette = settingsPalette()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val adaptivePolicy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        val compactRow = maxWidth < 420.dp
        val stackTrailing = adaptivePolicy.useLargeTextRows
        Column {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (stackTrailing) BeamUi.largeTextRowMinHeight else BeamUi.settingsRowMinHeight)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = title,
                        onClick = onClick
                    )
                    .padding(horizontal = BeamUi.space16, vertical = BeamUi.settingsRowVerticalPadding),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = if (stackTrailing) Alignment.Top else Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.text,
                            fontWeight = FontWeight.Bold,
                            maxLines = if (stackTrailing) 3 else 2,
                            overflow = TextOverflow.Clip
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textMuted,
                            maxLines = when {
                                adaptivePolicy.isExtremeFontScale -> 5
                                adaptivePolicy.isVeryLargeFontScale || compactRow -> 4
                                else -> 3
                            },
                            overflow = TextOverflow.Clip
                        )
                    }
                    if (!stackTrailing) {
                        trailing()
                    }
                }
                if (stackTrailing) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        trailing()
                    }
                }
            }
            if (!last) {
                HorizontalDivider(color = palette.borderSoft)
            }
        }
    }
}

@Composable
private fun BackupSafetyNote() {
    val palette = settingsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space8, vertical = BeamUi.space12),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = null,
            tint = palette.textTertiary,
            modifier = Modifier.size(BeamUi.iconSm)
        )
        Text(
            text = stringResource(R.string.backup_android_folder_note),
            style = MaterialTheme.typography.bodySmall,
            color = palette.textTertiary,
            maxLines = 4,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
private fun SignatureTrustCard() {
    val palette = settingsPalette()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.lg),
        color = palette.surface,
        border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
    ) {
        Row(
            modifier = Modifier.padding(BeamUi.space16),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(BeamUi.iconMd)
            )
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
                Text(
                    text = stringResource(R.string.settings_signature_private_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.signature_local_private_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSub,
                    maxLines = 4,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

@Composable
private fun BackupRowActions(
    showChangeFolder: Boolean,
    changeFolderLabel: String,
    onChangeFolder: () -> Unit,
    primary: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8),
        horizontalAlignment = Alignment.Start
    ) {
        primary()
        if (showChangeFolder) {
            SettingsSmallAction(
                label = changeFolderLabel,
                onClick = onChangeFolder
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AutoRestorePreviewSheet(
    state: AutoRestoreUiState,
    onSelected: (com.rafaelpaula.beamdocs.backup.data.AutoRestoreSelectedRef) -> Unit,
    onRunRestore: () -> Unit,
    onDismiss: () -> Unit
) {
    val restoreFinished = state.lastResult != null && !state.isRunning
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = BeamUi.sheetMaxHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = BeamUi.sheetHorizontalPadding, vertical = BeamUi.sheetVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Text(
                text = stringResource(R.string.restore_auto_preview_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (state.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    text = stringResource(R.string.restore_auto_preview_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = stringResource(R.string.restore_auto_copy_notice),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                state.previews.forEach { preview ->
                    val selected = preview.selectedRef == state.selectedRef
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(BeamRadius.md),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            width = if (selected) BeamUi.borderThin else BeamUi.borderHairline,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                            }
                        ),
                        onClick = { onSelected(preview.selectedRef) }
                    ) {
                        Column(
                            modifier = Modifier.padding(BeamUi.space12),
                            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = selected, onClick = { onSelected(preview.selectedRef) })
                                Spacer(Modifier.width(BeamUi.space8))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(
                                            R.string.restore_auto_source,
                                            preview.selectedRef.sourceLabel
                                        ),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = preview.selectedRef.manifestIdentity,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = stringResource(
                                    R.string.restore_auto_preview_counts,
                                    preview.restorableCount,
                                    preview.skippedCount
                                ),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = stringResource(
                                    R.string.restore_auto_updated_at,
                                    formatBackupTimestamp(preview.selectedRef.backupUpdatedAt)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (preview.folderNames.isNotEmpty()) {
                                Text(
                                    text = stringResource(
                                        R.string.restore_auto_folders,
                                        preview.folderNames.joinToString()
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                state.lastResult?.let { result ->
                    Text(
                        text = stringResource(
                            R.string.restore_auto_result_summary,
                            result.restored,
                            result.skipped,
                            result.failed
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        if (restoreFinished) {
                            onDismiss()
                        } else {
                            onRunRestore()
                        }
                    },
                    enabled = restoreFinished || (state.selectedRef != null && !state.isRunning),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = BeamUi.buttonHeight)
                ) {
                    Text(
                        text = when {
                            state.isRunning -> stringResource(R.string.restore_auto_running)
                            restoreFinished -> stringResource(R.string.close)
                            else -> stringResource(R.string.restore_auto_run)
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Clip,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.height(BeamUi.space12))
        }
    }
}

@Composable
private fun autoBackupSubtitle(settings: BackupSettings): String =
    when {
        settings.treeUri == null -> stringResource(R.string.backup_auto_choose_folder_first)
        settings.folderAccessState == BackupFolderAccessState.ACCESS_LOST ->
            stringResource(R.string.backup_auto_access_lost_desc)
        settings.autoBackupEnabled -> stringResource(
            R.string.backup_auto_enabled_folder_desc,
            backupFolderDisplayName(settings)
        )
        else -> stringResource(
            R.string.backup_auto_disabled_folder_desc,
            backupFolderDisplayName(settings)
        )
    }

@Composable
private fun manualBackupSubtitle(settings: BackupSettings): String =
    when {
        settings.treeUri == null -> stringResource(R.string.backup_manual_choose_folder_desc)
        settings.folderAccessState == BackupFolderAccessState.ACCESS_LOST -> stringResource(
            R.string.backup_manual_access_lost_desc,
            backupFolderDisplayName(settings)
        )
        else -> stringResource(
            R.string.backup_manual_folder_desc,
            backupFolderDisplayName(settings),
            backupLastOutcomeText(settings)
        )
    }

@Composable
private fun backupChangeFolderLabel(settings: BackupSettings): String =
    when {
        settings.treeUri == null -> stringResource(R.string.backup_choose_folder_action)
        settings.folderAccessState == BackupFolderAccessState.ACCESS_LOST ->
            stringResource(R.string.backup_choose_folder_again)
        else -> stringResource(R.string.backup_change_folder)
    }

@Composable
private fun backupFolderDisplayName(settings: BackupSettings): String =
    settings.folderDisplayName?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.backup_folder_display_fallback)

@Composable
private fun backupLastOutcomeText(settings: BackupSettings): String =
    when (settings.lastOutcome) {
        BackupLastOutcomeState.NEVER_RUN -> stringResource(R.string.backup_last_never)
        BackupLastOutcomeState.COMPLETED -> stringResource(
            R.string.backup_last_completed,
            settings.lastExportedCount
        )
        BackupLastOutcomeState.COMPLETED_WITH_ISSUES -> stringResource(
            R.string.backup_last_completed_with_issues,
            settings.lastExportedCount,
            settings.lastSkippedCount,
            settings.lastFailedCount
        )
        BackupLastOutcomeState.FAILED -> stringResource(R.string.backup_last_failed)
    }

private fun formatBackupTimestamp(timestampMillis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(timestampMillis))

private fun createBackupFolderPickerIntent(): Intent =
    Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        addFlags(Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)
    }

private fun resolveBackupFolderDisplayName(context: Context, treeUri: Uri): String {
    val documentUri = runCatching {
        DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri)
        )
    }.getOrNull() ?: return context.getString(R.string.backup_folder_display_fallback)
    val projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
    return runCatching {
        context.contentResolver.query(documentUri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(0)?.takeIf { it.isNotBlank() }
            } else {
                null
            }
        }
    }.getOrNull() ?: context.getString(R.string.backup_folder_display_fallback)
}

@Composable
private fun SettingsSmallAction(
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
            text = stringResource(R.string.privacy_local_only) + " · " + stringResource(R.string.privacy_no_cloud),
            style = MaterialTheme.typography.labelSmall,
            color = palette.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
private fun SettingsTrustFooterLargeText() {
    val palette = settingsPalette()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val adaptivePolicy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        val footerText = stringResource(R.string.privacy_local_only) + " · " + stringResource(R.string.privacy_no_cloud)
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
private fun SettingsPrivacyScreen(
    appLockEnabled: Boolean,
    snackbarHostState: SnackbarHostState,
    onAppLockChanged: (Boolean) -> Unit,
    onNavigateBack: () -> Unit
) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.privacy)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        }
    ) { padding ->
        BeamAdaptiveContent(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) { metrics ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = metrics.screenPaddingHorizontal,
                    vertical = BeamUi.space16
                ),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space20)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
                    Text(
                        text = stringResource(R.string.privacy_beamdocs_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = stringResource(R.string.privacy_beamdocs_body_short),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                AppLockPrivacyRow(
                    enabled = appLockEnabled,
                    onCheckedChange = onAppLockChanged
                )
            }
            item {
                PrivacySection(
                    icon = Icons.Default.Storage,
                    title = stringResource(R.string.privacy_local_storage),
                    body = stringResource(R.string.privacy_local_storage_desc)
                )
            }
            item {
                PrivacySection(
                    icon = Icons.Default.Lock,
                    title = stringResource(R.string.privacy_no_cloud),
                    body = stringResource(R.string.privacy_no_cloud_desc)
                )
            }
            item {
                PrivacySection(
                    icon = Icons.Default.Share,
                    title = stringResource(R.string.privacy_share_to_apps),
                    body = stringResource(R.string.privacy_share_to_apps_desc)
                )
            }
        }
        } // close BeamAdaptiveContent
    }
}

@Composable
private fun PrivacySection(
    icon: ImageVector,
    title: String,
    body: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(BeamUi.space16))
        Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AppLockPrivacyRow(
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.lg),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(BeamUi.borderThin, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(BeamUi.space16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space16)
        ) {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Text(
                    text = stringResource(R.string.app_lock_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.app_lock_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageSelectionSheet(
    currentLanguage: String,
    onLanguageSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius)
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
private fun ThemeSelectionSheet(
    currentTheme: ThemeMode,
    onThemeSelected: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius)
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

private fun Context.isDeviceCredentialAvailableForSettings(): Boolean =
    keyguardManagerForSettings()?.isDeviceSecure == true

private fun Context.createAppLockCredentialIntentForSettings(): Intent? =
    keyguardManagerForSettings()?.createConfirmDeviceCredentialIntent(
        getString(R.string.app_lock_prompt_title),
        getString(R.string.app_lock_prompt_body)
    )

private fun Context.keyguardManagerForSettings(): KeyguardManager? =
    getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
