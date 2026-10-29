package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactKind
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeleter
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactStatus
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrDerivedCacheEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactEscrowDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactReadPathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentPdfSelector
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrArtifactWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrDerivedCacheWrite
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import org.mockito.kotlin.whenever
import kotlin.coroutines.cancellation.CancellationException

/**
 * C0.9: the OCR result write decides which text files go by what the row ended up naming, never by
 * whether an exception arrived. Room can commit `updateOcrSuccessWithArtifact` and still report the
 * caller's cancellation afterwards (seen on A065 in C0.6-C0.8), so the fake DAO does exactly that.
 *
 * The files are a set: a path is "on disk" while it is in [files]. The row is [storedArtifact] and
 * [storedCache]; the fake DAO writes them the way the real `@Transaction` does, including keeping
 * the cache row when the result carries no cache.
 */
class DocumentsRepositoryOcrWriteOutcomeTest {

    private val files = mutableSetOf<String>()
    private var storedArtifact: DocumentOcrArtifactEntity? = null
    private var storedCache: DocumentOcrDerivedCacheEntity? = null
    private var savedCount = 0
    private var caller: Job? = null
    private var returned = false
    private var cancelCallerWhileSaving = false

    private lateinit var dao: DocumentsDao
    private lateinit var repository: DocumentsRepositoryImpl

    @Before
    fun setup() {
        dao = mock()
        val artifactDao: DocumentOcrArtifactDao = mock()
        val documentStore: SecureDocumentStore = mock()
        val registry: ArtifactRegistry = mock()
        val escrowDao: ArtifactEscrowDao = mock()
        val locators = LegacyArtifactLocatorResolver(registry = registry, escrowDao = escrowDao)
        val artifactPaths = DocumentArtifactPaths(
            locators,
            ArtifactReadPathResolver(
                locators = locators,
                materializedPaths = ArtifactStoragePathResolver(registry, documentStore),
                materialization = mock<ArtifactMaterializationScheduler>()
            )
        )
        val dispatchers = CoroutineDispatchers(
            main = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined
        )

        whenever(documentStore.saveTextArtifact(any(), any(), any())).thenAnswer { invocation ->
            val kind = invocation.arguments[1] as SecureTextArtifactKind
            if (cancelCallerWhileSaving) checkNotNull(caller).cancel()
            "/files/text/new_${kind.name.lowercase()}_${++savedCount}.bdtxt".also { files += it }
        }
        whenever(documentStore.deleteTextArtifact(anyOrNull())).thenAnswer { invocation ->
            (invocation.arguments[0] as? String)?.let(files::remove)
            Unit
        }
        artifactDao.stub { onBlocking { getByDocumentId(DOCUMENT_ID) } doSuspendableAnswer { storedArtifact } }
        dao.stub { onBlocking { getOcrDerivedCacheByDocumentId(DOCUMENT_ID) } doSuspendableAnswer { storedCache } }

        repository = DocumentsRepositoryImpl(
            dao = dao,
            artifactDao = artifactDao,
            documentStore = documentStore,
            artifactPaths = artifactPaths,
            pdfSelector = DocumentPdfSelector(
                dao,
                DocumentArtifactRefs(locators = locators, registry = registry),
                artifactPaths,
                documentStore,
                dispatchers
            ),
            autoBackupScheduler = mock<AutoBackupScheduler>(),
            documentDeleter = mock<DocumentDeleter>(),
            dispatchers = dispatchers
        )
    }

    @Test
    fun aCancellationReportedAfterTheCommitKeepsTheFilesTheRowNowNames() = runTest {
        givenAnEarlierResult()
        daoWrite { artifact, cache ->
            commit(artifact, cache)
            cancelCallerAfterCommit()
        }

        val job = launchCaller { writeResult(withCache = true) }

        assertTrue("the cancellation reaches the caller", job.isCancelled)
        assertFalse("the write does not return as if nothing happened", returned)
        assertEquals("every file the row names is still there", emptySet<String>(), missingFilesOfTheRow())
    }

