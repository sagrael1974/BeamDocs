package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.backup.data.AutoRestoreValidEntry
import com.rafaelpaula.beamdocs.backup.data.BackupManifestDocument
import com.rafaelpaula.beamdocs.backup.data.DataAutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.data.ExternalPdfBackupReader
import com.rafaelpaula.beamdocs.backup.domain.RestoreBackupSourceType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfValidationError
import com.rafaelpaula.beamdocs.core.file.PdfFileSizeLimitExceededException
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentArtifactCommitter
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/**
 * Auto-restore commits ref-first (S0-c4). Each case asserts the three things the journal exists to
 * keep in step: what the row was handed, what survived on disk, and whether an intent stayed open.
 */
class RunAutoRestoreUseCaseTest {

    private val reader = mock<ExternalPdfBackupReader>()
    private val documentsRepository = mock<DocumentsRepository>()
    private val foldersRepository = mock<FoldersRepository>()
    private val ocrScheduler = mock<OcrScheduler>()
    private val documentStore = FakeRestoreDocumentStore()
    private val commitStore = FakeArtifactCommitStore()
    private val writtenColumns = mutableListOf<String>()

    private val useCase = RunAutoRestoreUseCase(
        reader = reader,
        documentsRepository = documentsRepository,
        foldersRepository = foldersRepository,
        documentStore = documentStore,
        committer = DocumentArtifactCommitter(
            store = commitStore,
            recovery = ArtifactCommitJournalRecovery(
                journal = commitStore,
                documentStore = documentStore,
                dispatchers = dispatchers()
            ),
            documentStore = documentStore,
            dispatchers = dispatchers()
        ),
        ocrScheduler = ocrScheduler
    )

    @Test
    fun folderRestoreAcceptsMoreThanFreeCapacityWithoutApplyingCreationLimit() = runTest {
        val selectedRef = restoreRef(entryCount = 61)
        val savedWrites = mutableListOf<Pair<String, Boolean>>()
        acceptManifest(selectedRef)
        whenever(foldersRepository.createFolder("Receipts")).thenReturn(7L)
        val savedCount = AtomicInteger()
        stubSave { invocation ->
            savedWrites += invocation.getArgument<String>(6) to invocation.getArgument<Boolean>(7)
            savedCount.incrementAndGet().toLong()
        }

        val result = useCase(selectedRef)

        assertEquals(61, result.restored)
        assertEquals(0, result.skipped)
        assertEquals(0, result.failed)
        assertEquals(61, savedCount.get())
        assertTrue(
            savedWrites.all { (sourceType, isPending) ->
                sourceType == SOURCE_TYPE_RESTORE && !isPending
            }
        )
    }

    @Test
    fun `a restored row owns refs and the plaintext sources are gone`() = runTest {
        val selectedRef = restoreRef(entryCount = 1)
        acceptManifest(selectedRef)
        stubSave()

        val result = useCase(selectedRef)

        assertEquals(1, result.restored)
        assertEquals(2, writtenColumns.size)
        assertTrue(
            "the row must own encoded refs, never a path",
            writtenColumns.all { ArtifactRefCodec.looksLikeRef(it) }
        )
        assertEquals(
            "only the key-addressed copies survive the commit",
            documentStore.storedArtifacts(),
            documentStore.existing()
        )
        assertEquals(emptyList<String>(), commitStore.openIntents())
        assertEquals(emptyList<String>(), commitStore.retired)
        assertEquals(
            "restore no longer encrypts in place; the committer owns the copy",
            0,
            documentStore.securePdfCalls
        )
    }

    @Test
    fun `every entry is minted its own fresh refs`() = runTest {
        val selectedRef = restoreRef(entryCount = 2)
        acceptManifest(selectedRef)
        stubSave()

        useCase(selectedRef)

        // ADR-2, restore branch: refs are minted per entry, never matched against an existing row.
        assertEquals(4, writtenColumns.size)
        assertEquals(writtenColumns.size, writtenColumns.toSet().size)
    }

    @Test
    fun `a declined row is a failed entry that leaves nothing behind`() = runTest {
        val selectedRef = restoreRef(entryCount = 1)
        acceptManifest(selectedRef)
        stubSave { throw IllegalStateException("row refused") }

        val result = useCase(selectedRef)

        assertEquals(0, result.restored)
        assertEquals(0, result.skipped)
        assertEquals(1, result.failed)
        assertEquals(emptySet<String>(), documentStore.existing())
        assertEquals(emptyList<String>(), commitStore.openIntents())
        assertEquals(
            "both reserved refs are taken back, not just the one that was copied first",
            2,
            commitStore.retired.size
        )
    }

    @Test
    fun `a copy that cannot be made is a failed entry, not a restored one`() = runTest {
        val selectedRef = restoreRef(entryCount = 1)
        acceptManifest(selectedRef)
        stubSave()
        documentStore.copyResult = SecureArtifactCopyResult.Failed

        val result = useCase(selectedRef)

        assertEquals(0, result.restored)
        assertEquals(0, result.skipped)
        assertEquals(1, result.failed)
        assertEquals(emptySet<String>(), documentStore.existing())
        assertEquals(emptyList<String>(), commitStore.openIntents())
    }

    @Test
    fun `an unreadable pdf is still skipped, not failed`() = runTest {
        val selectedRef = restoreRef(entryCount = 1)
        acceptManifest(selectedRef)
        documentStore.validation = PdfValidationResult.Invalid(PdfValidationError.Empty)

        val result = useCase(selectedRef)

        assertEquals(0, result.restored)
        assertEquals(1, result.skipped)
        assertEquals(0, result.failed)
        assertEquals(emptySet<String>(), documentStore.existing())
    }

