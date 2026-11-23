package com.rafaelpaula.beamdocs.backup.data.usecase

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.rafaelpaula.beamdocs.backup.data.BDBAK_DOCUMENT_PDF_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_FORMAT_VERSION
import com.rafaelpaula.beamdocs.backup.data.BdbakEntryPlan
import com.rafaelpaula.beamdocs.backup.data.BdbakFormatLimits
import com.rafaelpaula.beamdocs.backup.data.BdbakKdfParams
import com.rafaelpaula.beamdocs.backup.data.BdbakRestoreStageResult
import com.rafaelpaula.beamdocs.backup.data.BdbakSavedSignatureAccess
import com.rafaelpaula.beamdocs.backup.data.FakeSavedSignatureRepository
import com.rafaelpaula.beamdocs.backup.data.NoSignatureExpectedDecoder
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamWriteResult
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamingArchiveWriter
import com.rafaelpaula.beamdocs.backup.data.RestoreStagingRuns
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** The production dispatchers the backup classes hard-coded before B2, so these tests keep their threading. */
private val backupDispatchers = CoroutineDispatchers(main = Dispatchers.Unconfined, io = Dispatchers.IO, default = Dispatchers.Default)

/**
 * Guard for the decrypted staging of an encrypted restore. The outer `withContext` already hands a
 * cancelled caller its cancellation, so this test pins the cleanup, not the catch's `ensureActive`.
 *
 * SEC2e2: each restore is its own staging run. The forced-order cases gate the archive stream at a
 * byte offset, so one restore stops inside its staging, after its first entry is written, while the
 * test or a second restore acts.
 */
class RunEncryptedRestoreUseCaseTest {

    private val cacheDir = Files.createTempDirectory("bdbak-restore-cancel").toFile()
    private val stagingDir = File(cacheDir, RestoreStagingRuns.STAGING_DIR)
    private val resolver = mock<ContentResolver>()
    private val context = mock<Context> {
        on { cacheDir } doReturn this@RunEncryptedRestoreUseCaseTest.cacheDir
        on { contentResolver } doReturn resolver
    }
    private val commit = mock<CommitBdbakRestoreUseCase>()
    private val stagingRuns = RestoreStagingRuns(PrivacyLogger())
    private val useCase = useCase(stagingRuns)

    @After
    fun tearDown() {
        cacheDir.deleteRecursively()
    }

    @Test
    fun `a cancelled restore still wipes the staging and the password`() = runTest {
        stagingDir.mkdirs()
        val leftover = File(stagingDir, "entry_0.pdf").apply { writeText("decrypted") }
        val password = WipeablePassword.from("password123".toCharArray())
        lateinit var caller: Job
        var result: EncryptedRestoreResult? = null
        whenever(resolver.query(any(), any(), anyOrNull(), anyOrNull(), anyOrNull())).thenAnswer {
            caller.cancel()
            throw IllegalStateException("provider gone")
        }

        caller = launch { result = useCase(OperationalUri.from(mock<Uri>()), password) }
        caller.join()

        assertTrue(caller.isCancelled)
        assertNull(result)
        assertTrue("the decrypted staging must not outlive the restore", stagingFiles().isEmpty())
        assertTrue("an earlier process's leftover goes at restore start", !leftover.exists())
        assertTrue(password.isWiped())
    }

    /** `withContext` refuses a cancelled caller before its block, so the block's `finally` never runs. */
    @Test
    fun `a restore cancelled before it starts still wipes the password`() = runTest {
        val password = WipeablePassword.from("password123".toCharArray())

        val caller = launch {
            currentCoroutineContext().job.cancel()
            useCase(OperationalUri.from(mock<Uri>()), password)
        }
        caller.join()

        assertTrue(caller.isCancelled)
        assertTrue(password.isWiped())
    }

    /**
     * BK2a: an archive newer than this reader's format is refused as an invalid archive before
     * anything is staged or committed. The archive is a real one with only its header version raised:
     * the header is plaintext and validated before the key is derived.
     */
    @Test
    fun `an archive of a newer format is refused before the commit is ever called`() = runTest {
        val newer = archiveBytes(PDF_A).withFormatVersion(BDBAK_FORMAT_VERSION + 1)
        whenever(resolver.query(any(), any(), anyOrNull(), anyOrNull(), anyOrNull())).thenReturn(null)
        whenever(resolver.openInputStream(any())).thenReturn(ByteArrayInputStream(newer))

        val result = useCase(OperationalUri.from(mock<Uri>()), WipeablePassword.from(PASSWORD.toCharArray()))

        assertEquals(EncryptedRestoreResult(restored = 0, failed = 0, error = EncryptedRestoreError.INVALID_ARCHIVE), result)
        verifyNoInteractions(commit)
        assertTrue("nothing is left staged", stagingFiles().isEmpty())
    }

