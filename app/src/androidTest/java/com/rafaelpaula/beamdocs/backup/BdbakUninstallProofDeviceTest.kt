package com.rafaelpaula.beamdocs.backup

import android.content.Context
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.backup.data.BdbakBackupPlanner
import com.rafaelpaula.beamdocs.backup.data.BdbakDestinationWriter
import com.rafaelpaula.beamdocs.backup.data.usecase.RunEncryptedBackupUseCase
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreSignatureOutcome
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.repository.BackupSnapshotRepositoryImpl
import java.io.File
import java.security.KeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The production dispatchers the backup classes hard-coded before B2, so these tests keep their threading. */
private val backupDispatchers = CoroutineDispatchers(main = Dispatchers.Unconfined, io = Dispatchers.IO, default = Dispatchers.Default)

/**
 * BK4 device proof: a `.bdbak` exported on one install restores the same content after a real
 * uninstall and on another device. The two phases run in separate installs, driven by
 * `scripts/bdbak_uninstall_proof.sh`, and only when it passes `-e bk4Phase export|restore`; in any
 * other run (the regular `connectedDebugAndroidTest`) both are skipped.
 *
 * Both phases open the same named on-disk database and the same library root, so an empty library
 * in the restore phase proves the uninstall removed them. The archive and the expected fingerprint
 * cross the uninstall through the host, in [HANDOFF_DIR]. All data is synthetic.
 */
@RunWith(AndroidJUnit4::class)
class BdbakUninstallProofDeviceTest {

    private lateinit var appContext: Context
    private lateinit var libraryContext: Context
    private lateinit var handoff: File
    private val wiring = BdbakDeviceRestoreWiring()

    @Before
    fun setUp() {
        appContext = InstrumentationRegistry.getInstrumentation().targetContext
        libraryContext = BdbakDeviceRestoreWiring.IsolatedStorageContext(appContext, File(appContext.filesDir, LIBRARY_DIR))
        handoff = File(appContext.filesDir, HANDOFF_DIR)
    }

    @After
    fun tearDown() {
        wiring.close()
    }

    /** Seeds the library, records its fingerprint, exports it with the saved signature opted in. */
    @Test
    fun exportPhase() = runBlocking {
        assumeTrue("BK4 runs only from its script", phase() == EXPORT)
        appContext.deleteDatabase(DATABASE)
        File(appContext.filesDir, LIBRARY_DIR).deleteRecursively()
        handoff.deleteRecursively()

        val database = wiring.onDiskDatabase(libraryContext, DATABASE)
        val store = wiring.secureStore(libraryContext)
        val documents = Bk4ProofLibrarySeed(wiring, libraryContext, database, store, wiring.signatures(libraryContext)).seed()
        val expected = reader(database, store).read()
        assertTrue("the seed covers the saved and the embedded signature", hasBothSignatures(expected))

        val tree = FileProviderBackupDocumentTree(appContext, File(handoff, "tree"))
        val backedUp = backup(database, store, tree)

        assertEquals(EncryptedBackupResult(exported = documents, skipped = 0, error = null, signatureSkipped = false), backedUp)
        val archive = File(handoff, ARCHIVE)
        appContext.contentResolver.openInputStream(requireNotNull(tree.finishedArchiveUri)).use { input ->
            archive.outputStream().use { requireNotNull(input).copyTo(it) }
        }
        File(handoff, FINGERPRINT).writeText(expected.encode())
        File(handoff, "tree").deleteRecursively()
        assertTrue("the export used the document key", documentKeyExists())
    }

