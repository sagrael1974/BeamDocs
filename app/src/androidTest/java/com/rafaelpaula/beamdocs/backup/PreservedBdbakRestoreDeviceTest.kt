package com.rafaelpaula.beamdocs.backup

import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreSignatureOutcome
import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.file.EncryptedPayloadKind
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentTypeSource
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElementsCodec
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableElementContent
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * D4 / DQ2 on a device: the `.bdbak` files preserved in `:data:backup`
 * (`src/test/resources/bdbak-preserved`, packaged here as test assets, see its README) restore
 * through the normal restore path into the current Room schema, and each restored PDF reads back
 * through the Keystore-backed store as the bytes the historical build archived.
 */
@RunWith(AndroidJUnit4::class)
class PreservedBdbakRestoreDeviceTest {
    private val wiring = BdbakDeviceRestoreWiring()
    private lateinit var appContext: Context
    private lateinit var testRoot: File
    private lateinit var restoreContext: Context
    private lateinit var database: AppDatabase
    private lateinit var store: EncryptedSecureDocumentStore

    @Before
    fun setUp() {
        appContext = InstrumentationRegistry.getInstrumentation().targetContext
        testRoot = File(appContext.filesDir, "qa-bdbak-preserved-${UUID.randomUUID()}").also(File::mkdirs)
        restoreContext = BdbakDeviceRestoreWiring.IsolatedStorageContext(appContext, File(testRoot, "restore"))
        database = wiring.database(restoreContext)
        store = wiring.secureStore(restoreContext)
    }

    @After
    fun tearDown() {
        wiring.close()
        if (::testRoot.isInitialized) testRoot.deleteRecursively()
    }

    /** BK1: every preserved archive packaged as an asset is one this test restores. */
    @Test
    fun everyPackagedArchiveIsCoveredHere() {
        val packaged = InstrumentationRegistry.getInstrumentation().context.assets.list("").orEmpty()
            .filter { it.endsWith(".bdbak") }.toSortedSet()
        assertEquals(ARCHIVES.map { it.fileName }.toSortedSet(), packaged)
    }

    @Test
    fun aV1ArchiveRestoresItsPdf() = runBlocking {
        assertEquals(EncryptedRestoreResult(restored = 1, failed = 0, error = null), restore(V1))

        val row = rows().single()
        assertEquals(V1.pdfSha256.single(), sha256(wiring.restoredPdfBytes(database, store, row.fileUri)))
        assertEquals(1_750_000_000_000L, row.createdAt)
        assertNull(row.folderId)
        assertEquals(0L, row.revisionNumber)
    }

    @Test
    fun anEarlyV2ArchiveWithoutAWorkspaceEntryRestoresItsPdf() = runBlocking {
        assertEquals(EncryptedRestoreResult(restored = 1, failed = 0, error = null), restore(V2_EARLY))

        val row = rows().single()
        assertEquals(V2_EARLY.pdfSha256.single(), sha256(wiring.restoredPdfBytes(database, store, row.fileUri)))
        assertEquals(2, row.pageCount)
        assertTrue(database.folderDao().getAllFoldersSnapshot().isEmpty())
    }

    @Test
    fun aLateV2ArchiveRestoresTitleFolderAndFavourite() = runBlocking {
        assertEquals(EncryptedRestoreResult(restored = 2, failed = 0, error = null), restore(V2_LATE))

        val folder = database.folderDao().getAllFoldersSnapshot().single()
        assertEquals("Test folder", folder.name)
        val invoice = rows().single { it.fileName == "Sample invoice.pdf" }
        assertEquals(folder.id, invoice.folderId)
        assertTrue(invoice.isFavorite)
        assertEquals(V2_LATE.pdfSha256[0], sha256(wiring.restoredPdfBytes(database, store, invoice.fileUri)))
        val receipt = rows().single { it.fileName == "Sample receipt.pdf" }
        assertNull(receipt.folderId)
        assertFalse(receipt.isFavorite)
        assertEquals(V2_LATE.pdfSha256[1], sha256(wiring.restoredPdfBytes(database, store, receipt.fileUri)))
    }

