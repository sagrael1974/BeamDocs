package com.rafaelpaula.beamdocs.backup

import android.content.Context
import android.database.Cursor
import androidx.core.content.FileProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureInkColor
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureStroke
import com.rafaelpaula.beamdocs.signatures.domain.model.StrokePoint
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

/**
 * A populated library on real Room and the Keystore-backed store under an isolated storage root,
 * shared by the BK3 failure cases and the B4 retry case. [populate] builds it by restoring two
 * preserved archives (folders, an edited document, a reminder, learning) and saving a local
 * signature; [capture] reads every row of every table and every file under the root, so a case can
 * compare the library before and after. Nothing here touches the installed app's own database or
 * files: the database is in memory and every file lives under [testRoot], deleted by [close].
 */
internal class PopulatedBdbakLibrary(name: String) : AutoCloseable {
    val wiring = BdbakDeviceRestoreWiring()
    val appContext: Context = InstrumentationRegistry.getInstrumentation().targetContext
    val testRoot: File = File(appContext.filesDir, "qa-bdbak-$name-${UUID.randomUUID()}").also(File::mkdirs)
    private val libraryRoot = File(testRoot, "library")
    val restoreContext: Context = BdbakDeviceRestoreWiring.IsolatedStorageContext(appContext, libraryRoot)
    val database: AppDatabase = wiring.database(restoreContext)
    val store: EncryptedSecureDocumentStore = wiring.secureStore(restoreContext)
    private val archiveDirs = mutableListOf<File>()

    /** The populated library; returns its first snapshot. */
    suspend fun populate(): Snapshot {
        assertEquals(EncryptedRestoreResult(3, 0, null), restore(asset(V3_FULL)))
        assertEquals(EncryptedRestoreResult(2, 0, null), restore(asset(V4_LEARNING)))
        assertNotNull(wiring.signatures(restoreContext).saveAsDefault(drawnSignature()))
        val before = capture()
        assertEquals("all ten tables", 10, before.tables.size)
        listOf("documents", "folders", "document_reminders", "document_correction_memory_rules", "artifact_registry").forEach { table ->
            assertTrue("the library holds $table", before.tables.getValue(table).isNotEmpty())
        }
        assertTrue("the library holds a saved signature", before.files.keys.any { it.startsWith(SIGNATURE_FILES) })
        return before
    }

    class Snapshot(val tables: Map<String, List<List<String>>>, val files: Map<String, String>)

    /** Every row of every table, and every file under the isolated root by path and SHA-256. */
    fun capture(): Snapshot {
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
        return Snapshot(tables, files)
    }

    fun assertIdentical(before: Snapshot) {
        val after = capture()
        assertEquals("tables", before.tables, after.tables)
        assertEquals("files", before.files, after.files)
        assertNoStagingResidue()
    }

    fun assertNoStagingResidue() {
        assertFalse("no staged plaintext", File(restoreContext.cacheDir, STAGING_DIR).listFiles().orEmpty().isNotEmpty())
    }

    suspend fun restore(bytes: ByteArray, password: String = PASSWORD): EncryptedRestoreResult =
        wiring.restoreUseCase(restoreContext, database, store)(
            source = archiveUri(bytes),
            password = WipeablePassword.from(password.toCharArray())
        )

    /** A content URI over a copy outside the library root, so the archive is not part of the files compared. */
    fun archiveUri(bytes: ByteArray): OperationalUri {
        val file = File(appContext.filesDir, "Documents/BeamDocsQa-${UUID.randomUUID()}/archive.bdbak")
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
        archiveDirs += requireNotNull(file.parentFile)
        return OperationalUri.from(FileProvider.getUriForFile(appContext, "${appContext.packageName}.provider", file))
    }

    fun asset(name: String): ByteArray =
        InstrumentationRegistry.getInstrumentation().context.assets.open(name).use { it.readBytes() }

    override fun close() {
        wiring.close()
        testRoot.deleteRecursively()
        archiveDirs.forEach { it.deleteRecursively() }
    }

    private fun Cursor.text(index: Int): String? = when (getType(index)) {
        Cursor.FIELD_TYPE_NULL -> null
        Cursor.FIELD_TYPE_BLOB -> sha256(getBlob(index))
        else -> getString(index)
    }

    private fun drawnSignature() = SignatureSource.Drawn(
        DrawnSignature(
            strokes = listOf(SignatureStroke(listOf(StrokePoint(0.1f, 0.5f, 1f, 0L), StrokePoint(0.9f, 0.4f, 1f, 16L)))),
            aspectRatio = 2f,
            inkColor = SignatureInkColor.Black
        )
    )

    companion object {
        /** Preserved archives (see the README next to them); `PreservedBdbakRestoreDeviceTest` pins their bytes. */
        const val V3_FULL = "v3-full-6f7bd934.bdbak"
        const val V4_LEARNING = "v4-d2a1f5e7.bdbak"
        const val PASSWORD = "d4-synthetic-fixture-password"
        const val STAGING_DIR = "BdbakRestoreStaging"
        const val SIGNATURE_FILES = "files/signatures/"

        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
