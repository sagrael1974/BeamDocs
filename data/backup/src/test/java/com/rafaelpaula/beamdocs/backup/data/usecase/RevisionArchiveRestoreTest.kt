package com.rafaelpaula.beamdocs.backup.data.usecase

import android.content.Context
import com.rafaelpaula.beamdocs.backup.data.invoke
import com.rafaelpaula.beamdocs.backup.data.BDBAK_DOCUMENT_PDF_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_ELEMENTS_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_SIGNATURE_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_SOURCE_PDF_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_WORKSPACE_ENTRY_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_WORKSPACE_ENTRY_REF
import com.rafaelpaula.beamdocs.backup.data.BdbakDocumentOrigin
import com.rafaelpaula.beamdocs.backup.data.BdbakEntryPlan
import com.rafaelpaula.beamdocs.backup.data.BdbakFormatLimits
import com.rafaelpaula.beamdocs.backup.data.BdbakHeader
import com.rafaelpaula.beamdocs.backup.data.BdbakKdfParams
import com.rafaelpaula.beamdocs.backup.data.BdbakManualType
import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStageResult
import com.rafaelpaula.beamdocs.backup.data.stagerFor
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamWriteResult
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamingArchiveWriter
import com.rafaelpaula.beamdocs.backup.data.BdbakLearningCorrectionPreference
import com.rafaelpaula.beamdocs.backup.data.BdbakLearningFolderPreference
import com.rafaelpaula.beamdocs.backup.data.BdbakLearningRule
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceDocument
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceFolder
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceLearning
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceLearningJson
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayload
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayloadBuilder
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayloadCodec
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceRevision
import com.rafaelpaula.beamdocs.backup.data.RestoreFollowUpScheduler
import com.rafaelpaula.beamdocs.backup.data.BdbakBackupPlanner
import com.rafaelpaula.beamdocs.backup.data.BdbakDestinationWriter
import com.rafaelpaula.beamdocs.backup.data.BdbakSavedSignatureAccess
import com.rafaelpaula.beamdocs.backup.data.FakeSavedSignatureRepository
import com.rafaelpaula.beamdocs.backup.data.NoSignatureExpectedDecoder
import com.rafaelpaula.beamdocs.backup.data.RevisionArchiveFixtures as Fixtures
import com.rafaelpaula.beamdocs.backup.data.RevisionArchiveFixtures.layoutSize
import com.rafaelpaula.beamdocs.backup.data.RevisionArchiveFixtures.withInt
import com.rafaelpaula.beamdocs.backup.domain.BackupSnapshotRepository
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.core.artifact.DocumentTextArtifactRef
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.data.artifact.RevisionAssetReader
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRevisionSnapshot
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElements
import com.rafaelpaula.beamdocs.backup.data.SCANNED_ORIGIN
import com.rafaelpaula.beamdocs.backup.domain.BackupWorkspaceSnapshot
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
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentTypeSource
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentOcrState
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredFolderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredManualType
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredLearningWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredReminderWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceIds
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredWorkspaceRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElementsCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

/** The production dispatchers the backup classes hard-coded before B2, so these tests keep their threading. */
private val backupDispatchers = CoroutineDispatchers(main = Dispatchers.Unconfined, io = Dispatchers.IO, default = Dispatchers.Default)

/**
 * Archive v3 restore (R3e) and v4 group A (BK2a): archives are written by the real streaming writer
 * and staged by the real stager, so these cases exercise the bytes a backup produces, not hand-built
 * stage results. A v3 case is a staged archive whose header is lowered to 3.
 */
