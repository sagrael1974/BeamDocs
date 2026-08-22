package com.rafaelpaula.beamdocs.settings.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.components.AutoRestorePreviewSheet
import com.rafaelpaula.beamdocs.settings.ui.components.EncryptedBackupPasswordDialog
import com.rafaelpaula.beamdocs.settings.ui.content.BackupEncryptedSection
import com.rafaelpaula.beamdocs.settings.ui.content.BackupPdfCopiesSection
import com.rafaelpaula.beamdocs.settings.ui.content.BackupSafetyNote

/**
 * The Backup screen: the recommended encrypted archive, and the advanced plain PDF copies.
 *
 * The screen owns the folder picker and the overlays; each section renders itself from the slice
 * of [BackupSettingsBinding] it belongs to, so no section carries an argument list of its own.
 * Whether a flow may use the remembered folder is decided by [BackupFolderSelectionPolicy] rather
 * than restated here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BackupSettingsScreen(
    binding: BackupSettingsBinding,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit
) {
    var pendingEncryptedRestoreSource by remember { mutableStateOf<OperationalUri?>(null) }
    val folderPicker = rememberBackupFolderPicker(binding.folder)
    val encryptedRestoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { picked ->
        if (picked != null) {
            pendingEncryptedRestoreSource = OperationalUri.from(picked)
        }
    }

    val onFolderClick = {
        if (binding.settings.treeUri == null) {
            folderPicker.launch(BackupFolderSelectionIntent.Neutral)
        } else {
            binding.folder.onChangeFolder()
        }
    }
    val onOpenRestorePreview = {
        if (BackupFolderSelectionPolicy.shouldPromptForFolder(binding.settings)) {
            folderPicker.launch(BackupFolderSelectionIntent.RestoreAuto)
        } else {
            binding.autoRestore.onRestoreFromBackupFolder()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BackupSettingsTopBar(onNavigateBack = onNavigateBack) }
    ) { padding ->
        BackupSettingsContent(
            binding = binding,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            onFolderClick = onFolderClick,
            onRestoreFromFile = { encryptedRestoreLauncher.launch(ENCRYPTED_ARCHIVE_MIME_TYPES) },
            onOpenRestorePreview = onOpenRestorePreview
        )

        BackupSettingsOverlays(
            binding = binding,
            pendingEncryptedRestoreSource = pendingEncryptedRestoreSource,
            onEncryptedRestoreSourceConsumed = { pendingEncryptedRestoreSource = null }
        )
    }
}

@Composable
private fun BackupSettingsContent(
    binding: BackupSettingsBinding,
    modifier: Modifier,
    onFolderClick: () -> Unit,
    onRestoreFromFile: () -> Unit,
    onOpenRestorePreview: () -> Unit
) {
    BeamAdaptiveContent(modifier = modifier) { metrics ->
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
                BackupEncryptedSection(
                    settings = binding.settings,
                    encrypted = binding.encrypted,
                    onFolderClick = onFolderClick,
                    onRestoreFromFile = onRestoreFromFile
                )
            }
            item {
                BackupPdfCopiesSection(
                    settings = binding.settings,
                    pdfCopies = binding.pdfCopies,
                    onOpenRestorePreview = onOpenRestorePreview
                )
            }
            item { BackupSafetyNote() }
        }
    }
}

/**
 * The three overlays the screen can open. Creating and restoring share one password dialog, but
 * only creating asks for a confirmation.
 */
@Composable
private fun BackupSettingsOverlays(
    binding: BackupSettingsBinding,
    pendingEncryptedRestoreSource: OperationalUri?,
    onEncryptedRestoreSourceConsumed: () -> Unit
) {
    val autoRestore = binding.autoRestore
    if (autoRestore.state.isLoading || autoRestore.state.previews.isNotEmpty()) {
        AutoRestorePreviewSheet(
            state = autoRestore.state,
            onSelected = autoRestore.onPreviewSelected,
            onRunRestore = autoRestore.onRunRestore,
            onDismiss = autoRestore.onDismiss
        )
    }
    if (binding.encrypted.state.isPasswordRequested) {
        EncryptedBackupPasswordDialog(
            title = stringResource(R.string.encrypted_backup_password_title),
            body = stringResource(R.string.encrypted_backup_password_body),
            confirmLabel = stringResource(R.string.encrypted_backup_create_action),
            isRunning = binding.encrypted.state.isCreating,
            requireConfirmation = true,
            onConfirm = binding.encrypted.onCreate,
            onDismiss = binding.encrypted.onDismissPassword
        )
    }
    pendingEncryptedRestoreSource?.let { source ->
        EncryptedBackupPasswordDialog(
            title = stringResource(R.string.encrypted_restore_password_title),
            body = stringResource(R.string.encrypted_restore_password_body),
            confirmLabel = stringResource(R.string.encrypted_restore_action),
            isRunning = binding.encrypted.state.isRestoring,
            requireConfirmation = false,
            onConfirm = { password ->
                onEncryptedRestoreSourceConsumed()
                binding.encrypted.onRestore(source, password)
            },
            onDismiss = onEncryptedRestoreSourceConsumed
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BackupSettingsTopBar(onNavigateBack: () -> Unit) {
    TopAppBar(
        title = { Text(stringResource(R.string.settings_data_backup)) },
        navigationIcon = {
            IconButton(onClick = onNavigateBack) {
                Icon(BeamIcons.Back, contentDescription = stringResource(R.string.cd_back))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
        )
    )
}

/** The archive has no registered type, so the picker offers the generic ones it can appear as. */
private val ENCRYPTED_ARCHIVE_MIME_TYPES = arrayOf(
    "application/octet-stream",
    "application/x-bdbak",
    "*/*"
)
