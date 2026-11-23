package com.rafaelpaula.beamdocs.backup.data.usecase

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.rafaelpaula.beamdocs.backup.data.BDBAK_DOCUMENT_PDF_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_WORKSPACE_ENTRY_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_WORKSPACE_ENTRY_REF
import com.rafaelpaula.beamdocs.backup.data.BdbakEntryPlan
import com.rafaelpaula.beamdocs.backup.data.BdbakFormatLimits
import com.rafaelpaula.beamdocs.backup.data.BdbakKdfParams
import com.rafaelpaula.beamdocs.backup.data.BdbakLearningCorrectionPreference
import com.rafaelpaula.beamdocs.backup.data.BdbakLearningFolderPreference
import com.rafaelpaula.beamdocs.backup.data.BdbakLearningRule
import com.rafaelpaula.beamdocs.backup.data.BdbakSavedSignatureAccess
import com.rafaelpaula.beamdocs.backup.data.RestoreStagingRuns
import com.rafaelpaula.beamdocs.backup.data.BdbakSavedSignaturePng
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamWriteResult
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamingArchiveWriter
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceDocument
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceFolder
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceLearning
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayload
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayloadCodec
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceReminder
import com.rafaelpaula.beamdocs.backup.data.FakeSavedSignatureRepository
import com.rafaelpaula.beamdocs.backup.data.FakeSignatureDecoder
import com.rafaelpaula.beamdocs.backup.data.RestoreFollowUpScheduler
import com.rafaelpaula.beamdocs.backup.data.SCANNED_ORIGIN
import com.rafaelpaula.beamdocs.backup.data.testPng
import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.EnqueueAutoBackupCatchUpUseCase
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentArtifactCommitter
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentOcrState
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredCorrectionRuleWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredFolderPreferenceWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredFolderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredLearningWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredReminderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceIds
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

/** The production dispatchers the backup classes hard-coded before B2, so these tests keep their threading. */
private val backupDispatchers = CoroutineDispatchers(main = Dispatchers.Unconfined, io = Dispatchers.IO, default = Dispatchers.Default)

/**
 * BK3: a library that already holds two documents with their files, a pinned folder, a reminder,
 * learning and a saved signature, behind the production restore chain - [RunEncryptedRestoreUseCase]
 * with the real stager, planner, preparer, committer and [CommitBdbakRestoreUseCase]. Fakes sit only
 * at the edges: the Room transaction ([saveRestoredWorkspaceAtomically] appends to the library), the
 * journal ([commitStore]), the file store (plain files under `storage`) and the signature repository.
 *
 * [state] is everything a restore may change. A refused or cancelled restore leaves it equal; only
 * [FakeArtifactCommitStore.retired] may grow, which stands for the `DELETED` registry rows a rollback
 * after a reservation leaves (ADR-2). All values are synthetic.
 */
internal class PopulatedLibrary(root: File) : RestoredWorkspaceRepository {
    private val storage = File(root, "storage").also(File::mkdirs)
    private val thumbnails = File(root, "thumbnails").also(File::mkdirs)
    private val cacheDir = File(root, "cache").also(File::mkdirs)
    val stagingDir = File(cacheDir, STAGING_DIR)
    val commitStore = FakeArtifactCommitStore()
    val signatures = FakeSavedSignatureRepository(saved = LOCAL_SIGNATURE.copyOf())

    /**
     * Runs before each file copy under a reserved storage key: after the reservation and before the
     * library transaction. A test throws from here to stop a restore at exactly that point.
     */
    var beforeCopy: () -> Unit = {}

    private var folders = listOf(RestoredFolderWrite(archiveRef = "local_folder", name = "Synthetic local folder", isPinned = true))
    private var documents = listOf(
        localDocument(fileName = "Synthetic local A.pdf", storageKey = "dpdf-local-a", folderRef = "local_folder"),
        localDocument(fileName = "Synthetic local B.pdf", storageKey = "dpdf-local-b", folderRef = null)
    )
    private var reminders = listOf(
        RestoredReminderWrite(
            documentRef = "dpdf-local-b", title = "Synthetic local renewal", dueDate = "2027-01-10", reminderTime = null,
            reminderOption = DocumentReminderOption.THREE_DAYS, source = DocumentReminderSource.MANUAL,
            createdAt = 1_000L, updatedAt = 1_000L
        )
    )
    private var learning = listOf(
        RestoredLearningWrite(
            correctionRules = listOf(RestoredCorrectionRuleWrite("INVOICE", "SYNTHETIC LOCAL", "__NONE__", "FOLDER", "local_folder", 2, 0, 1_000L, 2_000L)),
            correctionPreferences = emptyList(),
            folderPreferences = listOf(RestoredFolderPreferenceWrite("finance", "local_folder", 4, 2_000L))
        )
    )

    init {
        File(storage, "dpdf-local-a").writeBytes(byteArrayOf(5, 5, 5))
        File(storage, "dpdf-local-b").writeBytes(byteArrayOf(6, 6))
    }