class RevisionArchiveRestoreTest {
    private val root = Files.createTempDirectory("bdbak-revision-restore").toFile()
    private val storage = File(root, "storage").also(File::mkdirs)
    private val commitStore = FakeArtifactCommitStore()
    private val workspace = RecordingWorkspaceRepository()
    private val payloads = mutableMapOf<String, Pair<EncryptedPayloadKind, ByteArray>>()

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun anEditedDocumentRestoresEditableWithItsPayloadReboundToTheNewRefs() = runTest {
        val staged = stage(editedArchive(plainRefs = listOf("dpdf:00000000-0000-4000-8000-000000000099")))

        val result = restore(staged)

        assertEquals(BdbakRestoreCommitResult(restored = 2, failed = 0), result)
        val edited = workspace.documents.single { it.archiveRef == Fixtures.currentRef }
        val revision = requireNotNull(edited.revision)
        assertEquals(Fixtures.REVISION, revision.revision)
        val newSource = ArtifactRefCodec.decodeOrNull(edited.fileRef, ArtifactKind.DOCUMENT_PDF) as DocumentPdfRef
        val newSignature = requireNotNull(ArtifactRefCodec.decodeOrNull(revision.signatureRef, ArtifactKind.DOCUMENT_THUMBNAIL))
        val minted = listOfNotNull(edited.fileRef, edited.thumbnailRef, revision.currentRef, revision.elementsRef, revision.signatureRef)
        assertEquals("every ref is fresh and owned once", 5, minted.toSet().size)
        assertTrue("no archived ref is resurrected", minted.none { it in archivedRefs })
        assertArrayEquals(SOURCE_PDF, storedBytes(edited.fileRef))
        assertArrayEquals(CURRENT_PDF, storedBytes(revision.currentRef))
        assertArrayEquals(Fixtures.PNG, payloadBytes(revision.signatureRef, EncryptedPayloadKind.SIGNATURE_SNAPSHOT))
        val elements = requireNotNull(
            EditableDocumentElementsCodec.decode(
                payloadBytes(revision.elementsRef, EncryptedPayloadKind.EDITING_ELEMENTS),
                newSource, Fixtures.REVISION, Fixtures.PAGES
            )
        )
        assertEquals(newSignature, elements.signatureSnapshot)
        assertEquals(Fixtures.elements().elements.map { it.placement }, elements.elements.map { it.placement })
        assertEquals("a Fill revision comes back with the source layout", PageLayout.identity(Fixtures.PAGES), elements.layout)
        assertNull("a document whose source is current stays revision 0", workspace.documents.single { it !== edited }.revision)
        assertEquals(emptyList<String>(), commitStore.openIntents())
        assertTrue(staged.entries.none { it.plainFile.exists() })
    }

    /**
     * Page tools R1 (K1, K2): a payload v3 with a reorder (3-1-2) and an extra rotation comes back
     * unchanged apart from the rebinding to the new source and signature snapshot.
     */
    @Test
    fun aPageLayoutSurvivesBackupAndRestoreUnchangedApartFromRebinding() = runTest {
        val layout = requireNotNull(PageLayout.of(listOf(2, 0, 1), listOf(0, 90, 0)))
        val archived = Fixtures.elements().let { elements ->
            elements.copy(
                pageCount = 3,
                layout = layout,
                elements = elements.elements.map { it.copy(placement = it.placement.copy(pageIndex = 1)) }
            )
        }
        val staged = stage(
            editedArchive(
                payload = EditableDocumentElementsCodec.encode(archived),
                source = byteArrayOf(THREE_PAGES),
                current = byteArrayOf(THREE_PAGES, 1),
                pages = 3
            )
        )

        assertEquals(BdbakRestoreCommitResult(restored = 1, failed = 0), restore(staged))

        val edited = workspace.documents.single()
        val revision = requireNotNull(edited.revision)
        val newSource = ArtifactRefCodec.decodeOrNull(edited.fileRef, ArtifactKind.DOCUMENT_PDF) as DocumentPdfRef
        val newSnapshot = ArtifactRefCodec.decodeOrNull(revision.signatureRef, ArtifactKind.DOCUMENT_THUMBNAIL) as DocumentThumbnailRef
        val restored = requireNotNull(
            EditableDocumentElementsCodec.decode(
                payloadBytes(revision.elementsRef, EncryptedPayloadKind.EDITING_ELEMENTS),
                newSource, Fixtures.REVISION, 3
            )
        )
        assertEquals(archived.reboundTo(newSource, newSnapshot), restored)
        assertEquals(layout, restored.layout)
    }

    @Test
    fun anArchiveWhoseEntriesDoNotAddUpIsRefusedBeforeAnythingIsReserved() = runTest {
        val cases = mapOf(
            "missing elements entry" to editedArchive().filterNot { it.kind == BDBAK_ELEMENTS_KIND },
            "missing signature entry" to editedArchive().filterNot { it.kind == BDBAK_SIGNATURE_KIND },
            "orphan revision entry" to editedArchive(workspaceRevision = null),
            "unknown entry kind" to editedArchive() + ArchiveEntry("dpdf:00000000-0000-4000-8000-000000000098", "document_mystery", byteArrayOf(1)),
            "entry of the wrong kind" to editedArchive().map { if (it.kind == BDBAK_SOURCE_PDF_KIND) it.copy(kind = BDBAK_SIGNATURE_KIND) else it },
            "no workspace payload" to editedArchive().filterNot { it.ref == BDBAK_WORKSPACE_ENTRY_REF }
        )
        cases.forEach { (name, entries) ->
            val result = restore(stage(entries))
            assertTrue(name, result.invalidArchive)
            assertNothingWritten(name)
        }
    }

    @Test
    fun aPayloadThatDoesNotMatchItsArchivedBindingFailsBeforeAnythingIsReserved() = runTest {
        val cases = mapOf(
            "bound to another source" to editedArchive(payload = Fixtures.payload(source = Fixtures.OTHER_SOURCE)),
            "names a foreign snapshot" to editedArchive(payload = Fixtures.payload(signature = Fixtures.OTHER_SIGNATURE)),
            "another revision" to editedArchive(workspaceRevision = archivedRevision().copy(revision = Fixtures.REVISION + 1)),
            "not a payload" to editedArchive(payload = byteArrayOf(1, 2, 3)),
            "source with another page count" to editedArchive(source = byteArrayOf(TWO_PAGES, 1)),
            "empty signature" to editedArchive(signature = ByteArray(0))
        )
        cases.forEach { (name, entries) ->
            val result = restore(stage(entries))
            assertEquals(name, BdbakRestoreCommitResult(restored = 0, failed = 1), result)
            assertNothingWritten(name)
        }
    }

