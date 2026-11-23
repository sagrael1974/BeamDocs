package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.backup.data.AutoRestoreFollowUp
import com.rafaelpaula.beamdocs.backup.data.AutoRestoreValidEntry
import com.rafaelpaula.beamdocs.backup.data.BackupManifestDocument
import com.rafaelpaula.beamdocs.backup.data.DataAutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.data.ExternalPdfBackupReader
import com.rafaelpaula.beamdocs.backup.domain.RestoreBackupSourceType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.PdfValidationError
import com.rafaelpaula.beamdocs.core.file.PdfFileSizeLimitExceededException
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactKind
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.folders.domain.model.FolderException
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentArtifactCommitter
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreation
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentOcrState
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.folders.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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
import org.mockito.kotlin.doThrow
import org.mockito.Mockito.mockingDetails
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/** The production dispatchers the backup classes hard-coded before B2, so these tests keep their threading. */
private val backupDispatchers = CoroutineDispatchers(main = Dispatchers.Unconfined, io = Dispatchers.IO, default = Dispatchers.Default)

/**
 * Auto-restore commits ref-first (S0-c4). Each case asserts the three things the journal exists to
 * keep in step: what the row was handed, what survived on disk, and whether an intent stayed open.
 */
class RunAutoRestoreUseCaseTest {

    private val reader = mock<ExternalPdfBackupReader>()
    private val documentsRepository = mock<RunAutoRestoreUseCaseDocumentRoles>()
    private val foldersRepository = mock<FoldersRepository>()
    private val ocrScheduler = mock<OcrScheduler>()
    private val documentStore = FakeRestoreDocumentStore()
    private val commitStore = FakeArtifactCommitStore()
    private val writtenColumns = mutableListOf<String>()
    private val privacyLogger = mock<PrivacyLogger>()

