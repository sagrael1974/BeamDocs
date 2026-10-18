package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRevisionSnapshot

import android.content.Context
import android.net.Uri
import com.rafaelpaula.beamdocs.backup.data.BackupDocumentChild
import com.rafaelpaula.beamdocs.backup.data.BackupDocumentTree
import com.rafaelpaula.beamdocs.backup.data.BdbakArchiveCodec
import com.rafaelpaula.beamdocs.backup.data.BdbakDestinationWriter
import com.rafaelpaula.beamdocs.backup.data.BdbakParseResult
import com.rafaelpaula.beamdocs.backup.domain.BackupSnapshotRepository
import com.rafaelpaula.beamdocs.backup.domain.BackupWorkspaceSnapshot
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

class RunEncryptedBackupUseCaseTest {
    @Test fun cancellationDuringRevisionSnapshotPropagatesWithoutCreatingAnArchive() = runTest {
        val root = Files.createTempDirectory("bdbak-snapshot-cancel").toFile()
        val tree = InMemoryDocumentTree()
        val useCase = RunEncryptedBackupUseCase(mock<Context> { on { cacheDir }.thenReturn(root) },
            object : BackupSnapshotRepository {
                override suspend fun snapshot(): BackupWorkspaceSnapshot = throw kotlinx.coroutines.CancellationException("cancel")
            }, BdbakDestinationWriter(tree), FakeSecureDocumentStore(root))
        try {
            useCase(OperationalUri.from(tree.treeUri), WipeablePassword.from("password123".toCharArray()))
            org.junit.Assert.fail("Snapshot cancellation must reach caller")
        } catch (_: kotlinx.coroutines.CancellationException) { }
        assertEquals(0, tree.createdCount)
    }

    @Test fun theWholeRunIsOneReaderFromTheSnapshotOnAndLeavesOnCancellation() = runTest {
        val root = Files.createTempDirectory("bdbak-reader-gate").toFile()
        val tree = InMemoryDocumentTree()
        val readers = ArtifactReaderGate()
        var idleAtSnapshot: Boolean? = null
        val useCase = RunEncryptedBackupUseCase(mock<Context> { on { cacheDir }.thenReturn(root) },
            object : BackupSnapshotRepository {
                override suspend fun snapshot(): BackupWorkspaceSnapshot {
                    idleAtSnapshot = readers.isIdle
                    throw kotlinx.coroutines.CancellationException("cancel")
                }
            }, BdbakDestinationWriter(tree), FakeSecureDocumentStore(root), readers)

        runCatching { useCase(OperationalUri.from(tree.treeUri), WipeablePassword.from("password123".toCharArray())) }

        assertEquals(false, idleAtSnapshot)
        assertTrue(readers.isIdle)
    }

    @Test fun legacyArchiveWriterRefusesToFlattenAnEditableRevision() = runTest {
        val root = Files.createTempDirectory("bdbak-revision-guard").toFile()
        val tree = InMemoryDocumentTree()
        val source = com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef(
            com.rafaelpaula.beamdocs.core.artifact.ArtifactId("00000000-0000-4000-8000-000000000007")
        )
        val snapshot = BackupWorkspaceSnapshot(listOf(document(7, "secure/7.bdpdf")), emptyList(), emptyList(),
            documentRevisions = mapOf(7L to DocumentRevisionSnapshot(
                7, 1, source, null, null, null, null, null
            )))
        val useCase = RunEncryptedBackupUseCase(mock<Context> { on { cacheDir }.thenReturn(root) },
            object : BackupSnapshotRepository { override suspend fun snapshot() = snapshot },
            BdbakDestinationWriter(tree), FakeSecureDocumentStore(root, availableByDefault = true))
        val result = useCase(OperationalUri.from(tree.treeUri), WipeablePassword.from("password123".toCharArray()))
        assertEquals(EncryptedBackupError.CREATE_FAILED, result.error)
        assertEquals(0, tree.createdCount)
    }

    @Test
    fun maximumDocumentBoundary_succeedsWithWorkspaceEntry() = runTest {
        val root = Files.createTempDirectory("bdbak-usecase-max").toFile()
        val tree = InMemoryDocumentTree()
        val useCase = RunEncryptedBackupUseCase(
            context = mock<Context> { on { cacheDir }.thenReturn(root) },
            backupSnapshotRepository = StaticSnapshotRepository(documentCount = 1_999),
            destinationWriter = BdbakDestinationWriter(tree),
            documentStore = FakeSecureDocumentStore(root, availableByDefault = true)
        )

        val result = useCase(
            treeUri = OperationalUri.from(tree.treeUri),
            password = WipeablePassword.from("password123".toCharArray())
        )

        assertEquals(null, result.error)
        assertEquals(1_999, result.exported)
        val parsed = BdbakArchiveCodec.parse(tree.archiveBytes) as BdbakParseResult.Success
        assertEquals(2_000, parsed.manifest.entries.size)
        assertEquals(1, parsed.manifest.entries.count { it.ref == "workspace_metadata" })
    }