    /** What a refused restore must not change; [FakeArtifactCommitStore.retired] is left out on purpose. */
    data class State(
        val folders: List<RestoredFolderWrite>,
        val documents: List<RestoredDocumentWrite>,
        val reminders: List<RestoredReminderWrite>,
        val learning: List<RestoredLearningWrite>,
        val files: Map<String, List<Byte>>,
        val savedSignature: List<Byte>?,
        val signatureCalls: List<String>,
        val openIntents: List<String>
    )

    fun state(): State = State(
        folders = folders,
        documents = documents,
        reminders = reminders,
        learning = learning,
        files = storage.listFiles().orEmpty().sortedBy { it.name }.associate { it.name to it.readBytes().toList() },
        savedSignature = signatures.saved?.toList(),
        signatureCalls = signatures.log.toList(),
        openIntents = commitStore.openIntents()
    )

    /** Plaintext the restore produced and did not clean up: staged entries or generated thumbnails. */
    fun residue(): List<String> =
        stagingDir.listFiles().orEmpty().map { "staging/${it.name}" } + thumbnails.listFiles().orEmpty().map { "thumbnail/${it.name}" }

    override suspend fun saveRestoredWorkspaceAtomically(
        folders: List<RestoredFolderWrite>,
        documents: List<RestoredDocumentWrite>,
        reminders: List<RestoredReminderWrite>,
        learning: RestoredLearningWrite
    ): RestoredWorkspaceIds {
        this.folders = this.folders + folders
        this.documents = this.documents + documents
        this.reminders = this.reminders + reminders
        this.learning = this.learning + learning
        return RestoredWorkspaceIds(
            documentIdsByArchiveRef = documents.mapIndexed { index, write -> requireNotNull(write.archiveRef) to 100L + index }.toMap(),
            reminders = emptyList()
        )
    }

    /** The production restore of [source], read through a mocked content resolver as a stream. */
    suspend fun restore(source: InputStream, password: String = PASSWORD): EncryptedRestoreResult {
        val resolver = mock<ContentResolver>()
        whenever(resolver.query(any(), any(), anyOrNull(), anyOrNull(), anyOrNull())).thenReturn(null)
        whenever(resolver.openInputStream(any())).thenReturn(source)
        val context = mock<Context> {
            on { cacheDir } doReturn this@PopulatedLibrary.cacheDir
            on { contentResolver } doReturn resolver
        }
        return RunEncryptedRestoreUseCase(context, commit(), BdbakSavedSignatureAccess(signatures, FakeSignatureDecoder()), RestoreStagingRuns(PrivacyLogger()), dispatchers = backupDispatchers)(
            OperationalUri.from(mock<Uri>()),
            WipeablePassword.from(password.toCharArray())
        )
    }

    private fun commit(): CommitBdbakRestoreUseCase {
        val dispatchers = dispatchers()
        return CommitBdbakRestoreUseCase(
            documentsRepository = documentsRepository,
            restoredWorkspaceRepository = this,
            documentStore = store,
            committer = DocumentArtifactCommitter(
                store = commitStore,
                recovery = ArtifactCommitJournalRecovery(journal = commitStore, documentStore = store, dispatchers = dispatchers, clock = SystemDefaultZoneClock),
                documentStore = store,
                dispatchers = dispatchers
            ),
            followUps = RestoreFollowUpScheduler(
                enqueueDocumentOcr = EnqueueDocumentOcrUseCase(
                    documentOcrState = documentsRepository,
                    documentQueries = documentsRepository,
                    ocrScheduler = object : OcrScheduler {
                        override fun enqueue(documentId: Long) = Unit
                        override fun cancel(documentId: Long) = Unit
                    }
                ),
                reminderScheduler = object : ReminderScheduler {
                    override fun schedule(reminder: DocumentReminder) = Unit
                    override fun cancel(reminderId: String) = Unit
                },
                enqueueAutoBackupCatchUp = EnqueueAutoBackupCatchUpUseCase(documentsRepository, object : AutoBackupScheduler {
                    override fun enqueueNewPdf(documentId: Long) = Unit
                }),
                settingsRepository = mock<SettingsRepository>().also {
                    whenever(it.backupSettingsFlow).thenReturn(flowOf(BackupSettings()))
                },
                privacyLogger = PrivacyLogger(),
                clock = SystemDefaultZoneClock
            ),
            writePayload = { _, _, _ -> error("the fixture archive holds no edited document") },
            dispatchers = backupDispatchers
        )
    }

    /** The names the restore avoids; the rows themselves live in [documents]. */
    private val documentsRepository: PopulatedLibraryFixtureDocumentRoles = mock<PopulatedLibraryFixtureDocumentRoles>().also { repository ->
        whenever(repository.getDocuments()).doAnswer {
            flowOf(documents.mapIndexed { index, write ->
                DocumentItem(id = index + 1L, fileName = write.fileName, thumbnailUri = null, createdAt = write.createdAt, pageCount = write.pageCount)
            })
        }
    }

