package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRevisionSnapshot

import android.content.Context
import android.net.Uri
import com.rafaelpaula.beamdocs.backup.data.BackupDocumentChild
import com.rafaelpaula.beamdocs.backup.data.BackupDocumentTree
import com.rafaelpaula.beamdocs.backup.data.BDBAK_DOCUMENT_PDF_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_ELEMENTS_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_SIGNATURE_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_SOURCE_PDF_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_WORKSPACE_ENTRY_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_WORKSPACE_ENTRY_REF
import com.rafaelpaula.beamdocs.backup.data.BdbakArchiveCodec
import com.rafaelpaula.beamdocs.backup.data.BdbakBackupPlanner
import com.rafaelpaula.beamdocs.backup.data.BdbakSavedSignatureAccess
import com.rafaelpaula.beamdocs.backup.data.FakeSavedSignatureRepository
import com.rafaelpaula.beamdocs.backup.data.NoSignatureExpectedDecoder
import com.rafaelpaula.beamdocs.backup.data.FakeSignatureDecoder
import com.rafaelpaula.beamdocs.backup.data.testPng
import com.rafaelpaula.beamdocs.backup.data.BdbakRestorePlanResult
import com.rafaelpaula.beamdocs.backup.data.BdbakRestorePlanner
import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStageResult
import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStager
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayloadCodec
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceRevision
import com.rafaelpaula.beamdocs.backup.data.RevisionArchiveFixtures as Fixtures
import com.rafaelpaula.beamdocs.backup.data.BdbakDestinationWriter
import com.rafaelpaula.beamdocs.backup.data.BdbakParseResult
import com.rafaelpaula.beamdocs.backup.domain.BackupSnapshotRepository
import com.rafaelpaula.beamdocs.backup.domain.BackupWorkspaceSnapshot
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactKind
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.artifact.DocumentTextArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import com.rafaelpaula.beamdocs.documents.data.artifact.RevisionAssetReader
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

/** The production dispatchers the backup classes hard-coded before B2, so these tests keep their threading. */
private val backupDispatchers = CoroutineDispatchers(main = Dispatchers.Unconfined, io = Dispatchers.IO, default = Dispatchers.Default)

/** The pre-BK2c call shape: no saved signature asked for. */
private suspend operator fun RunEncryptedBackupUseCase.invoke(
    treeUri: OperationalUri,
    password: WipeablePassword
): EncryptedBackupResult = invoke(treeUri, password, includeSavedSignature = false)

private fun noSignatures() = BdbakSavedSignatureAccess(FakeSavedSignatureRepository(), NoSignatureExpectedDecoder)

class RunEncryptedBackupUseCaseTest {
    @Test fun cancellationDuringRevisionSnapshotPropagatesWithoutCreatingAnArchive() = runTest {
        val root = Files.createTempDirectory("bdbak-snapshot-cancel").toFile()
        val tree = InMemoryDocumentTree()
        val useCase = RunEncryptedBackupUseCase(mock<Context> { on { cacheDir }.thenReturn(root) },
            object : BackupSnapshotRepository {
                override suspend fun snapshot(): BackupWorkspaceSnapshot = throw kotlinx.coroutines.CancellationException("cancel")
            }, BdbakDestinationWriter(tree), BdbakBackupPlanner(FakeSecureDocumentStore(root), NoRevisionAssets), noSignatures(), dispatchers = backupDispatchers,
            clock = SystemDefaultZoneClock)
        try {
            useCase(OperationalUri.from(tree.treeUri), WipeablePassword.from("password123".toCharArray()))
            org.junit.Assert.fail("Snapshot cancellation must reach caller")
        } catch (_: kotlinx.coroutines.CancellationException) { }
        assertEquals(0, tree.createdCount)
    }

