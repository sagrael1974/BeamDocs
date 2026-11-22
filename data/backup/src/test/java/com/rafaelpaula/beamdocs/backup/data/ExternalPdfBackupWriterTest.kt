package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import com.rafaelpaula.beamdocs.backup.domain.BackupErrorType
import com.rafaelpaula.beamdocs.backup.domain.BackupResult
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactKind
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.nio.file.Files

/** The production dispatchers the backup classes hard-coded before B2, so these tests keep their threading. */
private val backupDispatchers = CoroutineDispatchers(main = Dispatchers.Unconfined, io = Dispatchers.IO, default = Dispatchers.Default)

class ExternalPdfBackupWriterTest {
    private val tempDir = Files.createTempDirectory("beamdocs-backup-writer").toFile()

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun writeManualSnapshot_createsFolderTreeCopiesReadablePdfAndWritesManifest() = runTest {
        val source = File(tempDir, "source.pdf").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val tree = FakeBackupDocumentTree()
        val writer = writer(tree, FakeSecureDocumentStore(mapOf("secure/source.bdpdf" to source)))
        val snapshot = BackupSnapshot(
            sessionId = "20260707_100000_000",
            backupType = "manual",
            createdAt = 1000L,
            appVersion = "1.0.0",
            documents = listOf(document(extractedText = "private OCR text", folderId = 5L)),
            folders = listOf(FolderItem(id = 5L, name = "Bills/Taxes", createdAt = 900L))
        )

        val result = writer.writeManualSnapshot(tree.treeUri, snapshot)

        assertEquals(BackupResult(exported = 1, skipped = 0, failed = 0), result)
        val pdf = tree.createdDocuments.single { it.mimeType == BACKUP_MIME_TYPE_PDF }
        assertEquals("Bills_Taxes", tree.displayName(pdf.parentUri))
        assertArrayEquals(source.readBytes(), tree.bytes(pdf.uri))
        val manifest = tree.createdDocuments.single { it.displayName == "manifest_${snapshot.sessionId}.json" }
        val manifestJson = tree.bytes(manifest.uri).toString(Charsets.UTF_8)
        assertTrue(manifestJson.contains("\"relativePath\": \"Bills_Taxes/Invoice_"))
        assertFalse(manifestJson.contains("private OCR text"))
        assertFalse(manifestJson.contains("secure/source.bdpdf"))
    }

    @Test
    fun writeManualSnapshot_deletesPartialPdfWhenCopyVerificationFails() = runTest {
        val source = File(tempDir, "source.pdf").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val tree = FakeBackupDocumentTree(querySizeOverride = 1L)
        val writer = writer(tree, FakeSecureDocumentStore(mapOf("secure/source.bdpdf" to source)))

        val result = writer.writeManualSnapshot(
            tree.treeUri,
            BackupSnapshot(
                sessionId = "20260707_100000_000",
                backupType = "manual",
                createdAt = 1000L,
                appVersion = "1.0.0",
                documents = listOf(document()),
                folders = emptyList()
            )
        )

        assertEquals(BackupResult(exported = 0, skipped = 0, failed = 1), result)
        val pdfUri = tree.createdDocuments.single { it.mimeType == BACKUP_MIME_TYPE_PDF }.uri
        assertEquals(listOf(pdfUri), tree.deletedDocuments)
    }

    @Test
    fun writeManualSnapshot_returnsAccessLostWhenPersistedWritePermissionIsMissing() = runTest {
        val tree = FakeBackupDocumentTree(hasWritePermission = false)
        val writer = writer(tree, FakeSecureDocumentStore(emptyMap()))

        val result = writer.writeManualSnapshot(
            tree.treeUri,
            BackupSnapshot(
                sessionId = "20260707_100000_000",
                backupType = "manual",
                createdAt = 1000L,
                appVersion = "1.0.0",
                documents = listOf(document()),
                folders = emptyList()
            )
        )

        assertEquals(BackupResult(0, 1, 0, BackupErrorType.ACCESS_LOST), result)
        assertEquals(emptyList<FakeBackupDocumentTree.CreatedDocument>(), tree.createdDocuments)
    }

