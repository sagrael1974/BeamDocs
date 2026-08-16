package com.rafaelpaula.beamdocs.core.platform.backup

import com.rafaelpaula.beamdocs.core.privacy.OperationalUri

/**
 * Outcome of persisting SAF access to a folder the user just picked.
 *
 * The caller passes the raw picker result and receives a decision; the flag
 * normalisation, the persistable-permission grant and the folder-name lookup all
 * happen behind [BackupRepository.persistBackupFolderAccess].
 */
sealed interface BackupFolderGrant {
    /**
     * Access is persisted. [persistedFlags] are the flags actually taken, and
     * [folderDisplayName] is null when the provider exposes no readable name —
     * the UI owns the fallback label.
     */
    data class Granted(
        val treeUri: OperationalUri,
        val persistedFlags: Int,
        val folderDisplayName: String?
    ) : BackupFolderGrant

    /** The grant could not be persisted; the remembered folder stays untouched. */
    data object Denied : BackupFolderGrant
}