    /** `withContext` refuses a cancelled worker before its block, so the block's `finally` never runs. */
    @Test fun aRunCancelledBeforeItStartsStillWipesThePassword() = runTest {
        val root = Files.createTempDirectory("bdbak-cancel-before-start").toFile()
        val tree = InMemoryDocumentTree()
        val useCase = RunEncryptedBackupUseCase(mock<Context> { on { cacheDir }.thenReturn(root) },
            object : BackupSnapshotRepository {
                override suspend fun snapshot(): BackupWorkspaceSnapshot = error("never reached")
            }, BdbakDestinationWriter(tree), BdbakBackupPlanner(FakeSecureDocumentStore(root), NoRevisionAssets), noSignatures(), dispatchers = backupDispatchers,
            clock = SystemDefaultZoneClock)
        val password = WipeablePassword.from("password123".toCharArray())

        val worker = launch {
            currentCoroutineContext().job.cancel()
            useCase(OperationalUri.from(tree.treeUri), password)
        }
        worker.join()

        assertTrue(worker.isCancelled)
        assertTrue(password.isWiped())
        assertEquals(0, tree.createdCount)
    }

    @Test fun theWholeRunIsOneReaderFromTheSnapshotOnAndLeavesOnCancellation() = runTest {
        val root = Files.createTempDirectory("bdbak-reader-gate").toFile()
        val tree = InMemoryDocumentTree()
        val readers = ArtifactReaderGate()
        var idleAtSnapshot: Boolean? = null
        val useCase = RunEncryptedBackupUseCase(mock<Context> { on { cacheDir }.thenReturn(root) },
            object : BackupSnapshotRepository {
                override suspend fun snapshot(): BackupWorkspaceSnapshot {
                    idleAtSnapshot = readers.isIdle
                    throw kotlinx.coroutines.CancellationException("cancel")
                }
            }, BdbakDestinationWriter(tree), BdbakBackupPlanner(FakeSecureDocumentStore(root), NoRevisionAssets), noSignatures(), readers = readers, dispatchers = backupDispatchers,
            clock = SystemDefaultZoneClock)

        runCatching { useCase(OperationalUri.from(tree.treeUri), WipeablePassword.from("password123".toCharArray())) }

        assertEquals(false, idleAtSnapshot)
        assertTrue(readers.isIdle)
    }

    @Test fun anEditedDocumentTravelsWithItsSourceElementsAndSignatureInAV3Archive() = runTest {
        val root = Files.createTempDirectory("bdbak-revision-v3").toFile()
        val tree = InMemoryDocumentTree()
        val store = editedStore(root)
        val before = root.walkTopDown().filter { it.isFile }.map { it.name }.toSet()

        val result = editedUseCase(root, tree, store, FakeRevisionAssets())(
            OperationalUri.from(tree.treeUri), WipeablePassword.from(PASSWORD.toCharArray())
        )

        assertEquals(EncryptedBackupResult(exported = 1, skipped = 0, error = null), result)
        assertEquals("the run leaves no plaintext beside the archive", before, root.walkTopDown().filter { it.isFile }.map { it.name }.toSet())
        val staged = stage(root, tree.archiveBytes)
        assertEquals(4, staged.header.formatVersion)
        assertEquals(
            mapOf(
                BDBAK_WORKSPACE_ENTRY_REF to BDBAK_WORKSPACE_ENTRY_KIND,
                Fixtures.currentRef to BDBAK_DOCUMENT_PDF_KIND,
                Fixtures.sourceRef to BDBAK_SOURCE_PDF_KIND,
                Fixtures.elementsRef to BDBAK_ELEMENTS_KIND,
                Fixtures.signatureRef to BDBAK_SIGNATURE_KIND
            ),
            staged.manifest.entries.associate { it.ref to it.kind }
        )
        val workspace = requireNotNull(BdbakWorkspacePayloadCodec.decode(requireNotNull(staged.workspaceEntry).plainBytes))
        assertEquals(3, workspace.version)
        assertEquals(
            BdbakWorkspaceRevision(Fixtures.REVISION, Fixtures.sourceRef, Fixtures.elementsRef, Fixtures.signatureRef),
            workspace.documents.single().revision
        )
        assertArrayEquals(SOURCE_PDF, staged.entry(Fixtures.sourceRef).readBytes())
        assertArrayEquals(CURRENT_PDF, staged.entry(Fixtures.currentRef).readBytes())
        assertArrayEquals(Fixtures.payload(), staged.entry(Fixtures.elementsRef).readBytes())
        assertArrayEquals(Fixtures.PNG, staged.entry(Fixtures.signatureRef).readBytes())
        // What the writer produced is exactly what a restore accepts.
        val planned = BdbakRestorePlanner.plan(staged, NoSignatureExpectedDecoder) as BdbakRestorePlanResult.Ready
        assertEquals(Fixtures.REVISION, requireNotNull(planned.documents.single().revision).revision)
    }