    @Test
    fun `an oversized backup PDF is skipped without creating an artifact`() = runTest {
        val selectedRef = restoreRef(entryCount = 1)
        acceptManifest(selectedRef)
        documentStore.saveFailure = PdfFileSizeLimitExceededException()

        val result = useCase(selectedRef)

        assertEquals(0, result.restored)
        assertEquals(1, result.skipped)
        assertEquals(0, result.failed)
        assertEquals(emptySet<String>(), documentStore.existing())
    }

    @Test
    fun `cancellation while saving a backup PDF is propagated`() = runTest {
        val selectedRef = restoreRef(entryCount = 1)
        acceptManifest(selectedRef)
        val cancellation = CancellationException("restore cancelled")
        documentStore.saveFailure = cancellation

        try {
            useCase(selectedRef)
            fail("Expected restore cancellation to propagate")
        } catch (actual: CancellationException) {
            assertTrue(actual === cancellation || actual.cause === cancellation)
        }
    }

    private suspend fun acceptManifest(selectedRef: DataAutoRestoreSelectedRef) {
        whenever(reader.isSameManifest(selectedRef)).thenReturn(true)
        whenever(foldersRepository.getFolders()).thenReturn(flowOf(emptyList()))
    }

    private suspend fun stubSave(
        answer: (org.mockito.invocation.InvocationOnMock) -> Long = { invocation ->
            writtenColumns += listOfNotNull(
                invocation.getArgument<String>(1),
                invocation.getArgument<String?>(2)
            )
            writtenColumns.size.toLong()
        }
    ) {
        whenever(
            documentsRepository.saveDocument(
                fileName = any(),
                fileUri = any(),
                thumbnailUri = anyOrNull(),
                pageCount = any(),
                fileSizeBytes = anyOrNull(),
                requiresSignature = any(),
                sourceType = any(),
                isPending = any()
            )
        ).thenAnswer { invocation -> answer(invocation) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun dispatchers(): CoroutineDispatchers {
        val dispatcher = UnconfinedTestDispatcher()
        return CoroutineDispatchers(main = dispatcher, io = dispatcher, default = dispatcher)
    }

    private fun restoreRef(entryCount: Int): DataAutoRestoreSelectedRef =
        DataAutoRestoreSelectedRef(
            sourceLabel = "Manual",
            sourceType = RestoreBackupSourceType.MANUAL,
            manifestIdentity = "manifest",
            manifestUri = mock(),
            sourceFolderUri = mock(),
            backupUpdatedAt = 1L,
            entries = (1..entryCount).map { index ->
                AutoRestoreValidEntry(
                    manifestDocument = BackupManifestDocument(
                        documentId = index.toLong(),
                        folderId = null,
                        folderName = "Receipts",
                        relativePath = "documents/$index.pdf",
                        backupFileName = "document-$index.pdf",
                        mimeType = "application/pdf",
                        byteSize = 1L,
                        createdAt = index.toLong(),
                        backedUpAt = index.toLong()
                    ),
                    pdfUri = mock()
                )
            }
        )
}

/**
 * Files as a set of paths. It models the two things the commit path depends on — a source must
 * exist before it can be copied, and a delete must actually remove it — and nothing else.
 */
private class FakeRestoreDocumentStore : SecureDocumentStore {

    private val files = mutableSetOf<String>()
    var copyResult: SecureArtifactCopyResult = SecureArtifactCopyResult.Created
    var validation: PdfValidationResult = PdfValidationResult.Valid(pageCount = 1, sizeBytes = 1)
    var saveFailure: Throwable? = null
    var securePdfCalls = 0
        private set

    override fun savePdf(sourceUri: OperationalUri, fileName: String): String {
        saveFailure?.let { throw it }
        return "plain/$fileName".also { files += it }
    }

    override fun securePdf(plainPdfPath: String): String? {
        securePdfCalls += 1
        return null
    }

    override fun <T> withReadablePdf(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        block: (File) -> T
    ): T? = null

    override suspend fun <T> withReadablePdfSuspending(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        block: suspend (File) -> T
    ): T? = null

    override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? = null

    override fun isSecurePath(path: String): Boolean = path.startsWith(STORAGE_PREFIX)

    override fun exists(path: String): Boolean = path in files

    override fun artifactPath(storageKey: String, kind: ArtifactKind): String =
        "$STORAGE_PREFIX$storageKey"

    override fun copyArtifactToStorageKey(
        sourcePath: String,
        storageKey: String,
        kind: ArtifactKind
    ): SecureArtifactCopyResult {
        if (sourcePath !in files) return SecureArtifactCopyResult.SourceMissing
        if (copyResult == SecureArtifactCopyResult.Created) files += "$STORAGE_PREFIX$storageKey"
        return copyResult
    }

    override fun validatePdf(pdfPath: String): PdfValidationResult = validation

    override fun generateThumbnail(pdfPath: String): String = "$pdfPath.thumb".also { files += it }

    override fun renamePdf(currentPath: String, newName: String): String? = null

    override fun createDocumentFile(fileName: String): File = File("plain/$fileName")

    override fun deleteArtifact(path: String) {
        files -= path
    }

    fun existing(): Set<String> = files.toSet()

    fun storedArtifacts(): Set<String> =
        files.filterTo(mutableSetOf()) { it.startsWith(STORAGE_PREFIX) }

    private companion object {
        const val STORAGE_PREFIX = "storage/"
    }
}