    @Test
    fun aV3ArchiveRestoresAnEditedDocumentWithItsSourceAndEditElements() = runBlocking {
        assertEquals(EncryptedRestoreResult(restored = 1, failed = 0, error = null), restore(V3))

        val row = rows().single()
        assertEquals("Signed sample form.pdf", row.fileName)
        assertEquals(2L, row.revisionNumber)
        assertEquals("source", V3.pdfSha256[0], sha256(wiring.restoredPdfBytes(database, store, row.fileUri)))
        assertEquals("current", V3.pdfSha256[1], sha256(wiring.restoredPdfBytes(database, store, row.currentPdfRef)))
        val payloads = wiring.payloads(store)
        val signature = requireNotNull(
            payloads.read(wiring.storageKeyOf(database, row.signatureSnapshotRef, ArtifactKind.DOCUMENT_THUMBNAIL), EncryptedPayloadKind.SIGNATURE_SNAPSHOT)
        )
        assertEquals(V3_SIGNATURE_PNG_SHA256, sha256(signature))
        val elementsBytes = requireNotNull(
            payloads.read(wiring.storageKeyOf(database, row.editingPayloadRef, ArtifactKind.DOCUMENT_TEXT_ARTIFACT), EncryptedPayloadKind.EDITING_ELEMENTS)
        )
        val source = ArtifactRefCodec.decodeOrNull(row.fileUri, ArtifactKind.DOCUMENT_PDF) as DocumentPdfRef
        val elements = requireNotNull(EditableDocumentElementsCodec.decode(elementsBytes, source, row.revisionNumber, 1)) {
            "the restored elements payload must decode against the restored source"
        }
        assertEquals(listOf("Filled"), elements.elements.mapNotNull { (it.content as? EditableElementContent.Text)?.text })
        val signatureElement = elements.elements.mapNotNull { it.content as? EditableElementContent.Signature }.single()
        assertEquals(ArtifactRefCodec.decodeOrNull(row.signatureSnapshotRef, ArtifactKind.DOCUMENT_THUMBNAIL), signatureElement.snapshot)
    }

    @Test
    fun aFullV3ArchiveRestoresPinnedFoldersAndTheReminderOnItsDocument() = runBlocking {
        assertEquals(EncryptedRestoreResult(restored = 3, failed = 0, error = null), restore(V3_FULL))

        val folders = database.folderDao().getAllFoldersSnapshot().associateBy { it.name }
        assertEquals(setOf("Sample pinned folder", "Sample folder"), folders.keys)
        assertTrue(folders.getValue("Sample pinned folder").isPinned)
        assertFalse(folders.getValue("Sample folder").isPinned)

        val favourite = rows().single { it.fileName == "Sample favourite.pdf" }
        assertEquals(folders.getValue("Sample pinned folder").id, favourite.folderId)
        assertTrue(favourite.isFavorite)
        assertEquals(V3_FULL.pdfSha256[0], sha256(wiring.restoredPdfBytes(database, store, favourite.fileUri)))
        val plain = rows().single { it.fileName == "Sample plain.pdf" }
        assertNull(plain.folderId)
        assertFalse(plain.isFavorite)
        assertEquals(V3_FULL.pdfSha256[1], sha256(wiring.restoredPdfBytes(database, store, plain.fileUri)))
        val contract = rows().single { it.fileName == "Signed sample contract.pdf" }
        assertEquals(folders.getValue("Sample folder").id, contract.folderId)
        assertEquals(3L, contract.revisionNumber)
        assertEquals("source", V3_FULL.pdfSha256[2], sha256(wiring.restoredPdfBytes(database, store, contract.fileUri)))
        assertEquals("current", V3_FULL.pdfSha256[3], sha256(wiring.restoredPdfBytes(database, store, contract.currentPdfRef)))

        val reminder = database.documentReminderDao().getCommittedSnapshot().single()
        assertEquals("the reminder belongs to the restored plain document", plain.id, reminder.documentId)
        assertEquals("Sample renewal", reminder.title)
        assertEquals("2027-03-15", reminder.dueDate)
        assertEquals("18:45", reminder.reminderTime)
        assertEquals(DocumentReminderOption.THREE_DAYS, reminder.reminderOption)
        assertEquals(DocumentReminderSource.OCR_SUGGESTED, reminder.source)
        assertFalse(reminder.isPending)
    }