    @Test fun aDocumentWhoseSourceIsCurrentKeepsTheSingleEntryShape() = runTest {
        val root = Files.createTempDirectory("bdbak-revision-reset").toFile()
        val tree = InMemoryDocumentTree()
        val snapshot = BackupWorkspaceSnapshot(
            listOf(document(7, "secure/current.bdpdf")), emptyList(), emptyList(),
            documentArtifactRefs = mapOf(7L to Fixtures.sourceRef),
            documentRevisions = mapOf(7L to DocumentRevisionSnapshot(7, 3, Fixtures.SOURCE, null, null, null, null, null))
        )
        val useCase = RunEncryptedBackupUseCase(mock<Context> { on { cacheDir }.thenReturn(root) },
            object : BackupSnapshotRepository { override suspend fun snapshot() = snapshot },
            BdbakDestinationWriter(tree), BdbakBackupPlanner(FakeSecureDocumentStore(root, availableByDefault = true), FakeRevisionAssets()), noSignatures(), dispatchers = backupDispatchers,
            clock = SystemDefaultZoneClock)

        val result = useCase(OperationalUri.from(tree.treeUri), WipeablePassword.from(PASSWORD.toCharArray()))

        assertEquals(null, result.error)
        val parsed = BdbakArchiveCodec.parse(tree.archiveBytes) as BdbakParseResult.Success
        assertEquals(listOf(BDBAK_WORKSPACE_ENTRY_KIND, BDBAK_DOCUMENT_PDF_KIND), parsed.manifest.entries.map { it.kind })
    }

    @Test fun anEditedDocumentWithAnUnreadableOrForeignPayloadIsSkippedNeverFlattened() = runTest {
        listOf(
            FakeRevisionAssets(elements = null),
            FakeRevisionAssets(signature = null),
            FakeRevisionAssets(elements = Fixtures.payload(source = Fixtures.OTHER_SOURCE)),
            FakeRevisionAssets(elements = Fixtures.payload(revision = Fixtures.REVISION + 1)),
            FakeRevisionAssets(elements = Fixtures.payload(signature = Fixtures.OTHER_SIGNATURE)),
            FakeRevisionAssets(elements = Fixtures.payload(signature = null))
        ).forEachIndexed { index, assets ->
            val root = Files.createTempDirectory("bdbak-revision-skip-$index").toFile()
            val tree = InMemoryDocumentTree()
            val store = editedStore(root).apply { add("secure/plain.bdpdf", byteArrayOf(7)) }

            val result = editedUseCase(root, tree, store, assets, plainDocument = document(8, "secure/plain.bdpdf"))(
                OperationalUri.from(tree.treeUri), WipeablePassword.from(PASSWORD.toCharArray())
            )

            assertEquals("case $index", EncryptedBackupResult(exported = 1, skipped = 1, error = null), result)
            val parsed = BdbakArchiveCodec.parse(tree.archiveBytes) as BdbakParseResult.Success
            assertEquals("case $index", listOf(BDBAK_WORKSPACE_ENTRY_KIND, BDBAK_DOCUMENT_PDF_KIND), parsed.manifest.entries.map { it.kind })
            assertTrue("case $index", parsed.manifest.entries.none { it.ref == Fixtures.currentRef })
        }
    }

