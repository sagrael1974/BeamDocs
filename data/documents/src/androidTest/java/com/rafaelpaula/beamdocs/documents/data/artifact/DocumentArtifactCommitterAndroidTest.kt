package com.rafaelpaula.beamdocs.documents.data.artifact

import android.content.Context
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.RandomArtifactIdFactory
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import java.io.File
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The half of the ref-first commit only a device can prove: that a plaintext PDF adopted under a
 * fresh `DOCUMENT_PDF` ref is still a **readable PDF** afterwards.
 *
 * `DocumentArtifactCommitterTest` pins the ordering and the rollback against fakes, and
 * `PendingScanDocumentRegistrarAndroidTest` proves the thumbnail half on real bytes — but the PDF
 * there is promoted, not copied. The copy is what auto-restore (S0-c4) and the A4 copy depend on:
 * it replaces the in-place encryption those paths used to do, and if its envelope did not
 * decrypt, every restored document would be a row pointing at bytes nothing can open.
 */
@RunWith(AndroidJUnit4::class)
class DocumentArtifactCommitterAndroidTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var pdfFileManager: PdfFileManager
    private lateinit var documentStore: EncryptedSecureDocumentStore
    private lateinit var registry: RoomArtifactRegistry
    private lateinit var committer: DocumentArtifactCommitter

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        pdfFileManager = PdfFileManager(context, clock = SystemDefaultZoneClock)
        documentStore = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = pdfFileManager,
            cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider()),
            monotonic = TimeSource.Monotonic,
            clock = SystemDefaultZoneClock
        )
        val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
        registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers, clock = SystemDefaultZoneClock)
        val liveIntents = LiveCommitIntents()
        committer = DocumentArtifactCommitter(
            liveIntents = liveIntents,
            store = RoomArtifactCommitStore(
                database = database,
                registryDao = database.artifactRegistryDao(),
                journalDao = database.artifactCommitJournalDao(),
                idFactory = RandomArtifactIdFactory,
                clock = System::currentTimeMillis
            ),
            recovery = ArtifactCommitJournalRecovery(
                liveIntents = liveIntents,
                journal = RoomArtifactCommitJournalStore(
                    database = database,
                    journalDao = database.artifactCommitJournalDao(),
                    registryDao = database.artifactRegistryDao(),
                    ownerReferences = database.artifactOwnerReferenceDao()
                ),
                documentStore = documentStore,
                dispatchers = dispatchers,
                clock = System::currentTimeMillis,
                graceWindowMillis = 0L
            ),
            documentStore = documentStore,
            dispatchers = dispatchers
        )
    }

    @After
    fun tearDown() {
        database.close()
        pdfFileManager.thumbnailsDir.listFiles()?.forEach { it.delete() }
        pdfFileManager.documentsDir.listFiles()?.forEach { it.delete() }
    }

    @Test
    fun anAdoptedPdfStillOpensUnderItsStorageKey() = runBlocking {
        val source = File(pdfFileManager.documentsDir, "restored.pdf")
        writeOnePagePdf(source)
        val thumbnailSource = requireNotNull(documentStore.generateThumbnail(source.absolutePath))

        val committed = committer.commit(
            pdfSourcePath = source.absolutePath,
            thumbnailSourcePath = thumbnailSource
        ) { pdfRef, thumbnailRef -> pdfRef to requireNotNull(thumbnailRef) }

        assertTrue("expected a commit, was $committed", committed is DocumentCommitResult.Committed)
        val (pdfRef, thumbnailRef) = (committed as DocumentCommitResult.Committed).value
        val storedPdf = storedPathOf(pdfRef, ArtifactKind.DOCUMENT_PDF)
        assertTrue(
            "the adopted copy has to decrypt back into a valid pdf",
            documentStore.validatePdf(storedPdf) is PdfValidationResult.Valid
        )
        assertTrue(File(storedPathOf(thumbnailRef, ArtifactKind.DOCUMENT_THUMBNAIL)).isFile)
        assertFalse("the plaintext source is a duplicate once the row owns it", source.exists())
        assertFalse(File(thumbnailSource).exists())
        assertEquals(0, database.artifactCommitJournalDao().openCount())
    }

    @Test
    fun aDeclinedRowLeavesNoBytesAndNoOpenIntent() = runBlocking {
        val source = File(pdfFileManager.documentsDir, "declined.pdf")
        writeOnePagePdf(source)

        val result = committer.commit(
            pdfSourcePath = source.absolutePath,
            thumbnailSourcePath = null
        ) { _, _ -> null }

        assertEquals(
            DocumentCommitResult.Failed(DocumentCommitFailure.ROW_NOT_WRITTEN),
            result
        )
        assertFalse(
            "no ref this commit minted may stay live",
            database.artifactRegistryDao().existsInState(ArtifactState.REGISTERED.name)
        )
        val retired = database.artifactRegistryDao()
            .inState(ArtifactState.DELETED.name, ArtifactKind.DOCUMENT_PDF.token, limit = 8)
        assertEquals(1, retired.size)
        val takenBack = requireNotNull(
            documentStore.artifactPath(
                requireNotNull(retired.single().storageKey),
                ArtifactKind.DOCUMENT_PDF
            )
        )
        assertFalse("the reserved copy goes back with its ref", File(takenBack).exists())
        assertTrue("the source stays the caller's", source.exists())
        assertEquals(0, database.artifactCommitJournalDao().openCount())
    }

    @Test
    fun aSignedCopyRollbackKeepsTheOriginalMarkedAndLeavesNoAdoptedPdf() = runBlocking {
        val originalId = database.documentsDao().insert(
            DocumentEntity(
                fileName = "original.pdf",
                fileUri = "dpdf:00000000-0000-4000-8000-000000000001",
                thumbnailUri = null,
                createdAt = 1L,
                pageCount = 1,
                requiresSignature = true
            )
        )
        val source = File(pdfFileManager.documentsDir, "signed-copy.pdf")
        writeOnePagePdf(source)

        val failure = runCatching {
            committer.commit(source.absolutePath, thumbnailSourcePath = null) { pdfRef, _ ->
                database.documentsDao().insert(
                    DocumentEntity(
                        fileName = "signed-copy.pdf",
                        fileUri = pdfRef,
                        thumbnailUri = null,
                        createdAt = 2L,
                        pageCount = 1,
                        signatureSourceDocumentId = originalId
                    )
                )
                database.documentsDao().updateRequiresSignature(originalId, false)
                throw IllegalStateException("signed-copy write failed")
            }
        }.exceptionOrNull()

        assertTrue(failure is IllegalStateException)
        assertTrue(requireNotNull(database.documentsDao().getById(originalId)).requiresSignature)
        assertEquals(1, database.documentsDao().getAllSnapshot().size)
        assertFalse(database.artifactRegistryDao().existsInState(ArtifactState.REGISTERED.name))
        assertTrue(source.exists())
        assertEquals(0, database.artifactCommitJournalDao().openCount())
    }

    @Test
    fun aBatchCommitsEveryDocumentUnderOneIntentAndEveryCopyStillOpens() = runBlocking {
        // The `.bdbak` shape (S0-c4b): several documents, one of them without a thumbnail, so the
        // ref grouping has to stay aligned across an entry that contributes only one artifact.
        val sources = (1..3).map { index ->
            File(pdfFileManager.documentsDir, "restored-$index.pdf").also(::writeOnePagePdf)
        }
        val thumbnails = sources.mapIndexed { index, source ->
            if (index == 1) null else documentStore.generateThumbnail(source.absolutePath)
        }
        val committed = committer.commitArtifacts(batchSources(sources, thumbnails)) { refs ->
            refs.map(ArtifactRefCodec::encode)
        }

        assertTrue("expected a commit, was $committed", committed is DocumentCommitResult.Committed)
        val flat = (committed as DocumentCommitResult.Committed).value
        assertEquals(5, flat.size)
        val refs = listOf(flat[0] to flat[1], flat[2] to null, flat[3] to flat[4])
        refs.forEachIndexed { index, (pdfRef, thumbnailRef) ->
            assertTrue(
                "every adopted copy has to decrypt back into a valid pdf",
                documentStore.validatePdf(
                    storedPathOf(pdfRef, ArtifactKind.DOCUMENT_PDF)
                ) is PdfValidationResult.Valid
            )
            if (index == 1) {
                assertEquals(null, thumbnailRef)
            } else {
                assertTrue(
                    File(
                        storedPathOf(requireNotNull(thumbnailRef), ArtifactKind.DOCUMENT_THUMBNAIL)
                    ).isFile
                )
            }
        }
        assertEquals("no ref may be handed to two documents", flat.size, flat.toSet().size)
        assertTrue(
            "the plaintext sources are duplicates once the rows own them",
            sources.none { it.exists() } && thumbnails.filterNotNull().none { File(it).exists() }
        )
        assertEquals(0, database.artifactCommitJournalDao().openCount())
    }

    @Test
    fun aDeclinedBatchTakesBackEveryReservedArtifact() = runBlocking {
        val sources = (1..2).map { index ->
            File(pdfFileManager.documentsDir, "declined-$index.pdf").also(::writeOnePagePdf)
        }
        val thumbnails = sources.map { documentStore.generateThumbnail(it.absolutePath) }
        val result = committer.commitArtifacts(batchSources(sources, thumbnails)) { null }

        // The workspace transaction is all-or-nothing, so one declined write retires all four refs.
        assertEquals(DocumentCommitResult.Failed(DocumentCommitFailure.ROW_NOT_WRITTEN), result)
        assertFalse(
            "no ref this commit minted may stay live",
            database.artifactRegistryDao().existsInState(ArtifactState.REGISTERED.name)
        )
        val retired = database.artifactRegistryDao()
            .inState(ArtifactState.DELETED.name, null, limit = 8)
        assertEquals(4, retired.size)
        retired.forEach { record ->
            val kind = requireNotNull(ArtifactKind.fromToken(record.kind))
            val takenBack = requireNotNull(
                documentStore.artifactPath(requireNotNull(record.storageKey), kind)
            )
            assertFalse("every reserved copy goes back with its ref", File(takenBack).exists())
        }
        assertTrue("the sources stay the caller's", sources.all { it.exists() })
        assertTrue(thumbnails.filterNotNull().all { File(it).exists() })
        assertEquals(0, database.artifactCommitJournalDao().openCount())
    }

    /** The `.bdbak` restore shape: per document its PDF, then its thumbnail when there is one. */
    private fun batchSources(sources: List<File>, thumbnails: List<String?>): List<CommitArtifactSource> =
        sources.flatMapIndexed { index, source ->
            listOfNotNull(
                CommitArtifactSource.File(ArtifactKind.DOCUMENT_PDF, source.absolutePath),
                thumbnails[index]?.let { CommitArtifactSource.File(ArtifactKind.DOCUMENT_THUMBNAIL, it) }
            )
        }

    private suspend fun storedPathOf(encodedRef: String, kind: ArtifactKind): String {
        val ref = ArtifactRefCodec.decodeOrNull(encodedRef, kind)
        val record = requireNotNull(registry.recordOf(requireNotNull(ref)))
        assertEquals(ArtifactState.REGISTERED.name, record.state.name)
        return requireNotNull(documentStore.artifactPath(requireNotNull(record.storageKey), kind))
    }

    private fun writeOnePagePdf(target: File) {
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        page.canvas.drawColor(Color.WHITE)
        document.finishPage(page)
        target.outputStream().use(document::writeTo)
        document.close()
    }
}
