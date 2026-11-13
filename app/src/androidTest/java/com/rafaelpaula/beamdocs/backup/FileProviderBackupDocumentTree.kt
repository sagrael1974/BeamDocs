package com.rafaelpaula.beamdocs.backup

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.rafaelpaula.beamdocs.backup.data.BackupDocumentChild
import com.rafaelpaula.beamdocs.backup.data.BackupDocumentTree
import java.io.File
import java.io.OutputStream
import java.util.UUID

/**
 * A true content-URI archive target for the device tests: files under [root], served through the
 * app's FileProvider (`files/Documents/`), so a restore reads the archive the way it reads a picked
 * file.
 */
internal class FileProviderBackupDocumentTree(
    private val context: Context,
    private val root: File = File(context.filesDir, "Documents/BeamDocsQa-${UUID.randomUUID()}")
) : BackupDocumentTree {
    private val resolver: ContentResolver = context.contentResolver
    val treeUri: Uri = Uri.parse("content://beamdocs.test.backup/tree/root")

    init {
        root.mkdirs()
    }

    private val documents = linkedMapOf<Uri, BackupDocumentChild>()
    private val files = linkedMapOf<Uri, File>()
    var finishedArchiveUri: Uri? = null
        private set

    override fun hasPersistedWritePermission(treeUri: Uri): Boolean = treeUri == this.treeUri
    override fun rootDocumentUri(treeUri: Uri): Uri? = treeUri.takeIf { it == this.treeUri }
    override fun findChild(parentUri: Uri, displayName: String, mimeType: String): Uri? =
        documents.values.firstOrNull { it.displayName == displayName && it.mimeType == mimeType }?.uri
    override fun listChildren(parentUri: Uri): List<BackupDocumentChild> = documents.values.toList()

    override fun createDocument(parentUri: Uri, mimeType: String, displayName: String): Uri? {
        val file = File(root, displayName)
        if (!file.createNewFile()) return null
        val uri = uriFor(file)
        documents[uri] = BackupDocumentChild(uri, displayName, mimeType)
        files[uri] = file
        return uri
    }

    override fun renameDocument(uri: Uri, displayName: String): Uri? {
        val file = files[uri] ?: return null
        val renamed = File(root, displayName)
        if (!file.renameTo(renamed)) return null
        val child = documents[uri] ?: return null
        val renamedUri = uriFor(renamed)
        documents.remove(uri)
        files.remove(uri)
        documents[renamedUri] = child.copy(uri = renamedUri, displayName = displayName)
        files[renamedUri] = renamed
        if (!displayName.endsWith(".part")) finishedArchiveUri = renamedUri
        return renamedUri
    }

    override fun openOutputStream(uri: Uri, mode: String): OutputStream? = resolver.openOutputStream(uri, mode)
    override fun queryDisplayName(uri: Uri): String? = documents[uri]?.displayName
    override fun querySize(uri: Uri): Long? = files[uri]?.length()

    override fun deleteDocument(uri: Uri) {
        files.remove(uri)?.delete()
        documents.remove(uri)
    }

    fun displayNameOf(uri: Uri): String = requireNotNull(documents[uri]?.displayName)
    fun deleteAll() {
        documents.keys.toList().forEach(::deleteDocument)
        root.deleteRecursively()
    }

    private fun uriFor(file: File): Uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.provider",
        file
    )
}
