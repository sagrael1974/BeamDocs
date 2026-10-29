package com.rafaelpaula.beamdocs.settings.ui.backup

import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreErrorType
import com.rafaelpaula.beamdocs.backup.domain.AutoRestorePreview
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.platform.backup.BackupRepository
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.settings.ui.AutoRestoreUiState
import com.rafaelpaula.beamdocs.settings.ui.BackupSettingsEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Owns the auto-restore preview and run for Settings › Data & Backup.
 *
 * Restore reads a folder the user just picked, so it is kept apart from the backup-folder
 * bookkeeping around it: a restore preview may adopt the picked folder, but only once that folder
 * has proven to hold a restorable backup.
 *
 * All file work is delegated to [BackupRepository], which owns its dispatcher; nothing here picks
 * one.
 */
internal class AutoRestoreCoordinator(
    private val scope: CoroutineScope,
    private val repository: SettingsRepository,
    private val backupRepository: BackupRepository,
    private val emitEvent: suspend (BackupSettingsEvent) -> Unit,
) {
    private val _state = MutableStateFlow(AutoRestoreUiState())
    val state: StateFlow<AutoRestoreUiState> = _state.asStateFlow()
    private var previewGeneration = 0

    fun preview(uri: OperationalUri, flags: Int, folderDisplayName: String? = null) {
        scope.launch { previewNow(uri, flags, folderDisplayName) }
    }

    /**
     * The folder-selection path is already inside a coroutine and must finish before it returns.
     *
     * A cancelled preview shows nothing and only stops loading, and only while no newer preview has
     * started since.
     */
    suspend fun previewNow(uri: OperationalUri, flags: Int, folderDisplayName: String?) {
        val generation = ++previewGeneration
        _state.value = AutoRestoreUiState(isLoading = true)
        try {
            val previews = suspendRunCatching { backupRepository.previewAutoRestore(uri) }
                .getOrDefault(emptyList())
            if (previews.isNotEmpty() && flags != 0) {
                suspendRunCatching {
                    repository.saveBackupFolder(
                        uri = uri,
                        persistableFlags = flags,
                        folderDisplayName = folderDisplayName,
                        releasePreviousPermission = false
                    )
                }
            }
            showPreview(previews)
        } finally {
            if (generation == previewGeneration && _state.value.isLoading) {
                _state.value = AutoRestoreUiState()
            }
        }
    }

    fun previewFromBackupFolder(settings: BackupSettings) {
        val uriToken = settings.treeUri
        if (uriToken == null) {
            scope.launch { emitEvent(BackupSettingsEvent.ShowError(R.string.backup_choose_folder_first)) }
            return
        }
        if (settings.folderAccessState != BackupFolderAccessState.AVAILABLE) {
            scope.launch { emitEvent(BackupSettingsEvent.ShowError(R.string.backup_folder_access_lost)) }
            return
        }
        preview(uriToken.asOperationalUri(), 0)
    }

    fun select(ref: AutoRestoreSelectedRef) {
        _state.value = _state.value.copy(selectedRef = ref)
    }

    fun dismiss() {
        _state.value = AutoRestoreUiState()
    }

    fun run() {
        val selected = _state.value.selectedRef ?: return
        if (_state.value.isRunning) return
        scope.launch {
            _state.value = _state.value.copy(isRunning = true)
            val result = try {
                runRestore(selected)
            } finally {
                // The one reset, before reporting: once it runs a newer restore may start, and nothing
                // of this run may touch the state after that. A cancelled run may already have
                // committed documents, so it reports neither success nor "nothing changed".
                _state.value = _state.value.copy(isRunning = false)
            }
            _state.value = _state.value.copy(lastResult = result)
            emitEvent(BackupSettingsEvent.ShowMessage(result.toMessageRes()))
        }
    }

    /**
     * The use case counts every committed document itself and only throws before its first commit,
     * so a thrown failure really did leave the library unchanged. Cancellation is not a failure.
     */
    private suspend fun runRestore(selected: AutoRestoreSelectedRef): AutoRestoreResult =
        try {
            backupRepository.runAutoRestore(selected)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            AutoRestoreResult(0, selected.entryCount, 0, AutoRestoreErrorType.IO_FAILURE)
        }

    private suspend fun showPreview(previews: List<AutoRestorePreview>) {
        _state.value = AutoRestoreUiState(
            isLoading = false,
            previews = previews,
            selectedRef = previews.firstOrNull()?.selectedRef
        )
        if (previews.isEmpty()) {
            emitEvent(BackupSettingsEvent.ShowError(R.string.restore_auto_no_manifest))
        }
    }
}

private fun AutoRestoreResult.toMessageRes(): Int = when (errorType) {
    AutoRestoreErrorType.MANIFEST_CHANGED -> R.string.restore_auto_refresh_required
    AutoRestoreErrorType.NO_MANIFEST -> R.string.restore_auto_no_manifest
    AutoRestoreErrorType.ACCESS_LOST -> R.string.backup_folder_access_lost
    AutoRestoreErrorType.IO_FAILURE -> R.string.restore_auto_failed
    null -> when {
        skipped > 0 || failed > 0 -> R.string.restore_auto_finished_with_issues
        // Every PDF came back; only a folder or an OCR request did not. The sheet keeps the same
        // warning under its counters for mixed results.
        followUpFailed > 0 -> R.string.restore_auto_follow_up_issues
        else -> R.string.restore_auto_finished
    }
}