    @Test
    fun tooManyDocuments_returnsDedicatedErrorBeforeCreatingDestination() = runTest {
        val root = Files.createTempDirectory("bdbak-usecase-limit").toFile()
        val tree = InMemoryDocumentTree()
        val useCase = RunEncryptedBackupUseCase(
            context = mock<Context> { on { cacheDir }.thenReturn(root) },
            backupSnapshotRepository = StaticSnapshotRepository(documentCount = 2_000),
            destinationWriter = BdbakDestinationWriter(tree),
            documentStore = FakeSecureDocumentStore(root, availableByDefault = true)
        )

        val result = useCase(
            treeUri = OperationalUri.from(tree.treeUri),
            password = WipeablePassword.from("password123".toCharArray())
        )

        assertEquals(EncryptedBackupError.TOO_MANY_DOCUMENTS, result.error)
        assertEquals(0, result.exported)
        assertEquals(0, tree.createdCount)
    }

    @Test
    fun documentMissingDuringPrePass_isSkippedAndNeverDeclaredInArchive() = runTest {
        val root = Files.createTempDirectory("bdbak-usecase-skip").toFile()
        val tree = InMemoryDocumentTree()
        val store = FakeSecureDocumentStore(root).apply {
            add("secure/present.bdpdf", byteArrayOf(1, 2, 3))
        }
        val useCase = RunEncryptedBackupUseCase(
            context = mock<Context> { on { cacheDir }.thenReturn(root) },
            backupSnapshotRepository = MutatingSnapshotRepository(
                documents = listOf(
                    document(1L, "secure/present.bdpdf"),
                    document(2L, "secure/deleted.bdpdf")
                ),
                onSnapshot = { store.missing += "secure/deleted.bdpdf" }
            ),
            destinationWriter = BdbakDestinationWriter(tree),
            documentStore = store
        )

        val result = useCase(
            treeUri = OperationalUri.from(tree.treeUri),
            password = WipeablePassword.from("password123".toCharArray())
        )

        assertEquals(null, result.error)
        assertEquals(1, result.exported)
        assertEquals(1, result.skipped)
        assertTrue(tree.finalNames.single().endsWith(".bdbak"))
        val parsed = BdbakArchiveCodec.parse(tree.archiveBytes)
        assertTrue(parsed is BdbakParseResult.Success)
        assertTrue(
            (parsed as BdbakParseResult.Success).manifest.entries.none { it.ref == "document_2_pdf" }
        )
    }

    @Test
    fun migratedDocument_preservesItsArtifactRefInTheArchive() = runTest {
        val root = Files.createTempDirectory("bdbak-usecase-artifact-ref").toFile()
        val tree = InMemoryDocumentTree()
        val artifactRef = "dpdf:00000000-0000-4000-8000-000000000007"
        val useCase = RunEncryptedBackupUseCase(
            context = mock<Context> { on { cacheDir }.thenReturn(root) },
            backupSnapshotRepository = object : BackupSnapshotRepository {
                override suspend fun snapshot() = BackupWorkspaceSnapshot(
                    documents = listOf(document(7L, "secure/7.bdpdf")),
                    folders = emptyList(),
                    reminders = emptyList(),
                    documentArtifactRefs = mapOf(7L to artifactRef)
                )
            },
            destinationWriter = BdbakDestinationWriter(tree),
            documentStore = FakeSecureDocumentStore(root, availableByDefault = true)
        )

        val result = useCase(
            treeUri = OperationalUri.from(tree.treeUri),
            password = WipeablePassword.from("password123".toCharArray())
        )

        assertEquals(null, result.error)
        val parsed = BdbakArchiveCodec.parse(tree.archiveBytes) as BdbakParseResult.Success
        assertTrue(parsed.manifest.entries.any { it.ref == artifactRef })
    }