    @Test
    fun aCancellationReportedAfterTheCommitRemovesTheFilesTheRowNoLongerNames() = runTest {
        givenAnEarlierResult()
        daoWrite { artifact, cache ->
            commit(artifact, cache)
            cancelCallerAfterCommit()
        }

        val job = launchCaller { writeResult(withCache = true) }

        assertTrue("the cancellation reaches the caller", job.isCancelled)
        assertFalse("the write does not return as if nothing happened", returned)
        assertEquals("only files the row names are left", namedByTheRow(), files.toSet())
    }

    @Test
    fun aResultWithoutADerivedCacheKeepsTheFilesOfTheStoredCache() = runTest {
        givenAnEarlierResult()
        daoWrite { artifact, cache -> commit(artifact, cache) }

        writeResult(withCache = false)

        assertEquals("every file the row names is still there", emptySet<String>(), missingFilesOfTheRow())
    }

    @Test
    fun aFailureBeforeTheCommitKeepsTheEarlierResultAndRemovesTheNewFiles() = runTest {
        givenAnEarlierResult()
        val earlierFiles = files.toSet()
        daoWrite { _, _ -> throw IllegalStateException("write") }

        val thrown = runCatching { writeResult(withCache = true) }.exceptionOrNull()

        assertEquals("write", thrown?.message)
        assertEquals(earlierFiles, files.toSet())
        assertEquals(emptySet<String>(), missingFilesOfTheRow())
    }

    @Test
    fun aCancellationBeforeTheCommitKeepsTheEarlierResultAndRemovesTheNewFiles() = runTest {
        givenAnEarlierResult()
        val earlierFiles = files.toSet()
        daoWrite { _, _ ->
            checkNotNull(caller).cancel()
            throw CancellationException("cancelled_before_commit")
        }

        val job = launchCaller { writeResult(withCache = true) }

        assertTrue("the cancellation reaches the caller", job.isCancelled)
        assertFalse("the write does not return as if nothing happened", returned)
        assertEquals(earlierFiles, files.toSet())
    }

    @Test
    fun aCancellationWhileTheFilesAreWrittenStopsBeforeTheRow() = runTest {
        givenAnEarlierResult()
        val earlierFiles = files.toSet()
        cancelCallerWhileSaving = true
        daoWrite { artifact, cache -> commit(artifact, cache) }

        val job = launchCaller { writeResult(withCache = true) }

        assertTrue("the cancellation reaches the caller", job.isCancelled)
        assertFalse("the write does not return as if nothing happened", returned)
        assertEquals("the row keeps the earlier result", OLD_LAYOUT, storedArtifact?.layoutJson)
        assertEquals(earlierFiles, files.toSet())
    }

    @Test
    fun aCommittedWriteKeepsTheNewFilesAndRemovesTheEarlierOnes() = runTest {
        givenAnEarlierResult()
        daoWrite { artifact, cache -> commit(artifact, cache) }

        writeResult(withCache = true)

        assertEquals(emptySet<String>(), missingFilesOfTheRow())
        assertEquals("only files the row names are left", namedByTheRow(), files.toSet())
    }

    private fun givenAnEarlierResult() {
        storedArtifact = DocumentOcrArtifactEntity(
            documentId = DOCUMENT_ID,
            status = DocumentOcrArtifactStatus.READY,
            artifactVersion = 1,
            layoutVersion = 1,
            readingOrderVersion = 1,
            derivedTextVersion = 1,
            layoutJson = OLD_LAYOUT,
            extractedTextSnapshot = OLD_SNAPSHOT,
            createdAt = 1L,
            updatedAt = 1L
        )
        storedCache = DocumentOcrDerivedCacheEntity(
            documentId = DOCUMENT_ID,
            sourceLayoutHash = "old-layout-hash",
            entityExtractorVersion = 1,
            segmenterVersion = 0,
            intelligenceVersion = 0,
            entitiesJson = OLD_ENTITIES,
            segmentsJson = null,
            createdAt = 1L,
            updatedAt = 1L
        )
        files += setOf(OLD_LAYOUT, OLD_SNAPSHOT, OLD_ENTITIES)
    }