    private val store: SecureDocumentStore = mock<SecureDocumentStore>().also { store ->
        whenever(store.validatePdf(any())).doAnswer { call ->
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = File(call.getArgument<String>(0)).length())
        }
        whenever(store.generateThumbnail(any())).doAnswer { call ->
            File(thumbnails, "thumb-${File(call.getArgument<String>(0)).name}.jpg").also { it.writeBytes(byteArrayOf(7)) }.path
        }
        whenever(store.copyArtifactToStorageKey(any(), any(), any())).doAnswer { call ->
            beforeCopy()
            File(call.getArgument<String>(0)).copyTo(File(storage, call.getArgument<String>(1)), overwrite = true)
            SecureArtifactCopyResult.Created
        }
        whenever(store.artifactPath(any(), any())).doAnswer { call -> File(storage, call.getArgument<String>(0)).path }
        whenever(store.deleteArtifact(any())).doAnswer { call ->
            val file = File(call.getArgument<String>(0))
            file.delete()
            !file.exists()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun dispatchers(): CoroutineDispatchers {
        val dispatcher = UnconfinedTestDispatcher()
        return CoroutineDispatchers(main = dispatcher, io = dispatcher, default = dispatcher)
    }

    companion object {
        const val PASSWORD = "populated-library-password"
        const val STAGING_DIR = "BdbakRestoreStaging"
        const val DOCUMENT_A = "dpdf:00000000-0000-4000-8000-000000000081"
        const val DOCUMENT_B = "dpdf:00000000-0000-4000-8000-000000000082"
        val LOCAL_SIGNATURE = testPng(width = 2, height = 2)

        /**
         * A complete v4 archive for this library: a folder, two documents, a reminder, learning and
         * an archived saved signature. [workspace] replaces the payload for cases a well-formed one
         * cannot express.
         */
        fun archive(workspace: ByteArray = BdbakWorkspacePayloadCodec.encode(archivedPayload())): ByteArray =
            writeArchive(listOf(Triple(BDBAK_WORKSPACE_ENTRY_REF, BDBAK_WORKSPACE_ENTRY_KIND, workspace)) + archivedPdfs())

        fun archivedPayload() = BdbakWorkspacePayload(
            folders = listOf(BdbakWorkspaceFolder("folder_0", "Synthetic archived folder", true, 1L)),
            documents = listOf(
                BdbakWorkspaceDocument(DOCUMENT_A, "Synthetic archived A.pdf", 1L, 1, 3L, "folder_0", true, origin = SCANNED_ORIGIN),
                BdbakWorkspaceDocument(DOCUMENT_B, "Synthetic archived B.pdf", 1L, 1, 2L, null, false, origin = SCANNED_ORIGIN)
            ),
            reminders = listOf(
                BdbakWorkspaceReminder(DOCUMENT_B, "Synthetic archived renewal", "2027-02-20", null, "THREE_DAYS", "OCR_SUGGESTED", 1L, 1L)
            ),
            learning = BdbakWorkspaceLearning(
                correctionRules = listOf(BdbakLearningRule("INVOICE", "SYNTHETIC ARCHIVED", "__NONE__", "FOLDER", "folder_0", 3, 1, 1L, 2L)),
                correctionPreferences = listOf(BdbakLearningCorrectionPreference("INVOICE", "SYNTHETIC ARCHIVED", "__NONE__", "folder_0", 2, 1L, 2L)),
                folderPreferences = listOf(BdbakLearningFolderPreference("finance", "folder_0", 5, 2L))
            ),
            savedSignature = BdbakSavedSignaturePng(testPng(width = 8, height = 3))
        )

        fun archivedPdfs() = listOf(
            Triple(DOCUMENT_A, BDBAK_DOCUMENT_PDF_KIND, byteArrayOf(1, 1, 1)),
            Triple(DOCUMENT_B, BDBAK_DOCUMENT_PDF_KIND, byteArrayOf(2, 2))
        )

        fun writeArchive(entries: List<Triple<String, String, ByteArray>>): ByteArray {
            val output = ByteArrayOutputStream()
            val written = runBlocking {
                BdbakStreamingArchiveWriter().write(
                    output = output,
                    password = WipeablePassword.from(PASSWORD.toCharArray()),
                    appVersion = "1.0.0",
                    createdAt = 1L,
                    plan = entries.map { (ref, kind, bytes) -> BdbakEntryPlan(ref, kind, bytes.size.toLong(), 1L) },
                    kdfParams = BdbakKdfParams(version = 1, iterations = BdbakFormatLimits.MIN_KDF_ITERATIONS, saltBytes = 16),
                    readPlaintext = { plan -> entries.single { it.first == plan.ref }.third.copyOf() }
                )
            }
            check(written is BdbakStreamWriteResult.Success)
            return output.toByteArray()
        }

        private fun localDocument(fileName: String, storageKey: String, folderRef: String?) = RestoredDocumentWrite(
            archiveRef = storageKey,
            fileName = fileName,
            fileRef = storageKey,
            thumbnailRef = null,
            pageCount = 1,
            nameSource = DocumentNameSource.USER,
            requiresSignature = false,
            sourceType = SOURCE_TYPE_SCAN,
            manualType = null,
            folderRef = folderRef,
            createdAt = 500L
        )
    }
}

/** The document roles the subject under test is built from, behind one mock. */
private interface PopulatedLibraryFixtureDocumentRoles : DocumentOcrState, DocumentQueries
