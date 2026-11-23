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
import com.rafaelpaula.beamdocs.backup.data.BdbakSavedSignatureAccess
import com.rafaelpaula.beamdocs.backup.data.RestoreStagingRuns
import com.rafaelpaula.beamdocs.backup.data.BdbakSavedSignaturePng
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamWriteResult
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamingArchiveWriter
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceDocument
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayload
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayloadCodec
import com.rafaelpaula.beamdocs.backup.data.FakeSavedSignatureRepository
import com.rafaelpaula.beamdocs.backup.data.FakeSignatureDecoder
import com.rafaelpaula.beamdocs.backup.data.RestoreFollowUpScheduler
import com.rafaelpaula.beamdocs.backup.data.SCANNED_ORIGIN
import com.rafaelpaula.beamdocs.backup.data.testPng
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreSignatureOutcome
import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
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
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentArtifactCommitter
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentOcrState
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredFolderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredLearningWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredReminderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceIds
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceRepository
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.Base64

/** The production dispatchers the backup classes hard-coded before B2, so these tests keep their threading. */
private val backupDispatchers = CoroutineDispatchers(main = Dispatchers.Unconfined, io = Dispatchers.IO, default = Dispatchers.Default)

/**
 * DQ10 group C (BK2c) on restore, through [RunEncryptedRestoreUseCase] with the real stager,
 * planner and commit: validated before anything is reserved, written only after the commit, a
 * local signature always wins, and no plaintext workspace stays in the staging directory.
 */
class SavedSignatureRestoreTest {
    private val root = Files.createTempDirectory("bdbak-signature-restore").toFile()
    private val storage = File(root, "storage").also(File::mkdirs)
    private val cacheDir = File(root, "cache").also(File::mkdirs)
    private val stagingDir = File(cacheDir, "BdbakRestoreStaging")
    private val events = mutableListOf<String>()
    private val workspace = RecordingWorkspaceRepository(events)
    private val resolver = mock<ContentResolver>()
    private val png = testPng(width = 8, height = 3)

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun anArchivedSignatureIsRestoredAfterTheCommitWhenTheDeviceHasNone() = runTest {
        val signatures = FakeSavedSignatureRepository(events = events)

        val result = restore(archive(savedSignature = png), signatures)

        assertEquals(EncryptedRestoreResult(1, 0, null, EncryptedRestoreSignatureOutcome.RESTORED), result)
        assertArrayEquals(png, signatures.saved)
        assertEquals("the signature is written only after the committed workspace", listOf("workspace", "restore"), events)
        assertStagingEmpty()
    }

    @Test
    fun aLocalSignatureIsKeptAndTheArchivedOneIgnored() = runTest {
        val local = testPng(width = 2, height = 2)
        val signatures = FakeSavedSignatureRepository(saved = local.copyOf(), events = events)

        val result = restore(archive(savedSignature = png), signatures)

        assertEquals(EncryptedRestoreSignatureOutcome.KEPT_LOCAL, result.savedSignature)
        assertEquals(1, result.restored)
        assertArrayEquals(local, signatures.saved)
    }

    @Test
    fun aLegacyPlaintextSignatureCountsAsLocal() = runTest {
        val signatures = FakeSavedSignatureRepository(legacyPlaintext = true, events = events)

        val result = restore(archive(savedSignature = png), signatures)

        assertEquals(EncryptedRestoreSignatureOutcome.KEPT_LOCAL, result.savedSignature)
        assertNull(signatures.saved)
    }

    @Test
    fun aValidSignatureWhoseWriteFailsAfterTheCommitIsFailedAndKeepsTheRestoredDocuments() = runTest {
        val signatures = FakeSavedSignatureRepository(writeFails = true, events = events)

        val result = restore(archive(savedSignature = png), signatures)

        assertEquals(EncryptedRestoreResult(1, 0, null, EncryptedRestoreSignatureOutcome.FAILED), result)
        assertEquals(1, workspace.documents.size)
        assertStagingEmpty()
    }

    @Test
    fun anArchiveWithoutTheFieldRestoresWithoutTouchingTheSignature() = runTest {
        val signatures = FakeSavedSignatureRepository(events = events)

        val result = restore(archive(savedSignature = null), signatures)

        assertEquals(EncryptedRestoreResult(1, 0, null, EncryptedRestoreSignatureOutcome.NOT_IN_ARCHIVE), result)
        assertEquals(listOf("workspace"), events)
    }