    private class StaticSnapshotRepository(
        private val documents: List<DocumentItem> = emptyList(),
        documentCount: Int = documents.size
    ) : BackupSnapshotRepository {
        private val snapshotDocuments = if (documents.isNotEmpty()) {
            documents
        } else {
            (1..documentCount).map { index -> document(index.toLong(), "secure/$index.bdpdf") }
        }

        override suspend fun snapshot(): BackupWorkspaceSnapshot = BackupWorkspaceSnapshot(
            documents = snapshotDocuments,
            folders = emptyList(),
            reminders = emptyList()
        )
    }

    private class MutatingSnapshotRepository(
        private val documents: List<DocumentItem>,
        private val onSnapshot: () -> Unit
    ) : BackupSnapshotRepository {
        override suspend fun snapshot(): BackupWorkspaceSnapshot {
            val snapshot = BackupWorkspaceSnapshot(
                documents = documents,
                folders = emptyList(),
                reminders = emptyList()
            )
            onSnapshot()
            return snapshot
        }
    }

    private class FakeSecureDocumentStore(
        private val root: File,
        private val availableByDefault: Boolean = false
    ) : SecureDocumentStore {
        private val files = mutableMapOf<String, File>()
        val missing = mutableSetOf<String>()

        fun add(path: String, bytes: ByteArray) {
            files[path] = root.resolve(path.substringAfterLast('/')).also { it.writeBytes(bytes) }
        }

        override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = null
        override fun securePdf(plainPdfPath: String): String? = null
        override fun <T> withReadablePdf(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: (File) -> T
        ): T? = readableFile(pdfPath)?.let(block)

        override suspend fun <T> withReadablePdfSuspending(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: suspend (File) -> T
        ): T? = readableFile(pdfPath)?.let { block(it) }

        override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? = null
        override fun isSecurePath(path: String): Boolean = path.startsWith("secure/")
        override fun exists(path: String): Boolean =
            path !in missing && (path in files || availableByDefault)

        override fun plaintextSizeOf(path: String): Long? = when {
            !exists(path) -> null
            path in files -> files.getValue(path).length()
            else -> 1L
        }

        private fun readableFile(path: String): File? {
            if (!exists(path)) return null
            return files.getOrPut(path) {
                root.resolve("generated-${path.hashCode()}.pdf").also { it.writeBytes(byteArrayOf(1)) }
            }
        }
        override fun validatePdf(pdfPath: String): PdfValidationResult =
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = files[pdfPath]?.length() ?: 0L)

        override fun generateThumbnail(pdfPath: String): String? = null
        override fun renamePdf(currentPath: String, newName: String): String? = null
        override fun createDocumentFile(fileName: String): File = root.resolve(fileName)
        override fun deleteArtifact(path: String) = Unit
    }

    private class InMemoryDocumentTree : BackupDocumentTree {
        val treeUri: Uri = mock()
        private val rootUri: Uri = mock()
        private val nodes = linkedMapOf<Uri, String>()
        private val streams = mutableMapOf<Uri, ByteArrayOutputStream>()
        var createdCount: Int = 0
            private set
        val finalNames: List<String>
            get() = nodes.values.filter { it.endsWith(".bdbak") }
        val archiveBytes: ByteArray
            get() = streams.values.single().toByteArray()

        override fun hasPersistedWritePermission(treeUri: Uri): Boolean = true
        override fun rootDocumentUri(treeUri: Uri): Uri = rootUri
        override fun findChild(parentUri: Uri, displayName: String, mimeType: String): Uri? = null
        override fun listChildren(parentUri: Uri): List<BackupDocumentChild> =
            nodes.map { (uri, name) -> BackupDocumentChild(uri, name, "application/octet-stream") }

        override fun createDocument(parentUri: Uri, mimeType: String, displayName: String): Uri {
            createdCount += 1
            return mock<Uri>().also { nodes[it] = displayName }
        }

        override fun renameDocument(uri: Uri, displayName: String): Uri? =
            uri.takeIf { it in nodes }?.also { nodes[it] = displayName }

        override fun openOutputStream(uri: Uri, mode: String) =
            ByteArrayOutputStream().also { streams[uri] = it }
        override fun queryDisplayName(uri: Uri): String? = nodes[uri]
        override fun querySize(uri: Uri): Long? = null
        override fun deleteDocument(uri: Uri) { nodes.remove(uri) }
    }

    private companion object {
        fun document(id: Long, fileUri: String): DocumentItem = DocumentItem(
            id = id,
            fileName = "Document $id.pdf",
            fileUri = fileUri,
            pdfPath = fileUri,
            thumbnailUri = null,
            createdAt = id,
            pageCount = 1,
            fileSizeBytes = 3L
        )
    }
}