    /**
     * Page tools R4 (A1): the archive is authenticated and otherwise valid; the only defect is the
     * page layout inside the revision payload. The document is refused, and with it the whole restore,
     * before any ref is reserved. Each edit breaks one field of an identity layout of three pages.
     */
    @Test
    fun aBrokenPageLayoutInTheArchivedPayloadFailsBeforeAnythingIsReserved() = runTest {
        val valid = Fixtures.payload(pageCount = 3)
        assertEquals("the layout starts where the offsets below assume", 3, valid.layoutSize())
        val order = Fixtures.LAYOUT_OFFSET + 4
        val rotations = order + 3 * 4
        val cases = mapOf(
            "rotation 45" to valid.withInt(rotations + 4, 45),
            "duplicate index" to valid.withInt(order + 4, 0),
            "last index repeated, so index 2 is missing" to valid.withInt(order + 8, 1),
            "index out of range" to valid.withInt(order + 8, 3),
            "layout shorter than the page count" to valid.withInt(Fixtures.LAYOUT_OFFSET, 2),
            "layout longer than the page count" to valid.withInt(Fixtures.LAYOUT_OFFSET, 4)
        )
        cases.forEach { (name, payload) ->
            assertEquals(name, BdbakRestoreCommitResult(restored = 0, failed = 1), restore(stage(layoutArchive(payload))))
            assertNothingWritten(name)
        }
    }

    /** The control for A1: the same archive with an unbroken layout restores, so each case above failed for its own edit. */
    @Test
    fun theSameArchiveWithAnUnbrokenPageLayoutRestores() = runTest {
        val staged = stage(layoutArchive(Fixtures.payload(pageCount = 3)))

        assertEquals(BdbakRestoreCommitResult(restored = 1, failed = 0), restore(staged))
        assertEquals(PageLayout.identity(3), requireNotNull(restoredElements(3)).layout)
    }

    /**
     * Page tools R4 (A2): the very bytes a backup run writes restore with the layout intact. A reorder
     * (3-1-2) with a 90 degree turn on source page 3 and its elements, and a layout-only revision (a
     * layout is the whole edit: no elements, no signature). The restore binds to the new source ref.
     */
    @Test
    fun aBackupRunsPageLayoutRestoresFromTheArchiveItWrote() = runTest {
        val layout = requireNotNull(PageLayout.of(listOf(2, 0, 1), listOf(0, 0, 90)))
        val archived = Fixtures.elements(pageCount = 3, layout = layout).let { value ->
            value.copy(elements = value.elements.map { it.copy(placement = it.placement.copy(pageIndex = 2)) })
        }

        assertEquals(BdbakRestoreCommitResult(restored = 1, failed = 0), restore(stage(backedUp(archived, withSignature = true))))

        val edited = workspace.documents.single()
        val revision = requireNotNull(edited.revision)
        val newSource = ArtifactRefCodec.decodeOrNull(edited.fileRef, ArtifactKind.DOCUMENT_PDF) as DocumentPdfRef
        val newSnapshot = ArtifactRefCodec.decodeOrNull(revision.signatureRef, ArtifactKind.DOCUMENT_THUMBNAIL) as DocumentThumbnailRef
        val restored = requireNotNull(restoredElements(3))
        assertEquals(listOf(2, 0, 1), restored.layout.displayOrder)
        assertEquals("the turn stays on source page 3", listOf(0, 0, 90), restored.layout.extraRotations)
        assertEquals(newSource, restored.source)
        assertEquals(archived.reboundTo(newSource, newSnapshot), restored)
    }

    @Test
    fun aLayoutOnlyRevisionRestoresFromTheArchiveABackupRunWrote() = runTest {
        val layout = requireNotNull(PageLayout.of(listOf(2, 0, 1), listOf(0, 90, 0)))
        val archived = Fixtures.elements(signature = null, pageCount = 3, layout = layout).copy(elements = emptyList())

        assertEquals(BdbakRestoreCommitResult(restored = 1, failed = 0), restore(stage(backedUp(archived, withSignature = false))))

        val revision = requireNotNull(workspace.documents.single().revision)
        val newSource = ArtifactRefCodec.decodeOrNull(workspace.documents.single().fileRef, ArtifactKind.DOCUMENT_PDF) as DocumentPdfRef
        val restored = requireNotNull(restoredElements(3))
        assertNull("no signature snapshot travels", revision.signatureRef)
        assertTrue(restored.elements.isEmpty())
        assertNull(restored.signatureSnapshot)
        assertEquals(archived.reboundTo(newSource, null), restored)
        assertEquals(listOf(2, 0, 1), restored.layout.displayOrder)
        assertEquals(listOf(0, 90, 0), restored.layout.extraRotations)
    }

