package com.rafaelpaula.beamdocs.backup.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.rafaelpaula.beamdocs.backup.domain.BackupErrorType
import com.rafaelpaula.beamdocs.backup.domain.BackupResult
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.RedactedUri
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExternalPdfBackupWriter internal constructor(
    private val pdfAccess: DocumentPdfAccess,
    private val privacyLogger: PrivacyLogger,
    private val documentTree: BackupDocumentTree,
    private val autoManifestReader: AutoBackupManifestReader,
    private val autoManifestWriter: AutoBackupManifestWriter,
    private val dispatchers: CoroutineDispatchers,
    private val clock: Clock
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        pdfAccess: DocumentPdfAccess,
        privacyLogger: PrivacyLogger,
        dispatchers: CoroutineDispatchers,
        clock: Clock
    ) : this(
        pdfAccess = pdfAccess,
        privacyLogger = privacyLogger,
        documentTree = AndroidBackupDocumentTree(context.contentResolver),
        autoManifestReader = AutoBackupManifestReader(context.contentResolver),
        autoManifestWriter = AutoBackupManifestWriter(context.contentResolver, privacyLogger),
        dispatchers = dispatchers,
        clock = clock
    )

    suspend fun validateAccess(treeUri: OperationalUri): Boolean =
        validateAccess(treeUri.unwrapForOperation())

    suspend fun validateAccess(treeUri: Uri): Boolean = withContext(dispatchers.io) {
        documentTree.hasPersistedWritePermission(treeUri) && documentTree.rootDocumentUri(treeUri) != null
    }

    suspend fun writeManualSnapshot(treeUri: OperationalUri, snapshot: BackupSnapshot): BackupResult =
        writeManualSnapshot(treeUri.unwrapForOperation(), snapshot)

    suspend fun writeManualSnapshot(treeUri: Uri, snapshot: BackupSnapshot): BackupResult =
        withContext(dispatchers.io) {
            if (!documentTree.hasPersistedWritePermission(treeUri)) {
                return@withContext BackupResult(0, snapshot.documents.size, 0, BackupErrorType.ACCESS_LOST)
            }

            suspendRunCatching {
                val root = documentTree.rootDocumentUri(treeUri)
                    ?: return@withContext BackupResult(0, snapshot.documents.size, 0, BackupErrorType.ACCESS_LOST)
                val beamDocsDir = findOrCreateDirectory(root, "BeamDocs")
                    ?: return@withContext BackupResult(0, snapshot.documents.size, 0, BackupErrorType.ROOT_CREATE_FAILED)
                val manualDir = findOrCreateDirectory(beamDocsDir, "Manual")
                    ?: return@withContext BackupResult(0, snapshot.documents.size, 0, BackupErrorType.ROOT_CREATE_FAILED)
                val sessionDir = findOrCreateDirectory(manualDir, snapshot.sessionId)
                    ?: return@withContext BackupResult(0, snapshot.documents.size, 0, BackupErrorType.ROOT_CREATE_FAILED)

                writeSnapshotFiles(sessionDir, snapshot)
            }.getOrElse {
                BackupResult(0, snapshot.documents.size, 0, BackupErrorType.IO_FAILURE)
            }
        }

    suspend fun writeAutoDocument(treeUri: OperationalUri, backupDocument: AutoBackupDocument): BackupResult =
        writeAutoDocument(treeUri.unwrapForOperation(), backupDocument)

    suspend fun writeAutoDocument(treeUri: Uri, backupDocument: AutoBackupDocument): BackupResult =
        withContext(dispatchers.io) {
            if (!documentTree.hasPersistedWritePermission(treeUri)) {
                return@withContext BackupResult(0, 1, 0, BackupErrorType.ACCESS_LOST)
            }

            suspendRunCatching {
                val root = documentTree.rootDocumentUri(treeUri)
                    ?: return@withContext BackupResult(0, 1, 0, BackupErrorType.ACCESS_LOST)
                val beamDocsDir = findOrCreateDirectory(root, "BeamDocs")
                    ?: return@withContext BackupResult(0, 1, 0, BackupErrorType.ROOT_CREATE_FAILED)
                val autoDir = findOrCreateDirectory(beamDocsDir, "Auto")
                    ?: return@withContext BackupResult(0, 1, 0, BackupErrorType.ROOT_CREATE_FAILED)
                val monthDir = findOrCreateDirectory(autoDir, BackupNamePolicy.monthFolder(backupDocument.createdAt))
                    ?: return@withContext BackupResult(0, 1, 0, BackupErrorType.ROOT_CREATE_FAILED)

                writeAutoSingleDocument(
                    monthDir = monthDir,
                    month = BackupNamePolicy.monthFolder(backupDocument.createdAt),
                    backupDocument = backupDocument
                )
            }.getOrElse {
                BackupResult(0, 1, 0, BackupErrorType.IO_FAILURE)
            }
        }

    private suspend fun writeSnapshotFiles(sessionDir: Uri, snapshot: BackupSnapshot): BackupResult {
        val folderNames = snapshot.folders.associate { folder ->
            folder.id to BackupNamePolicy.folderName(folder.name)
        }
        val manifestDocuments = mutableListOf<BackupManifestDocument>()
        var exported = 0
        var skipped = 0
        var failed = 0

        snapshot.documents.forEach { document ->
            when (val outcome = writeSingleDocumentInternal(sessionDir, document, document.folderId?.let { folderNames[it] })) {
                is SingleDocumentWriteOutcome.Exported -> {
                    exported += 1
                    manifestDocuments += outcome.manifestDocument
                }
                SingleDocumentWriteOutcome.Failed -> failed += 1
                SingleDocumentWriteOutcome.Skipped -> skipped += 1
            }
        }

        if (!writeManifest(sessionDir, snapshot, manifestDocuments)) {
            failed += 1
        }
        return BackupResult(exported, skipped, failed)
    }

    private suspend fun writeAutoSingleDocument(
        monthDir: Uri,
        month: String,
        backupDocument: AutoBackupDocument
    ): BackupResult {
        return when (val outcome = writeSingleDocumentInternal(
            sessionDir = monthDir,
            document = backupDocument.document,
            folderName = backupDocument.folderName
        )) {
            is SingleDocumentWriteOutcome.Exported -> {
                val manifestUpdated = updateAutoManifest(
                    monthDir = monthDir,
                    month = month,
                    appVersion = backupDocument.appVersion,
                    document = outcome.manifestDocument,
                    nowMillis = outcome.manifestDocument.backedUpAt
                )
                BackupResult(
                    exported = 1,
                    skipped = 0,
                    failed = 0,
                    manifestUpdated = manifestUpdated
                )
            }
            SingleDocumentWriteOutcome.Failed -> BackupResult(exported = 0, skipped = 0, failed = 1)
            SingleDocumentWriteOutcome.Skipped -> BackupResult(exported = 0, skipped = 1, failed = 0)
        }
    }

    private suspend fun writeSingleDocumentInternal(
        sessionDir: Uri,
        document: com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem,
        folderName: String?
    ): SingleDocumentWriteOutcome {
        val read = pdfAccess.withPdf(document.id, DocumentPdfPurpose.PLAIN_BACKUP) { source ->
            if (!source.exists() || !source.isFile || !source.canRead()) {
                return@withPdf SingleDocumentWriteOutcome.Skipped
            }

            val relativeFolder = BackupNamePolicy.folderName(folderName)
            val targetFolder = findOrCreateDirectory(sessionDir, relativeFolder)
                ?: return@withPdf SingleDocumentWriteOutcome.Failed
            val backedUpAt = clock.millis()
            val displayName = BackupNamePolicy.pdfDisplayName(
                documentId = document.id,
                originalFileName = document.fileName,
                nowMillis = backedUpAt
            )
            val targetFile = createFile(targetFolder, BACKUP_MIME_TYPE_PDF, displayName)
                ?: return@withPdf SingleDocumentWriteOutcome.Failed
            val writeSucceeded = copyFile(source, targetFile)
            if (!writeSucceeded) {
                deleteDocument(targetFile)
                return@withPdf SingleDocumentWriteOutcome.Failed
            }
            val backupFileName = queryDisplayName(targetFile)
            SingleDocumentWriteOutcome.Exported(
                BackupManifestDocument(
                    documentId = document.id,
                    folderId = document.folderId,
                    folderName = folderName,
                    relativePath = "$relativeFolder/$backupFileName",
                    backupFileName = backupFileName,
                    mimeType = BACKUP_MIME_TYPE_PDF,
                    byteSize = source.length(),
                    createdAt = document.createdAt,
                    backedUpAt = backedUpAt
                )
            )
        }
        return (read as? DocumentPdfReadResult.Read)?.value ?: SingleDocumentWriteOutcome.Skipped
    }

    private fun copyFile(source: File, targetUri: Uri): Boolean =
        runCatching {
            documentTree.openOutputStream(targetUri, "w")?.use { output ->
                source.inputStream().use { input -> input.copyTo(output) }
            } ?: return false
            val writtenSize = documentTree.querySize(targetUri)
            writtenSize == null || writtenSize == source.length()
        }.getOrDefault(false)

    private fun writeManifest(
        sessionDir: Uri,
        snapshot: BackupSnapshot,
        documents: List<BackupManifestDocument>
    ): Boolean {
        val manifest = createFile(sessionDir, BACKUP_MIME_TYPE_JSON, "manifest_${snapshot.sessionId}.json")
            ?: return false
        return runCatching {
            documentTree.openOutputStream(manifest, "w")?.use { output ->
                output.write(BackupManifestBuilder.build(snapshot, documents).toByteArray(Charsets.UTF_8))
            } ?: return false
            true
        }.onFailure {
            deleteDocument(manifest)
        }.getOrDefault(false)
    }

    private fun updateAutoManifest(
        monthDir: Uri,
        month: String,
        appVersion: String,
        document: BackupManifestDocument,
        nowMillis: Long
    ): Boolean {
        val latestManifest = autoManifestReader.readLatest(monthDir, month)
        val existsBefore = latestManifest != null
        val entriesBefore = latestManifest?.latestRestorableEntries?.size ?: 0
        val updatedManifest = AutoBackupManifestCodec.merge(
            current = latestManifest,
            appVersion = appVersion,
            month = month,
            document = document,
            nowMillis = nowMillis
        )
        val writeResult = autoManifestWriter.writeVersioned(monthDir, updatedManifest)
        privacyLogger.debug(
            SafeErrorCode.of("auto_backup_manifest_update_done"),
            PrivacyMetadata.of(
                "manifestUri" to PrivacySafeString.fromAllowlisted(
                    writeResult.manifestUri?.let { RedactedUri.from(it).asLogValue() } ?: "none"
                ),
                "existsBefore" to PrivacySafeString.flag(existsBefore),
                "entriesBefore" to PrivacySafeString.count(entriesBefore),
                "entriesAfter" to PrivacySafeString.count(updatedManifest.latestRestorableEntries.size),
                "writeSuccess" to PrivacySafeString.flag(writeResult.writeSuccess)
            )
        )
        return writeResult.writeSuccess
    }

    private fun findOrCreateDirectory(parentUri: Uri, name: String): Uri? {
        findChild(parentUri, name, DocumentsContract.Document.MIME_TYPE_DIR)?.let { return it }
        return documentTree.createDocument(parentUri, DocumentsContract.Document.MIME_TYPE_DIR, name)
    }

    private fun createFile(parentUri: Uri, mimeType: String, displayName: String): Uri? =
        documentTree.createDocument(parentUri, mimeType, displayName)

    private fun deleteDocument(uri: Uri) {
        documentTree.deleteDocument(uri)
    }

    private fun findChild(parentUri: Uri, displayName: String, mimeType: String): Uri? =
        documentTree.findChild(parentUri, displayName, mimeType)

    private fun queryDisplayName(uri: Uri): String =
        documentTree.queryDisplayName(uri) ?: "document.pdf"

    private sealed interface SingleDocumentWriteOutcome {
        data class Exported(val manifestDocument: BackupManifestDocument) : SingleDocumentWriteOutcome
        data object Skipped : SingleDocumentWriteOutcome
        data object Failed : SingleDocumentWriteOutcome
    }
}

