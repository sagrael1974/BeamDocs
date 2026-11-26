package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.backup.data.invoke
import com.rafaelpaula.beamdocs.backup.data.BDBAK_WORKSPACE_ENTRY_REF
import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStageResult
import com.rafaelpaula.beamdocs.backup.data.stagerFor
import com.rafaelpaula.beamdocs.backup.data.PreservedBdbakArchive
import com.rafaelpaula.beamdocs.backup.data.RestoreFollowUpScheduler
import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.backup.domain.EnqueueAutoBackupCatchUpUseCase
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.EncryptedPayloadKind
import com.rafaelpaula.beamdocs.core.file.PdfValidationError
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentOcrState
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredFolderWrite
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredManualType
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredLearningWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredReminderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceIds
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElementsCodec
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableElementContent
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File
import java.nio.file.Files

/** The production dispatchers the backup classes hard-coded before B2, so these tests keep their threading. */
private val backupDispatchers = CoroutineDispatchers(main = Dispatchers.Unconfined, io = Dispatchers.IO, default = Dispatchers.Default)

/**
 * D4 / DQ2: `.bdbak` archives written once by historical builds and kept as test resources
 * (`src/test/resources/bdbak-preserved`, see its README) still restore into the current build.
 * Nothing here re-encodes an archive: each case reads the preserved bytes, stages them with the
 * real stager and commits them with the real restore use case.
 */
class PreservedBdbakArchiveRestoreTest {
    private val root = Files.createTempDirectory("bdbak-preserved-restore").toFile()
    private val storage = File(root, "storage").also(File::mkdirs)
    private val commitStore = FakeArtifactCommitStore()
    private val workspace = RecordingWorkspaceRepository()
    private val payloads = mutableMapOf<String, Pair<EncryptedPayloadKind, ByteArray>>()

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun everyPreservedArchiveIsTheUnchangedFileItsBuildWrote() {
        PreservedBdbakArchive.entries.forEach { archive ->
            assertEquals("${archive.fileName} as written by ${archive.writtenBy}", archive.archiveSha256, sha256(archive.bytes()))
            assertEquals(archive.fileName, archive.formatVersion, stage(archive).header.formatVersion)
        }
    }

    @Test
    fun aV1ArchiveDecryptsWithItsHeaderOnlyAadAndRestoresItsPdf() = runTest {
        val staged = stage(PreservedBdbakArchive.V1)
        assertNull("v1 never carries trusted workspace metadata", staged.workspaceEntry)

        assertEquals(BdbakRestoreCommitResult(restored = 1, failed = 0), restore(staged))

        val document = workspace.documents.single()
        assertEquals(PreservedBdbakArchive.V1_PDF_SHA256, sha256(storedPdf(document.fileRef)))
        assertTrue(String(storedPdf(document.fileRef), Charsets.US_ASCII).contains("(BeamDocs D4 fixture v1)"))
        assertEquals(1, document.pageCount)
        assertEquals(1_750_000_000_000L, document.createdAt)
        assertNull(document.folderRef)
        assertFalse(document.isFavorite)
        assertNull("a legacy archive restores at revision 0", document.revision)
    }

    @Test
    fun anEarlyV2ArchiveWithoutAWorkspaceEntryStillRestoresItsPdf() = runTest {
        val staged = stage(PreservedBdbakArchive.V2_EARLY)
        assertTrue(
            "the early v2 file is the one without a workspace entry",
            staged.manifest.entries.none { it.ref == BDBAK_WORKSPACE_ENTRY_REF }
        )
        assertNull(staged.workspaceEntry)

        assertEquals(BdbakRestoreCommitResult(restored = 1, failed = 0), restore(staged))

        val document = workspace.documents.single()
        assertEquals(PreservedBdbakArchive.V2_EARLY_PDF_SHA256, sha256(storedPdf(document.fileRef)))
        assertEquals(2, document.pageCount)
        assertTrue(workspace.folders.isEmpty())
        assertNull(document.revision)
    }