    /** A damaged image behind a valid header is refused before anything is reserved, local signature or not. */
    @Test
    fun aSignatureThatDoesNotDecodeRefusesTheWholeArchiveBeforeTheCommit() = runTest {
        val damaged = testPng(width = 8, height = 3, damageBody = true)
        listOf(null, testPng(width = 2, height = 2)).forEach { local ->
            events.clear()
            val signatures = FakeSavedSignatureRepository(saved = local?.copyOf(), events = events)
            val decoder = FakeSignatureDecoder(broken = setOf(BdbakSavedSignaturePng(damaged.copyOf())))

            val result = restore(archive(savedSignature = damaged), signatures, decoder)

            assertEquals(EncryptedRestoreResult(0, 1, EncryptedRestoreError.INVALID_ARCHIVE), result)
            assertEquals(1, decoder.calls)
            assertEquals("nothing is committed and the signature is never written", emptyList<String>(), events)
            assertTrue(workspace.documents.isEmpty())
            assertEquals(local?.toList(), signatures.saved?.toList())
            assertEquals(0, commitStore.reserveCalls)
            assertStagingEmpty()
        }
    }

    @Test
    fun aMalformedFieldIsAnInvalidArchiveBeforeTheDecoderIsAsked() = runTest {
        listOf(
            "\"not base64 !\"",
            "42",
            "\"${Base64.getEncoder().encodeToString("not a png".toByteArray())}\"",
            "\"${Base64.getEncoder().encodeToString(ByteArray(BdbakFormatLimits.MAX_SAVED_SIGNATURE_BYTES + 1))}\""
        ).forEach { field ->
            events.clear()
            val decoder = FakeSignatureDecoder()

            val result = restore(archive(rawSignatureField = field), FakeSavedSignatureRepository(events = events), decoder)

            assertEquals(field.take(20), EncryptedRestoreError.INVALID_ARCHIVE, result.error)
            assertEquals(0, result.restored)
            assertEquals(0, decoder.calls)
            assertTrue(events.isEmpty())
        }
    }

    @Test
    fun aFailedCommitLeavesTheSignatureUntouched() = runTest {
        workspace.fail = true
        val signatures = FakeSavedSignatureRepository(events = events)

        val result = restore(archive(savedSignature = png), signatures)

        assertEquals(EncryptedRestoreError.COMMIT_FAILED, result.error)
        assertEquals(EncryptedRestoreSignatureOutcome.NOT_IN_ARCHIVE, result.savedSignature)
        assertNull(signatures.saved)
        assertFalse(events.contains("restore"))
        assertStagingEmpty()
    }

    private fun assertStagingEmpty() {
        assertFalse("no plaintext stays in the staging directory", stagingDir.exists() && stagingDir.listFiles().orEmpty().isNotEmpty())
    }

    private suspend fun restore(
        archive: ByteArray,
        signatures: FakeSavedSignatureRepository,
        decoder: FakeSignatureDecoder = FakeSignatureDecoder()
    ): EncryptedRestoreResult {
        whenever(resolver.query(any(), any(), anyOrNull(), anyOrNull(), anyOrNull())).thenReturn(null)
        whenever(resolver.openInputStream(any())).thenReturn(ByteArrayInputStream(archive))
        val context = mock<Context> {
            on { cacheDir } doReturn this@SavedSignatureRestoreTest.cacheDir
            on { contentResolver } doReturn resolver
        }
        return RunEncryptedRestoreUseCase(context, commit(), BdbakSavedSignatureAccess(signatures, decoder), RestoreStagingRuns(PrivacyLogger()), dispatchers = backupDispatchers)(
            OperationalUri.from(mock<Uri>()),
            WipeablePassword.from(PASSWORD.toCharArray())
        )
    }

    /** A format v4 archive with one document; the field is written as given, or encoded from [savedSignature]. */
    private fun archive(savedSignature: ByteArray? = null, rawSignatureField: String? = null): ByteArray {
        val payload = BdbakWorkspacePayload(
            documents = listOf(BdbakWorkspaceDocument(DOCUMENT_REF, "Signed.pdf", 1L, 1, PDF.size.toLong(), null, false, origin = SCANNED_ORIGIN)),
            savedSignature = savedSignature?.let { BdbakSavedSignaturePng(it.copyOf()) }
        )
        var workspaceBytes = BdbakWorkspacePayloadCodec.encode(payload)
        if (rawSignatureField != null) {
            val json = workspaceBytes.decodeToString()
            workspaceBytes = (json.dropLast(1) + ",\"savedSignature\":$rawSignatureField}").toByteArray()
        }
        val entries = linkedMapOf(
            BDBAK_WORKSPACE_ENTRY_REF to (BDBAK_WORKSPACE_ENTRY_KIND to workspaceBytes),
            DOCUMENT_REF to (BDBAK_DOCUMENT_PDF_KIND to PDF)
        )
        val output = ByteArrayOutputStream()
        val written = runBlocking {
            BdbakStreamingArchiveWriter().write(
                output = output,
                password = WipeablePassword.from(PASSWORD.toCharArray()),
                appVersion = "1.0.0",
                createdAt = 1L,
                plan = entries.map { (ref, entry) -> BdbakEntryPlan(ref, entry.first, entry.second.size.toLong(), 1L) },
                kdfParams = BdbakKdfParams(version = 1, iterations = BdbakFormatLimits.MIN_KDF_ITERATIONS, saltBytes = 16),
                readPlaintext = { plan -> entries[plan.ref]?.second?.copyOf() }
            )
        }
        check(written is BdbakStreamWriteResult.Success)
        return output.toByteArray()
    }

