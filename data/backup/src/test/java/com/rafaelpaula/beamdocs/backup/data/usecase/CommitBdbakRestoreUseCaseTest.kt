package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import com.rafaelpaula.beamdocs.backup.data.BDBAK_WORKSPACE_ENTRY_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_WORKSPACE_ENTRY_REF
import com.rafaelpaula.beamdocs.backup.data.BdbakHeader
import com.rafaelpaula.beamdocs.backup.data.invoke
import com.rafaelpaula.beamdocs.backup.data.stagedArchive
import com.rafaelpaula.beamdocs.backup.data.BdbakKdfParams
import com.rafaelpaula.beamdocs.backup.data.BdbakManifest
import com.rafaelpaula.beamdocs.backup.data.BdbakManifestEntry
import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStageResult
import com.rafaelpaula.beamdocs.backup.data.BdbakStagedRestoreEntry
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamWriteResult
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceDocument
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceFolder
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayload
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayloadCodec
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayloadBuilder
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamingArchiveWriter
import com.rafaelpaula.beamdocs.backup.data.BdbakEntryPlan
import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStager
import com.rafaelpaula.beamdocs.backup.domain.BackupWorkspaceSnapshot
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceReminder
import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.backup.data.RestoreFollowUpScheduler
import com.rafaelpaula.beamdocs.backup.domain.EnqueueAutoBackupCatchUpUseCase
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfValidationError
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.PersistedSafPermissionToken
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentArtifactCommitter
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrArtifactWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredFolderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredLearningWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredReminderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceIds
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import kotlinx.coroutines.flow.map