    private val useCase = RunAutoRestoreUseCase(
        reader = reader,
        documentsRepository = documentsRepository,
        documentStore = documentStore,
        committer = DocumentArtifactCommitter(
            store = commitStore,
            recovery = ArtifactCommitJournalRecovery(
                journal = commitStore,
                documentStore = documentStore,
                dispatchers = dispatchers(),
                clock = SystemDefaultZoneClock
            ),
            documentStore = documentStore,
            dispatchers = dispatchers()
        ),
        followUp = AutoRestoreFollowUp(
            foldersRepository = foldersRepository,
            documentsRepository = documentsRepository,
            enqueueDocumentOcr = EnqueueDocumentOcrUseCase(documentsRepository, documentsRepository, ocrScheduler)
        ),
        privacyLogger = privacyLogger,
        dispatchers = backupDispatchers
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

    @Test
    fun `a folder that cannot be filed after the commit still counts the entry as restored`() = runTest {
        val selectedRef = restoreRef(entryCount = 2)
        acceptManifest(selectedRef)
        whenever(foldersRepository.createFolder("Receipts")).thenReturn(7L)
        stubSave()
        whenever(documentsRepository.moveDocumentsToFolder(any(), anyOrNull()))
            .thenThrow(IllegalStateException("folder write refused"))

        val result = useCase(selectedRef)

        assertEquals(2, result.restored)
        assertEquals(0, result.skipped)
        assertEquals(0, result.failed)
        assertEquals(2, result.followUpFailed)
        verify(ocrScheduler, times(2)).enqueue(any())
    }

    @Test
    fun `an OCR request that cannot be queued after the commit still counts the entry as restored`() = runTest {
        val selectedRef = restoreRef(entryCount = 2)
        acceptManifest(selectedRef)
        whenever(foldersRepository.createFolder("Receipts")).thenReturn(7L)
        stubSave()
        doThrow(IllegalStateException("queue refused")).whenever(ocrScheduler).enqueue(any())

        val result = useCase(selectedRef)

        assertEquals(2, result.restored)
        assertEquals(0, result.skipped)
        assertEquals(0, result.failed)
        assertEquals(2, result.followUpFailed)
        verify(documentsRepository, times(2)).moveDocumentsToFolder(any(), anyOrNull())
    }

    @Test
    fun `a document whose folder and OCR both fail is counted once`() = runTest {
        val selectedRef = restoreRef(entryCount = 1)
        acceptManifest(selectedRef)
        whenever(foldersRepository.createFolder("Receipts")).thenReturn(7L)
        stubSave()
        whenever(documentsRepository.moveDocumentsToFolder(any(), anyOrNull()))
            .thenThrow(IllegalStateException("folder write refused"))
        doThrow(IllegalStateException("queue refused")).whenever(ocrScheduler).enqueue(any())

        val result = useCase(selectedRef)

        assertEquals(1, result.restored)
        assertEquals(1, result.followUpFailed)
        assertTrue(result.hasIssues)
    }

    @Test
    fun `a backup that names no folder is a complete restore`() = runTest {
        val selectedRef = restoreRef(entryCount = 2, folderName = "  ")
        acceptManifest(selectedRef)
        stubSave()

        val result = useCase(selectedRef)

        assertEquals(2, result.restored)
        assertEquals(0, result.followUpFailed)
        assertEquals(false, result.hasIssues)
        verify(documentsRepository, never()).moveDocumentsToFolder(any(), anyOrNull())
        verify(ocrScheduler, times(2)).enqueue(any())
    }

    @Test
    fun `a named folder that cannot be recreated is a follow-up failure, and OCR still runs`() = runTest {
        val selectedRef = restoreRef(entryCount = 2)
        acceptManifest(selectedRef)
        whenever(foldersRepository.createFolder(any()))
            .thenAnswer { throw FolderException.FolderNameTooLong(32) }
        stubSave()

        val result = useCase(selectedRef)

        assertEquals(2, result.restored)
        assertEquals(2, result.followUpFailed)
        verify(documentsRepository, never()).moveDocumentsToFolder(any(), anyOrNull())
        verify(ocrScheduler, times(2)).enqueue(any())
    }

    @Test
    fun `an ambiguous folder name that cannot be resolved is a follow-up failure`() = runTest {
        val selectedRef = restoreRef(entryCount = 1)
        acceptManifest(
            selectedRef,
            folders = listOf(FolderItem(1L, "Receipts", 1L), FolderItem(2L, "Receipts", 2L))
        )
        whenever(foldersRepository.createFolder(any()))
            .thenAnswer { throw FolderException.FolderAlreadyExists("taken") }
        stubSave()

        val result = useCase(selectedRef)

        assertEquals(1, result.restored)
        assertEquals(1, result.followUpFailed)
        verify(foldersRepository, times(99)).createFolder(any())
    }

    @Test
    fun `a folder list that cannot be read is retried for the next document`() = runTest {
        val selectedRef = restoreRef(entryCount = 2)
        acceptManifest(selectedRef)
        whenever(foldersRepository.getFolders())
            .thenThrow(IllegalStateException("folders unavailable"))
            .thenReturn(flowOf(emptyList()))
        whenever(foldersRepository.createFolder("Receipts")).thenReturn(7L)
        stubSave()

        val result = useCase(selectedRef)

        assertEquals(2, result.restored)
        assertEquals(1, result.followUpFailed)
        verify(documentsRepository, times(1)).moveDocumentsToFolder(any(), anyOrNull())
    }

    @Test
    fun `a validation that throws mid-batch fails only that entry`() = runTest {
        val selectedRef = restoreRef(entryCount = 3)
        acceptManifest(selectedRef)
        whenever(foldersRepository.createFolder("Receipts")).thenReturn(7L)
        stubSave()
        documentStore.validationFailures["plain/document-2.pdf"] = IllegalStateException("unreadable")

        val result = useCase(selectedRef)

        assertEquals(2, result.restored)
        assertEquals(0, result.skipped)
        assertEquals(1, result.failed)
        assertEquals(selectedRef.entries.size, result.restored + result.skipped + result.failed)
        assertEquals(documentStore.storedArtifacts(), documentStore.existing())
    }

    @Test
    fun `a thumbnail that throws fails only that entry and its PDF source is deleted`() = runTest {
        val selectedRef = restoreRef(entryCount = 2)
        acceptManifest(selectedRef)
        whenever(foldersRepository.createFolder("Receipts")).thenReturn(7L)
        stubSave()
        documentStore.thumbnailFailures["plain/document-1.pdf"] = IllegalStateException("render failed")

        val result = useCase(selectedRef)

        assertEquals(1, result.restored)
        assertEquals(1, result.failed)
        assertEquals(documentStore.storedArtifacts(), documentStore.existing())
    }

    @Test
    fun `a cleanup that throws does not stop the batch`() = runTest {
        val selectedRef = restoreRef(entryCount = 2)
        acceptManifest(selectedRef)
        whenever(foldersRepository.createFolder("Receipts")).thenReturn(7L)
        stubSave()
        documentStore.validationFailures["plain/document-1.pdf"] = IllegalStateException("unreadable")
        documentStore.deleteFailures["plain/document-1.pdf"] = IllegalStateException("delete refused")

        val result = useCase(selectedRef)

        assertEquals(1, result.restored)
        assertEquals(1, result.failed)
        assertTrue(
            "the source the store refused to delete is the only leftover",
            "plain/document-1.pdf" in documentStore.existing()
        )
    }

    /** SEC2c: the store's answer replaces a second look, and a file that stays is still counted. */
    @Test
    fun `a source the store reports as remaining is counted as left over`() = runTest {
        val selectedRef = restoreRef(entryCount = 2)
        acceptManifest(selectedRef)
        whenever(foldersRepository.createFolder("Receipts")).thenReturn(7L)
        stubSave()
        documentStore.thumbnailFailures["plain/document-1.pdf"] = IllegalStateException("render failed")
        documentStore.keptOnDelete += "plain/document-1.pdf"

        val result = useCase(selectedRef)

        assertEquals(1, result.restored)
        assertEquals(1, result.failed)
        assertTrue("plain/document-1.pdf" in documentStore.existing())
        assertEquals(
            listOf("auto_restore_source_cleanup_failed leftoverCount=1"),
            loggedWarnings()
        )
    }

    @Test
    fun `a cleanup that throws during cancellation does not replace the cancellation`() = runTest {
        val selectedRef = restoreRef(entryCount = 1)
        acceptManifest(selectedRef)
        val cancellation = CancellationException("restore cancelled")
        stubSave { throw cancellation }
        documentStore.deleteFailures["plain/document-1.pdf"] = IllegalStateException("delete refused")

        try {
            useCase(selectedRef)
            fail("Expected restore cancellation to propagate")
        } catch (actual: CancellationException) {
            assertTrue(actual === cancellation || actual.cause === cancellation)
        }
        assertTrue(
            "the thumbnail is still tried after the PDF delete failed",
            "plain/document-1.pdf.thumb" !in documentStore.existing()
        )
        assertEquals(
            "the source left behind keeps its count-only diagnostic on cancellation",
            listOf("auto_restore_source_cleanup_failed leftoverCount=1"),
            loggedWarnings()
        )
    }

    @Test
    fun `follow-up failures before a cancellation are still logged`() = runTest {
        val selectedRef = restoreRef(entryCount = 2)
        acceptManifest(selectedRef)
        whenever(foldersRepository.createFolder("Receipts")).thenReturn(7L)
        stubSave()
        doThrow(IllegalStateException("queue refused"))
            .doThrow(CancellationException("restore cancelled"))
            .whenever(ocrScheduler).enqueue(any())

        try {
            useCase(selectedRef)
            fail("Expected restore cancellation to propagate")
        } catch (_: CancellationException) {
        }
        assertEquals(
            listOf("auto_restore_follow_up_failed ocrNotQueuedCount=1,unfiledCount=0"),
            loggedWarnings()
        )
    }

    /**
     * Warnings as `code metadata`. [SafeErrorCode] is a value class, so the mock receives its
     * underlying string; reading the recorded invocations avoids matching on the mangled method.
     */
    private fun loggedWarnings(): List<String> =
        mockingDetails(privacyLogger).invocations
            .filter { it.method.name.startsWith("warn") }
            .map { "${it.arguments[0]} ${(it.arguments[1] as PrivacyMetadata).asLogString()}" }

    @Test
    fun `cancellation while filing a committed document is propagated`() = runTest {
        val selectedRef = restoreRef(entryCount = 2)
        acceptManifest(selectedRef)
        whenever(foldersRepository.createFolder("Receipts")).thenReturn(7L)
        stubSave()
        val cancellation = CancellationException("restore cancelled")
        whenever(documentsRepository.moveDocumentsToFolder(any(), anyOrNull())).thenThrow(cancellation)

        try {
            useCase(selectedRef)
            fail("Expected restore cancellation to propagate")
        } catch (actual: CancellationException) {
            assertTrue(actual === cancellation || actual.cause === cancellation)
        }
        verify(ocrScheduler, never()).enqueue(any())
        assertEquals("the second entry is never started", 2, writtenColumns.size)
    }

    @Test
    fun `cancellation while queueing OCR for a committed document is propagated`() = runTest {
        val selectedRef = restoreRef(entryCount = 2)
        acceptManifest(selectedRef)
        whenever(foldersRepository.createFolder("Receipts")).thenReturn(7L)
        stubSave()
        val cancellation = CancellationException("restore cancelled")
        doThrow(cancellation).whenever(ocrScheduler).enqueue(any())

        try {
            useCase(selectedRef)
            fail("Expected restore cancellation to propagate")
        } catch (actual: CancellationException) {
            assertTrue(actual === cancellation || actual.cause === cancellation)
        }
        assertEquals("the second entry is never started", 2, writtenColumns.size)
    }

    private suspend fun acceptManifest(
        selectedRef: DataAutoRestoreSelectedRef,
        folders: List<FolderItem> = emptyList()
    ) {
        whenever(reader.isSameManifest(selectedRef)).thenReturn(true)
        whenever(foldersRepository.getFolders()).thenReturn(flowOf(folders))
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

    private fun restoreRef(entryCount: Int, folderName: String? = "Receipts"): DataAutoRestoreSelectedRef =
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
                        folderName = folderName,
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
    override fun saveTextArtifact(documentId: Long, kind: SecureTextArtifactKind, text: String): String? =
        error("text artifact call on a PDF-only test double")

    override fun readTextArtifact(ref: String?): String? = error("text artifact call on a PDF-only test double")

    override fun deleteTextArtifact(ref: String?) {
        error("text artifact call on a PDF-only test double")
    }

    private val files = mutableSetOf<String>()
    var copyResult: SecureArtifactCopyResult = SecureArtifactCopyResult.Created
    var validation: PdfValidationResult = PdfValidationResult.Valid(pageCount = 1, sizeBytes = 1)
    var saveFailure: Throwable? = null
    val validationFailures = mutableMapOf<String, Throwable>()
    val thumbnailFailures = mutableMapOf<String, Throwable>()
    /** A path whose delete throws and leaves the file where it was. */
    val deleteFailures = mutableMapOf<String, Throwable>()
    /** A path whose delete answers `false` without throwing and leaves the file where it was. */
    val keptOnDelete = mutableSetOf<String>()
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

    override fun validatePdf(pdfPath: String): PdfValidationResult {
        validationFailures[pdfPath]?.let { throw it }
        return validation
    }

    override fun generateThumbnail(pdfPath: String): String {
        thumbnailFailures[pdfPath]?.let { throw it }
        return "$pdfPath.thumb".also { files += it }
    }

    override fun renamePdf(currentPath: String, newName: String): String? = null

    override fun createDocumentFile(fileName: String): File = File("plain/$fileName")

    override fun deleteArtifact(path: String): Boolean {
        deleteFailures[path]?.let { throw it }
        if (path !in keptOnDelete) files -= path
        return path !in files
    }

    fun existing(): Set<String> = files.toSet()

    fun storedArtifacts(): Set<String> =
        files.filterTo(mutableSetOf()) { it.startsWith(STORAGE_PREFIX) }

    private companion object {
        const val STORAGE_PREFIX = "storage/"
    }
}

/** The document roles the subject under test is built from, behind one mock. */
private interface RunAutoRestoreUseCaseDocumentRoles : DocumentCommands, DocumentCreation, DocumentOcrState, DocumentQueries
