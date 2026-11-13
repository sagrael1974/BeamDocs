package com.rafaelpaula.beamdocs.backup

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.system.Os
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureInkColor
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureStroke
import com.rafaelpaula.beamdocs.signatures.domain.model.StrokePoint
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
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
import org.junit.Assert.assertFalse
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
    private val wiring = BdbakDeviceRestoreWiring()
    private lateinit var appContext: Context
    private lateinit var testRoot: File
    private lateinit var libraryRoot: File
    private lateinit var restoreContext: Context
    private lateinit var database: AppDatabase
    private lateinit var store: EncryptedSecureDocumentStore
    private lateinit var before: Library

    @Before
    fun setUp() = runBlocking {
        appContext = InstrumentationRegistry.getInstrumentation().targetContext
        testRoot = File(appContext.filesDir, "qa-bdbak-failure-${UUID.randomUUID()}").also(File::mkdirs)
        libraryRoot = File(testRoot, "library")
        restoreContext = BdbakDeviceRestoreWiring.IsolatedStorageContext(appContext, libraryRoot)
        database = wiring.database(restoreContext)
        store = wiring.secureStore(restoreContext)

        assertEquals(EncryptedRestoreResult(3, 0, null), restore(asset(V3_FULL)))
        assertEquals(EncryptedRestoreResult(2, 0, null), restore(asset(V4_LEARNING)))
        assertNotNull(wiring.signatures(restoreContext).saveAsDefault(drawnSignature()))
        before = capture()
        assertEquals("all ten tables", 10, before.tables.size)
        listOf("documents", "folders", "document_reminders", "document_correction_memory_rules", "artifact_registry").forEach { table ->
            assertTrue("the library holds $table", before.tables.getValue(table).isNotEmpty())
        }
        assertTrue("the library holds a saved signature", before.files.keys.any { it.startsWith("files/signatures/") })
    }

    @After
    fun tearDown() {
        wiring.close()
        if (::testRoot.isInitialized) testRoot.deleteRecursively()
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

    private suspend fun assertIdentical() {
        val after = capture()
        assertEquals("tables", before.tables, after.tables)
        assertEquals("files", before.files, after.files)
        assertNoStagingResidue()
    }

    private fun assertNoStagingResidue() {
        assertFalse("no staged plaintext", File(restoreContext.cacheDir, STAGING_DIR).listFiles().orEmpty().isNotEmpty())
    }

    private class Library(val tables: Map<String, List<List<String>>>, val files: Map<String, String>)

    /** Every row of every table, and every file under the isolated root by path and SHA-256. */
    private fun capture(): Library {
        val db = database.openHelper.readableDatabase
        val names = db.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT IN ('android_metadata', 'sqlite_sequence', 'room_master_table') ORDER BY name"
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }
        val tables = names.associateWith { name ->
            db.query("SELECT * FROM `$name` ORDER BY rowid").use { cursor ->
                buildList { while (cursor.moveToNext()) add((0 until cursor.columnCount).map { "${cursor.getColumnName(it)}=${cursor.text(it)}" }) }
            }
        }
        val files = libraryRoot.walkTopDown().filter(File::isFile)
            .associate { it.relativeTo(libraryRoot).invariantSeparatorsPath to sha256(it.readBytes()) }
        return Library(tables, files)
    }

    private fun Cursor.text(index: Int): String? = when (getType(index)) {
        Cursor.FIELD_TYPE_NULL -> null
        Cursor.FIELD_TYPE_BLOB -> sha256(getBlob(index))
        else -> getString(index)
    }

    private suspend fun restore(bytes: ByteArray, password: String = PASSWORD): EncryptedRestoreResult =
        wiring.restoreUseCase(restoreContext, database, store)(
            source = archiveUri(bytes),
            password = WipeablePassword.from(password.toCharArray())
        )

    /** A content URI over a copy outside the library root, so the archive is not part of the files compared. */
    private fun archiveUri(bytes: ByteArray): OperationalUri {
        val file = File(appContext.filesDir, "Documents/BeamDocsQa-${UUID.randomUUID()}/archive.bdbak")
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
        archiveDirs += requireNotNull(file.parentFile)
        return OperationalUri.from(FileProvider.getUriForFile(appContext, "${appContext.packageName}.provider", file))
    }

    private val archiveDirs = mutableListOf<File>()

    @After
    fun deleteArchiveCopies() {
        archiveDirs.forEach { it.deleteRecursively() }
    }

    private fun asset(name: String): ByteArray =
        InstrumentationRegistry.getInstrumentation().context.assets.open(name).use { it.readBytes() }

    private fun drawnSignature() = SignatureSource.Drawn(
        DrawnSignature(
            strokes = listOf(SignatureStroke(listOf(StrokePoint(0.1f, 0.5f, 1f, 0L), StrokePoint(0.9f, 0.4f, 1f, 16L)))),
            aspectRatio = 2f,
            inkColor = SignatureInkColor.Black
        )
    )

    private companion object {
        /** Preserved archives (see the README next to them); `PreservedBdbakRestoreDeviceTest` pins their bytes. */
        const val V3_FULL = "v3-full-6f7bd934.bdbak"
        const val V4_LEARNING = "v4-d2a1f5e7.bdbak"
        const val PASSWORD = "d4-synthetic-fixture-password"
        const val STAGING_DIR = "BdbakRestoreStaging"
        const val REGISTRY = "artifact_registry"
        const val PIPE_MODE = 0x180 // 0600
        const val TIMEOUT_SECONDS = 60L
        const val POLL_MILLIS = 20L

        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
