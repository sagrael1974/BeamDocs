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
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BackgroundDark
import com.rafaelpaula.beamdocs.core.ui.theme.BackgroundLight
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.SurfaceAltDark
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOptionsFactory
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.settings.ui.components.DeleteSignatureConfirmationDialog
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
    onAutoRestorePreviewSelected: (AutoRestoreSelectedRef) -> Unit,
    onDismissAutoRestore: () -> Unit,
    onRunAutoRestore: () -> Unit,
    onRequestEncryptedBackup: () -> Unit,
    onDismissEncryptedBackupPassword: () -> Unit,
    onCreateEncryptedBackup: (CharArray) -> Unit,
    onRestoreEncryptedBackup: (OperationalUri, CharArray) -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var activeBackupFolderIntent by remember { mutableStateOf<BackupFolderSelectionIntent?>(null) }
    var pendingEncryptedRestoreSource by remember { mutableStateOf<OperationalUri?>(null) }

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
                snackbarHostState.showSnackbar(
                    context.getString(
                        if (selectionIntent == BackupFolderSelectionIntent.RestoreAuto) {
                            R.string.restore_auto_failed
                        } else {
                            R.string.backup_failed
                        }
                    )
                )
            }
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
            activeBackupFolderIntent = BackupFolderSelectionIntent.RestoreAuto
            backupFolderLauncher.launch(createBackupFolderPickerIntent())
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
                        Icon(BeamIcons.Back, contentDescription = stringResource(R.string.cd_back))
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
                    BackupSettingsSection(
                        title = stringResource(R.string.backup_beamdocs_title),
                        description = stringResource(R.string.backup_beamdocs_desc),
                        recommended = stringResource(R.string.backup_beamdocs_recommended)
                    ) {
                        BackupFolderRow(
                            title = stringResource(R.string.backup_shared_folder_title),
                            subtitle = backupFolderSubtitle(backupSettings),
                            actionLabel = backupChangeFolderLabel(backupSettings),
                            onClick = {
                                if (backupSettings.treeUri == null) {
                                    chooseBackupFolder()
                                } else {
                                    onChangeBackupFolder()
                                }
                            }
                        )
                        BackupStatusRow(
                            title = stringResource(R.string.backup_beamdocs_last_title),
                            subtitle = encryptedBackupLastRunText(backupSettings)
                        )
                        BackupActionButton(
                            label = stringResource(R.string.backup_beamdocs_create_action),
                            icon = BeamIcons.Backup,
                            enabled = !encryptedBackupState.isCreating && !encryptedBackupState.isRestoring,
                            onClick = onRequestEncryptedBackup
                        )
                        BackupActionButton(
                            label = stringResource(R.string.backup_beamdocs_restore_action),
                            icon = BeamIcons.Restore,
                            enabled = !encryptedBackupState.isCreating && !encryptedBackupState.isRestoring,
                            outlined = true,
                            onClick = {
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
                    BackupSettingsSection(
                        title = stringResource(R.string.backup_pdf_copies_title),
                        description = stringResource(R.string.backup_pdf_copies_desc),
                        // The rank marker is a section label, never a title prefix: an
                        // "Advanced:" prefix does not survive PL/DE word order.
                        sectionLabel = stringResource(R.string.backup_advanced_section)
                    ) {
                        BackupToggleRow(
                            title = stringResource(R.string.backup_pdf_auto_title),
                            subtitle = autoBackupSubtitle(backupSettings),
                            checked = backupSettings.autoBackupEnabled,
                            onCheckedChange = onAutoBackupToggleRequested,
                            onClick = {
                                onAutoBackupToggleRequested(!backupSettings.autoBackupEnabled)
                            }
                        )
                        BackupStatusRow(
                            title = stringResource(R.string.backup_pdf_last_title),
                            subtitle = backupLastOutcomeText(backupSettings)
                        )
                        // Both PDF actions stay outlined so the only filled button on the
                        // screen belongs to the recommended encrypted backup.
                        BackupActionButton(
                            label = if (isBackupRunning) {
                                stringResource(R.string.backup_running)
                            } else {
                                stringResource(R.string.backup_pdf_copy_now_action)
                            },
                            icon = BeamIcons.Backup,
                            enabled = !isBackupRunning,
                            outlined = true,
                            onClick = onBackupNow
                        )
                        BackupActionButton(
                            label = stringResource(R.string.backup_pdf_restore_action),
                            icon = BeamIcons.Restore,
                            outlined = true,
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
        if (encryptedBackupState.isPasswordRequested) {
            EncryptedBackupPasswordDialog(
                title = stringResource(R.string.encrypted_backup_password_title),
                body = stringResource(R.string.encrypted_backup_password_body),
                confirmLabel = stringResource(R.string.encrypted_backup_create_action),
                isRunning = encryptedBackupState.isCreating,
                // A mistyped create password produces an archive nobody can ever open, and the
                // mistake only surfaces after a reinstall. Restore has no such trap.
                requireConfirmation = true,
                onConfirm = onCreateEncryptedBackup,
                onDismiss = onDismissEncryptedBackupPassword
            )
        }
        pendingEncryptedRestoreSource?.let { source ->
            EncryptedBackupPasswordDialog(
                title = stringResource(R.string.encrypted_restore_password_title),
                body = stringResource(R.string.encrypted_restore_password_body),
                confirmLabel = stringResource(R.string.encrypted_restore_action),
                isRunning = encryptedBackupState.isRestoring,
                requireConfirmation = false,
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
private fun BackupSettingsSection(
    title: String,
    description: String,
    recommended: String? = null,
    sectionLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = settingsPalette()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val adaptivePolicy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        val stackRecommended = recommended != null && adaptivePolicy.useLargeTextRows
        Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space10)) {
            if (sectionLabel != null) {
                BackupSectionLabel(label = sectionLabel, palette = palette)
            }
            if (stackRecommended) {
                Column(
                    modifier = Modifier.padding(horizontal = BeamUi.space20),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                ) {
                    BackupSectionTitle(title = title, palette = palette)
                    BackupSectionRecommended(recommended = recommended, palette = palette)
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = BeamUi.space20),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
                ) {
                    BackupSectionTitle(
                        title = title,
                        palette = palette,
                        modifier = Modifier.weight(1f)
                    )
                    if (recommended != null) {
                        BackupSectionRecommended(recommended = recommended, palette = palette)
                    }
                }
            }
            Text(
                text = description,
                modifier = Modifier.padding(horizontal = BeamUi.space20),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space8),
                content = content
            )
        }
    }
}

@Composable
private fun BackupSectionTitle(
    title: String,
    palette: SettingsPalette,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        modifier = modifier,
        style = MaterialTheme.typography.titleSmall,
        color = palette.textSub,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun BackupSectionLabel(
    label: String,
    palette: SettingsPalette
) {
    Text(
        text = label,
        modifier = Modifier.padding(horizontal = BeamUi.space20),
        style = MaterialTheme.typography.labelMedium,
        color = palette.textTertiary,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Clip
    )
}

@Composable
private fun BackupSectionRecommended(
    recommended: String,
    palette: SettingsPalette
) {
    Text(
        text = recommended,
        style = MaterialTheme.typography.labelMedium,
        color = palette.primary,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        textAlign = TextAlign.End
    )
}

@Composable
private fun BackupStatusRow(
    title: String,
    subtitle: String
) {
    val palette = settingsPalette()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space20, vertical = BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Clip
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textMuted,
            maxLines = 4,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
private fun BackupActionButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean = true,
    outlined: Boolean = false,
    onClick: () -> Unit
) {
    val modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = BeamUi.buttonHeight)
        .padding(horizontal = BeamUi.space20)
    val content: @Composable RowScope.() -> Unit = {
        Icon(imageVector = icon, contentDescription = null)
        Text(
            text = label,
            maxLines = 3,
            overflow = TextOverflow.Clip,
            textAlign = TextAlign.Center
        )
    }
    if (outlined) {
        OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier, content = content)
    } else {
        Button(onClick = onClick, enabled = enabled, modifier = modifier, content = content)
    }
}

@Composable
private fun EncryptedBackupPasswordDialog(
    title: String,
    body: String,
    confirmLabel: String,
    isRunning: Boolean,
    requireConfirmation: Boolean,
    onConfirm: (CharArray) -> Unit,
    onDismiss: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val longEnough = password.length >= MIN_BDBAK_PASSWORD_LENGTH
    val matches = !requireConfirmation || confirmation == password
    // The mismatch is only reported once the user has actually typed into the second field, not
    // while it is still empty by definition.
    val showMismatch = requireConfirmation && confirmation.isNotEmpty() && !matches
    val canConfirm = longEnough && matches && !isRunning
    val clear = {
        password = ""
        confirmation = ""
    }
    AlertDialog(
        onDismissRequest = {
            if (!isRunning) {
                clear()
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
                if (requireConfirmation) {
                    OutlinedTextField(
                        value = confirmation,
                        onValueChange = { confirmation = it },
                        label = { Text(stringResource(R.string.encrypted_backup_password_confirm_label)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        enabled = !isRunning,
                        isError = showMismatch,
                        supportingText = if (showMismatch) {
                            { Text(stringResource(R.string.encrypted_backup_password_mismatch)) }
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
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
                    clear()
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
                    clear()
                    onDismiss()
                }
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun encryptedBackupLastRunText(settings: BackupSettings): String {
    val at = settings.encryptedLastOutcomeAt
    return when {
        settings.encryptedLastOutcome == BackupLastOutcomeState.NEVER_RUN || at == null ->
            stringResource(R.string.encrypted_backup_last_never)
        settings.encryptedLastOutcome == BackupLastOutcomeState.FAILED -> stringResource(
            R.string.encrypted_backup_last_failed,
            formatBackupTimestamp(at)
        )
        settings.encryptedLastOutcome == BackupLastOutcomeState.COMPLETED_WITH_ISSUES -> stringResource(
            R.string.encrypted_backup_last_completed_with_issues,
            formatBackupTimestamp(at),
            settings.encryptedLastExportedCount,
            settings.encryptedLastSkippedCount
        )
        else -> stringResource(
            R.string.encrypted_backup_last_completed,
            formatBackupTimestamp(at),
            settings.encryptedLastExportedCount
        )
    }
}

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
    GroupedSettingsRow(
        icon = null,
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
    last: Boolean = false,
    onClick: () -> Unit
) {
    val palette = settingsPalette()
    GroupedSettingsRow(
        icon = null,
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
            imageVector = BeamIcons.Info,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AutoRestorePreviewSheet(
    state: AutoRestoreUiState,
    onSelected: (AutoRestoreSelectedRef) -> Unit,
    onRunRestore: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = settingsPalette()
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
                            palette.primaryCont
                        } else {
                            palette.surfaceMuted
                        },
                        border = BorderStroke(
                            width = if (selected) BeamUi.borderThin else BeamUi.borderHairline,
                            color = if (selected) {
                                palette.primary.copy(alpha = 0.32f)
                            } else {
                                palette.borderSoft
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
        settings.autoBackupEnabled && !settings.initialFullBackupCompleted ->
            stringResource(R.string.backup_auto_initial_full_pending)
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
private fun backupFolderSubtitle(settings: BackupSettings): String =
    when {
        settings.treeUri == null -> stringResource(R.string.backup_choose_folder_first)
        settings.folderAccessState == BackupFolderAccessState.ACCESS_LOST ->
            stringResource(R.string.backup_folder_access_lost)
        else -> backupFolderDisplayName(settings)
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