class CommitBdbakRestoreUseCaseTest {
    private val tempDir = Files.createTempDirectory("beamdocs-bdbak-restore").toFile()
    private val stagingDir = Files.createTempDirectory("beamdocs-bdbak-staging").toFile()
    private val commitStore = FakeArtifactCommitStore()

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
        stagingDir.deleteRecursively()
    }

    @Test
    fun invoke_commitsStagedEntriesAsNewRestoreDocumentsAndQueuesOcr() = runTest {
        val repository = FakeDocumentsRepository(
            existingDocuments = listOf(existingDocument("Restored doc_7_pdf.pdf"))
        )
        val store = FakeSecureDocumentStore(tempDir)
        val scheduler = FakeOcrScheduler()
        val staged = stagedRestore(
            stagedEntry("doc_7_pdf", byteArrayOf(1, 2, 3)),
            stagedEntry("doc_8_pdf", byteArrayOf(4, 5, 6))
        )

        val result = restoreUseCase(repository, store, scheduler)(staged)

        assertEquals(BdbakRestoreCommitResult(restored = 2, failed = 0), result)
        assertEquals(
            listOf("Restored doc_7_pdf (1).pdf", "Restored doc_8_pdf.pdf"),
            repository.savedDocuments.map { it.fileName }
        )
        assertTrue(
            repository.savedDocuments.all { document ->
                document.pageCount == 1 &&
                    document.sourceType == SOURCE_TYPE_RESTORE &&
                    !document.isPending
            }
        )
        val writtenColumns = repository.savedDocuments.flatMap { document ->
            listOfNotNull(document.fileUri, document.thumbnailUri)
        }
        assertEquals(4, writtenColumns.size)
        assertTrue(
            "every restored row must own an encoded ref, never a path",
            writtenColumns.all { ArtifactRefCodec.looksLikeRef(it) }
        )
        assertEquals(
            "each entry is minted its own fresh refs",
            writtenColumns.size,
            writtenColumns.toSet().size
        )
        assertEquals(4, store.storedArtifacts().size)
        assertEquals(emptyList<String>(), commitStore.openIntents())
        assertEquals(listOf(100L, 101L), scheduler.enqueuedIds)
        assertTrue(staged.entries.none { entry -> entry.plainFile.exists() })
    }

    @Test
    fun archiveWrittenBeforeAndAfterRefFirstRestoresWithFreshOwnedRefs() = runTest {
        val archiveRefs = listOf(
            "document_7_pdf", // legacy archive-local locator
            "dpdf:11111111-1111-4111-8111-111111111111" // ref-first archive
        )
        archiveRefs.forEachIndexed { index, archiveRef ->
            val document = DocumentItem(
                id = 7L, fileName = "Invoice.pdf", fileUri = "ignored", thumbnailUri = null,
                createdAt = 1000L, pageCount = 1
            )
            val payload = BdbakWorkspacePayloadBuilder.build(
                BackupWorkspaceSnapshot(documents = listOf(document), folders = emptyList(), reminders = emptyList()),
                folderRefById = emptyMap(),
                documentRefById = mapOf(document.id to archiveRef)
            )
            val workspace = BdbakWorkspacePayloadCodec.encode(payload)
            val pdf = byteArrayOf(1, 2, 3)
            val archive = ByteArrayOutputStream()
            val written = BdbakStreamingArchiveWriter().write(
                output = archive,
                password = WipeablePassword.from("test-password".toCharArray()),
                appVersion = "1.0.0", createdAt = 1000L,
                plan = listOf(
                    BdbakEntryPlan(BDBAK_WORKSPACE_ENTRY_REF, BDBAK_WORKSPACE_ENTRY_KIND, workspace.size.toLong(), 1000L),
                    BdbakEntryPlan(archiveRef, "document_pdf", pdf.size.toLong(), 1000L)
                ),
                readPlaintext = { entry -> if (entry.ref == archiveRef) pdf.copyOf() else workspace.copyOf() }
            )
            assertTrue("archive must be valid for $archiveRef", written is BdbakStreamWriteResult.Success)
            val stage = BdbakRestoreStager(File(stagingDir, "bridge-$index").also(File::mkdirs))
                .stage(ByteArrayInputStream(archive.toByteArray()), WipeablePassword.from("test-password".toCharArray()))
                as BdbakRestoreStageResult.Success
            val repository = FakeDocumentsRepository()
            val store = FakeSecureDocumentStore(File(tempDir, "bridge-store-$index").also(File::mkdirs))
            val result = restoreUseCase(repository, store, FakeOcrScheduler())(stage)
            assertEquals(BdbakRestoreCommitResult(restored = 1, failed = 0), result)
            val restored = repository.savedDocuments.single()
            assertTrue(ArtifactRefCodec.looksLikeRef(restored.fileUri))
            assertTrue(restored.fileUri != archiveRef)
            assertTrue(restored.thumbnailUri?.let(ArtifactRefCodec::looksLikeRef) == true)
            assertTrue(commitStore.openIntents().isEmpty())
        }
    }

    @Test
    fun invoke_restoresMoreThanFreeCapacityWithoutApplyingDocumentLimit() = runTest {
        val repository = FakeDocumentsRepository()
        val store = FakeSecureDocumentStore(tempDir)
        val scheduler = FakeOcrScheduler()
        val staged = stagedRestore(
            *(1..61).map { index ->
                stagedEntry("restored_$index", byteArrayOf(index.toByte()))
            }.toTypedArray()
        )

        val result = restoreUseCase(repository, store, scheduler)(staged)

        assertEquals(BdbakRestoreCommitResult(restored = 61, failed = 0), result)
        assertEquals(61, repository.savedDocuments.size)
        assertEquals(61, scheduler.enqueuedIds.size)
        assertTrue(repository.savedDocuments.all { document ->
            document.sourceType == SOURCE_TYPE_RESTORE && !document.isPending
        })
    }

    @Test
    fun invoke_abortsAllEntriesWhenAnyPreparedPdfIsInvalid() = runTest {
        val repository = FakeDocumentsRepository()
        // The staged payload is the source now, so validation sees the staging file, not a copy.
        val invalidEntry = stagedEntry("doc_8_pdf", byteArrayOf(4, 5, 6))
        val store = FakeSecureDocumentStore(tempDir).apply {
            invalidFileNames += invalidEntry.plainFile.name
        }
        val scheduler = FakeOcrScheduler()
        val staged = stagedRestore(
            stagedEntry("doc_7_pdf", byteArrayOf(1, 2, 3)),
            invalidEntry
        )

        val result = restoreUseCase(repository, store, scheduler)(staged)

        assertEquals(BdbakRestoreCommitResult(restored = 0, failed = 2), result)
        assertEquals(emptyList<SavedDocument>(), repository.savedDocuments)
        assertEquals(emptyList<Long>(), scheduler.enqueuedIds)
        assertEquals(
            "the thumbnail produced for the valid entry is taken back too",
            emptySet<String>(),
            store.generatedThumbnails()
        )
        assertEquals(
            "nothing was reserved: the abort happens before the commit",
            emptyList<String>(),
            commitStore.retired
        )
        assertEquals(emptySet<String>(), store.storedArtifacts())
        assertTrue(staged.entries.none { entry -> entry.plainFile.exists() })
    }

    @Test
    fun invoke_keepsRefsAlignedWhenOneEntryHasNoThumbnail() = runTest {
        val repository = FakeDocumentsRepository()
        val withoutThumbnail = stagedEntry("doc_7_pdf", byteArrayOf(1, 2, 3))
        val store = FakeSecureDocumentStore(tempDir).apply {
            unthumbnailableFileNames += withoutThumbnail.plainFile.name
        }
        val staged = stagedRestore(withoutThumbnail, stagedEntry("doc_8_pdf", byteArrayOf(4, 5, 6)))

        val result = restoreUseCase(repository, store, FakeOcrScheduler())(staged)

        // The flat ref list holds 3 refs for 2 documents; a mis-grouping would hand the second
        // document the first one's thumbnail ref as its PDF.
        assertEquals(BdbakRestoreCommitResult(restored = 2, failed = 0), result)
        assertEquals(2, repository.savedDocuments.size)
        assertTrue(
            "a document without a thumbnail must not consume the next document's ref",
            repository.savedDocuments.all { document ->
                ArtifactRefCodec.decodeOrNull(document.fileUri, ArtifactKind.DOCUMENT_PDF) != null
            }
        )
        assertEquals(null, repository.savedDocuments.first().thumbnailUri)
        assertTrue(
            ArtifactRefCodec.decodeOrNull(
                repository.savedDocuments[1].thumbnailUri,
                ArtifactKind.DOCUMENT_THUMBNAIL
            ) != null
        )
        assertEquals(3, store.storedArtifacts().size)
        assertEquals(emptyList<String>(), commitStore.openIntents())
    }

    @Test
    fun invoke_restoresAFolderOnlyArchiveWithoutReservingAnything() = runTest {
        val repository = FakeDocumentsRepository()
        val workspaceRepository = FakeRestoredWorkspaceRepository(repository)
        val staged = stagedRestore(
            workspaceEntry(
                BdbakWorkspacePayload(
                    folders = listOf(BdbakWorkspaceFolder("folder_0", "Faktury", true, 10L))
                )
            )
        )

        val result = restoreUseCase(
            repository = repository,
            store = FakeSecureDocumentStore(tempDir),
            scheduler = FakeOcrScheduler(),
            workspaceRepository = workspaceRepository
        )(staged)

        assertEquals(BdbakRestoreCommitResult(restored = 0, failed = 0), result)
        assertEquals("Faktury", workspaceRepository.folders.single().name)
        assertEquals(emptyList<String>(), commitStore.openIntents())
        assertEquals(emptyList<String>(), commitStore.retired)
    }

    @Test
    fun invoke_failsTheWholeArchiveWhenAnArtifactCopyCannotBeMade() = runTest {
        val repository = FakeDocumentsRepository()
        val store = FakeSecureDocumentStore(tempDir).apply {
            copyResult = SecureArtifactCopyResult.Failed
        }
        val scheduler = FakeOcrScheduler()
        val staged = stagedRestore(
            stagedEntry("doc_7_pdf", byteArrayOf(1, 2, 3)),
            stagedEntry("doc_8_pdf", byteArrayOf(4, 5, 6))
        )

        val result = restoreUseCase(repository, store, scheduler)(staged)

        // One intent covers the archive, so a single failed copy takes the whole set back.
        assertEquals(BdbakRestoreCommitResult(restored = 0, failed = 2), result)
        assertEquals(emptyList<SavedDocument>(), repository.savedDocuments)
        assertEquals(4, commitStore.retired.size)
        assertEquals(emptyList<String>(), commitStore.openIntents())
        assertEquals(emptySet<String>(), store.storedArtifacts())
        assertEquals(emptySet<String>(), store.generatedThumbnails())
        assertTrue(staged.entries.none { entry -> entry.plainFile.exists() })
    }

    @Test
    fun invoke_cleansArtifactsWhenRepositorySaveFails() = runTest {
        val repository = FakeDocumentsRepository(failOnSave = true)
        val store = FakeSecureDocumentStore(tempDir)
        val scheduler = FakeOcrScheduler()
        val staged = stagedRestore(stagedEntry("doc_7_pdf", byteArrayOf(1, 2, 3)))

        val result = restoreUseCase(repository, store, scheduler)(staged)

        assertEquals(BdbakRestoreCommitResult(restored = 0, failed = 1), result)
        assertEquals(emptyList<Long>(), scheduler.enqueuedIds)
        assertEquals(
            "both reserved refs are taken back, not just the one copied first",
            2,
            commitStore.retired.size
        )
        assertEquals(emptyList<String>(), commitStore.openIntents())
        assertEquals(emptySet<String>(), store.storedArtifacts())
        assertEquals(emptySet<String>(), store.generatedThumbnails())
        assertTrue(staged.entries.none { entry -> entry.plainFile.exists() })
    }

    @Test
    fun invoke_countsASchedulerCancellationThatIsNotTheRestoresAsAnEnqueueFailure() = runTest {
        // The enqueue cannot suspend, so a CancellationException from it belongs to the scheduler.
        // The .bdbak follow-up has always counted it with every other scheduler failure.
        val repository = FakeDocumentsRepository()
        val store = FakeSecureDocumentStore(tempDir)
        val scheduler = FakeOcrScheduler(enqueueFailure = CancellationException("work request cancelled"))
        val staged = stagedRestore(stagedEntry("doc_7_pdf", byteArrayOf(1, 2, 3)))

        val result = restoreUseCase(repository, store, scheduler)(staged)

        assertEquals(BdbakRestoreCommitResult(restored = 1, failed = 0), result)
    }

    @Test
    fun invoke_keepsCommittedArtifactsWhenOcrEnqueueFailsAfterAtomicSave() = runTest {
        val repository = FakeDocumentsRepository()
        val store = FakeSecureDocumentStore(tempDir)
        val scheduler = FakeOcrScheduler(enqueueFailure = IllegalStateException("enqueue_failed"))
        val staged = stagedRestore(stagedEntry("doc_7_pdf", byteArrayOf(1, 2, 3)))

        val result = restoreUseCase(repository, store, scheduler)(staged)

        assertEquals(BdbakRestoreCommitResult(restored = 1, failed = 0), result)
        assertEquals(listOf("Restored doc_7_pdf.pdf"), repository.savedDocuments.map { it.fileName })
        assertEquals(
            "a failed OCR enqueue must never take a committed artifact with it",
            2,
            store.storedArtifacts().size
        )
        assertEquals(emptyList<String>(), commitStore.openIntents())
        assertEquals(emptyList<String>(), commitStore.retired)
        assertTrue(staged.entries.none { entry -> entry.plainFile.exists() })
    }

    @Test
    fun invoke_neverCommitsTheWorkspacePayloadAsADocument() = runTest {
        val repository = FakeDocumentsRepository()
        val store = FakeSecureDocumentStore(tempDir)
        val scheduler = FakeOcrScheduler()
        val staged = stagedRestore(
            workspaceEntry(),
            stagedEntry("doc_7_pdf", byteArrayOf(1, 2, 3))
        )

        val result = restoreUseCase(repository, store, scheduler)(staged)

        assertEquals(BdbakRestoreCommitResult(restored = 1, failed = 0), result)
        assertEquals(listOf("Restored doc_7_pdf.pdf"), repository.savedDocuments.map { it.fileName })
        assertTrue(staged.entries.none { entry -> entry.plainFile.exists() })
    }

    @Test
    fun invoke_restoresWorkspaceTitleFavoriteAndFolderMetadata() = runTest {
        val repository = FakeDocumentsRepository()
        val workspaceRepository = FakeRestoredWorkspaceRepository(repository)
        val artifactRef = "dpdf:00000000-0000-4000-8000-000000000007"
        val staged = stagedRestore(
            workspaceEntry(
                BdbakWorkspacePayload(
                    folders = listOf(BdbakWorkspaceFolder("folder_0", "Faktury", true, 10L)),
                    documents = listOf(
                        BdbakWorkspaceDocument(
                            ref = artifactRef,
                            title = "Invoice April.pdf",
                            createdAt = 20L,
                            pageCount = 1,
                            fileSizeBytes = 3L,
                            folderRef = "folder_0",
                            isFavorite = true
                        )
                    )
                )
            ),
            stagedEntry(artifactRef, byteArrayOf(1, 2, 3))
        )

        val result = restoreUseCase(
            repository = repository,
            store = FakeSecureDocumentStore(tempDir),
            scheduler = FakeOcrScheduler(),
            workspaceRepository = workspaceRepository
        )(staged)

        assertEquals(BdbakRestoreCommitResult(restored = 1, failed = 0), result)
        assertEquals("Invoice April.pdf", workspaceRepository.documents.single().fileName)
        assertTrue(
            ArtifactRefCodec.looksLikeRef(workspaceRepository.documents.single().fileRef)
        )
        assertEquals(true, workspaceRepository.documents.single().isFavorite)
        assertEquals("folder_0", workspaceRepository.documents.single().folderRef)
        assertEquals("Faktury", workspaceRepository.folders.single().name)
        assertEquals(true, workspaceRepository.folders.single().isPinned)
        assertEquals(20L, workspaceRepository.documents.single().createdAt)
    }

    @Test
    fun invoke_schedulesOnlyNonOverdueRestoredReminders() = runTest {
        val repository = FakeDocumentsRepository()
        val workspaceRepository = FakeRestoredWorkspaceRepository(repository)
        val scheduled = mutableListOf<DocumentReminder>()
        val reminderScheduler = object : ReminderScheduler {
            override fun schedule(reminder: DocumentReminder) { scheduled += reminder }
            override fun cancel(reminderId: String) = Unit
        }
        val today = java.time.LocalDate.now()
        val staged = stagedRestore(
            workspaceEntry(
                BdbakWorkspacePayload(
                    documents = listOf(
                        BdbakWorkspaceDocument("doc_7_pdf", "Invoice.pdf", 20L, 1, 3L, null, false)
                    ),
                    reminders = listOf(
                        BdbakWorkspaceReminder(
                            "doc_7_pdf", "Future", today.plusDays(1).toString(),
                            "18:45", "ONE_DAY", "MANUAL", 1L, 2L
                        ),
                        BdbakWorkspaceReminder(
                            "doc_7_pdf", "Past", today.minusDays(1).toString(),
                            null, "SAME_DAY", "MANUAL", 3L, 4L
                        )
                    )
                )
            ),
            stagedEntry("doc_7_pdf", byteArrayOf(1, 2, 3))
        )

        val result = restoreUseCase(
            repository = repository,
            store = FakeSecureDocumentStore(tempDir),
            scheduler = FakeOcrScheduler(),
            workspaceRepository = workspaceRepository,
            reminderScheduler = reminderScheduler
        )(staged)

        assertEquals(BdbakRestoreCommitResult(restored = 1, failed = 0), result)
        assertEquals(2, workspaceRepository.reminders.size)
        assertEquals(1, scheduled.size)
        assertEquals("Future", scheduled.single().title)
        // The archived local time survives the restore; the reminder without one keeps 09:00.
        assertEquals("18:45", workspaceRepository.reminders.first { it.title == "Future" }.reminderTime)
        assertNull(workspaceRepository.reminders.first { it.title == "Past" }.reminderTime)
    }

    @Test
    fun invoke_scopesAutoBackupCatchUpToRestoredIds() = runTest {
        val repository = FakeDocumentsRepository()
        val autoBackupScheduler = RecordingAutoBackupScheduler()
        val settingsRepository = enabledSettingsRepository()
        val staged = stagedRestore(stagedEntry("doc_7_pdf", byteArrayOf(1, 2, 3)))

        restoreUseCase(
            repository = repository,
            store = FakeSecureDocumentStore(tempDir),
            scheduler = FakeOcrScheduler(),
            settingsRepository = settingsRepository,
            autoBackupScheduler = autoBackupScheduler
        )(staged)

        assertEquals(listOf(100L), autoBackupScheduler.enqueuedIds)
    }

    @Test
    fun namePolicy_sanitizesRefsAndUsesSafeFallback() {
        val name = BdbakRestoreCommitNamePolicy.uniqueRestoredName(
            entry = stagedEntry("../", byteArrayOf(1)),
            existingNames = emptySet()
        )

        assertEquals("Restored document.pdf", name)
    }

    /** An archive written before v3: every non-workspace entry is a PDF, its workspace is optional. */
    private fun stagedRestore(vararg entries: BdbakStagedRestoreEntry): BdbakRestoreStageResult.Success =
        stagedArchive(
            header = BdbakHeader(
                formatVersion = 2,
                kdfAlgorithm = "PBKDF2_HMAC_SHA256",
                kdfParams = BdbakKdfParams(version = 1, iterations = 120_000, saltBytes = 16),
                saltBase64 = "c2FsdA==",
                archiveNonceBase64 = "bm9uY2U="
            ),
            manifest = BdbakManifest(
                appVersion = "1.0.0",
                createdAt = 1000L,
                entries = entries.map { it.manifestEntry }
            ),
            entries = entries.toList()
        )

    private fun workspaceEntry(): BdbakStagedRestoreEntry =
        workspaceEntry(BdbakWorkspacePayload())

    /** [stagedRestore] is a v2 archive, and a v2 writer wrote workspace payload v1. */
    private fun workspaceEntry(payload: BdbakWorkspacePayload): BdbakStagedRestoreEntry {
        val bytes = BdbakWorkspacePayloadCodec.encode(payload.copy(version = 1))
        return BdbakStagedRestoreEntry(
            manifestEntry = BdbakManifestEntry(
                ref = BDBAK_WORKSPACE_ENTRY_REF,
                kind = BDBAK_WORKSPACE_ENTRY_KIND,
                byteSize = bytes.size.toLong(),
                createdAt = 1000L
            ),
            plainFile = File(stagingDir, "entry_workspace.json").also { file ->
                file.parentFile?.mkdirs()
                file.writeBytes(bytes)
            }
        )
    }

    private fun legacyWorkspaceEntry(): BdbakStagedRestoreEntry =
        BdbakStagedRestoreEntry(
            manifestEntry = BdbakManifestEntry(
                ref = BDBAK_WORKSPACE_ENTRY_REF,
                kind = BDBAK_WORKSPACE_ENTRY_KIND,
                byteSize = 2L,
                createdAt = 1000L
            ),
            plainFile = File(stagingDir, "entry_workspace.json").also { file ->
                file.parentFile?.mkdirs()
                file.writeBytes("{}".toByteArray())
            }
        )

    private fun stagedEntry(ref: String, bytes: ByteArray): BdbakStagedRestoreEntry =
        BdbakStagedRestoreEntry(
            manifestEntry = BdbakManifestEntry(
                ref = ref,
                kind = "document_pdf",
                byteSize = bytes.size.toLong(),
                createdAt = 1000L
            ),
            plainFile = File(stagingDir, "entry_${ref.hashCode()}.pdf").also { file ->
                file.parentFile?.mkdirs()
                file.writeBytes(bytes)
            }
        )

    private fun restoreUseCase(
        repository: DocumentsRepository,
        store: SecureDocumentStore,
        scheduler: OcrScheduler,
        workspaceRepository: RestoredWorkspaceRepository = FakeRestoredWorkspaceRepository(repository),
        reminderScheduler: ReminderScheduler = NoOpReminderScheduler,
        settingsRepository: SettingsRepository = disabledSettingsRepository(),
        autoBackupScheduler: AutoBackupScheduler = NoOpAutoBackupScheduler,
        commitStore: FakeArtifactCommitStore = this.commitStore
    ): CommitBdbakRestoreUseCase =
        CommitBdbakRestoreUseCase(
            documentsRepository = repository,
            restoredWorkspaceRepository = workspaceRepository,
            documentStore = store,
            committer = DocumentArtifactCommitter(
                store = commitStore,
                recovery = ArtifactCommitJournalRecovery(
                    journal = commitStore,
                    documentStore = store,
                    dispatchers = testDispatchers()
                ),
                documentStore = store,
                dispatchers = testDispatchers()
            ),
            followUps = RestoreFollowUpScheduler(
                enqueueDocumentOcr = EnqueueDocumentOcrUseCase(repository, repository, scheduler),
                reminderScheduler = reminderScheduler,
                enqueueAutoBackupCatchUp = EnqueueAutoBackupCatchUpUseCase(
                    documentsRepository = repository,
                    autoBackupScheduler = autoBackupScheduler
                ),
                settingsRepository = settingsRepository,
                privacyLogger = PrivacyLogger()
            ),
            writePayload = { _, _, _ -> error("Archives in this test carry no editable revision.") }
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun testDispatchers(): CoroutineDispatchers {
        val dispatcher = UnconfinedTestDispatcher()
        return CoroutineDispatchers(main = dispatcher, io = dispatcher, default = dispatcher)
    }

    private fun disabledSettingsRepository(): SettingsRepository = mock<SettingsRepository>().also { repository ->
        whenever(repository.backupSettingsFlow).thenReturn(flowOf(BackupSettings()))
    }

    private fun enabledSettingsRepository(): SettingsRepository = mock<SettingsRepository>().also { repository ->
        whenever(repository.backupSettingsFlow).thenReturn(
            flowOf(
                BackupSettings(
                    treeUri = PersistedSafPermissionToken.fromRawToken("content://backup"),
                    autoBackupEnabled = true,
                    folderAccessState = BackupFolderAccessState.AVAILABLE
                )
            )
        )
    }

    private fun existingDocument(fileName: String): DocumentItem =
        DocumentItem(
            id = 1L,
            fileName = fileName,
            fileUri = "secure/existing.bdpdf",
            thumbnailUri = null,
            createdAt = 1000L,
            pageCount = 1
        )

    private class FakeDocumentsRepository(
        private val existingDocuments: List<DocumentItem> = emptyList(),
        private val failOnSave: Boolean = false
    ) : DocumentsRepository {
        val savedDocuments = mutableListOf<SavedDocument>()
        private var nextId = 100L

        override fun getDocuments(): Flow<List<DocumentItem>> = flowOf(existingDocuments)
        override suspend fun getDocument(id: Long): DocumentItem? = null
        override fun getDocumentFlow(id: Long, resolveReadableThumbnail: Boolean): Flow<DocumentItem?> = flowOf(null)
        override suspend fun getReadyOcrLayoutJson(id: Long): String? = null

        override suspend fun saveDocument(
            fileName: String,
            fileUri: String,
            thumbnailUri: String?,
            pageCount: Int,
            fileSizeBytes: Long?,
            requiresSignature: Boolean,
            sourceType: String,
            isPending: Boolean
        ): Long {
            if (failOnSave) error("save_failed")
            savedDocuments += SavedDocument(
                fileName = fileName,
                fileUri = fileUri,
                thumbnailUri = thumbnailUri,
                pageCount = pageCount,
                sourceType = sourceType,
                isPending = isPending
            )
            return nextId++
        }

        override suspend fun saveRestoredDocumentsAtomically(documents: List<RestoredDocumentWrite>): List<Long> {
            if (failOnSave) error("save_failed")
            val ids = documents.map { nextId++ }
            documents.forEach { document ->
                savedDocuments += SavedDocument(
                    fileName = document.fileName,
                    fileUri = document.fileRef,
                    thumbnailUri = document.thumbnailRef,
                    pageCount = document.pageCount,
                    sourceType = document.sourceType,
                    isPending = document.isPending
                )
            }
            return ids
        }

        override suspend fun renameDocument(id: Long, newName: String): Unit = unsupported()
        override suspend fun renameDocumentWithNameSource(
            id: Long,
            newName: String,
            nameSource: DocumentNameSource
        ): Unit = unsupported()
        override suspend fun getExpiredPendingDraftIds(cutoffMillis: Long): List<Long> = unsupported()
        override suspend fun cleanupExpiredCaches(): Unit = unsupported()
        override suspend fun updateOcrStatus(id: Long, text: String?, status: OcrStatus): Unit = unsupported()
        override suspend fun moveDocumentsToFolder(ids: List<Long>, folderId: Long?): Unit = unsupported()
        override suspend fun getDocumentCountByFolder(folderId: Long): Int = unsupported()
        override suspend fun updateRequiresSignature(id: Long, requiresSignature: Boolean): Unit = unsupported()
        override suspend fun updateFavorite(id: Long, isFavorite: Boolean): Unit = unsupported()
        override suspend fun updateSmartMetadata(id: Long, category: String?, suggestedName: String?): Unit = unsupported()
        override suspend fun updateOcrSuccessWithArtifact(
            id: Long,
            text: String,
            category: String?,
            suggestedName: String?,
            analysisType: String?,
            analysisIssuer: String?,
            analysisDate: String?,
            analysisConfidence: Float?,
            analysisSignalFingerprint: String?,
            namingFinalPrivacyBand: PrivacySafetyBand?,
            namingSuppressedFieldCount: Int,
            suggestedNameBasis: SuggestedNameBasis?,
            artifact: OcrArtifactWrite
        ): Unit = unsupported()
        override suspend fun updateManualDocumentType(id: Long, documentType: DocumentType): Unit = unsupported()

        private fun unsupported(): Nothing = throw UnsupportedOperationException("Not used in this test")

        override fun getRecentDocuments(limit: Int): Flow<List<DocumentItem>> =
            getDocuments().map { documents -> documents.take(limit.coerceAtLeast(0)) }
        override fun getDocumentCount(): Flow<Int> = getDocuments().map { documents -> documents.size }
        override suspend fun getDocumentSnapshot(id: Long, resolveReadableThumbnail: Boolean): DocumentItem? =
            getDocument(id)
        override suspend fun resolveReadableThumbnail(thumbnailRef: String?): String? = null
        override suspend fun createDocumentWithinLimit(
            request: com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationRequest,
            limit: com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
        ): com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult = com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult.LimitReached
        override suspend fun getPendingDocumentIdForSession(pendingSessionId: String): Long? = null
        override suspend fun commitPendingDocumentWithinLimit(
            id: Long,
            limit: com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
        ): com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult = com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult.NotFound
    }

    private class FakeRestoredWorkspaceRepository(
        private val documentsRepository: DocumentsRepository
    ) : RestoredWorkspaceRepository {
        var folders: List<RestoredFolderWrite> = emptyList()
        var documents: List<RestoredDocumentWrite> = emptyList()
        var reminders: List<RestoredReminderWrite> = emptyList()
        var learning: RestoredLearningWrite = RestoredLearningWrite.NONE

        override suspend fun saveRestoredWorkspaceAtomically(
            folders: List<RestoredFolderWrite>,
            documents: List<RestoredDocumentWrite>,
            reminders: List<RestoredReminderWrite>,
            learning: RestoredLearningWrite
        ): RestoredWorkspaceIds {
            this.learning = learning
            this.folders = folders
            this.documents = documents
            this.reminders = reminders
            val ids = documentsRepository.saveRestoredDocumentsAtomically(documents)
            val idsByRef = documents.mapIndexedNotNull { index, document ->
                document.archiveRef?.let { it to ids[index] }
            }.toMap()
            val restoredReminders = reminders.mapNotNull { reminder ->
                val documentId = idsByRef[reminder.documentRef] ?: return@mapNotNull null
                DocumentReminder(
                    reminderId = "restored-${reminder.title}",
                    documentId = documentId,
                    title = reminder.title,
                    dueDate = reminder.dueDate,
                    reminderTime = reminder.reminderTime,
                    reminderOption = reminder.reminderOption,
                    source = reminder.source,
                    createdAt = reminder.createdAt,
                    updatedAt = reminder.updatedAt
                )
            }
            return RestoredWorkspaceIds(
                documentIdsByArchiveRef = idsByRef,
                reminders = restoredReminders
            )
        }
    }

    private object NoOpReminderScheduler : ReminderScheduler {
        override fun schedule(reminder: DocumentReminder) = Unit
        override fun cancel(reminderId: String) = Unit
    }

    private object NoOpAutoBackupScheduler : AutoBackupScheduler {
        override fun enqueueNewPdf(documentId: Long) = Unit
    }

    private class RecordingAutoBackupScheduler : AutoBackupScheduler {
        val enqueuedIds = mutableListOf<Long>()

        override fun enqueueNewPdf(documentId: Long) {
            enqueuedIds += documentId
        }
    }

    /**
     * Files as real files on disk, so "what survived the commit" is an observation, not a claim.
     * `securePdf` is deliberately fatal: S0-c4b must never encrypt in place again.
     */
    private class FakeSecureDocumentStore(
        private val tempDir: File
    ) : SecureDocumentStore {
        val invalidFileNames = mutableSetOf<String>()
        val unthumbnailableFileNames = mutableSetOf<String>()
        val deletedPaths = mutableListOf<String>()
        var copyResult: SecureArtifactCopyResult = SecureArtifactCopyResult.Created
        val deletedFileNames: List<String>
            get() = deletedPaths.map { it.substringAfterLast(File.separator).substringAfterLast('/') }

        override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = null

        override fun securePdf(plainPdfPath: String): String? =
            error("restore must not encrypt in place any more")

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
        override fun isSecurePath(path: String): Boolean = path.startsWith(storageDir.path)
        override fun exists(path: String): Boolean = File(path).exists()

        override fun artifactPath(storageKey: String, kind: ArtifactKind): String =
            File(storageDir, storageKey).path

        override fun copyArtifactToStorageKey(
            sourcePath: String,
            storageKey: String,
            kind: ArtifactKind
        ): SecureArtifactCopyResult {
            val source = File(sourcePath)
            if (!source.exists()) return SecureArtifactCopyResult.SourceMissing
            if (copyResult != SecureArtifactCopyResult.Created) return copyResult
            storageDir.mkdirs()
            source.copyTo(File(storageDir, storageKey), overwrite = true)
            return SecureArtifactCopyResult.Created
        }

        override fun validatePdf(pdfPath: String): PdfValidationResult {
            val file = File(pdfPath)
            if (file.name in invalidFileNames) {
                return PdfValidationResult.Invalid(PdfValidationError.Unreadable)
            }
            return PdfValidationResult.Valid(pageCount = 1, sizeBytes = file.length())
        }

        override fun generateThumbnail(pdfPath: String): String? {
            val source = File(pdfPath)
            if (source.name in unthumbnailableFileNames) return null
            thumbnailDir.mkdirs()
            return File(thumbnailDir, "${source.nameWithoutExtension}.jpg")
                .also { it.writeBytes(byteArrayOf(9)) }
                .path
        }

        override fun renamePdf(currentPath: String, newName: String): String? = null

        override fun createDocumentFile(fileName: String): File =
            error("restore must not materialise a plaintext document copy any more")

        override fun deleteArtifact(path: String) {
            deletedPaths += path
            File(path).takeIf { it.exists() }?.delete()
        }

        /** Everything the store holds under a storage key, i.e. what a committed row can still read. */
        fun storedArtifacts(): Set<String> =
            storageDir.listFiles().orEmpty().mapTo(mutableSetOf()) { it.name }

        fun generatedThumbnails(): Set<String> =
            thumbnailDir.listFiles().orEmpty().mapTo(mutableSetOf()) { it.name }

        private val storageDir: File get() = File(tempDir, "storage")
        private val thumbnailDir: File get() = File(tempDir, "thumbnails")
    }

    private class FakeOcrScheduler(
        private val enqueueFailure: Throwable? = null
    ) : OcrScheduler {
        val enqueuedIds = mutableListOf<Long>()
        override fun enqueue(documentId: Long) {
            enqueueFailure?.let { throw it }
            enqueuedIds += documentId
        }

        override fun cancel(documentId: Long) = Unit
    }

    private data class SavedDocument(
        val fileName: String,
        val fileUri: String,
        val thumbnailUri: String?,
        val pageCount: Int,
        val sourceType: String,
        val isPending: Boolean
    )
}
