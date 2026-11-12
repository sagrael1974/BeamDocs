package com.rafaelpaula.beamdocs.backup

import android.content.ContentResolver
import android.content.Context
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.backup.data.BackupDocumentChild
import com.rafaelpaula.beamdocs.backup.data.BackupDocumentTree
import com.rafaelpaula.beamdocs.backup.data.BdbakDestinationWriter
import com.rafaelpaula.beamdocs.backup.data.usecase.RunEncryptedBackupUseCase
import com.rafaelpaula.beamdocs.backup.domain.BackupWorkspaceSnapshot
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentCommitResult
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.repository.BackupSnapshotRepositoryImpl
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentTypeSource
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import java.io.File
import java.io.OutputStream
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Device-level backup proof. The destination is a real MediaStore URI, while the isolated source
 * and target contexts prevent the test from reading or modifying a developer's application data.
 */
@RunWith(AndroidJUnit4::class)
class EncryptedBackupRestoreDeviceE2eTest {

    private lateinit var appContext: Context
    private lateinit var testRoot: File
    private lateinit var sourceContext: Context
    private lateinit var restoreContext: Context
    private lateinit var destinationTree: ContentResolverBackupDocumentTree
    private val wiring = BdbakDeviceRestoreWiring()

    @Before
    fun setUp() {
        appContext = InstrumentationRegistry.getInstrumentation().targetContext
        testRoot = File(appContext.filesDir, "qa-bdbak-e2e-${UUID.randomUUID()}").also(File::mkdirs)
        sourceContext = BdbakDeviceRestoreWiring.IsolatedStorageContext(appContext, File(testRoot, "source"))
        restoreContext = BdbakDeviceRestoreWiring.IsolatedStorageContext(appContext, File(testRoot, "restore"))
        destinationTree = ContentResolverBackupDocumentTree(appContext)
    }

    @After
    fun tearDown() {
        wiring.close()
        if (::destinationTree.isInitialized) destinationTree.deleteAll()
        if (::testRoot.isInitialized) testRoot.deleteRecursively()
    }

    @Test
    fun encryptedBackupToContentResolverUriRestoresCleanWorkspaceWithoutPlaintextResidue() = runBlocking {
        val sourceDatabase = wiring.database(sourceContext)
        val sourceStore = wiring.secureStore(sourceContext)
        val originalBytes = onePagePdf(File(sourceContext.filesDir, "synthetic.pdf"))
        val encryptedSource = requireNotNull(sourceStore.securePdf(File(sourceContext.filesDir, "synthetic.pdf").absolutePath))
        // Seeded the way a save writes it: the PDF is adopted under a fresh artifact ref and the row
        // names that ref. A raw store path in `fileUri` resolves to nothing since the D3 legacy removal.
        val seeded = wiring.committer(sourceDatabase, sourceStore).commit(encryptedSource, thumbnailSourcePath = null) { pdfRef, _ ->
            sourceDatabase.documentsDao().insert(
                DocumentEntity(
                    fileName = DOCUMENT_NAME,
                    fileUri = pdfRef,
                    thumbnailUri = null,
                    createdAt = CREATED_AT,
                    pageCount = 1,
                    fileSizeBytes = originalBytes.size.toLong(),
                    isFavorite = true
                )
            )
        }
        assertTrue("the source document must be seeded through the committer", seeded is DocumentCommitResult.Committed)

        val pdfAccess = wiring.pdfAccess(sourceDatabase, sourceStore)
        val backup = RunEncryptedBackupUseCase(
            context = sourceContext,
            backupSnapshotRepository = BackupSnapshotRepositoryImpl(
                database = sourceDatabase,
                documentsDao = sourceDatabase.documentsDao(),
                folderDao = sourceDatabase.folderDao(),
                reminderDao = sourceDatabase.documentReminderDao(),
                pdfSelector = pdfAccess.first,
                artifactPaths = pdfAccess.second,
                dispatchers = BdbakDeviceRestoreWiring.dispatchers
            ),
            destinationWriter = BdbakDestinationWriter(destinationTree),
            documentStore = sourceStore,
            revisionAssets = wiring.revisionAssets(sourceDatabase, sourceStore, pdfAccess.first)
        )

        val backedUp = backup(
            treeUri = OperationalUri.from(destinationTree.treeUri),
            password = WipeablePassword.from(PASSWORD.toCharArray())
        )

        assertEquals(EncryptedBackupResult(exported = 1, skipped = 0, error = null), backedUp)
        val archiveUri = requireNotNull(destinationTree.finishedArchiveUri)
        assertEquals("content", archiveUri.scheme)
        assertTrue("archive must be readable through ContentResolver", appContext.contentResolver.openInputStream(archiveUri)?.use { it.read() } != null)
        assertFalse("the archive must be promoted from .part", destinationTree.displayNameOf(archiveUri).endsWith(".part"))
        assertFalse("source plaintext is removed after envelope encryption", File(sourceContext.filesDir, "synthetic.pdf").exists())

        val restoreDatabase = wiring.database(restoreContext)
        val restoreStore = wiring.secureStore(restoreContext)
        val restored = wiring.restoreUseCase(restoreContext, restoreDatabase, restoreStore)(
            source = OperationalUri.from(archiveUri),
            password = WipeablePassword.from(PASSWORD.toCharArray())
        )

        assertEquals(EncryptedRestoreResult(restored = 1, failed = 0, error = null), restored)
        val row = restoreDatabase.documentsDao().getAllSnapshot().single()
        assertEquals(DOCUMENT_NAME, row.fileName)
        assertEquals(CREATED_AT, row.createdAt)
        assertTrue(row.isFavorite)
        val restoredBytes = wiring.restoredPdfBytes(restoreDatabase, restoreStore, row.fileUri)
        assertArrayEquals(originalBytes, restoredBytes)
        assertEquals("workspace row and artifacts commit together", 0, restoreDatabase.artifactCommitJournalDao().openCount())
        assertNull("staging is wiped on successful restore", File(restoreContext.cacheDir, "BdbakRestoreStaging").takeIf(File::exists))
        assertFalse("clean target contains no loose source PDF", File(restoreContext.filesDir, "synthetic.pdf").exists())
    }