    @Test
    fun aRefusedPayloadWriteTakesTheWholeRestoreBack() = runTest {
        val result = restore(stage(editedArchive()), writePayload = { _, _, _ -> false })

        assertEquals(BdbakRestoreCommitResult(restored = 0, failed = 1), result)
        assertTrue(workspace.documents.isEmpty())
        assertEquals("every reserved ref is retired", 5, commitStore.retired.size)
        assertEquals(emptyList<String>(), commitStore.openIntents())
    }

    @Test
    fun cancellationWhileWritingThePayloadLeavesTheLibraryUnchanged() = runTest {
        try {
            restore(stage(editedArchive()), writePayload = { _, _, _ -> throw CancellationException("cancel") })
            fail("cancellation must reach the caller")
        } catch (_: CancellationException) {
        }
        assertTrue(workspace.documents.isEmpty())
        assertEquals(5, commitStore.retired.size)
        assertEquals(emptyList<String>(), commitStore.openIntents())
    }

    @Test
    fun aV2ArchiveStillRestoresEveryPdfAtRevisionZero() = runTest {
        val staged = stage(plainDocument("document_7_pdf") + plainDocument("document_8_pdf"))
        val legacy = staged.copy(header = staged.header.copy(formatVersion = 2))

        val result = restore(legacy)

        assertEquals(BdbakRestoreCommitResult(restored = 2, failed = 0), result)
        assertTrue(workspace.documents.all { it.revision == null })
    }

    /**
     * BK2a export -> restore: group A leaves through the payload builder the backup uses and lands
     * in the row writes as archived. Only a manual type travels; an analysis result does not.
     */
    @Test
    fun aV4ArchiveRestoresGroupAAsArchivedAndOnlyAManualType() = runTest {
        val manual = DocumentItem(
            id = 1L, fileName = "Manual.pdf", thumbnailUri = null, createdAt = 10L, pageCount = 1,
            nameSource = DocumentNameSource.GENERATED, requiresSignature = true, sourceType = SOURCE_TYPE_IMPORT,
            analysisType = DocumentType.INVOICE.name, category = DocumentType.INVOICE.categoryKey,
            typeSource = DocumentTypeSource.USER
        )
        val analysed = DocumentItem(
            id = 2L, fileName = "Analysed.pdf", thumbnailUri = null, createdAt = 20L, pageCount = 1,
            nameSource = DocumentNameSource.SMART_APPLIED, requiresSignature = false, sourceType = SOURCE_TYPE_SCAN,
            analysisType = DocumentType.MEDICAL.name, category = DocumentType.MEDICAL.categoryKey,
            typeSource = DocumentTypeSource.AUTO
        )
        val payload = BdbakWorkspacePayloadCodec.encode(
            BdbakWorkspacePayloadBuilder.build(
                snapshot = BackupWorkspaceSnapshot(documents = listOf(manual, analysed), folders = emptyList(), reminders = emptyList()),
                folderRefById = emptyMap(),
                documentRefById = mapOf(1L to REF_A, 2L to REF_B)
            )
        )
        val text = payload.decodeToString()
        assertFalse("an AUTO type is analysis and never reaches the archive", text.contains(DocumentType.MEDICAL.name))
        assertFalse(text.contains("\"${DocumentType.MEDICAL.categoryKey}\""))
        assertEquals("only the manual type travels", 1, Regex("\"manualType\"").findAll(text).count())

        val result = restore(stage(listOf(rawWorkspace(payload)) + plainDocument(REF_A) + plainDocument(REF_B)))

        assertEquals(BdbakRestoreCommitResult(restored = 2, failed = 0), result)
        val byRef = workspace.documents.associateBy { it.archiveRef }
        with(byRef.getValue(REF_A)) {
            assertEquals(DocumentNameSource.GENERATED, nameSource)
            assertTrue(requiresSignature)
            assertEquals(SOURCE_TYPE_IMPORT, sourceType)
            assertEquals(RestoredManualType(DocumentType.INVOICE.name, DocumentType.INVOICE.categoryKey), manualType)
        }
        with(byRef.getValue(REF_B)) {
            assertEquals(DocumentNameSource.SMART_APPLIED, nameSource)
            assertFalse(requiresSignature)
            assertEquals(SOURCE_TYPE_SCAN, sourceType)
            assertNull(manualType)
        }
    }