    /** A cancellation that is not the caller's, such as a provider call cancelled elsewhere. */
    @Test
    fun writeManualSnapshot_foreignCancellationWithAnActiveCallerIsAnIoFailure() = runTest {
        val tree = FakeBackupDocumentTree(rootFailure = CancellationException("provider call cancelled"))
        val writer = writer(tree, FakeSecureDocumentStore(emptyMap()))

        val result = writer.writeManualSnapshot(tree.treeUri, manualSnapshot())

        assertEquals(BackupResult(0, 1, 0, BackupErrorType.IO_FAILURE), result)
    }

    @Test
    fun writeAutoDocument_foreignCancellationWithAnActiveCallerIsAnIoFailure() = runTest {
        val tree = FakeBackupDocumentTree(rootFailure = CancellationException("provider call cancelled"))
        val writer = writer(tree, FakeSecureDocumentStore(emptyMap()))

        val result = writer.writeAutoDocument(tree.treeUri, autoDocument())

        assertEquals(BackupResult(0, 1, 0, BackupErrorType.IO_FAILURE), result)
    }

    /** Guard: the caller's own cancellation reaches it even when the write failed for its own reason. */
    @Test
    fun writeAutoDocument_cancelledCallerGetsNoResult() = runTest {
        lateinit var caller: Job
        var result: BackupResult? = null
        val tree = FakeBackupDocumentTree(rootFailure = IOException("provider gone"), beforeRoot = { caller.cancel() })
        val writer = writer(tree, FakeSecureDocumentStore(emptyMap()))

        caller = launch { result = writer.writeAutoDocument(tree.treeUri, autoDocument()) }
        caller.join()

        assertTrue(caller.isCancelled)
        assertNull(result)
    }

    private fun manualSnapshot() = BackupSnapshot(
        sessionId = "20260707_100000_000",
        backupType = "manual",
        createdAt = 1000L,
        appVersion = "1.0.0",
        documents = listOf(document()),
        folders = emptyList()
    )

    private fun autoDocument() = AutoBackupDocument(
        document = document(),
        folderName = null,
        createdAt = 1000L,
        appVersion = "1.0.0"
    )

    private fun writer(
        tree: FakeBackupDocumentTree,
        store: SecureDocumentStore
    ): ExternalPdfBackupWriter =
        ExternalPdfBackupWriter(
            pdfAccess = object : DocumentPdfAccess {
                override suspend fun select(documentId: Long, purpose: DocumentPdfPurpose) = error("not used")
                override suspend fun revisionSnapshot(documentId: Long) = null
                override suspend fun pdfPath(documentId: Long, purpose: DocumentPdfPurpose): String? = null
                override suspend fun <T> withPdf(documentId: Long, purpose: DocumentPdfPurpose, block: suspend (File) -> T): DocumentPdfReadResult<T> {
                    assertEquals(DocumentPdfPurpose.PLAIN_BACKUP, purpose)
                    return store.withReadablePdfSuspending("secure/source.bdpdf", ReadablePdfPurpose.BACKUP) {
                        DocumentPdfReadResult.Read(block(it))
                    } ?: DocumentPdfReadResult.Unavailable
                }
            },
            privacyLogger = PrivacyLogger(),
            documentTree = tree,
            autoManifestReader = AutoBackupManifestReader(mock<ContentResolver>()),
            autoManifestWriter = AutoBackupManifestWriter(mock(), PrivacyLogger()),
            dispatchers = backupDispatchers,
            clock = SystemDefaultZoneClock
        )

    private fun document(
        extractedText: String? = null,
        folderId: Long? = null
    ): DocumentItem =
        DocumentItem(
            id = 7L,
            fileName = "Invoice.pdf",
            fileUri = "secure/source.bdpdf",
            thumbnailUri = null,
            createdAt = 900L,
            pageCount = 1,
            extractedText = extractedText,
            folderId = folderId
        )