    @Test
    fun `dead runs of both name shapes go at restore start, however fresh, and foreign names stay`() = runTest {
        stagingDir.mkdirs()
        val dead = listOf("0f1e2d3c-4b5a-4968-8776-655443322110-0.pdf", "entry_3.pdf")
            .map { name -> File(stagingDir, name).apply { writeText("decrypted") } }
        val foreign = File(stagingDir, "notes.txt").apply { writeText("not staging") }
        whenever(resolver.query(any(), any(), anyOrNull(), anyOrNull(), anyOrNull())).thenReturn(null)
        whenever(resolver.openInputStream(any())).thenReturn(ByteArrayInputStream(archiveBytes(PDF_A).withFormatVersion(BDBAK_FORMAT_VERSION + 1)))

        useCase(OperationalUri.from(mock<Uri>()), WipeablePassword.from(PASSWORD.toCharArray()))

        dead.forEach { assertTrue("${it.name} must go", !it.exists()) }
        assertTrue(foreign.exists())
        assertEquals(listOf("notes.txt"), stagingFiles())
    }

    @Test
    fun `a failure halfway through writing an entry leaves no file of that run`() = runTest {
        val halfWriting = RestoreStagingRuns(PrivacyLogger(), { file, bytes ->
            file.writeBytes(bytes.copyOf(bytes.size / 2))
            throw IOException("disk full")
        }, File::delete)
        whenever(resolver.query(any(), any(), anyOrNull(), anyOrNull(), anyOrNull())).thenReturn(null)
        whenever(resolver.openInputStream(any())).thenReturn(ByteArrayInputStream(archiveBytes(PDF_A, PDF_B)))

        val result = useCase(halfWriting)(OperationalUri.from(mock<Uri>()), WipeablePassword.from(PASSWORD.toCharArray()))

        assertEquals(EncryptedRestoreError.RESTORE_FAILED, result.error)
        verifyNoInteractions(commit)
        assertEquals(emptyList<String>(), stagingFiles())
    }

    /**
     * Restore A stops inside its staging with its first entry written and is cancelled; restore B
     * starts, stages and reaches its commit. Only then does A's blocked read fail and A's `finally`
     * run. B's sweep at its start must have left A's live file alone, and A's `finally` must leave
     * B's files alone, so B commits every staged file.
     */
    @Test
    fun `an older cancelled restore leaves a newer restore's files and the newer one succeeds`() = runTest {
        val gate = CountDownLatch(1)
        val aReachedGate = CountDownLatch(1)
        val aDone = CountDownLatch(1)
        val archiveA = archiveBytes(PDF_A, PDF_B)
        whenever(resolver.query(any(), any(), anyOrNull(), anyOrNull(), anyOrNull())).thenReturn(null)
        whenever(resolver.openInputStream(any())).thenReturn(
            GatedInputStream(archiveA, gateAt = archiveA.size - GATE_BEFORE_END, gate, aReachedGate),
            ByteArrayInputStream(archiveBytes(PDF_A, PDF_B))
        )
        val observed = mutableMapOf<String, Any>()
        commit.stub {
            onBlocking { invoke(any(), any()) } doAnswer { invocation ->
                val staged = invocation.getArgument<BdbakRestoreStageResult.Success>(0).entries.map { it.plainFile }
                observed["aFilesWhileALive"] = stagingFiles() - staged.map(File::getName).toSet()
                gate.countDown()
                assertTrue("restore A must finish", aDone.await(10, TimeUnit.SECONDS))
                observed["bFilesAfterAEnded"] = staged.map { it.exists() && it.readBytes().isNotEmpty() }
                observed["aFilesAfterAEnded"] = stagingFiles() - staged.map(File::getName).toSet()
                BdbakRestoreCommitResult(restored = staged.size, failed = 0)
            }
        }

        val restoreA = launch(Dispatchers.Default) {
            try {
                useCase(OperationalUri.from(mock<Uri>()), WipeablePassword.from(PASSWORD.toCharArray()))
            } finally {
                aDone.countDown()
            }
        }
        assertTrue("restore A must reach its gate", aReachedGate.await(10, TimeUnit.SECONDS))
        assertEquals("restore A wrote its first entry", 1, stagingFiles().size)
        restoreA.cancel()
        val restoreB = async(Dispatchers.Default) {
            useCase(OperationalUri.from(mock<Uri>()), WipeablePassword.from(PASSWORD.toCharArray()))
        }
        val resultB = restoreB.await()
        restoreA.join()

        assertEquals("B's start sweep left A's live file", 1, (observed.getValue("aFilesWhileALive") as List<*>).size)
        assertEquals("A's finally left every file of B", listOf(true, true), observed.getValue("bFilesAfterAEnded"))
        assertEquals("A's finally removed A's own file", emptyList<String>(), observed.getValue("aFilesAfterAEnded"))
        assertEquals(EncryptedRestoreResult(restored = 2, failed = 0, error = null), resultB)
        assertTrue(restoreA.isCancelled)
        assertEquals(emptyList<String>(), stagingFiles())
    }

