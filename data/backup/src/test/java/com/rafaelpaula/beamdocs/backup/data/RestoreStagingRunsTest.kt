package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverSweepResult
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.nio.file.Files

/**
 * SEC2e2: restore staging belongs to runs registered in this process. A run's files go by its
 * `runId` when it ends; a file of a run that is not active is dead whatever its age; foreign names
 * are never touched; the sweep logs one fixed code with counts only.
 */
class RestoreStagingRunsTest {

    private val cacheDir = Files.createTempDirectory("restore-staging-runs").toFile()
    private val stagingDir = File(cacheDir, RestoreStagingRuns.STAGING_DIR)
    private val logs = RecordingTree()

    @Before
    fun plantTree() {
        Timber.plant(logs)
    }

    @After
    fun tearDown() {
        Timber.uprootAll()
        cacheDir.deleteRecursively()
    }

    @Test
    fun `dead runs of both name shapes go at once, live runs and foreign names stay`() {
        val runs = RestoreStagingRuns(PrivacyLogger())
        val live = runs.begin(cacheDir)
        val liveFile = live.writeEntry(0, PLAINTEXT)
        val now = System.currentTimeMillis()
        val dead = listOf(
            plant("$DEAD_RUN-0.pdf", now),
            plant("$DEAD_RUN-12.pdf", now - 60_000L),
            plant("entry_0.pdf", now),
            plant("entry_7.pdf", 0L)
        )
        val foreign = listOf(
            plant("$DEAD_RUN-0.pdf.bak", now),
            plant("x$DEAD_RUN-0.pdf", now),
            plant("$DEAD_RUN-01.pdf", now),
            plant("${DEAD_RUN.uppercase()}-5.pdf", now),
            plant("entry_.pdf", now),
            plant("entry_1.pdf.tmp", now),
            plant("notes.txt", now)
        )
        File(stagingDir, "$DEAD_RUN-3.pdf").mkdirs()

        val result = runs.sweepDeadRuns(cacheDir)

        dead.forEach { assertFalse("${it.name} is a dead run's file", it.exists()) }
        assertTrue("the live run's file stays", liveFile.exists())
        foreign.forEach { assertTrue("${it.name} is not a staging name", it.exists()) }
        assertTrue("a directory is never removed", File(stagingDir, "$DEAD_RUN-3.pdf").isDirectory)
        assertEquals(ProcessLeftoverSweepResult(removed = 4, kept = 1, failed = 0), result)
        assertEquals(
            listOf("privacy_event=restore_staging_sweep metadata=failed=0,kept=1,removed=4"),
            logs.messages
        )
    }

    @Test
    fun `a run registered before its first write survives a sweep between the two and one during the write`() {
        lateinit var runs: RestoreStagingRuns
        val sweptDuringWrite = mutableListOf<ProcessLeftoverSweepResult>()
        runs = RestoreStagingRuns(
            PrivacyLogger(),
            { file, bytes ->
                file.writeBytes(bytes)
                // The first byte is on disk and the write has not returned yet.
                sweptDuringWrite += runs.sweepDeadRuns(cacheDir)
            },
            File::delete
        )
        val run = runs.begin(cacheDir)

        runs.sweepDeadRuns(cacheDir)
        val first = run.writeEntry(0, PLAINTEXT)
        runs.sweepDeadRuns(cacheDir)

        assertTrue(first.exists())
        assertEquals(listOf(ProcessLeftoverSweepResult(removed = 0, kept = 1, failed = 0)), sweptDuringWrite)
    }

    @Test
    fun `ending a run deletes its files by run id, a half-written one too, and leaves others and the directory`() {
        val runs = RestoreStagingRuns(PrivacyLogger(), halfThenFail(), File::delete)
        val other = RestoreStagingRuns(PrivacyLogger())
        val otherRun = other.begin(cacheDir)
        val otherFile = otherRun.writeEntry(0, PLAINTEXT)
        val run = runs.begin(cacheDir)

        val failure = runCatching { run.writeEntry(0, PLAINTEXT) }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals("the half-written file exists before the run ends", 2, stagingDir.listFiles()!!.size)
        runs.end(run)

        assertEquals(listOf(otherFile.name), stagingDir.listFiles()!!.map(File::getName))
        assertTrue("the directory itself stays", stagingDir.isDirectory)
    }

    @Test
    fun `an ended run is dead, so a file of it written afterwards is swept`() {
        val runs = RestoreStagingRuns(PrivacyLogger())
        val run = runs.begin(cacheDir)
        runs.end(run)
        val late = run.writeEntry(0, PLAINTEXT)

        val result = runs.sweepDeadRuns(cacheDir)

        assertFalse(late.exists())
        assertEquals(ProcessLeftoverSweepResult(removed = 1, kept = 0, failed = 0), result)
    }

    @Test
    fun `a failed deletion is counted and the sweep goes on`() {
        val runs = RestoreStagingRuns(PrivacyLogger(), File::writeBytes) { file -> file.name != "entry_0.pdf" && file.delete() }
        plant("entry_0.pdf", 1L)
        val other = plant("entry_1.pdf", 1L)

        val result = runs.sweepDeadRuns(cacheDir)

        assertFalse(other.exists())
        assertEquals(ProcessLeftoverSweepResult(removed = 1, kept = 0, failed = 1), result)
    }

    @Test
    fun `no staging directory sweeps nothing`() {
        assertEquals(ProcessLeftoverSweepResult.NONE, RestoreStagingRuns(PrivacyLogger()).sweepDeadRuns(cacheDir))
    }

    private fun plant(name: String, lastModified: Long): File =
        File(stagingDir, name).also { file ->
            stagingDir.mkdirs()
            file.writeBytes(PLAINTEXT)
            assertTrue(file.setLastModified(lastModified))
        }

    private fun halfThenFail(): (File, ByteArray) -> Unit = { file, bytes ->
        file.writeBytes(bytes.copyOf(bytes.size / 2))
        throw IOException("disk full")
    }

    private class RecordingTree : Timber.Tree() {
        val messages = mutableListOf<String>()

        override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
            messages += message
        }
    }

    private companion object {
        const val DEAD_RUN = "0f1e2d3c-4b5a-4968-8776-655443322110"
        val PLAINTEXT = "decrypted pdf".toByteArray()
    }
}