    /**
     * BK2a export -> restore -> OCR on real Room: group A comes back as archived, a manual type comes
     * back as `USER` and survives the OCR result write that follows a restore, and an `AUTO` analysis
     * is not archived, so the restored row holds none until the OCR writes its own.
     */
    @Test
    fun aV4RoundTripKeepsGroupAAndTheManualTypeThroughTheOcrAfterRestore() = runBlocking {
        val sourceDatabase = wiring.database(sourceContext)
        val sourceStore = wiring.secureStore(sourceContext)
        val committer = wiring.committer(sourceDatabase, sourceStore)
        listOf(
            DocumentEntity(
                fileName = MANUAL_NAME, fileUri = "", thumbnailUri = null, createdAt = CREATED_AT, pageCount = 1,
                nameSource = DocumentNameSource.GENERATED, requiresSignature = true, sourceType = SOURCE_TYPE_IMPORT,
                analysisType = DocumentType.INVOICE.name, category = DocumentType.INVOICE.categoryKey,
                typeSource = DocumentTypeSource.USER
            ),
            DocumentEntity(
                fileName = ANALYSED_NAME, fileUri = "", thumbnailUri = null, createdAt = CREATED_AT, pageCount = 1,
                nameSource = DocumentNameSource.SMART_APPLIED, sourceType = SOURCE_TYPE_SCAN,
                analysisType = DocumentType.MEDICAL.name, category = DocumentType.MEDICAL.categoryKey,
                typeSource = DocumentTypeSource.AUTO
            )
        ).forEachIndexed { index, row ->
            val plain = File(sourceContext.filesDir, "synthetic-$index.pdf")
            onePagePdf(plain)
            val secured = requireNotNull(sourceStore.securePdf(plain.absolutePath))
            val seeded = committer.commit(secured, thumbnailSourcePath = null) { pdfRef, _ ->
                sourceDatabase.documentsDao().insert(row.copy(fileUri = pdfRef))
            }
            assertTrue(seeded is DocumentCommitResult.Committed)
        }

        assertEquals(EncryptedBackupResult(exported = 2, skipped = 0, error = null), backup(sourceDatabase, sourceStore))
        val restoreDatabase = wiring.database(restoreContext)
        val restoreStore = wiring.secureStore(restoreContext)
        val restored = wiring.restoreUseCase(restoreContext, restoreDatabase, restoreStore)(
            source = OperationalUri.from(requireNotNull(destinationTree.finishedArchiveUri)),
            password = WipeablePassword.from(PASSWORD.toCharArray())
        )

        assertEquals(EncryptedRestoreResult(restored = 2, failed = 0, error = null), restored)
        val dao = restoreDatabase.documentsDao()
        val manual = dao.getAllSnapshot().single { it.fileName == MANUAL_NAME }
        assertEquals(DocumentNameSource.GENERATED, manual.nameSource)
        assertTrue(manual.requiresSignature)
        assertEquals(SOURCE_TYPE_IMPORT, manual.sourceType)
        assertEquals(DocumentTypeSource.USER, manual.typeSource)
        assertEquals(DocumentType.INVOICE.name, manual.analysisType)
        assertEquals(DocumentType.INVOICE.categoryKey, manual.category)
        val analysed = dao.getAllSnapshot().single { it.fileName == ANALYSED_NAME }
        assertEquals(DocumentNameSource.SMART_APPLIED, analysed.nameSource)
        assertFalse(analysed.requiresSignature)
        assertEquals(SOURCE_TYPE_SCAN, analysed.sourceType)
        assertEquals(DocumentTypeSource.AUTO, analysed.typeSource)
        assertNull("an AUTO analysis is not archived", analysed.analysisType)
        assertNull(analysed.category)

        listOf(manual.id, analysed.id).forEach { id ->
            dao.updateOcrSuccessWithAnalysis(
                id = id, text = "recognised", category = DocumentType.RECEIPT.categoryKey, suggestedName = null,
                analysisType = DocumentType.RECEIPT.name, analysisIssuer = null, analysisDate = null,
                analysisConfidence = 0.9f, analysisSignalFingerprint = null, namingFinalPrivacyBand = null,
                namingSuppressedFieldCount = 0, suggestedNameBasis = null
            )
        }
        val manualAfterOcr = requireNotNull(dao.getById(manual.id))
        assertEquals("the OCR after restore keeps the manual type", DocumentType.INVOICE.name, manualAfterOcr.analysisType)
        assertEquals(DocumentType.INVOICE.categoryKey, manualAfterOcr.category)
        assertEquals(DocumentTypeSource.USER, manualAfterOcr.typeSource)
        val analysedAfterOcr = requireNotNull(dao.getById(analysed.id))
        assertEquals(DocumentType.RECEIPT.name, analysedAfterOcr.analysisType)
        assertEquals(DocumentType.RECEIPT.categoryKey, analysedAfterOcr.category)
    }

