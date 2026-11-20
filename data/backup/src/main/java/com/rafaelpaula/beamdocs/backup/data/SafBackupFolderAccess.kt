package com.rafaelpaula.beamdocs.backup.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.runCatchingNonSuspending
import com.rafaelpaula.beamdocs.core.platform.backup.BackupFolderGrant
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * SAF boundary for the backup folder the user picks: normalises the picker's grant flags, takes
 * the persistable permission and reads the folder name. Everything runs on the IO dispatcher, so
 * neither the composable nor the ViewModel touches a content provider.
 */
@Singleton
class SafBackupFolderAccess internal constructor(
    private val contentResolver: ContentResolver,
    private val documentTree: BackupDocumentTree,
    private val dispatchers: CoroutineDispatchers
) {
    @Inject
    constructor(@ApplicationContext context: Context, dispatchers: CoroutineDispatchers) : this(
        contentResolver = context.contentResolver,
        documentTree = AndroidBackupDocumentTree(context.contentResolver),
        dispatchers = dispatchers
    )

    suspend fun persist(treeUri: OperationalUri, pickerResultFlags: Int): BackupFolderGrant =
        withContext(dispatchers.io) {
            val uri = treeUri.unwrapForOperation()
            val flags = persistableFlags(pickerResultFlags)
            val persisted = runCatchingNonSuspending {
                contentResolver.takePersistableUriPermission(uri, flags)
            }.isSuccess
            if (persisted) {
                BackupFolderGrant.Granted(
                    treeUri = treeUri,
                    persistedFlags = flags,
                    folderDisplayName = resolveDisplayName(uri)
                )
            } else {
                BackupFolderGrant.Denied
            }
        }

    /**
     * Backup needs read and write. A picker result that carries neither flag is treated as a
     * provider that simply did not report them, not as a narrower grant.
     */
    private fun persistableFlags(pickerResultFlags: Int): Int =
        (pickerResultFlags and READ_WRITE_FLAGS).takeIf { it != 0 } ?: READ_WRITE_FLAGS

    private fun resolveDisplayName(treeUri: Uri): String? =
        runCatching {
            documentTree.rootDocumentUri(treeUri)?.let(documentTree::queryDisplayName)
        }.getOrNull()?.takeIf { it.isNotBlank() }

    private companion object {
        val READ_WRITE_FLAGS =
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}