    @Test fun theEntryBudgetCountsEveryRevisionEntryNotDocuments() = runTest {
        val root = Files.createTempDirectory("bdbak-revision-budget").toFile()
        val tree = InMemoryDocumentTree()
        val store = editedStore(root)
        // 1 995 plain documents + one edited (4 entries) = 1 999 entries: the last free slot.
        val fits = editedUseCase(root, tree, store, FakeRevisionAssets(), plainDocuments = 1_995)(
            OperationalUri.from(tree.treeUri), WipeablePassword.from(PASSWORD.toCharArray())
        )
        assertEquals(null, fits.error)
        assertEquals(1_996, fits.exported)

        val overTree = InMemoryDocumentTree()
        val over = editedUseCase(root, overTree, editedStore(root), FakeRevisionAssets(), plainDocuments = 1_996)(
            OperationalUri.from(overTree.treeUri), WipeablePassword.from(PASSWORD.toCharArray())
        )
        assertEquals(EncryptedBackupError.TOO_MANY_DOCUMENTS, over.error)
        assertEquals(0, overTree.createdCount)
    }

    @Test
    fun maximumDocumentBoundary_succeedsWithWorkspaceEntry() = runTest {
        val root = Files.createTempDirectory("bdbak-usecase-max").toFile()
        val tree = InMemoryDocumentTree()
        val useCase = RunEncryptedBackupUseCase(
            context = mock<Context> { on { cacheDir }.thenReturn(root) },
            backupSnapshotRepository = StaticSnapshotRepository(documentCount = 1_999),
            destinationWriter = BdbakDestinationWriter(tree),
            planner = BdbakBackupPlanner(FakeSecureDocumentStore(root, availableByDefault = true), NoRevisionAssets),
            savedSignatures = noSignatures(),
            dispatchers = backupDispatchers,
            clock = SystemDefaultZoneClock
        )

        val result = useCase(
            treeUri = OperationalUri.from(tree.treeUri),
            password = WipeablePassword.from("password123".toCharArray())
        )

        assertEquals(null, result.error)
        assertEquals(1_999, result.exported)
        val parsed = BdbakArchiveCodec.parse(tree.archiveBytes) as BdbakParseResult.Success
        assertEquals(2_000, parsed.manifest.entries.size)
        assertEquals(1, parsed.manifest.entries.count { it.ref == "workspace_metadata" })
    }

    @Test
    fun tooManyDocuments_returnsDedicatedErrorBeforeCreatingDestination() = runTest {
        val root = Files.createTempDirectory("bdbak-usecase-limit").toFile()
        val tree = InMemoryDocumentTree()
        val useCase = RunEncryptedBackupUseCase(
            context = mock<Context> { on { cacheDir }.thenReturn(root) },
            backupSnapshotRepository = StaticSnapshotRepository(documentCount = 2_000),
            destinationWriter = BdbakDestinationWriter(tree),
            planner = BdbakBackupPlanner(FakeSecureDocumentStore(root, availableByDefault = true), NoRevisionAssets),
            savedSignatures = noSignatures(),
            dispatchers = backupDispatchers,
            clock = SystemDefaultZoneClock
        )

        val result = useCase(
            treeUri = OperationalUri.from(tree.treeUri),
            password = WipeablePassword.from("password123".toCharArray())
        )

        assertEquals(EncryptedBackupError.TOO_MANY_DOCUMENTS, result.error)
        assertEquals(0, result.exported)
        assertEquals(0, tree.createdCount)
    }

    @Test
    fun documentMissingDuringPrePass_isSkippedAndNeverDeclaredInArchive() = runTest {
        val root = Files.createTempDirectory("bdbak-usecase-skip").toFile()
        val tree = InMemoryDocumentTree()
        val store = FakeSecureDocumentStore(root).apply {
            add("secure/present.bdpdf", byteArrayOf(1, 2, 3))
        }
        val useCase = RunEncryptedBackupUseCase(
            context = mock<Context> { on { cacheDir }.thenReturn(root) },
            backupSnapshotRepository = MutatingSnapshotRepository(
                documents = listOf(
                    document(1L, "secure/present.bdpdf"),
                    document(2L, "secure/deleted.bdpdf")
                ),
                onSnapshot = { store.missing += "secure/deleted.bdpdf" }
            ),
            destinationWriter = BdbakDestinationWriter(tree),
            planner = BdbakBackupPlanner(store, NoRevisionAssets),
            savedSignatures = noSignatures(),
            dispatchers = backupDispatchers,
            clock = SystemDefaultZoneClock
        )

        val result = useCase(
            treeUri = OperationalUri.from(tree.treeUri),
            password = WipeablePassword.from("password123".toCharArray())
        )

        assertEquals(null, result.error)
        assertEquals(1, result.exported)
        assertEquals(1, result.skipped)
        assertTrue(tree.finalNames.single().endsWith(".bdbak"))
        val parsed = BdbakArchiveCodec.parse(tree.archiveBytes)
        assertTrue(parsed is BdbakParseResult.Success)
        assertTrue(
            (parsed as BdbakParseResult.Success).manifest.entries.none { it.ref == "document_2_pdf" }
        )
    }