    /**
     * BK2b: the v4 archive of a BK2a build (`5bc5e9ba`) restores group A as archived - not the
     * v1-v3 defaults - and, lacking a learning section, writes no learning row.
     */
    @Test
    fun aV4ArchiveFromABk2aBuildRestoresGroupAAndNoLearning() = runBlocking {
        assertEquals(EncryptedRestoreResult(restored = 3, failed = 0, error = null), restoreFile(V4))

        val folders = database.folderDao().getAllFoldersSnapshot().associateBy { it.name }
        assertTrue(folders.getValue("Sample pinned folder").isPinned)
        val manual = rows().single { it.fileName == "Sample manual invoice.pdf" }
        assertEquals(folders.getValue("Sample pinned folder").id, manual.folderId)
        assertTrue(manual.isFavorite)
        assertEquals(DocumentNameSource.GENERATED, manual.nameSource)
        assertTrue(manual.requiresSignature)
        assertEquals(SOURCE_TYPE_IMPORT, manual.sourceType)
        assertEquals(DocumentTypeSource.USER, manual.typeSource)
        assertEquals(DocumentType.INVOICE.name, manual.analysisType)
        assertEquals(V4.pdfSha256[0], sha256(wiring.restoredPdfBytes(database, store, manual.fileUri)))
        val analysed = rows().single { it.fileName == "Sample analysed scan.pdf" }
        assertEquals(folders.getValue("Sample folder").id, analysed.folderId)
        assertEquals(DocumentNameSource.SMART_APPLIED, analysed.nameSource)
        assertEquals(SOURCE_TYPE_SCAN, analysed.sourceType)
        assertEquals(DocumentTypeSource.AUTO, analysed.typeSource)
        assertNull(analysed.analysisType)
        assertEquals(V4.pdfSha256[1], sha256(wiring.restoredPdfBytes(database, store, analysed.fileUri)))
        val named = rows().single { it.fileName == "Sample user named.pdf" }
        assertEquals(named.id, database.documentReminderDao().getCommittedSnapshot().single().documentId)

        assertTrue(database.documentCorrectionPreferenceDao().getAllRulesSnapshot().isEmpty())
        assertTrue(database.documentCorrectionPreferenceDao().getAllPreferencesSnapshot().isEmpty())
        assertTrue(database.folderPreferenceDao().getAllSnapshot().isEmpty())
    }

    /**
     * BK2c: the v4 archive of a BK2b build (`d2a1f5e7`) restores its learning with local folder ids
     * and carries no saved signature, so the signature step reports NOT_IN_ARCHIVE.
     */
    @Test
    fun aV4ArchiveFromABk2bBuildRestoresLearningAndNoSavedSignature() = runBlocking {
        assertEquals(
            EncryptedRestoreResult(restored = 2, failed = 0, error = null, savedSignature = EncryptedRestoreSignatureOutcome.NOT_IN_ARCHIVE),
            restoreFile(V4_LEARNING)
        )
        val folders = database.folderDao().getAllFoldersSnapshot().associateBy { it.name }
        val folderRule = database.documentCorrectionPreferenceDao().getAllRulesSnapshot().single { it.targetKind == "FOLDER" }
        assertEquals(folders.getValue("Sample folder").id.toString(), folderRule.targetKey)
        assertEquals(2, database.documentCorrectionPreferenceDao().getAllRulesSnapshot().size)
        assertEquals(folders.getValue("Sample pinned folder").id, database.documentCorrectionPreferenceDao().getAllPreferencesSnapshot().single().folderId)
        assertEquals(folders.getValue("Sample folder").id, database.folderPreferenceDao().getAllSnapshot().single().folderId)
    }