    /** BK2a: in v4 every PDF has exactly one complete record, or nothing is reserved at all. */
    @Test
    fun aV4ArchiveWhoseRecordsDoNotMatchItsPdfsIsRefusedBeforeAnythingIsReserved() = runTest {
        val manual = SCANNED_ORIGIN.copy(manualType = BdbakManualType(DocumentType.INVOICE.name, DocumentType.INVOICE.categoryKey))
        fun record(ref: String, title: String = "Plain.pdf", origin: BdbakDocumentOrigin = SCANNED_ORIGIN) =
            BdbakWorkspaceDocument(ref, title, 1L, 1, 2L, null, false, origin = origin)
        val valid = BdbakWorkspacePayloadCodec.encode(
            BdbakWorkspacePayload(documents = listOf(record(REF_A, origin = manual), record(REF_B)))
        ).decodeToString()
        fun edited(from: String, to: String): ByteArray {
            check(valid.contains(from)) { "fixture drifted: $from" }
            return valid.replaceFirst(from, to).toByteArray()
        }
        fun records(vararg records: BdbakWorkspaceDocument) =
            BdbakWorkspacePayloadCodec.encode(BdbakWorkspacePayload(documents = records.toList()))
        val pdfs = plainDocument(REF_A) + plainDocument(REF_B)
        val cases = mapOf(
            "missing record" to listOf(rawWorkspace(records(record(REF_A, origin = manual)))) + pdfs,
            "duplicate ref" to listOf(rawWorkspace(records(record(REF_A), record(REF_A, "Other.pdf"), record(REF_B)))) + pdfs,
            "orphaned record" to listOf(rawWorkspace(records(record(REF_A), record(REF_B), record(REF_C)))) + pdfs,
            "malformed record" to listOf(rawWorkspace(edited("\"title\":\"Plain.pdf\",", ""))) + pdfs,
            "missing name source" to listOf(rawWorkspace(edited("\"nameSource\":\"GENERATED\",", ""))) + pdfs,
            "unknown name source" to listOf(rawWorkspace(edited("\"nameSource\":\"GENERATED\"", "\"nameSource\":\"ROBOT\""))) + pdfs,
            "signature flag as text" to listOf(rawWorkspace(edited("\"requiresSignature\":false", "\"requiresSignature\":\"false\""))) + pdfs,
            "blank source type" to listOf(rawWorkspace(edited("\"sourceType\":\"scan\"", "\"sourceType\":\" \""))) + pdfs,
            "source type outside the v4 set" to listOf(rawWorkspace(edited("\"sourceType\":\"scan\"", "\"sourceType\":\"camera\""))) + pdfs,
            "manual type without category" to listOf(
                rawWorkspace(edited(",\"category\":\"${DocumentType.INVOICE.categoryKey}\"", ""))
            ) + pdfs,
            "blank manual type" to listOf(
                rawWorkspace(edited("\"analysisType\":\"${DocumentType.INVOICE.name}\"", "\"analysisType\":\"\""))
            ) + pdfs,
            "workspace payload v2" to listOf(rawWorkspace(edited("\"version\":3", "\"version\":2"))) + pdfs,
            "malformed folder" to listOf(
                rawWorkspace(edited("\"folders\":[]", "\"folders\":[{\"ref\":\"folder_0\",\"createdAt\":1}]"))
            ) + pdfs,
            "no workspace entry" to pdfs
        )
        cases.forEach { (name, entries) ->
            val result = restore(stage(entries))
            assertEquals(name, BdbakRestoreCommitResult(restored = 0, failed = 2, invalidArchive = true), result)
            assertNothingWritten(name)
        }
        // The unedited fixture restores, so each case above fails for its own edit.
        assertEquals(BdbakRestoreCommitResult(restored = 2, failed = 0), restore(stage(listOf(rawWorkspace(valid.toByteArray())) + pdfs)))
    }

    /**
     * BK2a: a v3 archive keeps exactly today's restore. Its payload v2 carries no group A (even a
     * record holding such fields is read without them), the reader picks the fixed defaults, a PDF
     * without a record still restores and a duplicate ref keeps its last record.
     */
    @Test
    fun aV3ArchiveRestoresWithTheV1ToV3DefaultsWhateverItsRecordsHold() = runTest {
        val archived = SCANNED_ORIGIN.copy(
            requiresSignature = true,
            manualType = BdbakManualType(DocumentType.INVOICE.name, DocumentType.INVOICE.categoryKey)
        )
        val payload = BdbakWorkspacePayloadCodec.encode(
            BdbakWorkspacePayload(
                version = 2,
                documents = listOf(
                    BdbakWorkspaceDocument(REF_A, "First.pdf", 1L, 1, 2L, null, false, origin = archived),
                    BdbakWorkspaceDocument(REF_A, "Second.pdf", 1L, 1, 2L, null, false, origin = archived)
                )
            )
        )
        val staged = stage(listOf(rawWorkspace(payload)) + plainDocument(REF_A) + plainDocument(REF_B))
        val v3 = staged.copy(header = staged.header.copy(formatVersion = 3))

        val result = restore(v3)

        assertEquals(BdbakRestoreCommitResult(restored = 2, failed = 0), result)
        assertEquals("Second.pdf", workspace.documents.single { it.archiveRef == REF_A }.fileName)
        workspace.documents.forEach { write ->
            assertEquals(DocumentNameSource.USER, write.nameSource)
            assertFalse(write.requiresSignature)
            assertEquals(SOURCE_TYPE_RESTORE, write.sourceType)
            assertNull(write.manualType)
        }
    }