    @Test
    fun migratedDocument_preservesItsArtifactRefInTheArchive() = runTest {
        val root = Files.createTempDirectory("bdbak-usecase-artifact-ref").toFile()
        val tree = InMemoryDocumentTree()
        val artifactRef = "dpdf:00000000-0000-4000-8000-000000000007"
        val useCase = RunEncryptedBackupUseCase(
            context = mock<Context> { on { cacheDir }.thenReturn(root) },
            backupSnapshotRepository = object : BackupSnapshotRepository {
                override suspend fun snapshot() = BackupWorkspaceSnapshot(
                    documents = listOf(document(7L, "secure/7.bdpdf")),
                    folders = emptyList(),
                    reminders = emptyList(),
                    documentArtifactRefs = mapOf(7L to artifactRef)
                )
            },
            destinationWriter = BdbakDestinationWriter(tree),
            planner = BdbakBackupPlanner(FakeSecureDocumentStore(root, availableByDefault = true), NoRevisionAssets),
            savedSignatures = noSignatures(),
            dispatchers = backupDispatchers,
            clock = SystemDefaultZoneClock
        )

        val result = useCase(
            treeUri = OperationalUri.from(tree.treeUri),
            password = WipeablePassword.from("password123".toCharArray())
        )

        assertEquals(null, result.error)
        val parsed = BdbakArchiveCodec.parse(tree.archiveBytes) as BdbakParseResult.Success
        assertTrue(parsed.manifest.entries.any { it.ref == artifactRef })
    }

    /** BK2c: the opt-in archives the saved signature inside the encrypted workspace entry only. */
    @Test fun anOptedInSignatureTravelsInTheWorkspaceEntryAndNowhereElse() = runTest {
        val root = Files.createTempDirectory("bdbak-signature-in").toFile()
        val tree = InMemoryDocumentTree()
        val png = testPng(width = 6, height = 2)
        val signatures = BdbakSavedSignatureAccess(FakeSavedSignatureRepository(saved = png.copyOf()), FakeSignatureDecoder())

        val result = editedUseCase(root, tree, editedStore(root), FakeRevisionAssets(), signatures = signatures)(
            OperationalUri.from(tree.treeUri), WipeablePassword.from(PASSWORD.toCharArray()), includeSavedSignature = true
        )

        assertEquals(EncryptedBackupResult(exported = 1, skipped = 0, error = null, signatureSkipped = false), result)
        val parsed = BdbakArchiveCodec.parse(tree.archiveBytes) as BdbakParseResult.Success
        assertEquals("no entry of its own in the plaintext manifest", 5, parsed.manifest.entries.size)
        val staged = stage(root, tree.archiveBytes)
        val workspace = requireNotNull(BdbakWorkspacePayloadCodec.decode(requireNotNull(staged.workspaceEntry).plainBytes))
        assertArrayEquals(png, requireNotNull(workspace.savedSignature).bytes)
        val planned = BdbakRestorePlanner.plan(staged, FakeSignatureDecoder()) as BdbakRestorePlanResult.Ready
        assertArrayEquals("restore accepts what export wrote", png, requireNotNull(planned.savedSignature).bytes)
    }

