package com.rafaelpaula.beamdocs.backup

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

    /** Copies the preserved asset unchanged to a content URI and runs the production restore on it. */
    private suspend fun restore(archive: Archive): EncryptedRestoreResult {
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
        const val V3_SIGNATURE_PNG_SHA256 = "08ced2188e8d3228c1911aeb0b9a4acd72647e5376c79bb7dc73618cb382d75c"

        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
