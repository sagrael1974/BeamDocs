package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.paywall.PaywallSource

/**
 * The Settings route hosts.
 *
 * Each route owns one ViewModel and one screen, and none of them touches the platform: App Lock,
 * external destinations and the activity re-creation arrive as [SettingsPlatformHost] lambdas from
 * `:app`. Snackbar text is resolved with `stringResource` in composition rather than through an Android
 * context, so an event only ever carries a resource id across the boundary.
 */
/** What the root Settings route takes from the app shell it scrolls under. */
data class SettingsRouteChrome(
    /** Measured height of the floating bottom shell the Settings list scrolls under. */
    val bottomShellHeight: Dp,
    /**
     * The shell's snackbar host. The shell draws it above the bottom shell and its edge fade, where a
     * host inside the Settings list would sit under the fade.
     */
    val snackbarHostState: SnackbarHostState
)

@Composable
fun SettingsRoute(
    onNavigateToPrivacy: () -> Unit,
    onNavigateToBackup: () -> Unit,
    onNavigateToSignature: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    onAppLockConfirmed: () -> Unit,
    platform: SettingsPlatformHost,
    chrome: SettingsRouteChrome,
    viewModel: SettingsRootViewModel = hiltViewModel()
) {
    val snackbarHostState = chrome.snackbarHostState
    val generalState by viewModel.generalSettingsState.collectAsStateWithLifecycle()
    val proState by viewModel.debugProSettingsState.collectAsStateWithLifecycle()
    val privacyState by viewModel.privacySettingsState.collectAsStateWithLifecycle()
    val shadowStatsHistory by viewModel.shadowStatsHistory.collectAsStateWithLifecycle()
    var deviceLockRequired by remember { mutableStateOf(false) }

    // The one message this route raises itself; showing it needs a string, so it is resolved here
    // instead of in the callback that decides to raise it.
    val deviceLockRequiredMessage = stringResource(R.string.app_lock_device_lock_required)
    LaunchedEffect(deviceLockRequired) {
        if (deviceLockRequired) {
            snackbarHostState.showSnackbar(deviceLockRequiredMessage)
            deviceLockRequired = false
        }
    }

    val onAppLockChanged: (Boolean) -> Unit = { requestedEnabled ->
        when (
            AppLockTogglePolicy.toggleAction(
                requestedEnabled = requestedEnabled,
                deviceCredentialAvailable = platform.isDeviceCredentialAvailable()
            )
        ) {
            AppLockToggleAction.Disable -> viewModel.setAppLockEnabled(false)
            AppLockToggleAction.ShowDeviceLockRequired -> deviceLockRequired = true
            AppLockToggleAction.RequestDeviceCredential -> platform.requestDeviceCredential { result ->
                when (result) {
                    AppLockCredentialResult.Unavailable -> deviceLockRequired = true
                    is AppLockCredentialResult.Completed ->
                        when (AppLockTogglePolicy.credentialResultAction(result.resultCode)) {
                            AppLockCredentialAction.EnableAndConfirmUnlock -> {
                                viewModel.setAppLockEnabled(true)
                                onAppLockConfirmed()
                            }
                            AppLockCredentialAction.Ignore -> Unit
                        }
                }
            }
        }
    }

    SettingsScreen(
        binding = SettingsScreenBinding(
            general = SettingsGeneralBinding(
                themeMode = generalState.themeMode,
                currentLanguage = generalState.currentLanguage,
                documentNamingMode = generalState.documentNamingMode,
                onThemeChanged = viewModel::setThemeMode,
                onLanguageChanged = viewModel::setLanguage,
                onDocumentNamingModeChanged = viewModel::setDocumentNamingMode,
            ),
            privacy = SettingsPrivacyBinding(
                appLockEnabled = privacyState.appLockEnabled,
                screenshotsAllowed = privacyState.screenshotsAllowed,
                onAppLockChanged = onAppLockChanged,
                onScreenshotsAllowedChanged = viewModel::setScreenshotsAllowed,
                onPrivacyClick = onNavigateToPrivacy,
            ),
            pro = SettingsProBinding(
                isPro = proState.isPro,
                onUpgradeClick = { onNavigateToPaywall(PaywallSource.SETTINGS) },
                qaOverrideAvailable = proState.debugOverrideAvailable,
                qaOverrideEnabled = proState.debugOverrideEnabled,
                shadowStatsHistory = shadowStatsHistory,
                onQaOverrideChanged = viewModel::setDebugProOverrideEnabled,
            ),
            entries = SettingsEntriesBinding(
                hasSavedSignature = generalState.hasSavedSignature,
                onSignatureClick = onNavigateToSignature,
                onBackupClick = onNavigateToBackup,
            ),
            about = SettingsAboutBinding(
                versionName = viewModel.appVersion.versionName,
                versionCode = viewModel.appVersion.versionCode,
            ),
        ),
        bottomShellHeight = chrome.bottomShellHeight,
        platform = platform
    )
}

