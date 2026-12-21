package com.rafaelpaula.beamdocs.backup

import android.content.Context
import android.net.Uri
import android.system.Os
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * BK3 on a device: a refused or interrupted `.bdbak` restore into a populated library on real Room
 * and the Keystore-backed store. The library is built by restoring two preserved archives (folders,
 * an edited document, a reminder, learning) and saving a local signature; every case then compares
 * all ten tables row by row and every file under the isolated storage root, before and after.
 *
 * A wrong password, a damaged or truncated archive and staging interrupted by a cancellation leave
 * everything identical. A cancellation after the commit reserved its refs and before the library
 * transaction may leave new `DELETED` rows in `artifact_registry` (ADR-2: retired, never
 * resurrected) and nothing else. The JVM twin is `PopulatedLibraryRestoreFailureTest`.
 */
@RunWith(AndroidJUnit4::class)
class BdbakRestoreFailureDeviceTest {
    private val library = PopulatedBdbakLibrary("failure")
    private val wiring = library.wiring
    private val testRoot: File get() = library.testRoot
    private val restoreContext: Context get() = library.restoreContext
    private val database: AppDatabase get() = library.database
    private val store: EncryptedSecureDocumentStore get() = library.store
    private lateinit var before: PopulatedBdbakLibrary.Snapshot

    @Before
    fun setUp() = runBlocking {
        before = library.populate()
    }

    @After
    fun tearDown() {
        library.close()
    }

    @Test
    fun aWrongPasswordLeavesTheLibraryIdentical() = runBlocking {
        val result = restore(asset(V4_LEARNING), password = "not-the-password")

        assertEquals(EncryptedRestoreResult(0, 0, EncryptedRestoreError.WRONG_PASSWORD), result)
        assertIdentical()
    }

    @Test
    fun aDamagedArchiveLeavesTheLibraryIdentical() = runBlocking {
        val bytes = asset(V4_LEARNING)
        bytes[bytes.size - 8] = (bytes[bytes.size - 8].toInt() xor 0x5A).toByte()

        val result = restore(bytes)

        // BK4b: the last entry fails after the earlier ones authenticated, so this is damage.
        assertEquals(EncryptedRestoreResult(0, 0, EncryptedRestoreError.DAMAGED_ARCHIVE), result)
        assertIdentical()
    }

    @Test
    fun aTruncatedArchiveLeavesTheLibraryIdentical() = runBlocking {
        val bytes = asset(V4_LEARNING)

        val result = restore(bytes.copyOf(bytes.size * 2 / 3))

        assertNotNull(result.error)
        assertEquals(0, result.restored)
        assertIdentical()
    }

    /**
     * The archive arrives through a named pipe that stops short of its last bytes, so the restore
     * waits mid-staging with the first entries already decrypted to the staging directory. It is
     * cancelled there, and the pipe closes after.
     */
    @Test
    fun cancellationDuringStagingLeavesTheLibraryIdentical() = runBlocking {
        val bytes = asset(V4_LEARNING)
        val pipe = File(testRoot, "archive-pipe")
        Os.mkfifo(pipe.path, PIPE_MODE)
        val release = CountDownLatch(1)
        val writer = thread {
            FileOutputStream(pipe).use { output ->
                output.write(bytes, 0, bytes.size - 8)
                output.flush()
                release.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            }
        }
        var result: EncryptedRestoreResult? = null
        val caller = launch(Dispatchers.IO) {
            result = wiring.restoreUseCase(restoreContext, database, store)(
                source = OperationalUri.from(Uri.fromFile(pipe)),
                password = WipeablePassword.from(PASSWORD.toCharArray())
            )
        }
        val staging = File(restoreContext.cacheDir, STAGING_DIR)
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS)
        while (staging.listFiles().orEmpty().isEmpty()) {
            check(System.nanoTime() < deadline) { "the restore never staged an entry" }
            delay(POLL_MILLIS)
        }

        caller.cancel()
        release.countDown()
        caller.join()
        writer.join()

        assertTrue(caller.isCancelled)
        assertNull(result)
        pipe.delete()
        assertIdentical()
    }

    /**
     * The commit is stopped at its first file copy: after every ref was reserved and before the
     * library transaction. Rows and files stay as they were; the reserved refs end as `DELETED`.
     */
    @Test
    fun cancellationAfterTheReservationLeavesOnlyRetiredRegistryRows() = runBlocking {
        lateinit var caller: Job
        val stopping = object : SecureDocumentStore by store {
            override fun copyArtifactToStorageKey(sourcePath: String, storageKey: String, kind: ArtifactKind): SecureArtifactCopyResult {
                caller.cancel()
                throw CancellationException("cancelled after the reservation")
            }
        }
        val archive = archiveUri(asset(V3_FULL))
        var result: EncryptedRestoreResult? = null

        caller = launch(Dispatchers.IO) {
            result = wiring.restoreUseCase(restoreContext, database, store, commitStore = stopping)(
                source = archive,
                password = WipeablePassword.from(PASSWORD.toCharArray())
            )
        }
        caller.join()

        assertTrue(caller.isCancelled)
        assertNull(result)
        val after = capture()
        assertEquals("every other table", before.tables - REGISTRY, after.tables - REGISTRY)
        val earlier = before.tables.getValue(REGISTRY)
        val now = after.tables.getValue(REGISTRY)
        assertTrue("earlier registry rows are unchanged", now.containsAll(earlier))
        val added = now - earlier.toSet()
        assertTrue("the restore reached its reservation", added.isNotEmpty())
        added.forEach { row -> assertTrue("a reserved ref ends retired", "state=DELETED" in row) }
        assertEquals("files", before.files, after.files)
        assertNoStagingResidue()
    }

    private fun assertIdentical() = library.assertIdentical(before)

    private fun assertNoStagingResidue() = library.assertNoStagingResidue()

    private fun capture() = library.capture()

    private suspend fun restore(bytes: ByteArray, password: String = PASSWORD): EncryptedRestoreResult =
        library.restore(bytes, password)

    private fun archiveUri(bytes: ByteArray): OperationalUri = library.archiveUri(bytes)

    private fun asset(name: String): ByteArray = library.asset(name)

    private companion object {
        const val V3_FULL = PopulatedBdbakLibrary.V3_FULL
        const val V4_LEARNING = PopulatedBdbakLibrary.V4_LEARNING
        const val PASSWORD = PopulatedBdbakLibrary.PASSWORD
        const val STAGING_DIR = PopulatedBdbakLibrary.STAGING_DIR
        const val REGISTRY = "artifact_registry"
        const val PIPE_MODE = 0x180 // 0600
        const val TIMEOUT_SECONDS = 60L
        const val POLL_MILLIS = 20L
    }
}