    private suspend fun TestScope.launchCaller(block: suspend () -> Unit): Job =
        launch(start = CoroutineStart.LAZY) {
            block()
            returned = true
        }.also { job ->
            caller = job
            job.join()
        }

    /**
     * Room's order: the transaction has committed, the caller's job is cancelled meanwhile, and the
     * call reports that cancellation only where the calling context can see it. Under
     * `NonCancellable` the write returns, and the caller meets the cancellation at its next check.
     */
    private suspend fun cancelCallerAfterCommit() {
        checkNotNull(caller).cancel()
        currentCoroutineContext().ensureActive()
    }

    /** The real DAO writes the cache only when the result carries one; the old row stays otherwise. */
    private fun commit(artifact: DocumentOcrArtifactEntity, cache: DocumentOcrDerivedCacheEntity?) {
        storedArtifact = artifact
        if (cache != null) storedCache = cache
    }

    private fun daoWrite(
        write: suspend (DocumentOcrArtifactEntity, DocumentOcrDerivedCacheEntity?) -> Unit
    ) {
        dao.stub {
            onBlocking {
                updateOcrSuccessWithArtifact(
                    any(), any(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(),
                    anyOrNull(), anyOrNull(), anyOrNull(), any(), anyOrNull(), any(), anyOrNull()
                )
            } doSuspendableAnswer { invocation ->
                write(
                    invocation.getArgument(ARTIFACT_ARGUMENT),
                    invocation.getArgument(DERIVED_CACHE_ARGUMENT)
                )
            }
        }
    }

    private suspend fun writeResult(withCache: Boolean) {
        repository.updateOcrSuccessWithArtifact(
            id = DOCUMENT_ID,
            text = "new text",
            category = "bank",
            suggestedName = null,
            analysisType = "BANK",
            analysisIssuer = null,
            analysisDate = null,
            analysisConfidence = 0.7f,
            analysisSignalFingerprint = "fingerprint",
            artifact = OcrArtifactWrite(
                status = DocumentOcrArtifactStatus.READY,
                errorCode = null,
                needsReprocess = false,
                lastProcessedAt = 2L,
                sourceKind = "OCR",
                engine = "ML_KIT_TEXT_RECOGNITION_LATIN",
                engineVersion = "bundled-latin-v1",
                artifactVersion = 1,
                layoutVersion = 1,
                readingOrderVersion = 1,
                derivedTextVersion = 1,
                layoutHash = "new-layout-hash",
                extractedTextHash = "new-text-hash",
                qualitySummaryJson = null,
                layoutJson = """{"layoutVersion":1}""",
                extractedTextSnapshot = "new text"
            ),
            derivedCache = if (withCache) {
                OcrDerivedCacheWrite(
                    sourceLayoutHash = "new-layout-hash",
                    entityExtractorVersion = 1,
                    segmenterVersion = 0,
                    intelligenceVersion = 0,
                    entitiesJson = """{"containsRawValues":false}""",
                    segmentsJson = null,
                    smartSummaryJson = null
                )
            } else {
                null
            }
        )
    }

    private fun namedByTheRow(): Set<String> = setOfNotNull(
        storedArtifact?.layoutJson,
        storedArtifact?.extractedTextSnapshot,
        storedArtifact?.qualitySummaryJson,
        storedCache?.entitiesJson,
        storedCache?.segmentsJson
    )

    private fun missingFilesOfTheRow(): Set<String> = namedByTheRow() - files

    private companion object {
        const val DOCUMENT_ID = 7L
        const val ARTIFACT_ARGUMENT = 12
        const val DERIVED_CACHE_ARGUMENT = 13
        const val OLD_LAYOUT = "/files/text/old_layout.bdtxt"
        const val OLD_SNAPSHOT = "/files/text/old_snapshot.bdtxt"
        const val OLD_ENTITIES = "/files/text/old_entities.bdtxt"
    }
}