@Composable
fun BackupSettingsRoute(
    onNavigateBack: () -> Unit,
    viewModel: BackupSettingsViewModel = hiltViewModel()
) {
    val backupState by viewModel.backupSettingsState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingBackupFolderIntent by remember { mutableStateOf<BackupFolderSelectionIntent?>(null) }
    var pendingMessageRes by remember { mutableStateOf<Int?>(null) }

    BackupFolderAccessRefreshEffect(viewModel)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is BackupSettingsEvent.ShowError -> pendingMessageRes = event.messageRes
                is BackupSettingsEvent.ShowMessage -> pendingMessageRes = event.messageRes
                is BackupSettingsEvent.OpenBackupFolderPicker -> pendingBackupFolderIntent = event.intent
            }
        }
    }
    SnackbarMessageEffect(
        messageRes = pendingMessageRes,
        snackbarHostState = snackbarHostState,
        onShown = { pendingMessageRes = null }
    )

    BackupSettingsScreen(
        binding = BackupSettingsBinding(
            settings = backupState.backupSettings,
            folder = BackupFolderBinding(
                pendingIntent = pendingBackupFolderIntent,
                onPickerConsumed = { pendingBackupFolderIntent = null },
                onFolderPicked = viewModel::onBackupFolderPicked,
                onChangeFolder = viewModel::requestChangeBackupFolder,
            ),
            encrypted = BackupEncryptedBinding(
                state = backupState.encryptedBackupState,
                onRequestBackup = viewModel::requestEncryptedBackup,
                onDismissPassword = viewModel::dismissEncryptedBackupPassword,
                onCreate = viewModel::createEncryptedBackup,
                onRestore = viewModel::restoreEncryptedBackup,
            ),
            pdfCopies = BackupPdfCopiesBinding(
                isBackupRunning = backupState.isBackupRunning,
                onAutoBackupToggleRequested = viewModel::requestAutoBackupToggle,
                onBackupNow = viewModel::requestManualBackup,
            ),
            autoRestore = BackupAutoRestoreBinding(
                state = backupState.autoRestoreState,
                onRestoreFromBackupFolder = viewModel::previewAutoRestoreFromBackupFolder,
                onPreviewSelected = viewModel::selectAutoRestorePreview,
                onRunRestore = viewModel::runAutoRestore,
                onDismiss = viewModel::dismissAutoRestorePreview,
            ),
        ),
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack
    )
}

/**
 * Re-validates the remembered folder whenever the screen comes back to the foreground.
 *
 * A grant can be revoked outside the app, and the loss is otherwise only noticed when a backup
 * next tries to write. Re-validating also clears a stale access-lost state, which nothing else
 * can do without picking the folder again.
 */
@Composable
private fun BackupFolderAccessRefreshEffect(viewModel: BackupSettingsViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshBackupFolderAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

@Composable
fun SignatureSettingsRoute(
    onNavigateBack: () -> Unit,
    drawingSurface: SignatureDrawingSurface,
    viewModel: SignatureSettingsViewModel = hiltViewModel()
) {
    val signatureState by viewModel.signatureSettingsState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingMessageRes by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SignatureSettingsEvent.ShowError -> pendingMessageRes = event.messageRes
            }
        }
    }
    SnackbarMessageEffect(
        messageRes = pendingMessageRes,
        snackbarHostState = snackbarHostState,
        onShown = { pendingMessageRes = null }
    )

    SignatureSettingsScreen(
        savedSignature = signatureState.savedSignature,
        signatureBitmap = signatureState.signatureBitmap,
        isImportingSignature = signatureState.isImportingSignature,
        snackbarHostState = snackbarHostState,
        sources = remember(viewModel, drawingSurface) {
            SignatureSources(
                onImage = viewModel::saveSignatureFromImage,
                onPdf = viewModel::saveSignatureFromPdf,
                onDrawn = viewModel::saveDrawnSignature,
                drawingSurface = drawingSurface
            )
        },
        onDeleteSignature = viewModel::deleteSignature,
        onNavigateBack = onNavigateBack
    )
}

@Composable
fun SettingsPrivacyRoute(
    onNavigateBack: () -> Unit
) {
    SettingsPrivacyScreen(
        onNavigateBack = onNavigateBack
    )
}

/**
 * Shows a one-shot event message. The resource id crosses the ViewModel boundary and the string is
 * resolved in composition, so no route needs an Android context to report an outcome.
 */
@Composable
private fun SnackbarMessageEffect(
    messageRes: Int?,
    snackbarHostState: SnackbarHostState,
    onShown: () -> Unit
) {
    val message = messageRes?.let { stringResource(it) }
    LaunchedEffect(message) {
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onShown()
        }
    }
}
