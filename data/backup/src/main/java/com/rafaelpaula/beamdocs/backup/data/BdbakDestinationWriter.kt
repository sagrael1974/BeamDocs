package com.rafaelpaula.beamdocs.backup.data

import android.content.Context
import android.net.Uri
import androidx.annotation.VisibleForTesting
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Owns the destination file of a Backup BeamDocs run inside the remembered backup folder.
 *
 * The archive is never written under the name the user will later trust. The file is created with
 * its final, human-readable name so the provider can settle the extension, immediately renamed to a
 * `.part` companion, and renamed back only after the last entry lands. An interrupted run therefore
 * leaves a `.part` file, never a truncated `.bdbak`.
 *
 * Leftover `.part` files from a previous, interrupted run are removed when the next run starts —
 * with only a document URI from the system picker this was impossible, because that URI has no
 * reachable parent; a remembered tree does.
 */
@Singleton
class BdbakDestinationWriter @VisibleForTesting constructor(
    private val documentTree: BackupDocumentTree
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        AndroidBackupDocumentTree(context.contentResolver)
    )

    fun open(treeUri: OperationalUri, nowMillis: Long): BdbakDestinationResult {
        val tree = treeUri.unwrapForOperation()
        if (!documentTree.hasPersistedWritePermission(tree)) return BdbakDestinationResult.AccessLost
        val root = documentTree.rootDocumentUri(tree) ?: return BdbakDestinationResult.AccessLost
        val children = runCatching { documentTree.listChildren(root) }
            .getOrElse { return BdbakDestinationResult.AccessLost }

        children
            .filter { child -> child.displayName.endsWith(STALE_PART_SUFFIX, ignoreCase = true) }
            .forEach { child -> documentTree.deleteDocument(child.uri) }

        val requestedName = BackupNamePolicy.bdbakDisplayName(
            nowMillis = nowMillis,
            existingNames = children.map { child -> child.displayName }
        )
        val created = runCatching { documentTree.createDocument(root, BDBAK_MIME_TYPE, requestedName) }
            .getOrNull()
            ?: return BdbakDestinationResult.CreateFailed
        // The provider may adjust the name it was handed — a same-name file it resolved itself, or an
        // extension derived from the MIME type. Whatever it settled on is the name to rename back to.
        val finalName = documentTree.queryDisplayName(created) ?: requestedName
        val partUri = documentTree.renameDocument(created, finalName + PART_SUFFIX)
        if (partUri == null) {
            // Writing under the final name would leave a truncated file the user believes is a
            // valid backup. Failing before the first byte is the safer outcome.
            documentTree.deleteDocument(created)
            return BdbakDestinationResult.CreateFailed
        }
        return BdbakDestinationResult.Ready(BdbakDestination(partUri = partUri, finalName = finalName))
    }

    fun openStream(destination: BdbakDestination): OutputStream? =
        runCatching { documentTree.openOutputStream(destination.partUri, "w") }.getOrNull()

    /** Promotes the finished `.part` file to its final name. */
    fun finish(destination: BdbakDestination): Boolean =
        documentTree.renameDocument(destination.partUri, destination.finalName) != null

    fun discard(destination: BdbakDestination) {
        documentTree.deleteDocument(destination.partUri)
    }

    private companion object {
        const val BDBAK_MIME_TYPE = "application/octet-stream"
        const val PART_SUFFIX = ".part"
        const val STALE_PART_SUFFIX = BackupNamePolicy.BDBAK_EXTENSION + PART_SUFFIX
    }
}

class BdbakDestination internal constructor(
    internal val partUri: Uri,
    internal val finalName: String
)

sealed interface BdbakDestinationResult {
    class Ready(val destination: BdbakDestination) : BdbakDestinationResult

    /** The remembered folder is gone or its permission was revoked. */
    data object AccessLost : BdbakDestinationResult

    data object CreateFailed : BdbakDestinationResult
}
