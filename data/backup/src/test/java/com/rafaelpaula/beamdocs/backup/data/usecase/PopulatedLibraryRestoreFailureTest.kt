package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.backup.data.BDBAK_DOCUMENT_PDF_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_ELEMENTS_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_SIGNATURE_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_SOURCE_PDF_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_WORKSPACE_ENTRY_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_WORKSPACE_ENTRY_REF
import com.rafaelpaula.beamdocs.backup.data.BdbakArchiveCodec
import com.rafaelpaula.beamdocs.backup.data.BdbakParseResult
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceDocument
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayload
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayloadBuilder
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspaceRevision
import com.rafaelpaula.beamdocs.backup.data.RevisionArchiveFixtures as Fixtures
import com.rafaelpaula.beamdocs.backup.data.RevisionArchiveFixtures.layoutSize
import com.rafaelpaula.beamdocs.backup.data.RevisionArchiveFixtures.withInt
import com.rafaelpaula.beamdocs.backup.data.SCANNED_ORIGIN
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayloadCodec
import com.rafaelpaula.beamdocs.backup.data.usecase.PopulatedLibrary.Companion.DOCUMENT_A
import com.rafaelpaula.beamdocs.backup.domain.BackupWorkspaceSnapshot
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreSignatureOutcome
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files

/**
 * BK3 on the JVM: a refused or cancelled `.bdbak` restore into a populated library leaves every
 * folder, document, reminder, learning row, file and the saved signature as they were, and leaves no
 * plaintext behind. Each case runs the production chain from the archive bytes on
 * ([PopulatedLibrary]); the device twin is `BdbakRestoreFailureDeviceTest` in `:app`.
 */
class PopulatedLibraryRestoreFailureTest {
    private val root = Files.createTempDirectory("bdbak-populated-library").toFile()
    private val library = PopulatedLibrary(root)
    private val before = library.state()

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    /** The control: the same archive restores, so every failure below comes from its own damage. */
    @Test
    fun theUndamagedArchiveRestoresAndTheStateSeesIt() = runTest {
        val result = library.restore(ByteArrayInputStream(PopulatedLibrary.archive()))

        assertEquals(EncryptedRestoreResult(2, 0, null, EncryptedRestoreSignatureOutcome.KEPT_LOCAL), result)
        val after = library.state()
        assertEquals(before.documents.size + 2, after.documents.size)
        assertEquals(before.folders.size + 1, after.folders.size)
        assertEquals(before.reminders.size + 1, after.reminders.size)
        assertEquals(before.learning.size + 1, after.learning.size)
        assertEquals(before.savedSignature, after.savedSignature)
        assertNotEquals(before, after)
        assertEquals(emptyList<String>(), library.residue())
    }

    @Test
    fun aWrongPasswordLeavesTheLibraryUnchanged() = runTest {
        val result = library.restore(ByteArrayInputStream(PopulatedLibrary.archive()), password = "not-the-password")

        assertEquals(EncryptedRestoreResult(0, 0, EncryptedRestoreError.WRONG_PASSWORD), result)
        assertUnchangedAndNothingReserved()
    }

    /**
     * One flipped byte inside the last entry's ciphertext: authentication fails for that entry after
     * the earlier ones authenticated, so it is reported as damage, never as a wrong password (BK4b).
     */
    @Test
    fun aDamagedArchiveLeavesTheLibraryUnchanged() = runTest {
        val archive = PopulatedLibrary.archive()
        archive[archive.size - 8] = (archive[archive.size - 8].toInt() xor 0x5A).toByte()

        val result = library.restore(ByteArrayInputStream(archive))

        assertEquals(EncryptedRestoreResult(0, 0, EncryptedRestoreError.DAMAGED_ARCHIVE), result)
        assertUnchangedAndNothingReserved()
    }

