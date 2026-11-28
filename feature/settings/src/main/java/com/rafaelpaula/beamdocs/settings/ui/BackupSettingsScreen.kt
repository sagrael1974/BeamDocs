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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.components.BeamSnackbarHost
import com.rafaelpaula.beamdocs.core.ui.components.BeamSubpageTopBar
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.launch.launchOrNoHandler
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.components.AutoRestorePreviewSheet
import com.rafaelpaula.beamdocs.settings.ui.components.EncryptedBackupCreateDialog
import com.rafaelpaula.beamdocs.settings.ui.components.EncryptedBackupPasswordDialog
import com.rafaelpaula.beamdocs.settings.ui.content.BackupEncryptedSection
import com.rafaelpaula.beamdocs.settings.ui.content.BackupPdfCopiesSection
import com.rafaelpaula.beamdocs.settings.ui.content.BackupSafetyNote
import com.rafaelpaula.beamdocs.settings.ui.content.BackupSectionDisclosure
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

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
    val showNoPickerMessage = rememberReplacingMessage(snackbarHostState)
    val noFolderPickerMessage = stringResource(R.string.error_backup_folder_no_picker)
    val noFilePickerMessage = stringResource(R.string.error_backup_file_no_picker)
    val folderPicker = rememberBackupFolderPicker(
        folder = binding.folder,
        onNoHandler = { showNoPickerMessage(noFolderPickerMessage) }
    )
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
        snackbarHost = { BeamSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BeamSubpageTopBar(
                title = stringResource(R.string.settings_data_backup),
                onNavigateBack = onNavigateBack
            )
        }
    ) { padding ->
        BackupSettingsContent(
            binding = binding,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            onFolderClick = onFolderClick,
            onRestoreFromFile = {
                // No result arrives when no app can pick the file, so no restore source is set.
                launchOrNoHandler(
                    launch = { encryptedRestoreLauncher.launch(ENCRYPTED_ARCHIVE_MIME_TYPES) },
                    onNoHandler = { showNoPickerMessage(noFilePickerMessage) }
                )
            },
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
internal fun BackupSettingsContent(
    binding: BackupSettingsBinding,
    modifier: Modifier,
    onFolderClick: () -> Unit,
    onRestoreFromFile: () -> Unit,
    onOpenRestorePreview: () -> Unit
) {
    // A new visit starts collapsed and recreation keeps the user's choice. Nothing the section
    // reports opens it on its own - not the settings arriving, a mirror switched on or a failure -
    // because the collapsed summary already shows those and the layout must not move by itself.
    var pdfCopiesExpanded by rememberSaveable { mutableStateOf(false) }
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
                    disclosure = BackupSectionDisclosure(
                        expanded = pdfCopiesExpanded,
                        onToggle = { pdfCopiesExpanded = !pdfCopiesExpanded }
                    ),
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
        EncryptedBackupCreateDialog(
            hasSavedSignature = binding.encrypted.state.hasSavedSignature,
            isRunning = binding.encrypted.state.isCreating,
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

/**
 * Shows a message on the screen's snackbar. A new message replaces the one still showing instead of
 * queueing behind it: cancelling `showSnackbar` dismisses its snackbar, so repeated taps on a picker
 * that cannot start never build a backlog.
 */
@Composable
private fun rememberReplacingMessage(snackbarHostState: SnackbarHostState): (String) -> Unit {
    val scope = rememberCoroutineScope()
    return remember(snackbarHostState, scope) {
        var current: Job? = null
        { message: String ->
            current?.cancel()
            current = scope.launch { snackbarHostState.showSnackbar(message) }
        }
    }
}

/** The archive has no registered type, so the picker offers the generic ones it can appear as. */
private val ENCRYPTED_ARCHIVE_MIME_TYPES = arrayOf(
    "application/octet-stream",
    "application/x-bdbak",
    "*/*"
)
