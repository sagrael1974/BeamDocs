package com.rafaelpaula.beamdocs.backup.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.rafaelpaula.beamdocs.backup.domain.AutoRestorePreview
import com.rafaelpaula.beamdocs.backup.domain.RestoreBackupSourceType
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.runCatchingNonSuspending
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExternalPdfBackupReader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: CoroutineDispatchers
) {
    private val manifestReader = AutoBackupManifestReader(context.contentResolver)
    private val manualManifestReader = ManualBackupManifestReader(context.contentResolver)

    suspend fun previewAutoRestore(treeUri: OperationalUri): List<AutoRestorePreview> =
        previewAutoRestore(treeUri.unwrapForOperation())

    suspend fun previewAutoRestore(treeUri: Uri): List<AutoRestorePreview> = withContext(dispatchers.io) {
        if (!hasPersistedReadPermission(treeUri)) return@withContext emptyList()
        runCatchingNonSuspending {
            findRestoreDirectories(treeUri).mapNotNull { sourceDir ->
                buildPreview(sourceDir)
            }.sortedByDescending { it.selectedRef.backupUpdatedAt }
        }.getOrDefault(emptyList())
    }

    internal suspend fun isSameManifest(ref: DataAutoRestoreSelectedRef): Boolean = withContext(dispatchers.io) {
        runCatchingNonSuspending {
            val latest = when (ref.sourceType) {
                RestoreBackupSourceType.AUTO -> manifestReader.readLatestCandidate(ref.sourceFolderUri, ref.sourceLabel)
                RestoreBackupSourceType.MANUAL -> manualManifestReader.readCandidate(ref.sourceFolderUri)
            } ?: return@runCatchingNonSuspending false
            latest.identity == ref.manifestIdentity &&
                latest.manifestUri == ref.manifestUri &&
                latest.updatedAt == ref.backupUpdatedAt
        }.getOrDefault(false)
    }

    private fun buildPreview(sourceDir: RestoreDirectory): AutoRestorePreview? {
        val candidate = when (sourceDir.sourceType) {
            RestoreBackupSourceType.AUTO -> manifestReader.readLatestCandidate(sourceDir.uri, sourceDir.sourceLabel)
            RestoreBackupSourceType.MANUAL -> manualManifestReader.readCandidate(sourceDir.uri)
        } ?: return null
        val previewEntries = AutoRestorePreviewPolicy.buildPreviewEntries(
            sourceLabel = candidate.sourceLabel,
            expectedAutoMonth = sourceDir.sourceLabel.takeIf { sourceDir.sourceType == RestoreBackupSourceType.AUTO },
            entries = candidate.entries,
            resolvePdfUri = { safePath -> findRelativeFile(sourceDir.uri, safePath) }
        )

        return AutoRestorePreview(
            selectedRef = DataAutoRestoreSelectedRef(
                sourceLabel = candidate.sourceLabel,
                sourceType = sourceDir.sourceType,
                manifestIdentity = candidate.identity,
                manifestUri = candidate.manifestUri,
                sourceFolderUri = sourceDir.uri,
                backupUpdatedAt = candidate.updatedAt,
                entries = previewEntries.validEntries
            ),
            restorableCount = previewEntries.validEntries.size,
            missingCount = previewEntries.missingCount,
            invalidCount = previewEntries.invalidCount,
            conflictCount = previewEntries.conflictCount,
            folderNames = previewEntries.validEntries
                .mapNotNull { it.manifestDocument.folderName?.trim()?.takeIf(String::isNotBlank) }
                .distinct()
                .sorted()
        )
    }

    private fun findRestoreDirectories(treeUri: Uri): List<RestoreDirectory> {
        val root = rootDocumentUri(treeUri)
        val rootName = queryDisplayName(root)
        if (rootName?.matches(MONTH_REGEX) == true) {
            return listOf(RestoreDirectory(rootName, RestoreBackupSourceType.AUTO, root))
        }
        if (manualManifestReader.readCandidate(root) != null) {
            return listOf(RestoreDirectory(rootName ?: "Manual", RestoreBackupSourceType.MANUAL, root))
        }

        val beamDocsRoot = when (rootName) {
            "BeamDocs" -> root
            else -> findChild(root, "BeamDocs", DocumentsContract.Document.MIME_TYPE_DIR)
        }
        val autoRoot = when (rootName) {
            "Auto" -> root
            else -> beamDocsRoot?.let { findChild(it, "Auto", DocumentsContract.Document.MIME_TYPE_DIR) }
        }
        val manualRoot = when (rootName) {
            "Manual" -> root
            else -> beamDocsRoot?.let { findChild(it, "Manual", DocumentsContract.Document.MIME_TYPE_DIR) }
        }

        val autoDirs = autoRoot?.let { rootUri ->
            listChildren(rootUri)
                .filter { it.mimeType == DocumentsContract.Document.MIME_TYPE_DIR && it.displayName.matches(MONTH_REGEX) }
                .map { RestoreDirectory(it.displayName, RestoreBackupSourceType.AUTO, it.uri) }
        }.orEmpty()
        val manualDirs = manualRoot?.let { rootUri ->
            listChildren(rootUri)
                .filter { it.mimeType == DocumentsContract.Document.MIME_TYPE_DIR }
                .map { RestoreDirectory(it.displayName, RestoreBackupSourceType.MANUAL, it.uri) }
        }.orEmpty()
        return autoDirs + manualDirs
    }

    private fun findRelativeFile(monthDir: Uri, relativePath: String): Uri? {
        val segments = relativePath.split('/').filter { it.isNotBlank() }
        if (segments.isEmpty()) return null
        var parent = monthDir
        segments.dropLast(1).forEach { segment ->
            parent = findChild(parent, segment, DocumentsContract.Document.MIME_TYPE_DIR) ?: return null
        }
        return findChild(parent, segments.last(), BACKUP_MIME_TYPE_PDF)
    }

    private fun hasPersistedReadPermission(treeUri: Uri): Boolean {
        return context.contentResolver.persistedUriPermissions.any { permission ->
            permission.uri == treeUri && permission.isReadPermission
        }
    }

    private fun rootDocumentUri(treeUri: Uri): Uri =
        DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri)
        )

    private fun findChild(parentUri: Uri, displayName: String, mimeType: String): Uri? =
        listChildren(parentUri)
            .firstOrNull { it.displayName == displayName && it.mimeType == mimeType }
            ?.uri

    private fun listChildren(parentUri: Uri): List<DocumentRef> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            parentUri,
            DocumentsContract.getDocumentId(parentUri)
        )
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val children = mutableListOf<DocumentRef>()
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                children += DocumentRef(
                    uri = DocumentsContract.buildDocumentUriUsingTree(parentUri, cursor.getString(idIndex)),
                    displayName = cursor.getString(nameIndex),
                    mimeType = cursor.getString(mimeIndex)
                )
            }
        }
        return children
    }

    private fun queryDisplayName(uri: Uri): String? {
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            if (cursor.moveToFirst()) return cursor.getString(index)
        }
        return null
    }

    private data class RestoreDirectory(
        val sourceLabel: String,
        val sourceType: RestoreBackupSourceType,
        val uri: Uri
    )
    private data class DocumentRef(val uri: Uri, val displayName: String, val mimeType: String)

    private companion object {
        val MONTH_REGEX = Regex("""\d{4}-\d{2}""")
    }
}