    /**
     * Page tools R1: the last v4 archive with an elements payload v2 (`f05345d6`) restores its
     * edited document with source, current PDF, signature snapshot and readable elements.
     */
    @Test
    fun aV4ArchiveWithAV2ElementsPayloadRestoresTheEditedDocument() = runBlocking {
        assertEquals(EncryptedRestoreResult(restored = 1, failed = 0, error = null), restoreFile(V4_EDITED))

        val row = rows().single()
        assertEquals("Sample edited form.pdf", row.fileName)
        assertEquals(2L, row.revisionNumber)
        assertEquals("source", V4_EDITED.pdfSha256[0], sha256(wiring.restoredPdfBytes(database, store, row.fileUri)))
        assertEquals("current", V4_EDITED.pdfSha256[1], sha256(wiring.restoredPdfBytes(database, store, row.currentPdfRef)))
        val payloads = wiring.payloads(store)
        val signature = requireNotNull(
            payloads.read(wiring.storageKeyOf(database, row.signatureSnapshotRef, ArtifactKind.DOCUMENT_THUMBNAIL), EncryptedPayloadKind.SIGNATURE_SNAPSHOT)
        )
        assertEquals(V3_SIGNATURE_PNG_SHA256, sha256(signature))
        val elementsBytes = requireNotNull(
            payloads.read(wiring.storageKeyOf(database, row.editingPayloadRef, ArtifactKind.DOCUMENT_TEXT_ARTIFACT), EncryptedPayloadKind.EDITING_ELEMENTS)
        )
        val source = ArtifactRefCodec.decodeOrNull(row.fileUri, ArtifactKind.DOCUMENT_PDF) as DocumentPdfRef
        val elements = requireNotNull(EditableDocumentElementsCodec.decode(elementsBytes, source, row.revisionNumber, 1)) {
            "the restored elements payload must decode against the restored source"
        }
        assertTrue("payload v2 reads as the source page layout", elements.layout.isSource)
        assertEquals(listOf("Sample filled"), elements.elements.mapNotNull { (it.content as? EditableElementContent.Text)?.text })
        val signatureElement = elements.elements.mapNotNull { it.content as? EditableElementContent.Signature }.single()
        assertEquals(ArtifactRefCodec.decodeOrNull(row.signatureSnapshotRef, ArtifactKind.DOCUMENT_THUMBNAIL), signatureElement.snapshot)
    }

    /**
     * BK1: the values restore forces on every row of a v1-v3 archive. They come from
     * `DocumentsRepositoryImpl.saveRestoredDocumentsAtomically` and the entity defaults, which the
     * `:data:backup` JVM test cannot see. BK2 must keep them for these archives.
     */
    private suspend fun assertRestoreDefaults(archive: Archive) {
        val restored = rows()
        assertTrue("${archive.fileName} restored no row", restored.isNotEmpty())
        restored.forEach { row ->
            val what = "${archive.fileName} / ${row.fileName}"
            assertEquals(what, DocumentNameSource.USER, row.nameSource)
            assertFalse(what, row.requiresSignature)
            assertEquals(what, SOURCE_TYPE_RESTORE, row.sourceType)
            assertEquals(what, DocumentTypeSource.AUTO, row.typeSource)
        }
    }

    /**
     * Copies the preserved asset unchanged to a content URI, runs the production restore on it and,
     * for every archive, checks the forced row defaults before the caller's own assertions.
     */
    private suspend fun restore(archive: Archive): EncryptedRestoreResult =
        restoreFile(archive).also { result ->
            if (result.error == null && result.restored > 0) assertRestoreDefaults(archive)
        }

    private suspend fun restoreFile(archive: Archive): EncryptedRestoreResult {
        val bytes = InstrumentationRegistry.getInstrumentation().context.assets.open(archive.fileName).use { it.readBytes() }
        assertEquals("${archive.fileName} is the preserved file", archive.sha256, sha256(bytes))
        val file = File(appContext.filesDir, "Documents/BeamDocsQa-${UUID.randomUUID()}/${archive.fileName}")
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
        try {
            val uri: Uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.provider", file)
            return wiring.restoreUseCase(restoreContext, database, store)(
                source = OperationalUri.from(uri),
                password = WipeablePassword.from(PASSWORD.toCharArray())
            )
        } finally {
            file.parentFile?.deleteRecursively()
        }
    }