    /** Opt-in but the signature cannot be read: the archive is still complete and the skip is its own issue. */
    @Test fun anUnreadableOptedInSignatureStillWritesAValidArchiveAndReportsTheSkip() = runTest {
        listOf(
            FakeSavedSignatureRepository(saved = testPng(), readFails = true),
            FakeSavedSignatureRepository(saved = null),
            FakeSavedSignatureRepository(saved = "not a png".toByteArray())
        ).forEachIndexed { index, repository ->
            val root = Files.createTempDirectory("bdbak-signature-skip-$index").toFile()
            val tree = InMemoryDocumentTree()
            val signatures = BdbakSavedSignatureAccess(repository, FakeSignatureDecoder())

            val result = editedUseCase(root, tree, editedStore(root), FakeRevisionAssets(), signatures = signatures)(
                OperationalUri.from(tree.treeUri), WipeablePassword.from(PASSWORD.toCharArray()), includeSavedSignature = true
            )

            assertEquals("case $index", EncryptedBackupResult(exported = 1, skipped = 0, error = null, signatureSkipped = true), result)
            assertTrue("case $index", result.hasIssues)
            val staged = stage(root, tree.archiveBytes)
            assertNull("case $index", BdbakWorkspacePayloadCodec.decode(requireNotNull(staged.workspaceEntry).plainBytes)?.savedSignature)
            assertTrue("case $index", BdbakRestorePlanner.plan(staged, NoSignatureExpectedDecoder) is BdbakRestorePlanResult.Ready)
        }
    }

    /** Switch off with a saved signature and a signed editable revision: the document stays editable, no signature travels. */
    @Test fun withoutTheOptInNoSignatureIsReadOrWrittenAndTheSignedRevisionStaysEditable() = runTest {
        val root = Files.createTempDirectory("bdbak-signature-off").toFile()
        val tree = InMemoryDocumentTree()
        val decoder = FakeSignatureDecoder()
        val signatures = BdbakSavedSignatureAccess(FakeSavedSignatureRepository(saved = testPng()), decoder)

        val result = editedUseCase(root, tree, editedStore(root), FakeRevisionAssets(), signatures = signatures)(
            OperationalUri.from(tree.treeUri), WipeablePassword.from(PASSWORD.toCharArray()), includeSavedSignature = false
        )

        assertEquals(EncryptedBackupResult(exported = 1, skipped = 0, error = null, signatureSkipped = false), result)
        assertEquals(0, decoder.calls)
        val staged = stage(root, tree.archiveBytes)
        assertFalse(requireNotNull(staged.workspaceEntry).plainBytes.decodeToString().contains("savedSignature"))
        val planned = BdbakRestorePlanner.plan(staged, NoSignatureExpectedDecoder) as BdbakRestorePlanResult.Ready
        assertNull(planned.savedSignature)
        assertEquals(Fixtures.REVISION, requireNotNull(planned.documents.single().revision).revision)
        assertArrayEquals(Fixtures.PNG, staged.entry(Fixtures.signatureRef).readBytes())
    }

    /** Restore holds the workspace entry in memory, so export refuses one above that bound. */
    @Test fun aWorkspacePayloadOverTheInMemoryLimitIsRefusedWithoutAnArchive() = runTest {
        val root = Files.createTempDirectory("bdbak-workspace-limit").toFile()
        val tree = InMemoryDocumentTree()
        val longTitle = "T".repeat(10_000)
        val documents = (1..1_800L).map { document(it, "secure/$it.bdpdf").copy(fileName = "$longTitle $it.pdf") }
        val useCase = RunEncryptedBackupUseCase(
            context = mock<Context> { on { cacheDir }.thenReturn(root) },
            backupSnapshotRepository = StaticSnapshotRepository(documents = documents),
            destinationWriter = BdbakDestinationWriter(tree),
            planner = BdbakBackupPlanner(FakeSecureDocumentStore(root, availableByDefault = true), NoRevisionAssets),
            savedSignatures = noSignatures(),
            dispatchers = backupDispatchers,
            clock = SystemDefaultZoneClock
        )

        val result = useCase(OperationalUri.from(tree.treeUri), WipeablePassword.from(PASSWORD.toCharArray()))

        assertEquals(EncryptedBackupError.LIBRARY_TOO_LARGE, result.error)
        assertEquals(0, tree.createdCount)
    }

    private fun editedStore(root: File) = FakeSecureDocumentStore(root, availableByDefault = true).apply {
        add("secure/current.bdpdf", CURRENT_PDF)
        add("secure/source.bdpdf", SOURCE_PDF)
    }