    private suspend fun backup(database: AppDatabase, store: EncryptedSecureDocumentStore): EncryptedBackupResult {
        val pdfAccess = wiring.pdfAccess(database, store)
        return RunEncryptedBackupUseCase(
            context = sourceContext,
            backupSnapshotRepository = BackupSnapshotRepositoryImpl(
                database = database,
                documentsDao = database.documentsDao(),
                folderDao = database.folderDao(),
                reminderDao = database.documentReminderDao(),
                pdfSelector = pdfAccess.first,
                artifactPaths = pdfAccess.second,
                dispatchers = BdbakDeviceRestoreWiring.dispatchers
            ),
            destinationWriter = BdbakDestinationWriter(destinationTree),
            documentStore = store,
            revisionAssets = wiring.revisionAssets(database, store, pdfAccess.first)
        )(
            treeUri = OperationalUri.from(destinationTree.treeUri),
            password = WipeablePassword.from(PASSWORD.toCharArray())
        )
    }

    private fun onePagePdf(target: File): ByteArray {
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        page.canvas.drawColor(Color.WHITE)
        document.finishPage(page)
        target.outputStream().use(document::writeTo)
        document.close()
        return target.readBytes()
    }

    /** A true content-URI archive target used only by this device test. */
    private class ContentResolverBackupDocumentTree(
        private val context: Context
    ) : BackupDocumentTree {
        private val resolver: ContentResolver = context.contentResolver
        val treeUri: Uri = Uri.parse("content://beamdocs.test.backup/tree/root")
        private val root = File(context.filesDir, "Documents/BeamDocsQa-${UUID.randomUUID()}").also(File::mkdirs)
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

    private companion object {
        const val PASSWORD = "test-password"
        const val DOCUMENT_NAME = "Quarterly report.pdf"
        const val MANUAL_NAME = "Sample manual type.pdf"
        const val ANALYSED_NAME = "Sample analysed.pdf"
        const val CREATED_AT = 1_725_000_000_000L
    }
}
