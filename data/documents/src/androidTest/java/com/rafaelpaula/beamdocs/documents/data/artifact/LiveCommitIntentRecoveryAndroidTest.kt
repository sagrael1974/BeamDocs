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
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitStore
import java.io.File
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * SEC2h-b0 on real Room and the real encrypted store: a commit whose copy outlives the grace window
 * is not claimed by a recovery pass sharing its [LiveCommitIntents], while a journal row no live
 * intent holds (a process that died) is recovered after the window as before. The live-intent
 * filter is SQL here (`ArtifactCommitJournalDao.due`), so the batch case runs on Room too.
 */
@RunWith(AndroidJUnit4::class)
class LiveCommitIntentRecoveryAndroidTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var pdfFileManager: PdfFileManager
    private lateinit var files: EncryptedSecureDocumentStore
    private lateinit var commitStore: RoomArtifactCommitStore
    private lateinit var recovery: ArtifactCommitJournalRecovery
    private lateinit var committer: DocumentArtifactCommitter
    private val liveIntents = LiveCommitIntents()
    private val copyEntered = CountDownLatch(1)
    private val copyReleased = CountDownLatch(1)

    @Volatile private var now = START

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        pdfFileManager = PdfFileManager(context, clock = SystemDefaultZoneClock)
        files = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = pdfFileManager,
            cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider()),
            monotonic = TimeSource.Monotonic,
            clock = SystemDefaultZoneClock
        )
        val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
        commitStore = RoomArtifactCommitStore(
            database = database,
            registryDao = database.artifactRegistryDao(),
            journalDao = database.artifactCommitJournalDao(),
            idFactory = RandomArtifactIdFactory,
            clock = { now }
        )
        recovery = ArtifactCommitJournalRecovery(
            journal = RoomArtifactCommitJournalStore(
                database = database,
                journalDao = database.artifactCommitJournalDao(),
                registryDao = database.artifactRegistryDao(),
                ownerReferences = database.artifactOwnerReferenceDao()
            ),
            documentStore = files,
            dispatchers = dispatchers,
            clock = { now },
            graceWindowMillis = ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS,
            liveIntents = liveIntents
        )
        committer = DocumentArtifactCommitter(
            store = commitStore,
            recovery = recovery,
            documentStore = HeldCopyStore(files, copyEntered, copyReleased),
            dispatchers = dispatchers,
            liveIntents = liveIntents
        )
    }

    @After
    fun tearDown() {
        copyReleased.countDown()
        database.close()
        pdfFileManager.thumbnailsDir.listFiles()?.forEach { it.delete() }
        pdfFileManager.documentsDir.listFiles()?.forEach { it.delete() }
    }

    @Test
    fun aCopySlowerThanTheGraceWindowIsNotClaimedAndStillCommits() = runBlocking {
        val source = onePagePdf("slow-copy.pdf")
        val commit = CoroutineScope(Dispatchers.IO).async {
            committer.commit(source.absolutePath, thumbnailSourcePath = null) { pdfRef, _ ->
                database.documentsDao().insert(document(pdfRef))
            }
        }
        assertTrue(copyEntered.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
        now += ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS + 1

        val pass = recovery.recover()

        assertEquals(0, pass.recovered)
        assertEquals(1, pass.deferred)
        assertEquals(1, pass.remaining)
        assertEquals(1, database.artifactCommitJournalDao().openCount())
        assertTrue(database.artifactRegistryDao().existsInState(ArtifactState.REGISTERED.name))
        assertFalse(database.artifactRegistryDao().existsInState(ArtifactState.DELETED.name))

        copyReleased.countDown()
        val committed = withTimeout(TIMEOUT_MILLIS) { commit.await() }
        assertTrue("expected a commit, was $committed", committed is DocumentCommitResult.Committed)
        val documentId = (committed as DocumentCommitResult.Committed).value
        val pdfRef = requireNotNull(database.documentsDao().getById(documentId)).fileUri
        assertEquals(0, database.artifactCommitJournalDao().openCount())
        assertTrue(
            "the row owns a readable copy",
            files.validatePdf(storedPath(pdfRef)) is PdfValidationResult.Valid
        )
        assertTrue("no commit is live any more", liveIntents.snapshot().isEmpty())
    }

    /** The kill case: a row no live intent holds is recovered after the window, not before. */
    @Test
    fun aRowOfADeadProcessIsRecoveredAfterTheGraceWindowOnly() = runBlocking {
        val storageKey = deadCommit(onePagePdf("dead.pdf"))
        val path = requireNotNull(files.artifactPath(storageKey, ArtifactKind.DOCUMENT_PDF))

        now = START + ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS - 1
        val early = recovery.recover()
        assertEquals(0, early.recovered)
        assertEquals(1, early.deferred)
        assertTrue(File(path).isFile)

        now = START + ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS
        val due = recovery.recover()
        assertEquals(1, due.recovered)
        assertEquals(0, due.remaining)
        assertFalse(File(path).exists())
        assertFalse(database.artifactRegistryDao().existsInState(ArtifactState.REGISTERED.name))
        assertEquals(0, database.artifactCommitJournalDao().openCount())
    }

    /** One `.bdbak`-shaped intent holding more rows than a batch must not starve a dead row. */
    @Test
    fun liveRowsDoNotTakeUpTheRecoveryBatch() = runBlocking {
        val sources = (1..LIMIT + 1).map { index -> onePagePdf("live-$index.pdf") }
        val commit = CoroutineScope(Dispatchers.IO).async {
            committer.commitArtifacts(
                sources.map { CommitArtifactSource.File(ArtifactKind.DOCUMENT_PDF, it.absolutePath) }
            ) { null }
        }
        assertTrue(copyEntered.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
        now += 1
        val deadKey = deadCommit(onePagePdf("dead.pdf"))
        now += ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS + 1

        val pass = recovery.recover(limit = LIMIT)

        assertEquals(1, pass.recovered)
        assertEquals(LIMIT + 1, pass.deferred)
        assertEquals(LIMIT + 1, pass.remaining)
        assertFalse(File(requireNotNull(files.artifactPath(deadKey, ArtifactKind.DOCUMENT_PDF))).exists())
        assertTrue(database.artifactRegistryDao().existsInState(ArtifactState.DELETED.name))

        copyReleased.countDown()
        assertEquals(
            DocumentCommitResult.Failed(DocumentCommitFailure.ROW_NOT_WRITTEN),
            withTimeout(TIMEOUT_MILLIS) { commit.await() }
        )
        assertFalse(database.artifactRegistryDao().existsInState(ArtifactState.REGISTERED.name))
        assertEquals(0, database.artifactCommitJournalDao().openCount())
    }

    /** What a process death after the copy leaves: a reserved, copied, journalled ref, never live. */
    private suspend fun deadCommit(source: File): String {
        val reserved = commitStore.reserve(UUID.randomUUID().toString(), listOf(ArtifactKind.DOCUMENT_PDF)).single()
        assertEquals(
            SecureArtifactCopyResult.Created,
            files.copyArtifactToStorageKey(source.absolutePath, reserved.storageKey, ArtifactKind.DOCUMENT_PDF)
        )
        return reserved.storageKey
    }

    private suspend fun storedPath(encodedRef: String): String {
        val ref = requireNotNull(ArtifactRefCodec.decodeOrNull(encodedRef, ArtifactKind.DOCUMENT_PDF))
        val record = requireNotNull(database.artifactRegistryDao().getById(ref.id.value))
        assertEquals(ArtifactState.REGISTERED.name, record.state)
        return requireNotNull(files.artifactPath(requireNotNull(record.storageKey), ArtifactKind.DOCUMENT_PDF))
    }

    private fun document(pdfRef: String) = DocumentEntity(
        fileName = "Invoice.pdf",
        fileUri = pdfRef,
        thumbnailUri = null,
        createdAt = 1L,
        pageCount = 1
    )

    private fun onePagePdf(name: String): File {
        val target = File(pdfFileManager.documentsDir, name)
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(200, 200, 1).create())
        page.canvas.drawColor(Color.WHITE)
        document.finishPage(page)
        target.outputStream().use(document::writeTo)
        document.close()
        return target
    }

    /** Holds the first copy before it starts, so nothing is published under the storage key yet. */
    private class HeldCopyStore(
        private val delegate: SecureDocumentStore,
        private val entered: CountDownLatch,
        private val released: CountDownLatch
    ) : SecureDocumentStore by delegate {
        override fun copyArtifactToStorageKey(
            sourcePath: String,
            storageKey: String,
            kind: ArtifactKind
        ): SecureArtifactCopyResult {
            if (entered.count > 0) {
                entered.countDown()
                check(released.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) { "copy never released" }
            }
            return delegate.copyArtifactToStorageKey(sourcePath, storageKey, kind)
        }
    }

    private companion object {
        const val START = 1_000_000L
        const val LIMIT = 2
        const val TIMEOUT_SECONDS = 30L
        const val TIMEOUT_MILLIS = 30_000L
    }
}