    private class FakeSecureDocumentStore(
        private val readablePdfs: Map<String, File>
    ) : SecureDocumentStore {
        override fun saveTextArtifact(documentId: Long, kind: SecureTextArtifactKind, text: String): String? =
            error("text artifact call on a PDF-only test double")

        override fun readTextArtifact(ref: String?): String? = error("text artifact call on a PDF-only test double")

        override fun deleteTextArtifact(ref: String?) {
            error("text artifact call on a PDF-only test double")
        }

        override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = null
        override fun securePdf(plainPdfPath: String): String? = null

        override fun <T> withReadablePdf(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: (File) -> T
        ): T? = readablePdfs[pdfPath]?.let(block)

        override suspend fun <T> withReadablePdfSuspending(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: suspend (File) -> T
        ): T? = readablePdfs[pdfPath]?.let { block(it) }

        override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? = null
        override fun isSecurePath(path: String): Boolean = path.startsWith("secure/")
        override fun exists(path: String): Boolean = readablePdfs.containsKey(path)
        override fun validatePdf(pdfPath: String): PdfValidationResult = error("Not used")
        override fun generateThumbnail(pdfPath: String): String? = null
        override fun renamePdf(currentPath: String, newName: String): String? = null
        override fun createDocumentFile(fileName: String): File = error("Not used")
        override fun deleteArtifact(path: String): Boolean = true
    }

    private class FakeBackupDocumentTree(
        private val hasWritePermission: Boolean = true,
        private val querySizeOverride: Long? = null,
        private val rootFailure: Exception? = null,
        private val beforeRoot: () -> Unit = {}
    ) : BackupDocumentTree {
        val treeUri: Uri = mock()
        private val rootUri: Uri = mock()
        val createdDocuments = mutableListOf<CreatedDocument>()
        val deletedDocuments = mutableListOf<Uri>()
        private val nodes = mutableMapOf(
            rootUri to Node(displayName = "Root", mimeType = DocumentsContract.Document.MIME_TYPE_DIR)
        )

        override fun hasPersistedWritePermission(treeUri: Uri): Boolean = hasWritePermission
        override fun rootDocumentUri(treeUri: Uri): Uri? {
            beforeRoot()
            rootFailure?.let { throw it }
            return rootUri
        }

        override fun findChild(parentUri: Uri, displayName: String, mimeType: String): Uri? =
            nodes.entries.firstOrNull { (_, node) ->
                node.parentUri == parentUri && node.displayName == displayName && node.mimeType == mimeType
            }?.key

        override fun listChildren(parentUri: Uri): List<BackupDocumentChild> =
            nodes.entries
                .filter { (_, node) -> node.parentUri == parentUri }
                .map { (uri, node) -> BackupDocumentChild(uri, node.displayName, node.mimeType) }

        override fun renameDocument(uri: Uri, displayName: String): Uri? {
            val node = nodes[uri] ?: return null
            nodes[uri] = node.copy(displayName = displayName)
            return uri
        }

        override fun createDocument(parentUri: Uri, mimeType: String, displayName: String): Uri {
            val uri = mock<Uri>()
            nodes[uri] = Node(parentUri = parentUri, displayName = displayName, mimeType = mimeType)
            createdDocuments += CreatedDocument(uri, parentUri, mimeType, displayName)
            return uri
        }

        override fun openOutputStream(uri: Uri, mode: String): OutputStream =
            object : ByteArrayOutputStream() {
                override fun close() {
                    nodes.getValue(uri).bytes = toByteArray()
                    super.close()
                }
            }

        override fun queryDisplayName(uri: Uri): String? = nodes[uri]?.displayName

        override fun querySize(uri: Uri): Long? =
            querySizeOverride ?: nodes[uri]?.bytes?.size?.toLong()

        override fun deleteDocument(uri: Uri) {
            deletedDocuments += uri
            nodes.remove(uri)
        }

        fun bytes(uri: Uri): ByteArray = nodes.getValue(uri).bytes
        fun displayName(uri: Uri): String = nodes.getValue(uri).displayName

        data class CreatedDocument(
            val uri: Uri,
            val parentUri: Uri,
            val mimeType: String,
            val displayName: String
        )

        private data class Node(
            val parentUri: Uri? = null,
            val displayName: String,
            val mimeType: String,
            var bytes: ByteArray = byteArrayOf()
        )
    }
}