    /** BK2b: group B reaches the workspace write as archived, folders still as archive refs. */
    @Test
    fun aV4ArchiveHandsItsLearningToTheWorkspaceWrite() = runTest {
        val payload = learningPayload(folderRef = "folder_0")

        val result = restore(stage(listOf(rawWorkspace(BdbakWorkspacePayloadCodec.encode(payload))) + plainDocument(REF_A)))

        assertEquals(BdbakRestoreCommitResult(restored = 1, failed = 0), result)
        assertEquals(payload.learning.toRestoredWrite(), workspace.learning)
        assertEquals("folder_0", workspace.learning?.correctionRules?.single()?.targetKey)
    }

    /** BK2b: an archive from a BK2a build has payload v3 without the section and still restores. */
    @Test
    fun aV4ArchiveWithoutTheLearningSectionRestoresWithNoLearning() = runTest {
        val json = Json.parseToJsonElement(BdbakWorkspacePayloadCodec.encode(learningPayload("folder_0")).decodeToString()).jsonObject
        val withoutSection = JsonObject(json - BdbakWorkspaceLearningJson.FIELD).toString().toByteArray()

        val result = restore(stage(listOf(rawWorkspace(withoutSection)) + plainDocument(REF_A)))

        assertEquals(BdbakRestoreCommitResult(restored = 1, failed = 0), result)
        assertEquals(RestoredLearningWrite.NONE, workspace.learning)
    }

    /** BK2b: a learning row naming a folder the payload does not declare refuses the archive. */
    @Test
    fun aV4ArchiveWithAnUnknownLearningFolderRefIsRefusedBeforeAnythingIsReserved() = runTest {
        val payload = learningPayload(folderRef = "folder_9")

        val result = restore(stage(listOf(rawWorkspace(BdbakWorkspacePayloadCodec.encode(payload))) + plainDocument(REF_A)))

        assertEquals(BdbakRestoreCommitResult(restored = 0, failed = 1, invalidArchive = true), result)
        assertNull(workspace.learning)
        assertNothingWritten("unknown learning folder ref")
    }

    private fun learningPayload(folderRef: String) = BdbakWorkspacePayload(
        folders = listOf(BdbakWorkspaceFolder("folder_0", "Synthetic folder", false, 1L)),
        documents = listOf(BdbakWorkspaceDocument(REF_A, "Plain.pdf", 1L, 1, 2L, "folder_0", false, origin = SCANNED_ORIGIN)),
        learning = BdbakWorkspaceLearning(
            correctionRules = listOf(BdbakLearningRule("INVOICE", "SYNTHETIC ISSUER", "__NONE__", "FOLDER", folderRef, 4, 1, 1_000L, 5_000L)),
            correctionPreferences = listOf(BdbakLearningCorrectionPreference("INVOICE", "SYNTHETIC ISSUER", "__NONE__", "folder_0", 3, 1_100L, 6_000L)),
            folderPreferences = listOf(BdbakLearningFolderPreference("finance", "folder_0", 6, 7_500L))
        )
    )

    /** A workspace entry of exactly these bytes, for cases a well-formed payload cannot express. */
    private fun rawWorkspace(bytes: ByteArray) = ArchiveEntry(BDBAK_WORKSPACE_ENTRY_REF, BDBAK_WORKSPACE_ENTRY_KIND, bytes)

    private fun assertNothingWritten(name: String) {
        assertTrue(name, workspace.documents.isEmpty())
        assertEquals(name, 0, commitStore.reserveCalls)
        assertTrue(name, commitStore.retired.isEmpty())
        assertTrue(name, commitStore.openIntents().isEmpty())
        assertTrue(name, payloads.isEmpty())
        assertTrue(name, storage.listFiles().orEmpty().isEmpty())
    }

    private suspend fun restore(
        staged: BdbakRestoreStageResult.Success,
        writePayload: (String, EncryptedPayloadKind, ByteArray) -> Boolean = { key, kind, bytes ->
            payloads[key] = kind to bytes.copyOf()
            true
        }
    ): BdbakRestoreCommitResult = CommitBdbakRestoreUseCase(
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
        writePayload = writePayload,
        dispatchers = backupDispatchers
    )(staged)

    private data class ArchiveEntry(val ref: String, val kind: String, val bytes: ByteArray)

    private fun archivedRevision() =
        BdbakWorkspaceRevision(Fixtures.REVISION, Fixtures.sourceRef, Fixtures.elementsRef, Fixtures.signatureRef)