    /**
     * Must start on a fresh install: no document key yet, no database, no library. Restores the
     * handed-over archive and compares the library with the fingerprint from before the export.
     */
    @Test
    fun restorePhase() = runBlocking {
        assumeTrue("BK4 runs only from its script", phase() == RESTORE)
        // Before anything that could create the key: an existing alias means this is not a new install.
        assertFalse("the document key must not exist before the restore", documentKeyExists())
        assertFalse("the database must not survive the uninstall", appContext.getDatabasePath(DATABASE).exists())
        assertFalse("the library must not survive the uninstall", File(appContext.filesDir, LIBRARY_DIR).exists())
        val expected = BdbakContentFingerprint.decode(File(handoff, FINGERPRINT).readText())
        assertTrue("the expected fingerprint covers both signatures", hasBothSignatures(expected))

        val database = wiring.onDiskDatabase(libraryContext, DATABASE)
        val store = wiring.secureStore(libraryContext)
        val signatures = wiring.signatures(libraryContext)
        assertEquals("the library starts empty", 0, database.documentsDao().getAllSnapshot().size)
        assertEquals(0, database.folderDao().getAllFoldersSnapshot().size)
        assertEquals(0, database.documentCorrectionPreferenceDao().getAllRulesSnapshot().size)
        assertNull("no saved signature before the restore", signatures.getDefaultSignature())

        val archive = File(handoff, ARCHIVE)
        val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.provider", archive)
        val restored = wiring.restoreUseCase(libraryContext, database, store)(
            source = OperationalUri.from(uri),
            password = WipeablePassword.from(PASSWORD.toCharArray())
        )

        val documents = requireNotNull(expected["documents.count"]).toInt()
        assertEquals(EncryptedRestoreResult(documents, 0, null, EncryptedRestoreSignatureOutcome.RESTORED), restored)
        val mismatches = expected.mismatchedFields(reader(database, store).read())
        assertEquals("fields that differ after the restore (names only): $mismatches", emptyList<String>(), mismatches)
    }

    private suspend fun backup(database: AppDatabase, store: EncryptedSecureDocumentStore, tree: FileProviderBackupDocumentTree): EncryptedBackupResult {
        val pdfAccess = wiring.pdfAccess(database, store)
        return RunEncryptedBackupUseCase(
            context = libraryContext,
            backupSnapshotRepository = BackupSnapshotRepositoryImpl(
                database = database,
                documentsDao = database.documentsDao(),
                folderDao = database.folderDao(),
                reminderDao = database.documentReminderDao(),
                pdfSelector = pdfAccess.first,
                artifactPaths = pdfAccess.second,
                dispatchers = BdbakDeviceRestoreWiring.dispatchers
            ),
            destinationWriter = BdbakDestinationWriter(tree),
            planner = BdbakBackupPlanner(store, wiring.revisionAssets(database, store, pdfAccess.first)),
            savedSignatures = wiring.signatureAccess(libraryContext),
            dispatchers = backupDispatchers,
            clock = SystemDefaultZoneClock
        )(
            treeUri = OperationalUri.from(tree.treeUri),
            password = WipeablePassword.from(PASSWORD.toCharArray()),
            includeSavedSignature = true
        )
    }

    private fun reader(database: AppDatabase, store: EncryptedSecureDocumentStore) =
        BdbakLibraryFingerprintReader(wiring, database, store, wiring.signatures(libraryContext))

    private fun phase(): String? = InstrumentationRegistry.getArguments().getString(PHASE_ARGUMENT)

    private fun documentKeyExists(): Boolean =
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.containsAlias(DOCUMENT_KEY_ALIAS)

    /** A proof that compares two missing signatures would pass vacuously. */
    private fun hasBothSignatures(fingerprint: BdbakContentFingerprint): Boolean =
        fingerprint["savedSignature.sha256"] != null &&
            fingerprint.fieldNames.any { it.endsWith(".embeddedSignature.sha256") && fingerprint[it] != null }

    private companion object {
        const val PHASE_ARGUMENT = "bk4Phase"
        const val EXPORT = "export"
        const val RESTORE = "restore"
        const val DATABASE = "bk4-uninstall-proof.db"
        const val LIBRARY_DIR = "bk4-proof-library"
        /** Under `files/Documents/`, which the app's FileProvider serves. */
        const val HANDOFF_DIR = "Documents/bk4-proof"
        const val ARCHIVE = "archive.bdbak"
        const val FINGERPRINT = "expected.fingerprint"
        const val PASSWORD = "bk4-synthetic-password"
        /** `DocumentEncryptionKeyProvider`'s private alias; the proof needs its presence, not the key. */
        const val DOCUMENT_KEY_ALIAS = "beamdocs_local_document_aes_v1"
    }
}