    private suspend fun rows(): List<DocumentEntity> = database.documentsDao().getAllSnapshot()

    /** The README of the preserved archives names the same values; `:data:backup` pins them too. */
    private class Archive(val fileName: String, val sha256: String, val pdfSha256: List<String>)

    private companion object {
        const val PASSWORD = "d4-synthetic-fixture-password"
        val V1 = Archive("v1-ea70f2df.bdbak", "32a88aab42e4178184bd4e79a2c552e0fd29dd61a9e5dba50044479fc5543edf", listOf("56e8f96061fd48f782127a45ebac3a176b1b277e5e713929568df1fa93da2b6f"))
        val V2_EARLY = Archive("v2-early-3f0a2f85.bdbak", "e1bc65b696ed5ec7411780156e5925ad521494e2475f31c448a3b83ecbdfb36b", listOf("6f05bcbefa33df71c4e70fc70bd1c96cda1541c144ac5ec59b562222c2c42895"))
        val V2_LATE = Archive("v2-late-5254bac8.bdbak", "158cc671dbc798b12103c05378dab0ec794692309c0ebe4048316f8b98e52182", listOf("2e429586b268c9ec565b96f2919f541c61f281cb2239453cb489105f205260c5", "ff06f02c72f2d480c03cfeb991d7d3d9b57dfc5188479d0f2b5cc7bb76cc3525"))
        val V3 = Archive("v3-bab47e8a.bdbak", "b5872571b735134a044f1d3237f824ed3ef4e7c86f61d5c5ad98cfacd191d5ed", listOf("1f0a4a9ab133586a2b669d79e5df512458988386fcf00d52ccd7e628af631bd2", "c3a59398a8e2cf68c9934acf21f2c5d030e8a17534b573ede8e998096d6a8066"))
        val V3_FULL = Archive(
            "v3-full-6f7bd934.bdbak", "7fb4e0fa49d1df232abe54fd24efd7dfc0ca4108efe72b0b45528f483fcaaea4",
            listOf(
                "6a40d6c900e381b0cdd08b93a51c7fc7e1cc700e89306e0ce94573e68f3f5a66", // favourite
                "854afa1f08b8db09c6b5f99e5a1393fac83be4a4e6c7b7825b075681a3b4152b", // plain
                "337e76fab33d10f4ce57b8a87233b36d84d3094f0720640c720c814de41277a6", // contract source
                "95f9904e6fe117430613da89e6ec92ef3a4fa5940c4bbaaaf7eaedc082472ef7" // contract current
            )
        )
        val V4 = Archive("v4-5bc5e9ba.bdbak", "54740dfe3fbabed31ad6b369376d1b8ae99ddec7f23b34796c2e25d9a904d59c", listOf("6a40d6c900e381b0cdd08b93a51c7fc7e1cc700e89306e0ce94573e68f3f5a66", "854afa1f08b8db09c6b5f99e5a1393fac83be4a4e6c7b7825b075681a3b4152b"))
        val V4_LEARNING = Archive("v4-d2a1f5e7.bdbak", "d988fdc2cd587c0fb72389b25c014470d30e4f0548f8c26f4f050274007d81c0", listOf("6a40d6c900e381b0cdd08b93a51c7fc7e1cc700e89306e0ce94573e68f3f5a66", "854afa1f08b8db09c6b5f99e5a1393fac83be4a4e6c7b7825b075681a3b4152b"))
        val V4_EDITED = Archive("v4-f05345d6.bdbak", "200be9146c2991f506b64da5209c2c5ff4c1d33b1c0fc39bd56f9b3f38171611", listOf("1f0a4a9ab133586a2b669d79e5df512458988386fcf00d52ccd7e628af631bd2", "c3a59398a8e2cf68c9934acf21f2c5d030e8a17534b573ede8e998096d6a8066"))
        val ARCHIVES = listOf(V1, V2_EARLY, V2_LATE, V3, V3_FULL, V4, V4_LEARNING, V4_EDITED)
        const val V3_SIGNATURE_PNG_SHA256 = "08ced2188e8d3228c1911aeb0b9a4acd72647e5376c79bb7dc73618cb382d75c"

        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
