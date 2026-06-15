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
    onAutoRestorePreviewSelected: (AutoRestoreSelectedRef) -> Unit,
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
    onSelected: (AutoRestoreSelectedRef) -> Unit,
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