    private val commitStore = FakeArtifactCommitStore()

    private fun commit(): CommitBdbakRestoreUseCase =
        CommitBdbakRestoreUseCase(
            documentsRepository = documents,
            restoredWorkspaceRepository = workspace,
            documentStore = store,
            committer = DocumentArtifactCommitter(
                store = commitStore,
                recovery = ArtifactCommitJournalRecovery(journal = commitStore, documentStore = store, dispatchers = dispatchers(), clock = SystemDefaultZoneClock),
                documentStore = store,
                dispatchers = dispatchers()
            ),
            followUps = RestoreFollowUpScheduler(
                enqueueDocumentOcr = EnqueueDocumentOcrUseCase(
                    documentOcrState = documents,
                    documentQueries = documents,
                    ocrScheduler = object : OcrScheduler {
                        override fun enqueue(documentId: Long) = Unit
                        override fun cancel(documentId: Long) = Unit
                    }
                ),
                reminderScheduler = object : ReminderScheduler {
                    override fun schedule(reminder: DocumentReminder) = Unit
                    override fun cancel(reminderId: String) = Unit
                },
                enqueueAutoBackupCatchUp = EnqueueAutoBackupCatchUpUseCase(documents, object : AutoBackupScheduler {
                    override fun enqueueNewPdf(documentId: Long) = Unit
                }),
                settingsRepository = mock<SettingsRepository>().also {
                    whenever(it.backupSettingsFlow).thenReturn(flowOf(BackupSettings()))
                },
                privacyLogger = PrivacyLogger(),
                clock = SystemDefaultZoneClock
            ),
            writePayload = { _, _, _ -> true },
            dispatchers = backupDispatchers
        )

    private val documents: SavedSignatureRestoreDocumentRoles = mock<SavedSignatureRestoreDocumentRoles>().also {
        whenever(it.getDocuments()).thenReturn(flowOf(emptyList()))
    }

    private val store: SecureDocumentStore = mock<SecureDocumentStore>().also { store ->
        whenever(store.validatePdf(any())).doAnswer { call ->
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = File(call.getArgument<String>(0)).length())
        }
        whenever(store.generateThumbnail(any())).thenReturn(null)
        whenever(store.copyArtifactToStorageKey(any(), any(), any())).doAnswer { call ->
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

    private class RecordingWorkspaceRepository(private val events: MutableList<String>) : RestoredWorkspaceRepository {
        var documents: List<RestoredDocumentWrite> = emptyList()
        var fail = false

        override suspend fun saveRestoredWorkspaceAtomically(
            folders: List<RestoredFolderWrite>,
            documents: List<RestoredDocumentWrite>,
            reminders: List<RestoredReminderWrite>,
            learning: RestoredLearningWrite
        ): RestoredWorkspaceIds {
            if (fail) error("transaction failed")
            events += "workspace"
            this.documents = documents
            return RestoredWorkspaceIds(
                documentIdsByArchiveRef = documents.mapIndexed { index, write -> requireNotNull(write.archiveRef) to 100L + index }.toMap(),
                reminders = emptyList()
            )
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun dispatchers(): CoroutineDispatchers {
        val dispatcher = UnconfinedTestDispatcher()
        return CoroutineDispatchers(main = dispatcher, io = dispatcher, default = dispatcher)
    }

    private companion object {
        const val PASSWORD = "signature-password"
        const val DOCUMENT_REF = "dpdf:00000000-0000-4000-8000-000000000001"
        val PDF = "%PDF-1.4 /Type /Page".toByteArray()
    }
}

/** The document roles the subject under test is built from, behind one mock. */
private interface SavedSignatureRestoreDocumentRoles : DocumentOcrState, DocumentQueries
