package com.rafaelpaula.beamdocs.backup

import android.app.Activity
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.EnqueueAutoBackupCatchUpUseCase
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.platform.backup.BackupRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.settings.ui.BackupSettingsRoute
import com.rafaelpaula.beamdocs.settings.ui.BackupSettingsViewModel
import java.util.Collections
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * B4-AC5 through the UI: the real Backup route and ViewModel on the real [BackupRepository] of the
 * isolated wiring, over the populated library of [PopulatedBdbakLibrary]. The preserved archive is
 * picked through the activity-result registry (the system picker cannot be driven in a hosted test).
 * Two wrong passwords keep the dialog with the error under the field and leave every row and every
 * stored file identical; the right password then closes the dialog with the finished message and
 * adds the archive's documents exactly once.
 *
 * The repository is wrapped only to record each call's source and result; every call goes to the
 * production repository. Settings are [BdbakDeviceRestoreWiring.DisabledSettingsRepository], never
 * the installed app's DataStore.
 */
@RunWith(AndroidJUnit4::class)
class BdbakRestoreRetryRouteDeviceTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val library = PopulatedBdbakLibrary("retry")

    private val sources: MutableList<OperationalUri> = Collections.synchronizedList(mutableListOf())
    private val results: MutableList<EncryptedRestoreResult> = Collections.synchronizedList(mutableListOf())

    private val repository: BackupRepository = run {
        val real = library.wiring.backupRepository(library.restoreContext, library.database, library.store)
        object : BackupRepository by real {
            override suspend fun restoreEncryptedBackup(source: OperationalUri, password: WipeablePassword): EncryptedRestoreResult =
                real.restoreEncryptedBackup(source, password).also { result ->
                    sources += source
                    results += result
                }
        }
    }

    private val launches = mutableListOf<Int>()
    private val registry = object : ActivityResultRegistry() {
        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            launches += requestCode
        }
    }
    private val registryOwner = object : ActivityResultRegistryOwner {
        override val activityResultRegistry: ActivityResultRegistry get() = registry
    }

    @After
    fun tearDown() {
        library.close()
    }

    @Test
    fun twoWrongPasswordsLeaveTheLibraryIdenticalAndTheRightOneRestoresTheArchiveOnce() {
        val before = runBlocking { library.populate() }
        val archive = library.archiveUri(library.asset(PopulatedBdbakLibrary.V4_LEARNING))
        open()
        pick(archive)

        WRONG_PASSWORDS.forEachIndexed { index, wrong ->
            typeAndConfirm(wrong)
            awaitResults(index + 1)
            assertEquals("try ${index + 1} is a wrong password", EncryptedRestoreError.WRONG_PASSWORD, results[index].error)
            assertWrongPasswordShown()
            library.assertIdentical(before)
        }
        assertSame("the second try restores the same file", sources[0], sources[1])

        typeAndConfirm(PopulatedBdbakLibrary.PASSWORD)
        awaitResults(3)
        assertSame("the right password restores the same file", sources[0], sources[2])
        assertEquals(EncryptedRestoreResult(ARCHIVE_DOCUMENTS, 0, null), results[2])
        composeRule.onAllNodesWithText(string(R.string.encrypted_restore_password_title)).assertCountEquals(0)
        composeRule.onAllNodesWithText(string(R.string.encrypted_restore_finished)).assertCountEquals(1)

        val after = library.capture()
        val documentsBefore = before.tables.getValue(DOCUMENTS)
        val documentsAfter = after.tables.getValue(DOCUMENTS)
        assertEquals("the archive's documents are added once", documentsBefore.size + ARCHIVE_DOCUMENTS, documentsAfter.size)
        before.tables.forEach { (table, rows) ->
            assertTrue("every earlier row of $table is unchanged", after.tables.getValue(table).containsAll(rows))
        }
        assertEquals("reminders (the archive has none)", before.tables.getValue(REMINDERS), after.tables.getValue(REMINDERS))
        assertEquals(
            "the saved signature's files",
            before.files.filterKeys { it.startsWith(PopulatedBdbakLibrary.SIGNATURE_FILES) },
            after.files.filterKeys { it.startsWith(PopulatedBdbakLibrary.SIGNATURE_FILES) }
        )
        assertTrue("every earlier stored file is unchanged", after.files.entries.containsAll(before.files.entries))
        library.assertNoStagingResidue()
    }

    private fun open() {
        val viewModel = composeRule.runOnUiThread {
            BackupSettingsViewModel(
                BdbakDeviceRestoreWiring.DisabledSettingsRepository,
                repository,
                EnqueueAutoBackupCatchUpUseCase(
                    library.wiring.documentsRepository(library.database, library.store),
                    object : AutoBackupScheduler {
                        override fun enqueueNewPdf(documentId: Long) = Unit
                    }
                ),
                library.wiring.signatures(library.restoreContext)
            )
        }
        composeRule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                    ScannerAppTheme {
                        BeamScreenTheme(BeamScreen.Settings) {
                            BackupSettingsRoute(onNavigateBack = {}, viewModel = viewModel)
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    /** The screen's restore button, then the picker's answer for that launch through the registry. */
    private fun pick(archive: OperationalUri) {
        composeRule.onNode(hasText(string(R.string.backup_beamdocs_restore_action)) and hasClickAction() and !InDialog)
            .performClick()
        composeRule.waitForIdle()
        val picked = Intent().setData(archive.unwrapForOperation()).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        assertTrue(composeRule.runOnUiThread { registry.dispatchResult(launches.last(), Activity.RESULT_OK, picked) })
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(string(R.string.encrypted_restore_password_title)).assertCountEquals(1)
    }

    /** Types, then clicks confirm with the clock held: the busy spinner animates without end. */
    private fun typeAndConfirm(password: String) {
        field().performTextInput(password)
        composeRule.mainClock.autoAdvance = false
        val click = composeRule.onNode(hasText(string(R.string.encrypted_restore_action)) and hasClickAction() and InDialog)
            .fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        composeRule.runOnUiThread { click() }
    }

    /** Waits for the real restore to answer [count] times, then lets the screen settle. */
    private fun awaitResults(count: Int) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS)
        while (results.size < count) {
            check(System.nanoTime() < deadline) { "the restore never answered" }
            composeRule.mainClock.advanceTimeBy(FRAME_MS)
            Thread.sleep(POLL_MS)
        }
        composeRule.mainClock.advanceTimeBy(FRAMES_MS)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    /** The dialog stays, its field is empty and enabled, and the error is under it and nowhere else. */
    private fun assertWrongPasswordShown() {
        composeRule.onAllNodesWithText(string(R.string.encrypted_restore_password_title)).assertCountEquals(1)
        field().assertIsEnabled()
        assertEquals("", field().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        val wrong = string(R.string.encrypted_restore_wrong_password)
        composeRule.onAllNodes(hasText(wrong) and InDialog, useUnmergedTree = true).assertCountEquals(1)
        composeRule.onAllNodes(hasText(wrong) and !InDialog, useUnmergedTree = true).assertCountEquals(0)
    }

    private fun field() = composeRule.onAllNodes(hasSetTextAction() and InDialog).assertCountEquals(1)[0]

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private companion object {
        val InDialog = hasAnyAncestor(isDialog())
        val WRONG_PASSWORDS = listOf("Synthetic-Marker-0001", "Synthetic-Marker-0002")
        const val ARCHIVE_DOCUMENTS = 2
        const val DOCUMENTS = "documents"
        const val REMINDERS = "document_reminders"
        const val TIMEOUT_SECONDS = 60L
        const val FRAME_MS = 16L
        const val FRAMES_MS = 300L
        const val POLL_MS = 50L
    }
}