    private fun editedUseCase(
        root: File,
        tree: InMemoryDocumentTree,
        store: FakeSecureDocumentStore,
        assets: RevisionAssetReader,
        plainDocument: DocumentItem? = null,
        plainDocuments: Int = 0,
        signatures: BdbakSavedSignatureAccess = noSignatures()
    ): RunEncryptedBackupUseCase {
        val plain = listOfNotNull(plainDocument) + (1..plainDocuments).map { document(100L + it, "secure/plain-$it.bdpdf") }
        val snapshot = BackupWorkspaceSnapshot(
            documents = listOf(document(7, "secure/current.bdpdf")) + plain,
            folders = emptyList(),
            reminders = emptyList(),
            documentArtifactRefs = mapOf(7L to Fixtures.currentRef),
            documentRevisions = mapOf(
                7L to DocumentRevisionSnapshot(
                    7, Fixtures.REVISION, Fixtures.SOURCE, Fixtures.CURRENT, Fixtures.ELEMENTS, Fixtures.SIGNATURE, null, null
                )
            ),
            sourcePdfPaths = mapOf(7L to "secure/source.bdpdf")
        )
        return RunEncryptedBackupUseCase(
            mock<Context> { on { cacheDir }.thenReturn(root) },
            object : BackupSnapshotRepository { override suspend fun snapshot() = snapshot },
            BdbakDestinationWriter(tree), BdbakBackupPlanner(store, assets), signatures,
            dispatchers = backupDispatchers,
            clock = SystemDefaultZoneClock
        )
    }

    private fun stage(root: File, archive: ByteArray): BdbakRestoreStageResult.Success =
        BdbakRestoreStager(File(root, "staging-${archive.size}"))
            .stage(ByteArrayInputStream(archive), WipeablePassword.from(PASSWORD.toCharArray())) as BdbakRestoreStageResult.Success

    private fun BdbakRestoreStageResult.Success.entry(ref: String): File =
        entries.single { it.manifestEntry.ref == ref }.plainFile

    private class FakeRevisionAssets(
        private val elements: ByteArray? = Fixtures.payload(),
        private val signature: ByteArray? = Fixtures.PNG
    ) : RevisionAssetReader {
        override suspend fun elements(ref: DocumentTextArtifactRef): ByteArray? =
            elements?.takeIf { ref == Fixtures.ELEMENTS }?.copyOf()

        override suspend fun signature(ref: DocumentThumbnailRef): ByteArray? =
            signature?.takeIf { ref == Fixtures.SIGNATURE }?.copyOf()
    }

    private object NoRevisionAssets : RevisionAssetReader {
        override suspend fun elements(ref: DocumentTextArtifactRef): ByteArray? = null
        override suspend fun signature(ref: DocumentThumbnailRef): ByteArray? = null
    }

    private class StaticSnapshotRepository(
        private val documents: List<DocumentItem> = emptyList(),
        documentCount: Int = documents.size
    ) : BackupSnapshotRepository {
        private val snapshotDocuments = if (documents.isNotEmpty()) {
            documents
        } else {
            (1..documentCount).map { index -> document(index.toLong(), "secure/$index.bdpdf") }
        }

        override suspend fun snapshot(): BackupWorkspaceSnapshot = BackupWorkspaceSnapshot(
            documents = snapshotDocuments,
            folders = emptyList(),
            reminders = emptyList()
        )
    }

    private class MutatingSnapshotRepository(
        private val documents: List<DocumentItem>,
        private val onSnapshot: () -> Unit
    ) : BackupSnapshotRepository {
        override suspend fun snapshot(): BackupWorkspaceSnapshot {
            val snapshot = BackupWorkspaceSnapshot(
                documents = documents,
                folders = emptyList(),
                reminders = emptyList()
            )
            onSnapshot()
            return snapshot
        }
    }