    /** BK4b: nothing authenticated before the first entry, so its damage stays a wrong-password result. */
    @Test
    fun aDamagedFirstEntryStaysAWrongPassword() = runTest {
        val parsed = BdbakArchiveCodec.parse(PopulatedLibrary.archive()) as BdbakParseResult.Success
        val entries = parsed.encryptedEntries.mapIndexed { index, entry ->
            if (index != 0) {
                entry
            } else {
                entry.copy(cipherText = entry.cipherText.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 0x5A).toByte() })
            }
        }
        val archive = BdbakArchiveCodec.build(header = parsed.header, manifest = parsed.manifest, encryptedEntries = entries)

        val result = library.restore(ByteArrayInputStream(archive))

        assertEquals(EncryptedRestoreResult(0, 0, EncryptedRestoreError.WRONG_PASSWORD), result)
        assertUnchangedAndNothingReserved()
    }

    @Test
    fun aTruncatedArchiveLeavesTheLibraryUnchanged() = runTest {
        val archive = PopulatedLibrary.archive()

        val result = library.restore(ByteArrayInputStream(archive.copyOf(archive.size * 2 / 3)))

        assertNotNull(result.error)
        assertEquals(0, result.restored)
        assertUnchangedAndNothingReserved()
    }

    /**
     * The source dies while the archive is being staged, after the first entries were decrypted to
     * the staging directory, and the caller is cancelled with it.
     */
    @Test
    fun cancellationDuringStagingLeavesTheLibraryUnchangedAndNoStagedPlaintext() = runTest {
        val archive = PopulatedLibrary.archive()
        lateinit var caller: Job
        var stagedWhenCancelled = -1
        val source = StoppingInputStream(archive, stopAt = archive.size - 8) {
            stagedWhenCancelled = library.stagingDir.listFiles().orEmpty().size
            caller.cancel()
        }
        var result: EncryptedRestoreResult? = null

        caller = launch { result = library.restore(source) }
        caller.join()

        assertTrue(caller.isCancelled)
        assertNull(result)
        assertTrue("the cancellation must hit a staging that already holds plaintext", stagedWhenCancelled > 0)
        assertUnchangedAndNothingReserved()
    }

    /**
     * The commit reserved every ref and is stopped before the first file copy, so before the library
     * transaction. The reserved refs are retired (the `DELETED` registry rows the device test
     * allows), nothing else changes.
     */
    @Test
    fun cancellationAfterTheReservationLeavesTheLibraryUnchanged() = runTest {
        lateinit var caller: Job
        library.beforeCopy = {
            caller.cancel()
            throw CancellationException("cancelled after the reservation")
        }
        var result: EncryptedRestoreResult? = null

        caller = launch { result = library.restore(ByteArrayInputStream(PopulatedLibrary.archive())) }
        caller.join()

        assertTrue(caller.isCancelled)
        assertNull(result)
        assertEquals("the restore reached its reservation", 1, library.commitStore.reserveCalls)
        assertTrue(library.commitStore.reservedArtifacts > 0)
        assertEquals("every reserved ref is retired", library.commitStore.reservedArtifacts, library.commitStore.retired.size)
        assertEquals(before, library.state())
        assertEquals(emptyList<String>(), library.residue())
    }

    /** BK3 reader: an authenticated v4 archive with a `sourceType` outside the set never reserves. */
    @Test
    fun anAuthenticatedArchiveWithAnUnknownSourceTypeIsAnInvalidArchiveBeforeAnyReservation() = runTest {
        val valid = BdbakWorkspacePayloadCodec.encode(PopulatedLibrary.archivedPayload()).decodeToString()
        check(valid.contains(SCAN_SOURCE)) { "fixture drifted" }
        val camera = valid.replaceFirst(SCAN_SOURCE, "\"sourceType\":\"camera\"").toByteArray()

        val result = library.restore(ByteArrayInputStream(PopulatedLibrary.archive(workspace = camera)))

        assertEquals(EncryptedRestoreResult(0, 2, EncryptedRestoreError.INVALID_ARCHIVE), result)
        assertUnchangedAndNothingReserved()
    }

    /** BK3 writer: a local row holding `camera` exports as `restore`, restores, and keeps its value. */
    @Test
    fun aLocalRowWithAnUnknownSourceTypeExportsAsRestoreAndRestores() = runTest {
        val local = DocumentItem(id = 1L, fileName = "Synthetic camera.pdf", thumbnailUri = null, createdAt = 1L, pageCount = 1, sourceType = "camera")
        val payload = BdbakWorkspacePayloadBuilder.build(
            snapshot = BackupWorkspaceSnapshot(documents = listOf(local), folders = emptyList(), reminders = emptyList()),
            folderRefById = emptyMap(),
            documentRefById = mapOf(1L to DOCUMENT_A)
        )
        val archive = PopulatedLibrary.writeArchive(
            listOf(
                Triple(BDBAK_WORKSPACE_ENTRY_REF, BDBAK_WORKSPACE_ENTRY_KIND, BdbakWorkspacePayloadCodec.encode(payload)),
                Triple(DOCUMENT_A, BDBAK_DOCUMENT_PDF_KIND, byteArrayOf(1, 1, 1))
            )
        )

        val result = library.restore(ByteArrayInputStream(archive))

        assertEquals(EncryptedRestoreResult(1, 0, null, EncryptedRestoreSignatureOutcome.NOT_IN_ARCHIVE), result)
        assertEquals(SOURCE_TYPE_RESTORE, library.state().documents.last().sourceType)
        assertEquals("the substitute exists only in the archive", "camera", local.sourceType)
    }

    /**
     * Page tools R4 (A1b): an authenticated archive whose only defect is a 45 degree turn in the page
     * layout of the edited document's revision payload. A valid document comes before it in the same
     * archive, so a restore that kept the first one would change the state: it must change nothing.
     */
    @Test
    fun anAuthenticatedArchiveWithABrokenPageLayoutRefusesTheWholeRestore() = runTest {
        val rotationOfThePage = Fixtures.LAYOUT_OFFSET + 4 + 4
        assertEquals("the layout starts where the offset assumes", 1, Fixtures.payload().layoutSize())
        val edited = BdbakWorkspaceDocument(
            Fixtures.currentRef, "Synthetic edited.pdf", 1L, 1, 4L, null, false,
            BdbakWorkspaceRevision(Fixtures.REVISION, Fixtures.sourceRef, Fixtures.elementsRef, Fixtures.signatureRef),
            SCANNED_ORIGIN
        )
        val workspace = BdbakWorkspacePayload(
            documents = listOf(BdbakWorkspaceDocument(DOCUMENT_A, "Synthetic valid.pdf", 1L, 1, 3L, null, false, origin = SCANNED_ORIGIN), edited)
        )
        val archive = PopulatedLibrary.writeArchive(
            listOf(
                Triple(BDBAK_WORKSPACE_ENTRY_REF, BDBAK_WORKSPACE_ENTRY_KIND, BdbakWorkspacePayloadCodec.encode(workspace)),
                Triple(DOCUMENT_A, BDBAK_DOCUMENT_PDF_KIND, byteArrayOf(1, 1, 1)),
                Triple(Fixtures.currentRef, BDBAK_DOCUMENT_PDF_KIND, byteArrayOf(1, 1)),
                Triple(Fixtures.sourceRef, BDBAK_SOURCE_PDF_KIND, byteArrayOf(2, 2)),
                Triple(Fixtures.elementsRef, BDBAK_ELEMENTS_KIND, Fixtures.payload().withInt(rotationOfThePage, 45)),
                Triple(Fixtures.signatureRef, BDBAK_SIGNATURE_KIND, Fixtures.PNG)
            )
        )

        val result = library.restore(ByteArrayInputStream(archive))

        assertEquals(EncryptedRestoreResult(0, 2, EncryptedRestoreError.COMMIT_FAILED), result)
        assertUnchangedAndNothingReserved()
    }

    private fun assertUnchangedAndNothingReserved() {
        assertEquals(before, library.state())
        assertEquals(0, library.commitStore.reserveCalls)
        assertTrue(library.commitStore.retired.isEmpty())
        assertEquals(emptyList<String>(), library.residue())
    }

    /** Hands out [bytes] up to [stopAt], then runs [onStop] once and fails like a source that went away. */
    private class StoppingInputStream(
        private val bytes: ByteArray,
        private val stopAt: Int,
        private val onStop: () -> Unit
    ) : InputStream() {
        private var position = 0
        private var stopped = false

        override fun read(): Int {
            val buffer = ByteArray(1)
            return if (read(buffer, 0, 1) < 0) -1 else buffer[0].toInt() and 0xFF
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (position >= stopAt) {
                if (!stopped) onStop()
                stopped = true
                throw IOException("source gone")
            }
            val count = minOf(length, stopAt - position)
            System.arraycopy(bytes, position, buffer, offset, count)
            position += count
            return count
        }
    }

    private companion object {
        const val SCAN_SOURCE = "\"sourceType\":\"scan\""
    }
}