    @Test
    fun aLateV2ArchiveGivesBackTitleFolderAndFavourite() = runTest {
        assertEquals(BdbakRestoreCommitResult(restored = 2, failed = 0), restore(stage(PreservedBdbakArchive.V2_LATE)))

        val folder = workspace.folders.single()
        assertEquals("Test folder", folder.name)
        val invoice = workspace.documents.single { it.fileName == "Sample invoice.pdf" }
        assertEquals(folder.archiveRef, invoice.folderRef)
        assertTrue(invoice.isFavorite)
        assertEquals(PreservedBdbakArchive.V2_LATE_INVOICE_PDF_SHA256, sha256(storedPdf(invoice.fileRef)))
        val receipt = workspace.documents.single { it.fileName == "Sample receipt.pdf" }
        assertNull(receipt.folderRef)
        assertFalse(receipt.isFavorite)
        assertEquals(PreservedBdbakArchive.V2_LATE_RECEIPT_PDF_SHA256, sha256(storedPdf(receipt.fileRef)))
        assertTrue(workspace.documents.all { it.revision == null })
    }

    @Test
    fun aV3ArchiveGivesBackTheCurrentPdfTheSourcePdfAndTheLinkedEditElements() = runTest {
        assertEquals(BdbakRestoreCommitResult(restored = 1, failed = 0), restore(stage(PreservedBdbakArchive.V3)))

        val document = workspace.documents.single()
        assertEquals("Signed sample form.pdf", document.fileName)
        val revision = requireNotNull(document.revision) { "the edited document must stay editable" }
        assertEquals(2L, revision.revision)
        assertEquals(PreservedBdbakArchive.V3_SOURCE_PDF_SHA256, sha256(storedPdf(document.fileRef)))
        assertEquals(PreservedBdbakArchive.V3_CURRENT_PDF_SHA256, sha256(storedPdf(revision.currentRef)))
        assertEquals(
            PreservedBdbakArchive.V3_SIGNATURE_PNG_SHA256,
            sha256(payload(revision.signatureRef, EncryptedPayloadKind.SIGNATURE_SNAPSHOT))
        )
        val newSource = ArtifactRefCodec.decodeOrNull(document.fileRef, ArtifactKind.DOCUMENT_PDF) as DocumentPdfRef
        val elements = requireNotNull(
            EditableDocumentElementsCodec.decode(
                payload(revision.elementsRef, EncryptedPayloadKind.EDITING_ELEMENTS),
                newSource, revision.revision, 1
            )
        ) { "the elements payload is rebound to the restored source" }
        val signatureRef = ArtifactRefCodec.decodeOrNull(revision.signatureRef, ArtifactKind.DOCUMENT_THUMBNAIL) as? DocumentThumbnailRef
        assertEquals(
            listOf(
                EditableElementContent.Text("Filled", TextStampKind.Text) to SignaturePlacement(0, .1f, .2f, .3f, true),
                EditableElementContent.Signature(requireNotNull(signatureRef)) to SignaturePlacement(0, .5f, .6f, .3f, true)
            ),
            elements.elements.map { it.content to it.placement }
        )
    }