    /** The startup maintenance sweeps while a restore is between two entries: the live run is kept and completes. */
    @Test
    fun `a sweep during a live restore leaves the run alone and the restore succeeds`() = runTest {
        val gate = CountDownLatch(1)
        val reachedGate = CountDownLatch(1)
        val archive = archiveBytes(PDF_A, PDF_B)
        whenever(resolver.query(any(), any(), anyOrNull(), anyOrNull(), anyOrNull())).thenReturn(null)
        whenever(resolver.openInputStream(any())).thenReturn(
            GatedInputStream(archive, gateAt = archive.size - GATE_BEFORE_END, gate, reachedGate, failAtGate = false)
        )
        commit.stub {
            onBlocking { invoke(any(), any()) } doAnswer { invocation ->
                val staged = invocation.getArgument<BdbakRestoreStageResult.Success>(0).entries.map { it.plainFile }
                BdbakRestoreCommitResult(restored = staged.count(File::exists), failed = staged.count { !it.exists() })
            }
        }

        val restore = async(Dispatchers.Default) {
            useCase(OperationalUri.from(mock<Uri>()), WipeablePassword.from(PASSWORD.toCharArray()))
        }
        assertTrue(reachedGate.await(10, TimeUnit.SECONDS))
        val sweep = stagingRuns.sweepDeadRuns(cacheDir)
        gate.countDown()

        assertEquals(0, sweep.removed)
        assertEquals(1, sweep.kept)
        assertEquals(EncryptedRestoreResult(restored = 2, failed = 0, error = null), restore.await())
        assertEquals(emptyList<String>(), stagingFiles())
    }

    private fun useCase(runs: RestoreStagingRuns) = RunEncryptedRestoreUseCase(
        context,
        commit,
        BdbakSavedSignatureAccess(FakeSavedSignatureRepository(), NoSignatureExpectedDecoder),
        runs,
        dispatchers = backupDispatchers
    )

    private fun stagingFiles(): List<String> = stagingDir.listFiles().orEmpty().map(File::getName).sorted()

    private suspend fun archiveBytes(vararg pdfs: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        val plan = pdfs.mapIndexed { index, pdf ->
            BdbakEntryPlan("dpdf:00000000-0000-4000-8000-00000000000${index + 1}", BDBAK_DOCUMENT_PDF_KIND, pdf.size.toLong(), 1L)
        }
        val written = BdbakStreamingArchiveWriter().write(
            output = output,
            password = WipeablePassword.from(PASSWORD.toCharArray()),
            appVersion = "1.0.0",
            createdAt = 1L,
            plan = plan,
            kdfParams = BdbakKdfParams(version = 1, iterations = BdbakFormatLimits.MIN_KDF_ITERATIONS, saltBytes = 16),
            readPlaintext = { entry -> pdfs[plan.indexOf(entry)].copyOf() }
        )
        assertTrue(written is BdbakStreamWriteResult.Success)
        return output.toByteArray()
    }

    /** The header is length-prefixed plaintext JSON; a one-digit version swap keeps its length. */
    private fun ByteArray.withFormatVersion(version: Int): ByteArray {
        val text = String(this, Charsets.ISO_8859_1)
        val current = Regex("(\"formatVersion\"\\s*:\\s*)$BDBAK_FORMAT_VERSION\\b")
        check(current.findAll(text).count() == 1) { "the header must name the format once" }
        return current.replace(text) { "${it.groupValues[1]}$version" }.toByteArray(Charsets.ISO_8859_1)
    }

    /**
     * Serves [bytes] up to [gateAt], then signals [reachedGate] and blocks on [gate]. After the gate
     * it fails like a vanished provider, or, with [failAtGate] false, serves the rest.
     */
    private class GatedInputStream(
        private val bytes: ByteArray,
        private val gateAt: Int,
        private val gate: CountDownLatch,
        private val reachedGate: CountDownLatch,
        private val failAtGate: Boolean = true
    ) : InputStream() {
        private var position = 0
        private var passedGate = false

        override fun read(): Int {
            val one = ByteArray(1)
            return if (read(one, 0, 1) < 0) -1 else one[0].toInt() and 0xff
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (position == gateAt && !passedGate) {
                reachedGate.countDown()
                check(gate.await(10, TimeUnit.SECONDS)) { "the gate was never opened" }
                passedGate = true
                if (failAtGate) throw IOException("source gone")
            }
            if (position >= bytes.size) return -1
            val limit = if (passedGate) bytes.size else gateAt
            val count = minOf(len, limit - position)
            System.arraycopy(bytes, position, b, off, count)
            position += count
            return count
        }
    }

    private companion object {
        const val PASSWORD = "restore-password"
        const val GATE_BEFORE_END = 1_000
        val PDF_A = ByteArray(2_000) { 1 }
        val PDF_B = ByteArray(2_000) { 2 }
    }
}
