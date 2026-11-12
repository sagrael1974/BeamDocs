package com.rafaelpaula.beamdocs.backup

import android.graphics.BitmapFactory
import com.rafaelpaula.beamdocs.backup.data.AndroidSavedSignatureImageDecoder
import com.rafaelpaula.beamdocs.backup.data.BdbakBackupPlanner
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreSignatureOutcome
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureInkColor
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureStroke
import com.rafaelpaula.beamdocs.signatures.domain.model.StrokePoint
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
import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionMemoryRuleEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionPreferenceEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.FolderEntity
import com.rafaelpaula.beamdocs.documents.data.local.FolderPreferenceEntity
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
            planner = BdbakBackupPlanner(sourceStore, wiring.revisionAssets(sourceDatabase, sourceStore, pdfAccess.first)),
            savedSignatures = wiring.signatureAccess(sourceContext)
        )

        val backedUp = backup(
            treeUri = OperationalUri.from(destinationTree.treeUri),
            password = WipeablePassword.from(PASSWORD.toCharArray()),
            includeSavedSignature = false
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

    /**
     * BK2b on real Room: the same archive restored twice into a populated library whose folder has
     * the archived name in another case. Counters equal `max` (never a sum), a FOLDER rule's
     * `targetKey` and `ruleId` carry the local folder id, an orphaned FOLDER rule or folder preference
     * is not exported, and fixed dates come back exactly for a new row and for a collision in both
     * directions (archive newer, local newer). All keys are synthetic.
     */
    @Test
    fun learningRestoredTwiceMergesByMaxRemapsFoldersAndKeepsArchivedDates() = runBlocking {
        val sourceDatabase = wiring.database(sourceContext)
        val sourceStore = wiring.secureStore(sourceContext)
        val sourceFolder = sourceDatabase.folderDao().insertFolder(FolderEntity(name = "Synthetic invoices"))
        seedDocument(sourceDatabase, sourceStore, sourceContext, folderId = sourceFolder)
        val sourceLearning = sourceDatabase.documentCorrectionPreferenceDao()
        sourceLearning.insertRule(rule(ISSUER_A, FOLDER, "$sourceFolder", positive = 4, negative = 1, createdAt = T + 1_000, lastUsedAt = T + 5_000))
        sourceLearning.insertRule(rule(ISSUER_B, FOLDER, "$sourceFolder", positive = 2, negative = 0, createdAt = T + 1_200, lastUsedAt = T + 5_200))
        sourceLearning.insertRule(rule(ISSUER_A, TITLE, TITLE_KEY, positive = 2, negative = 0, createdAt = T + 2_000, lastUsedAt = T + 8_000))
        sourceLearning.insertRule(rule(ISSUER_A, FOLDER, "$ORPHAN_FOLDER", positive = 7, negative = 0, createdAt = T, lastUsedAt = T))
        sourceLearning.insertPreference(
            DocumentCorrectionPreferenceEntity(
                analysisType = TYPE, normalizedIssuerKey = ISSUER_A, folderId = sourceFolder,
                count = 3, createdAt = T + 1_100, lastUsedAt = T + 6_000
            )
        )
        val sourcePreferences = sourceDatabase.folderPreferenceDao()
        sourcePreferences.upsertPreference(FolderPreferenceEntity(category = CATEGORY, folderId = sourceFolder, count = 6, lastUsedAt = T + 7_500))
        sourcePreferences.upsertPreference(FolderPreferenceEntity(category = CATEGORY, folderId = ORPHAN_FOLDER, count = 9, lastUsedAt = T))

        val exported = snapshotRepository(sourceDatabase, sourceStore).snapshot().learning
        assertEquals(
            "the orphaned FOLDER rule is not exported",
            listOf("$sourceFolder", "$sourceFolder", TITLE_KEY),
            exported.correctionRules.map { it.targetKey }.sorted()
        )
        assertEquals("the orphaned folder preference is not exported", listOf(sourceFolder), exported.folderPreferences.map { it.folderId })
        assertEquals(EncryptedBackupResult(exported = 1, skipped = 0, error = null), backup(sourceDatabase, sourceStore))

        val restoreDatabase = wiring.database(restoreContext)
        val restoreStore = wiring.secureStore(restoreContext)
        restoreDatabase.folderDao().insertFolder(FolderEntity(name = "Synthetic other A"))
        restoreDatabase.folderDao().insertFolder(FolderEntity(name = "Synthetic other B"))
        val local = restoreDatabase.folderDao().insertFolder(FolderEntity(name = "synthetic INVOICES"))
        assertTrue("the local folder id differs from the source id", local != sourceFolder)
        seedDocument(restoreDatabase, restoreStore, restoreContext, folderId = local)
        val localLearning = restoreDatabase.documentCorrectionPreferenceDao()
        // Collision, local newer: the local lastUsedAt is later and its createdAt earlier.
        localLearning.insertRule(rule(ISSUER_A, FOLDER, "$local", positive = 2, negative = 3, createdAt = T + 500, lastUsedAt = T + 9_000))
        // Collision, archive newer: the archived lastUsedAt is later and its createdAt earlier.
        localLearning.insertRule(rule(ISSUER_A, TITLE, TITLE_KEY, positive = 1, negative = 0, createdAt = T + 3_000, lastUsedAt = T + 4_000))
        restoreDatabase.folderPreferenceDao().upsertPreference(FolderPreferenceEntity(category = CATEGORY, folderId = local, count = 10, lastUsedAt = T + 7_000))

        repeat(2) { pass ->
            val restored = wiring.restoreUseCase(restoreContext, restoreDatabase, restoreStore)(
                source = OperationalUri.from(requireNotNull(destinationTree.finishedArchiveUri)),
                password = WipeablePassword.from(PASSWORD.toCharArray())
            )
            assertEquals("restore ${pass + 1}", EncryptedRestoreResult(restored = 1, failed = 0, error = null), restored)

            val rules = localLearning.getAllRulesSnapshot().associateBy { it.ruleId }
            assertEquals("restore ${pass + 1}: no orphan and no source folder id", 3, rules.size)
            assertEquals(
                "restore ${pass + 1}: local newer",
                rule(ISSUER_A, FOLDER, "$local", positive = 4, negative = 3, createdAt = T + 500, lastUsedAt = T + 9_000),
                rules["$TYPE|$ISSUER_A|$NO_KEY|$FOLDER|$local"]
            )
            assertEquals(
                "restore ${pass + 1}: a new FOLDER rule keeps the archived values under the local folder id",
                rule(ISSUER_B, FOLDER, "$local", positive = 2, negative = 0, createdAt = T + 1_200, lastUsedAt = T + 5_200),
                rules["$TYPE|$ISSUER_B|$NO_KEY|$FOLDER|$local"]
            )
            assertEquals(
                "restore ${pass + 1}: archive newer",
                rule(ISSUER_A, TITLE, TITLE_KEY, positive = 2, negative = 0, createdAt = T + 2_000, lastUsedAt = T + 8_000),
                rules["$TYPE|$ISSUER_A|$NO_KEY|$TITLE|$TITLE_KEY"]
            )
            with(localLearning.getAllPreferencesSnapshot().single()) {
                assertEquals("restore ${pass + 1}: new preference", listOf(local, 3L, T + 1_100, T + 6_000), listOf(folderId, count.toLong(), createdAt, lastUsedAt))
            }
            with(restoreDatabase.folderPreferenceDao().getAllSnapshot().single()) {
                assertEquals("restore ${pass + 1}: folder preference", listOf(local, 10L, T + 7_500), listOf(folderId, count.toLong(), lastUsedAt))
            }
        }
        assertEquals("the archived folder merged into the local one", 3, restoreDatabase.folderDao().getAllFoldersSnapshot().size)
    }

    private suspend fun seedDocument(database: AppDatabase, store: EncryptedSecureDocumentStore, context: Context, folderId: Long) {
        val plain = File(context.filesDir, "learning-${UUID.randomUUID()}.pdf")
        onePagePdf(plain)
        val secured = requireNotNull(store.securePdf(plain.absolutePath))
        val seeded = wiring.committer(database, store).commit(secured, thumbnailSourcePath = null) { pdfRef, _ ->
            database.documentsDao().insert(
                DocumentEntity(
                    fileName = "Learning sample.pdf", fileUri = pdfRef, thumbnailUri = null,
                    createdAt = CREATED_AT, pageCount = 1, folderId = folderId
                )
            )
        }
        assertTrue(seeded is DocumentCommitResult.Committed)
    }

    private fun rule(issuer: String, kind: String, targetKey: String, positive: Int, negative: Int, createdAt: Long, lastUsedAt: Long) =
        DocumentCorrectionMemoryRuleEntity(
            ruleId = "$TYPE|$issuer|$NO_KEY|$kind|$targetKey",
            analysisType = TYPE, normalizedIssuerKey = issuer, normalizedTitleKey = NO_KEY,
            targetKind = kind, targetKey = targetKey, positiveCount = positive, negativeCount = negative,
            createdAt = createdAt, lastUsedAt = lastUsedAt
        )

    private suspend fun backup(
        database: AppDatabase,
        store: EncryptedSecureDocumentStore,
        includeSavedSignature: Boolean = false
    ): EncryptedBackupResult {
        val pdfAccess = wiring.pdfAccess(database, store)
        return RunEncryptedBackupUseCase(
            context = sourceContext,
            backupSnapshotRepository = snapshotRepository(database, store),
            destinationWriter = BdbakDestinationWriter(destinationTree),
            planner = BdbakBackupPlanner(store, wiring.revisionAssets(database, store, pdfAccess.first)),
            savedSignatures = wiring.signatureAccess(sourceContext)
        )(
            treeUri = OperationalUri.from(destinationTree.treeUri),
            password = WipeablePassword.from(PASSWORD.toCharArray()),
            includeSavedSignature = includeSavedSignature
        )
    }

    /** BK2c: opt-in export, restore on a device without a saved signature; the signature decodes there. */
    @Test
    fun anOptedInSignatureIsRestoredAndDecodesWhenTheDeviceHasNone() = runBlocking {
        val sourceDatabase = wiring.database(sourceContext)
        val sourceStore = wiring.secureStore(sourceContext)
        seedPlainDocument(sourceDatabase, sourceStore, sourceContext)
        val sourceSignatures = wiring.signatures(sourceContext)
        val saved = requireNotNull(sourceSignatures.saveAsDefault(drawnSignature()))
        val original = requireNotNull(sourceSignatures.loadSignatureBytes(saved.ref))

        val backedUp = backup(sourceDatabase, sourceStore, includeSavedSignature = true)

        assertEquals(EncryptedBackupResult(exported = 1, skipped = 0, error = null, signatureSkipped = false), backedUp)
        val restored = restoreFinishedArchive()
        assertEquals(EncryptedRestoreResult(1, 0, null, EncryptedRestoreSignatureOutcome.RESTORED), restored)
        val target = wiring.signatures(restoreContext)
        val bytes = requireNotNull(target.loadSignatureBytes(requireNotNull(target.getDefaultSignature()).ref))
        assertArrayEquals(original, bytes)
        assertNotNull("the restored signature decodes", BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
        assertTrue("no plaintext staging survives", File(restoreContext.cacheDir, "BdbakRestoreStaging").listFiles().isNullOrEmpty())
    }

    /** BK2c: a device that already has a saved signature keeps it. */
    @Test
    fun aLocalSignatureIsKeptOverTheArchivedOne() = runBlocking {
        val sourceDatabase = wiring.database(sourceContext)
        val sourceStore = wiring.secureStore(sourceContext)
        seedPlainDocument(sourceDatabase, sourceStore, sourceContext)
        requireNotNull(wiring.signatures(sourceContext).saveAsDefault(drawnSignature()))
        val target = wiring.signatures(restoreContext)
        val local = requireNotNull(target.saveAsDefault(drawnSignature(inkColor = SignatureInkColor.Blue)))
        val localBytes = requireNotNull(target.loadSignatureBytes(local.ref))
        assertEquals(null, backup(sourceDatabase, sourceStore, includeSavedSignature = true).error)

        val restored = restoreFinishedArchive()

        assertEquals(EncryptedRestoreResult(1, 0, null, EncryptedRestoreSignatureOutcome.KEPT_LOCAL), restored)
        assertArrayEquals(localBytes, target.loadSignatureBytes(requireNotNull(target.getDefaultSignature()).ref))
    }

    /** BK2c: the real decoder proves a whole image; a damaged one behind a valid header is refused. */
    @Test
    fun theRealDecoderRefusesADamagedSignature() = runBlocking {
        val signatures = wiring.signatures(sourceContext)
        val png = requireNotNull(signatures.loadSignatureBytes(requireNotNull(signatures.saveAsDefault(drawnSignature())).ref))
        val decoder = AndroidSavedSignatureImageDecoder()

        assertTrue(decoder.decodes(png))
        assertFalse("truncated body", decoder.decodes(png.copyOf(png.size / 2)))
        assertFalse("damaged body", decoder.decodes(png.copyOf().also { bytes ->
            for (index in 60 until bytes.size - 20) bytes[index] = 0x5A
        }))
        assertFalse("not an image", decoder.decodes("not a png".toByteArray()))
    }

    private suspend fun restoreFinishedArchive(): EncryptedRestoreResult {
        val restoreDatabase = wiring.database(restoreContext)
        val restoreStore = wiring.secureStore(restoreContext)
        return wiring.restoreUseCase(restoreContext, restoreDatabase, restoreStore)(
            source = OperationalUri.from(requireNotNull(destinationTree.finishedArchiveUri)),
            password = WipeablePassword.from(PASSWORD.toCharArray())
        )
    }

    private suspend fun seedPlainDocument(database: AppDatabase, store: EncryptedSecureDocumentStore, context: Context) {
        val plain = File(context.filesDir, "signature-${UUID.randomUUID()}.pdf")
        onePagePdf(plain)
        val secured = requireNotNull(store.securePdf(plain.absolutePath))
        val seeded = wiring.committer(database, store).commit(secured, thumbnailSourcePath = null) { pdfRef, _ ->
            database.documentsDao().insert(
                DocumentEntity(fileName = "Signature sample.pdf", fileUri = pdfRef, thumbnailUri = null, createdAt = CREATED_AT, pageCount = 1)
            )
        }
        assertTrue(seeded is DocumentCommitResult.Committed)
    }

    private fun drawnSignature(inkColor: SignatureInkColor = SignatureInkColor.Black) = SignatureSource.Drawn(
        DrawnSignature(
            strokes = listOf(
                SignatureStroke(
                    listOf(
                        StrokePoint(0.1f, 0.5f, 1f, 0L),
                        StrokePoint(0.5f, 0.4f, 1f, 16L),
                        StrokePoint(0.9f, 0.5f, 1f, 32L)
                    )
                )
            ),
            aspectRatio = 2f,
            inkColor = inkColor
        )
    )

    private fun snapshotRepository(database: AppDatabase, store: EncryptedSecureDocumentStore): BackupSnapshotRepositoryImpl {
        val pdfAccess = wiring.pdfAccess(database, store)
        return BackupSnapshotRepositoryImpl(
            database = database,
            documentsDao = database.documentsDao(),
            folderDao = database.folderDao(),
            reminderDao = database.documentReminderDao(),
            pdfSelector = pdfAccess.first,
            artifactPaths = pdfAccess.second,
            dispatchers = BdbakDeviceRestoreWiring.dispatchers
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
        const val T = 1_760_000_000_000L
        const val TYPE = "INVOICE"
        const val NO_KEY = "__NONE__"
        const val FOLDER = "FOLDER"
        const val TITLE = "TITLE"
        const val TITLE_KEY = "Synthetic title {date}"
        const val ISSUER_A = "SYNTHETIC ISSUER A"
        const val ISSUER_B = "SYNTHETIC ISSUER B"
        const val CATEGORY = "finance"
        const val ORPHAN_FOLDER = 999_999L
    }
}