    /** BK1: the archive the current writer produces for a full library, preserved before BK2 changes it. */
    @Test
    fun aFullV3ArchiveGivesBackPinnedFoldersFavouriteEditAndReminder() = runTest {
        assertEquals(BdbakRestoreCommitResult(restored = 3, failed = 0), restore(stage(PreservedBdbakArchive.V3_FULL)))

        assertEquals(
            listOf("Sample pinned folder" to true, "Sample folder" to false),
            workspace.folders.map { it.name to it.isPinned }
        )
        val (pinned, plainFolder) = workspace.folders
        assertTrue("restore marks every row as restored", workspace.documents.all { it.sourceType == SOURCE_TYPE_RESTORE })

        val favourite = workspace.documents.single { it.fileName == "Sample favourite.pdf" }
        assertEquals(pinned.archiveRef, favourite.folderRef)
        assertTrue(favourite.isFavorite)
        assertNull(favourite.revision)
        assertEquals(PreservedBdbakArchive.V3_FULL_FAVOURITE_PDF_SHA256, sha256(storedPdf(favourite.fileRef)))

        val plain = workspace.documents.single { it.fileName == "Sample plain.pdf" }
        assertNull(plain.folderRef)
        assertFalse(plain.isFavorite)
        assertNull(plain.revision)
        assertEquals(PreservedBdbakArchive.V3_FULL_PLAIN_PDF_SHA256, sha256(storedPdf(plain.fileRef)))

        val contract = workspace.documents.single { it.fileName == "Signed sample contract.pdf" }
        assertEquals(plainFolder.archiveRef, contract.folderRef)
        assertFalse(contract.isFavorite)
        val revision = requireNotNull(contract.revision) { "the edited document must stay editable" }
        assertEquals(3L, revision.revision)
        assertEquals(PreservedBdbakArchive.V3_FULL_SOURCE_PDF_SHA256, sha256(storedPdf(contract.fileRef)))
        assertEquals(PreservedBdbakArchive.V3_FULL_CURRENT_PDF_SHA256, sha256(storedPdf(revision.currentRef)))
        assertEquals(
            PreservedBdbakArchive.V3_FULL_SIGNATURE_PNG_SHA256,
            sha256(payload(revision.signatureRef, EncryptedPayloadKind.SIGNATURE_SNAPSHOT))
        )
        val elements = requireNotNull(
            EditableDocumentElementsCodec.decode(
                payload(revision.elementsRef, EncryptedPayloadKind.EDITING_ELEMENTS),
                ArtifactRefCodec.decodeOrNull(contract.fileRef, ArtifactKind.DOCUMENT_PDF) as DocumentPdfRef,
                revision.revision, 1
            )
        ) { "the elements payload is rebound to the restored source" }
        val signatureRef = ArtifactRefCodec.decodeOrNull(revision.signatureRef, ArtifactKind.DOCUMENT_THUMBNAIL) as? DocumentThumbnailRef
        assertEquals(
            listOf(
                EditableElementContent.Text("Approved", TextStampKind.Text) to SignaturePlacement(0, .15f, .25f, .3f, true),
                EditableElementContent.Signature(requireNotNull(signatureRef)) to SignaturePlacement(0, .55f, .7f, .3f, true)
            ),
            elements.elements.map { it.content to it.placement }
        )

        assertEquals(
            listOf(
                RestoredReminderWrite(
                    documentRef = requireNotNull(plain.archiveRef),
                    title = "Sample renewal",
                    dueDate = "2027-03-15",
                    reminderTime = "18:45",
                    reminderOption = DocumentReminderOption.THREE_DAYS,
                    source = DocumentReminderSource.OCR_SUGGESTED,
                    createdAt = 1_760_000_300_000L,
                    updatedAt = 1_760_000_400_000L
                )
            ),
            workspace.reminders
        )
    }

    /**
     * BK2c: the v4 archive a BK2b build (`d2a1f5e7`) writes - group A and learning, no saved
     * signature. Learning comes back with folders as archive refs, and the absent signature field
     * means no signature, so the restore hands none to the signature repository.
     */
    @Test
    fun aV4ArchiveFromABk2bBuildGivesBackLearningAndNoSavedSignature() = runTest {
        assertEquals(BdbakRestoreCommitResult(restored = 2, failed = 0), restore(stage(PreservedBdbakArchive.V4_LEARNING)))

        val (pinned, plainFolder) = workspace.folders
        assertEquals(listOf("Sample pinned folder" to true, "Sample folder" to false), workspace.folders.map { it.name to it.isPinned })
        val manual = workspace.documents.single { it.fileName == "Sample learned invoice.pdf" }
        assertEquals(pinned.archiveRef, manual.folderRef)
        assertEquals(RestoredManualType(DocumentType.INVOICE.name, "finance"), manual.manualType)
        assertEquals(PreservedBdbakArchive.V4_MANUAL_PDF_SHA256, sha256(storedPdf(manual.fileRef)))
        val scan = workspace.documents.single { it.fileName == "Sample learned scan.pdf" }
        assertEquals(plainFolder.archiveRef, scan.folderRef)
        assertEquals(PreservedBdbakArchive.V4_PLAIN_PDF_SHA256, sha256(storedPdf(scan.fileRef)))

        val learning = workspace.learning
        val folderRule = learning.correctionRules.single { it.targetKind == "FOLDER" }
        assertEquals(listOf("INVOICE", "SAMPLE ISSUER", plainFolder.archiveRef, "3", "1"),
            listOf(folderRule.analysisType, folderRule.normalizedIssuerKey, folderRule.targetKey, folderRule.positiveCount.toString(), folderRule.negativeCount.toString()))
        val titleRule = learning.correctionRules.single { it.targetKind == "TITLE" }
        assertEquals("Sample title {date}", titleRule.targetKey)
        assertEquals(listOf(pinned.archiveRef to 4), learning.correctionPreferences.map { it.folderRef to it.count })
        assertEquals(listOf(Triple("finance", plainFolder.archiveRef, 5)), learning.folderPreferences.map { Triple(it.category, it.folderRef, it.count) })
    }