    private class FakeSecureDocumentStore(
        private val root: File,
        private val availableByDefault: Boolean = false
    ) : SecureDocumentStore {
        override fun saveTextArtifact(documentId: Long, kind: SecureTextArtifactKind, text: String): String? =
            error("text artifact call on a PDF-only test double")

        override fun readTextArtifact(ref: String?): String? = error("text artifact call on a PDF-only test double")

        override fun deleteTextArtifact(ref: String?) {
            error("text artifact call on a PDF-only test double")
        }

        private val files = mutableMapOf<String, File>()
        val missing = mutableSetOf<String>()

        fun add(path: String, bytes: ByteArray) {
            files[path] = root.resolve(path.substringAfterLast('/')).also { it.writeBytes(bytes) }
        }

        override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = null
        override fun securePdf(plainPdfPath: String): String? = null
        override fun <T> withReadablePdf(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: (File) -> T
        ): T? = readableFile(pdfPath)?.let(block)

        override suspend fun <T> withReadablePdfSuspending(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: suspend (File) -> T
        ): T? = readableFile(pdfPath)?.let { block(it) }

        override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? = null
        override fun isSecurePath(path: String): Boolean = path.startsWith("secure/")
        override fun exists(path: String): Boolean =
            path !in missing && (path in files || availableByDefault)

        override fun plaintextSizeOf(path: String): Long? = when {
            !exists(path) -> null
            path in files -> files.getValue(path).length()
            else -> 1L
        }

        private fun readableFile(path: String): File? {
            if (!exists(path)) return null
            return files.getOrPut(path) {
                root.resolve("generated-${path.hashCode()}.pdf").also { it.writeBytes(byteArrayOf(1)) }
            }
        }
        override fun validatePdf(pdfPath: String): PdfValidationResult =
            PdfValidationResult.Valid(pageCount = 1, sizeBytes = files[pdfPath]?.length() ?: 0L)

        override fun generateThumbnail(pdfPath: String): String? = null
        override fun renamePdf(currentPath: String, newName: String): String? = null
        override fun createDocumentFile(fileName: String): File = root.resolve(fileName)
        override fun deleteArtifact(path: String): Boolean = true
    }

    private class InMemoryDocumentTree : BackupDocumentTree {
        val treeUri: Uri = mock()
        private val rootUri: Uri = mock()
        private val nodes = linkedMapOf<Uri, String>()
        private val streams = mutableMapOf<Uri, ByteArrayOutputStream>()
        var createdCount: Int = 0
            private set
        val finalNames: List<String>
            get() = nodes.values.filter { it.endsWith(".bdbak") }
        val archiveBytes: ByteArray
            get() = streams.values.single().toByteArray()

        override fun hasPersistedWritePermission(treeUri: Uri): Boolean = true
        override fun rootDocumentUri(treeUri: Uri): Uri = rootUri
        override fun findChild(parentUri: Uri, displayName: String, mimeType: String): Uri? = null
        override fun listChildren(parentUri: Uri): List<BackupDocumentChild> =
            nodes.map { (uri, name) -> BackupDocumentChild(uri, name, "application/octet-stream") }

        override fun createDocument(parentUri: Uri, mimeType: String, displayName: String): Uri {
            createdCount += 1
            return mock<Uri>().also { nodes[it] = displayName }
        }

        override fun renameDocument(uri: Uri, displayName: String): Uri? =
            uri.takeIf { it in nodes }?.also { nodes[it] = displayName }

        override fun openOutputStream(uri: Uri, mode: String) =
            ByteArrayOutputStream().also { streams[uri] = it }
        override fun queryDisplayName(uri: Uri): String? = nodes[uri]
        override fun querySize(uri: Uri): Long? = null
        override fun deleteDocument(uri: Uri) { nodes.remove(uri) }
    }

    private companion object {
        const val PASSWORD = "password123"
        val CURRENT_PDF = byteArrayOf(1, 2, 3, 4)
        val SOURCE_PDF = byteArrayOf(5, 6, 7)

        fun document(id: Long, fileUri: String): DocumentItem = DocumentItem(
            id = id,
            fileName = "Document $id.pdf",
            fileUri = fileUri,
            pdfPath = fileUri,
            thumbnailUri = null,
            createdAt = id,
            pageCount = 1,
            fileSizeBytes = 3L
        )
    }
}