    private fun editedArchive(
        payload: ByteArray = Fixtures.payload(),
        source: ByteArray = SOURCE_PDF,
        signature: ByteArray = Fixtures.PNG,
        workspaceRevision: BdbakWorkspaceRevision? = archivedRevision(),
        plainRefs: List<String> = emptyList(),
        current: ByteArray = CURRENT_PDF,
        pages: Int = Fixtures.PAGES
    ): List<ArchiveEntry> = listOf(
        workspaceEntry(
            BdbakWorkspaceDocument(Fixtures.currentRef, "Filled.pdf", 1L, pages, 4L, null, false, workspaceRevision, SCANNED_ORIGIN),
            *plainRefs.map { BdbakWorkspaceDocument(it, "Plain.pdf", 1L, 1, 2L, null, false, origin = SCANNED_ORIGIN) }.toTypedArray()
        ),
        ArchiveEntry(Fixtures.currentRef, BDBAK_DOCUMENT_PDF_KIND, current),
        ArchiveEntry(Fixtures.sourceRef, BDBAK_SOURCE_PDF_KIND, source),
        ArchiveEntry(Fixtures.elementsRef, BDBAK_ELEMENTS_KIND, payload),
        ArchiveEntry(Fixtures.signatureRef, BDBAK_SIGNATURE_KIND, signature)
    ) + plainRefs.flatMap(::plainDocument)

    private fun plainDocument(ref: String) = listOf(ArchiveEntry(ref, BDBAK_DOCUMENT_PDF_KIND, byteArrayOf(9, 9)))

    /** Each archive carries one workspace entry; a v4 archive needs a record for every PDF in it. */
    private fun workspaceEntry(vararg documents: BdbakWorkspaceDocument) = ArchiveEntry(
        BDBAK_WORKSPACE_ENTRY_REF, BDBAK_WORKSPACE_ENTRY_KIND,
        BdbakWorkspacePayloadCodec.encode(BdbakWorkspacePayload(documents = documents.toList()))
    )

    private val archivedRefs = setOf(Fixtures.currentRef, Fixtures.sourceRef, Fixtures.elementsRef, Fixtures.signatureRef)

    private fun stage(entries: List<ArchiveEntry>): BdbakRestoreStageResult.Success {
        val output = ByteArrayOutputStream()
        val written = kotlinx.coroutines.runBlocking {
            BdbakStreamingArchiveWriter().write(
                output = output,
                password = WipeablePassword.from(PASSWORD.toCharArray()),
                appVersion = "1.0.0",
                createdAt = 1L,
                plan = entries.map { BdbakEntryPlan(it.ref, it.kind, it.bytes.size.toLong(), 1L) },
                kdfParams = KDF,
                readPlaintext = { plan -> entries.single { it.ref == plan.ref }.bytes.copyOf() }
            )
        }
        assertTrue(written is BdbakStreamWriteResult.Success)
        return stage(output.toByteArray())
    }

    /** A revision archive of three pages carrying [payload]; the PDFs are fake three-page files. */
    private fun layoutArchive(payload: ByteArray) =
        editedArchive(payload = payload, source = byteArrayOf(THREE_PAGES), current = byteArrayOf(THREE_PAGES, 1), pages = 3)

    /** The revision payload of the single restored document, decoded against its new source. */
    private fun restoredElements(pages: Int): EditableDocumentElements? {
        val edited = workspace.documents.single()
        val revision = requireNotNull(edited.revision)
        val newSource = ArtifactRefCodec.decodeOrNull(edited.fileRef, ArtifactKind.DOCUMENT_PDF) as DocumentPdfRef
        return EditableDocumentElementsCodec.decode(
            payloadBytes(revision.elementsRef, EncryptedPayloadKind.EDITING_ELEMENTS), newSource, Fixtures.REVISION, pages
        )
    }