    /**
     * BK2b: the v4 archive a BK2a build (`5bc5e9ba`) writes - group A, no learning section. Group A
     * comes back as archived, and the missing section restores as no learning instead of refusing.
     */
    @Test
    fun aV4ArchiveFromABk2aBuildGivesBackGroupAAndNoLearning() = runTest {
        assertEquals(BdbakRestoreCommitResult(restored = 3, failed = 0), restore(stage(PreservedBdbakArchive.V4)))

        assertEquals(
            listOf("Sample pinned folder" to true, "Sample folder" to false),
            workspace.folders.map { it.name to it.isPinned }
        )
        val (pinned, plainFolder) = workspace.folders
        val manual = workspace.documents.single { it.fileName == "Sample manual invoice.pdf" }
        assertEquals(pinned.archiveRef, manual.folderRef)
        assertTrue(manual.isFavorite)
        assertEquals(DocumentNameSource.GENERATED, manual.nameSource)
        assertTrue(manual.requiresSignature)
        assertEquals(SOURCE_TYPE_IMPORT, manual.sourceType)
        assertEquals(RestoredManualType(DocumentType.INVOICE.name, DocumentType.INVOICE.categoryKey), manual.manualType)
        assertEquals(PreservedBdbakArchive.V4_MANUAL_PDF_SHA256, sha256(storedPdf(manual.fileRef)))

        val analysed = workspace.documents.single { it.fileName == "Sample analysed scan.pdf" }
        assertEquals(plainFolder.archiveRef, analysed.folderRef)
        assertEquals(DocumentNameSource.SMART_APPLIED, analysed.nameSource)
        assertFalse(analysed.requiresSignature)
        assertEquals(SOURCE_TYPE_SCAN, analysed.sourceType)
        assertNull("an AUTO type is not archived", analysed.manualType)
        assertEquals(PreservedBdbakArchive.V4_PLAIN_PDF_SHA256, sha256(storedPdf(analysed.fileRef)))

        val named = workspace.documents.single { it.fileName == "Sample user named.pdf" }
        assertNull(named.folderRef)
        assertEquals(DocumentNameSource.USER, named.nameSource)
        assertEquals(SOURCE_TYPE_SCAN, named.sourceType)
        assertEquals(
            listOf(
                RestoredReminderWrite(
                    documentRef = requireNotNull(named.archiveRef),
                    title = "Sample renewal",
                    dueDate = "2027-06-30",
                    reminderTime = "08:15",
                    reminderOption = DocumentReminderOption.ONE_DAY,
                    source = DocumentReminderSource.MANUAL,
                    createdAt = 1_761_000_300_000L,
                    updatedAt = 1_761_000_400_000L
                )
            ),
            workspace.reminders
        )
        assertEquals("a BK2a archive carries no learning", RestoredLearningWrite.NONE, workspace.learning)
    }

    /**
     * Page tools R1: the last archive whose elements payload is v2 (`f05345d6`, before payload v3
     * added the page layout). Its edited document restores editable, and the payload reads back
     * against the restored source and snapshot.
     */
    @Test
    fun aV4ArchiveWithAV2ElementsPayloadRestoresTheEditedDocument() = runTest {
        assertEquals(BdbakRestoreCommitResult(restored = 1, failed = 0), restore(stage(PreservedBdbakArchive.V4_EDITED)))

        val document = workspace.documents.single()
        assertEquals("Sample edited form.pdf", document.fileName)
        val revision = requireNotNull(document.revision) { "the edited document must stay editable" }
        assertEquals(2L, revision.revision)
        assertEquals(PreservedBdbakArchive.V3_SOURCE_PDF_SHA256, sha256(storedPdf(document.fileRef)))
        assertEquals(PreservedBdbakArchive.V3_CURRENT_PDF_SHA256, sha256(storedPdf(revision.currentRef)))
        assertEquals(
            PreservedBdbakArchive.V3_SIGNATURE_PNG_SHA256,
            sha256(payload(revision.signatureRef, EncryptedPayloadKind.SIGNATURE_SNAPSHOT))
        )
        val newSource = ArtifactRefCodec.decodeOrNull(document.fileRef, ArtifactKind.DOCUMENT_PDF) as DocumentPdfRef
        val elements = requireNotNull(
            EditableDocumentElementsCodec.decode(
                payload(revision.elementsRef, EncryptedPayloadKind.EDITING_ELEMENTS),
                newSource, revision.revision, 1
            )
        ) { "the elements payload is rebound to the restored source" }
        assertTrue("payload v2 reads as the source page layout", elements.layout.isSource)
        val signatureRef = ArtifactRefCodec.decodeOrNull(revision.signatureRef, ArtifactKind.DOCUMENT_THUMBNAIL) as? DocumentThumbnailRef
        assertEquals(
            listOf(
                EditableElementContent.Text("Sample filled", TextStampKind.Text) to SignaturePlacement(0, .12f, .22f, .3f, true),
                EditableElementContent.Signature(requireNotNull(signatureRef)) to SignaturePlacement(0, .52f, .62f, .3f, true)
            ),
            elements.elements.map { it.content to it.placement }
        )
    }