/**
 * SAF tree boundary owned by [BdbakDestinationWriter].
 *
 * It is public so the app-level device test can supply an isolated destination backed by a real
 * [android.content.ContentResolver] URI. Production always supplies [AndroidBackupDocumentTree].
 */
interface BackupDocumentTree {
    fun hasPersistedWritePermission(treeUri: Uri): Boolean
    fun rootDocumentUri(treeUri: Uri): Uri?
    fun findChild(parentUri: Uri, displayName: String, mimeType: String): Uri?
    fun listChildren(parentUri: Uri): List<BackupDocumentChild>
    fun createDocument(parentUri: Uri, mimeType: String, displayName: String): Uri?
    fun renameDocument(uri: Uri, displayName: String): Uri?
    fun openOutputStream(uri: Uri, mode: String): OutputStream?
    fun queryDisplayName(uri: Uri): String?
    fun querySize(uri: Uri): Long?
    fun deleteDocument(uri: Uri)
}

data class BackupDocumentChild(
    val uri: Uri,
    val displayName: String,
    val mimeType: String
)

internal class AndroidBackupDocumentTree(
    private val contentResolver: ContentResolver
) : BackupDocumentTree {
    override fun hasPersistedWritePermission(treeUri: Uri): Boolean =
        contentResolver.persistedUriPermissions.any { permission ->
            permission.uri == treeUri && permission.isWritePermission
        }

    override fun rootDocumentUri(treeUri: Uri): Uri? =
        runCatching {
            val root = DocumentsContract.buildDocumentUriUsingTree(
                treeUri,
                DocumentsContract.getTreeDocumentId(treeUri)
            )
            root.takeIf { DocumentsContract.getDocumentId(it).isNotBlank() }
        }.getOrNull()

    override fun findChild(parentUri: Uri, displayName: String, mimeType: String): Uri? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            parentUri,
            DocumentsContract.getDocumentId(parentUri)
        )
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == displayName && cursor.getString(mimeIndex) == mimeType) {
                    return DocumentsContract.buildDocumentUriUsingTree(parentUri, cursor.getString(idIndex))
                }
            }
        }
        return null
    }

    override fun listChildren(parentUri: Uri): List<BackupDocumentChild> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            parentUri,
            DocumentsContract.getDocumentId(parentUri)
        )
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val children = mutableListOf<BackupDocumentChild>()
        contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                val displayName = cursor.getString(nameIndex) ?: continue
                children += BackupDocumentChild(
                    uri = DocumentsContract.buildDocumentUriUsingTree(parentUri, cursor.getString(idIndex)),
                    displayName = displayName,
                    mimeType = cursor.getString(mimeIndex).orEmpty()
                )
            }
        }
        return children
    }

    override fun createDocument(parentUri: Uri, mimeType: String, displayName: String): Uri? =
        DocumentsContract.createDocument(contentResolver, parentUri, mimeType, displayName)

    override fun renameDocument(uri: Uri, displayName: String): Uri? =
        runCatching { DocumentsContract.renameDocument(contentResolver, uri, displayName) }.getOrNull()

    override fun openOutputStream(uri: Uri, mode: String): OutputStream? =
        contentResolver.openOutputStream(uri, mode)

    override fun queryDisplayName(uri: Uri): String? {
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            if (cursor.moveToFirst()) {
                return cursor.getString(nameIndex)
            }
        }
        return null
    }

    override fun querySize(uri: Uri): Long? {
        val projection = arrayOf(DocumentsContract.Document.COLUMN_SIZE)
        contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            val sizeIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
            if (cursor.moveToFirst() && !cursor.isNull(sizeIndex)) {
                return cursor.getLong(sizeIndex)
            }
        }
        return null
    }

    override fun deleteDocument(uri: Uri) {
        runCatching { DocumentsContract.deleteDocument(contentResolver, uri) }
    }
}