    /**
     * The archive [RunEncryptedBackupUseCase] writes for one edited three-page document whose revision
     * payload is [archived]: the real planner and writer, fakes only at the file store and the folder.
     */
    private suspend fun backedUp(archived: EditableDocumentElements, withSignature: Boolean): ByteArray {
        val tree = RunEncryptedBackupUseCaseTest.InMemoryDocumentTree()
        val exportStore = RunEncryptedBackupUseCaseTest.FakeSecureDocumentStore(
            File(root, "export").also(File::mkdirs), availableByDefault = true
        ).apply {
            add("secure/current.bdpdf", byteArrayOf(THREE_PAGES, 1))
            add("secure/source.bdpdf", byteArrayOf(THREE_PAGES))
        }
        val payload = EditableDocumentElementsCodec.encode(archived)
        val assets = object : RevisionAssetReader {
            override suspend fun elements(ref: DocumentTextArtifactRef): ByteArray? = payload.copyOf().takeIf { ref == Fixtures.ELEMENTS }
            override suspend fun signature(ref: DocumentThumbnailRef): ByteArray? = Fixtures.PNG.copyOf().takeIf { ref == Fixtures.SIGNATURE }
        }
        val snapshot = BackupWorkspaceSnapshot(
            documents = listOf(
                DocumentItem(
                    id = 7L, fileName = "Filled.pdf", fileUri = "secure/current.bdpdf", pdfPath = "secure/current.bdpdf",
                    thumbnailUri = null, createdAt = 1L, pageCount = 3, fileSizeBytes = 2L
                )
            ),
            folders = emptyList(),
            reminders = emptyList(),
            documentArtifactRefs = mapOf(7L to Fixtures.currentRef),
            documentRevisions = mapOf(
                7L to DocumentRevisionSnapshot(
                    7L, Fixtures.REVISION, Fixtures.SOURCE, Fixtures.CURRENT, Fixtures.ELEMENTS,
                    Fixtures.SIGNATURE.takeIf { withSignature }, null, null
                )
            ),
            sourcePdfPaths = mapOf(7L to "secure/source.bdpdf")
        )
        val useCase = RunEncryptedBackupUseCase(
            context = mock<Context> { on { cacheDir }.thenReturn(File(root, "cache").also(File::mkdirs)) },
            backupSnapshotRepository = object : BackupSnapshotRepository { override suspend fun snapshot() = snapshot },
            destinationWriter = BdbakDestinationWriter(tree),
            planner = BdbakBackupPlanner(exportStore, assets),
            savedSignatures = BdbakSavedSignatureAccess(FakeSavedSignatureRepository(), NoSignatureExpectedDecoder),
            dispatchers = backupDispatchers,
            clock = SystemDefaultZoneClock
        )
        val result = useCase(OperationalUri.from(tree.treeUri), WipeablePassword.from(PASSWORD.toCharArray()), includeSavedSignature = false)
        assertEquals(EncryptedBackupResult(exported = 1, skipped = 0, error = null), result)
        return tree.archiveBytes
    }

    private fun stage(archive: ByteArray): BdbakRestoreStageResult.Success =
        stagerFor(File(root, "staging-${System.nanoTime()}"))
            .stage(ByteArrayInputStream(archive), WipeablePassword.from(PASSWORD.toCharArray())) as BdbakRestoreStageResult.Success

    private fun storedBytes(encodedRef: String): ByteArray {
        val ref = requireNotNull(ArtifactRefCodec.decodeOrNull(encodedRef, ArtifactKind.DOCUMENT_PDF))
        return File(storage, "${ref.kind.token}-${ref.id.value}").readBytes()
    }

    private fun payloadBytes(encodedRef: String?, kind: EncryptedPayloadKind): ByteArray {
        val ref = requireNotNull(ArtifactRefCodec.decodeOrNull(encodedRef, kind.artifactKind))
        val (storedKind, bytes) = requireNotNull(payloads["${ref.kind.token}-${ref.id.value}"])
        assertEquals(kind, storedKind)
        return bytes
    }

    private val documents: RevisionArchiveRestoreDocumentRoles = mock<RevisionArchiveRestoreDocumentRoles>().also {
        whenever(it.getDocuments()).thenReturn(flowOf(emptyList()))
    }

    /** Real files, so what a commit copied is an observation; a first byte of [TWO_PAGES] or [THREE_PAGES] sets the page count. */
    private val store: SecureDocumentStore = mock<SecureDocumentStore>().also { store ->
        whenever(store.validatePdf(any())).doAnswer { call ->
            val file = File(call.getArgument<String>(0))
            val pages = when (file.readBytes().firstOrNull()) {
                TWO_PAGES -> 2
                THREE_PAGES -> 3
                else -> 1
            }
            PdfValidationResult.Valid(pageCount = pages, sizeBytes = file.length())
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
        var documents: List<RestoredDocumentWrite> = emptyList()
        var learning: RestoredLearningWrite? = null

        override suspend fun saveRestoredWorkspaceAtomically(
            folders: List<RestoredFolderWrite>,
            documents: List<RestoredDocumentWrite>,
            reminders: List<RestoredReminderWrite>,
            learning: RestoredLearningWrite
        ): RestoredWorkspaceIds {
            this.documents = documents
            this.learning = learning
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
        const val PASSWORD = "restore-password"
        const val TWO_PAGES: Byte = 2
        const val THREE_PAGES: Byte = 33
        const val REF_A = "dpdf:00000000-0000-4000-8000-000000000071"
        const val REF_B = "dpdf:00000000-0000-4000-8000-000000000072"
        const val REF_C = "dpdf:00000000-0000-4000-8000-000000000073"
        val CURRENT_PDF = byteArrayOf(1, 1, 1)
        val SOURCE_PDF = byteArrayOf(3, 3)
        val KDF = BdbakKdfParams(version = 1, iterations = BdbakFormatLimits.MIN_KDF_ITERATIONS, saltBytes = 16)
    }
}

/** The document roles the subject under test is built from, behind one mock. */
private interface RevisionArchiveRestoreDocumentRoles : DocumentOcrState, DocumentQueries