    private fun stage(archive: PreservedBdbakArchive): BdbakRestoreStageResult.Success {
        val result = archive.bytes().inputStream().use { input ->
            stagerFor(File(root, "staging-${archive.name}"))
                .stage(input, WipeablePassword.from(PreservedBdbakArchive.PASSWORD.toCharArray()))
        }
        return result as? BdbakRestoreStageResult.Success
            ?: throw AssertionError("${archive.fileName} did not stage: $result")
    }

    private suspend fun restore(staged: BdbakRestoreStageResult.Success): BdbakRestoreCommitResult =
        CommitBdbakRestoreUseCase(
            documentsRepository = documents,
            restoredWorkspaceRepository = workspace,
            documentStore = store,
            committer = commitStore.committer(documentStore = store, dispatchers = dispatchers()),
            followUps = RestoreFollowUpScheduler(
                enqueueDocumentOcr = EnqueueDocumentOcrUseCase(
                    documentOcrState = documents,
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
            writePayload = { key, kind, bytes ->
                payloads[key] = kind to bytes.copyOf()
                true
            },
            dispatchers = backupDispatchers
        )(staged)

    private fun storedPdf(encodedRef: String?): ByteArray {
        val ref = requireNotNull(ArtifactRefCodec.decodeOrNull(encodedRef, ArtifactKind.DOCUMENT_PDF))
        return File(storage, "${ref.kind.token}-${ref.id.value}").readBytes()
    }

    private fun payload(encodedRef: String?, kind: EncryptedPayloadKind): ByteArray {
        val ref = requireNotNull(ArtifactRefCodec.decodeOrNull(encodedRef, kind.artifactKind))
        val (storedKind, bytes) = requireNotNull(payloads["${ref.kind.token}-${ref.id.value}"])
        assertEquals(kind, storedKind)
        return bytes
    }

    private val documents: PreservedBdbakArchiveRestoreDocumentRoles = mock<PreservedBdbakArchiveRestoreDocumentRoles>().also {
        whenever(it.getDocuments()).thenReturn(flowOf(emptyList()))
    }

    /** Real files, so a restored PDF is an observation; page count read from the PDF's own page tree. */
    private val store: SecureDocumentStore = mock<SecureDocumentStore>().also { store ->
        whenever(store.validatePdf(any())).doAnswer { call ->
            val file = File(call.getArgument<String>(0))
            val text = String(file.readBytes(), Charsets.US_ASCII)
            if (!text.startsWith("%PDF-")) return@doAnswer PdfValidationResult.Invalid(PdfValidationError.Unreadable)
            PdfValidationResult.Valid(pageCount = PAGE_OBJECT.findAll(text).count(), sizeBytes = file.length())
        }
        whenever(store.generateThumbnail(any())).doAnswer { call ->
            File(root, "thumb-${File(call.getArgument<String>(0)).name}.jpg").also { it.writeBytes(byteArrayOf(7)) }.path
        }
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

    private class RecordingWorkspaceRepository : RestoredWorkspaceRepository {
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
        val PAGE_OBJECT = Regex("/Type /Page(?![s])")

        fun sha256(bytes: ByteArray): String =
            java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}

/** The document roles the subject under test is built from, behind one mock. */
private interface PreservedBdbakArchiveRestoreDocumentRoles : DocumentOcrState, DocumentQueries
