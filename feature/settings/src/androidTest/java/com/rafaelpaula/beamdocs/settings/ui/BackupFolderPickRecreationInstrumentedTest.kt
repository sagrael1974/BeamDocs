package com.rafaelpaula.beamdocs.settings.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * B2-AC3 and the activity-result part of B2-AC1: a folder pick keeps its purpose across a real
 * activity recreation while the picker is open, for each of the six purposes; the purpose's action
 * runs exactly once; only "change folder" releases the previous permission; a cancelled result
 * and a second delivery of a handled result run nothing and show no message.
 *
 * Each case launches the picker, recreates the activity (ActivityScenario.recreate, a real
 * destroy and create with saved state) while no result has arrived, and dispatches the result
 * through the controlled registry to the launcher of the new composition.
 *
 * The duplicate delivery is dispatched with the same request code and data directly after the
 * first one was handled (dispatch 2) and once more after a recreation (dispatch 3); see
 * [assertDuplicateDeliveryRunsNothing].
 */
@RunWith(AndroidJUnit4::class)
class BackupFolderPickRecreationInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = BackupPickHarness()

    @Test
    fun createBackupPickSurvivesRecreationAndOpensThePasswordDialogOnce() {
        pickAcrossRecreation(launch = { harness.viewModel.requestEncryptedBackup() })

        assertEquals(listOf("persistBackupFolderAccess", "saveBackupFolder"), harness.calls)
        assertEquals(listOf(false), harness.releaseFlags)
        assertShown(R.string.encrypted_backup_password_title)
        assertNoMessage()
        assertDuplicateDeliveryRunsNothing()
        assertShown(R.string.encrypted_backup_password_title)
    }

    @Test
    fun manualBackupPickSurvivesRecreationAndStartsOneRun() {
        pickAcrossRecreation(launch = { harness.viewModel.requestManualBackup() })

        assertEquals(
            listOf("persistBackupFolderAccess", "saveBackupFolder", "runManualBackup", "updateBackupOutcome"),
            harness.calls
        )
        assertEquals(listOf(false), harness.releaseFlags)
        assertDuplicateDeliveryRunsNothing()
    }

    @Test
    fun autoBackupEnablePickSurvivesRecreationAndEnablesOnce() {
        pickAcrossRecreation(launch = { harness.viewModel.requestAutoBackupToggle(true) })

        assertEquals(
            listOf("persistBackupFolderAccess", "saveBackupFolder", "setAutoBackupEnabled:true", "enqueueCatchUp"),
            harness.calls
        )
        assertEquals(listOf(false), harness.releaseFlags)
        assertShown(R.string.backup_folder_saved_auto_enabled)
        assertDuplicateDeliveryRunsNothing()
    }

    @Test
    fun changeFolderPickSurvivesRecreationAndReleasesThePreviousPermission() {
        pickAcrossRecreation(launch = { harness.viewModel.requestChangeBackupFolder() })

        assertEquals(listOf("persistBackupFolderAccess", "saveBackupFolder"), harness.calls)
        assertEquals(listOf(true), harness.releaseFlags)
        assertShown(R.string.backup_folder_changed)
        assertDuplicateDeliveryRunsNothing()
    }

    @Test
    fun importPdfsPickSurvivesRecreationAndPreviewsWithoutSaving() {
        pickAcrossRecreation(launch = {
            clickAction(R.string.backup_pdf_copies_title)
            clickAction(R.string.backup_pdf_restore_action)
        }, launchOnUi = false)

        assertEquals(listOf("persistBackupFolderAccess", "previewAutoRestore"), harness.calls)
        assertEquals(emptyList<Boolean>(), harness.releaseFlags)
        assertDuplicateDeliveryRunsNothing()
    }

    @Test
    fun plainChoicePickSurvivesRecreationAndSavesOnce() {
        pickAcrossRecreation(launch = { clickAction(R.string.backup_choose_folder_action) }, launchOnUi = false)

        assertEquals(listOf("persistBackupFolderAccess", "saveBackupFolder"), harness.calls)
        assertEquals(listOf(false), harness.releaseFlags)
        assertShown(R.string.backup_folder_selected)
        assertDuplicateDeliveryRunsNothing()
    }

    @Test
    fun cancelledCreateBackupPickRunsNothingThenAValidPickOpensTheDialogOnce() {
        val cancelled = launchPicker(launch = { harness.viewModel.requestEncryptedBackup() })
        recreate()
        assertTrue(harness.dispatchCancelled(cancelled))
        composeRule.waitForIdle()

        assertEquals(emptyList<String>(), harness.calls)
        assertShown(R.string.encrypted_backup_password_title, count = 0)
        assertNoMessage()

        val valid = launchPicker(launch = { harness.viewModel.requestEncryptedBackup() })
        assertTrue(harness.dispatchPicked(valid))
        composeRule.waitForIdle()

        assertEquals(listOf("persistBackupFolderAccess", "saveBackupFolder"), harness.calls)
        assertShown(R.string.encrypted_backup_password_title)
        assertNoMessage()
    }

    /** Launches the picker, recreates the activity while it is open, then delivers the pick once. */
    private fun pickAcrossRecreation(launch: () -> Unit, launchOnUi: Boolean = true) {
        val requestCode = launchPicker(launch, launchOnUi)
        recreate()
        assertTrue("dispatch 1: the pick reaches the launcher", harness.dispatchPicked(requestCode))
        lastRequestCode = requestCode
        composeRule.waitForIdle()
    }

    private var lastRequestCode = 0
    private var composeRootMissing = true

    private fun launchPicker(launch: () -> Unit, launchOnUi: Boolean = true): Int {
        if (composeRootMissing) {
            composeRule.activityRule.scenario.onActivity(harness::setContentOn)
            composeRootMissing = false
        }
        composeRule.waitForIdle()
        val before = harness.launches.size
        if (launchOnUi) composeRule.runOnUiThread(launch) else launch()
        composeRule.waitForIdle()
        assertEquals("one picker launch", before + 1, harness.launches.size)
        return harness.launches.last()
    }

    /** A real recreation; the registry is saved and restored as the activity's own would be. */
    private fun recreate() {
        val saved = harness.saveRegistryState()
        composeRule.activityRule.scenario.recreate()
        harness.restoreRegistryState(saved)
        composeRule.activityRule.scenario.onActivity(harness::setContentOn)
        composeRule.waitForIdle()
    }

    /**
     * Dispatch 2 repeats dispatch 1 (same request code, same data) directly after it was handled.
     * The picker's launcher registers again when the screen recomposes after a result and gets a
     * new request code, so the registry may drop dispatch 2 (it answers false); either way it may
     * run nothing. Dispatch 3 sends the same data once more after a recreation, to the request code
     * the same launcher is registered under now: the registry keeps it as a pending result, the
     * launch being over, and hands it to the launcher when it registers again after the next
     * recreation, where the picker has no active purpose. Nothing may run and no message may show.
     */
    private fun assertDuplicateDeliveryRunsNothing() {
        val callsBefore = harness.calls.toList()

        harness.dispatchPicked(lastRequestCode)
        composeRule.waitForIdle()
        recreate()
        assertEquals("dispatch 2 runs no action", callsBefore, harness.calls)
        assertShown(R.string.backup_folder_selected, count = 0)

        val launcherNow = harness.currentRequestCodeOfLauncher(lastRequestCode)
        assertTrue("dispatch 3 reaches the registry", harness.dispatchPicked(launcherNow))
        composeRule.waitForIdle()
        recreate()
        assertEquals("dispatch 3 runs no action", callsBefore, harness.calls)
        assertNoMessage()
    }
    private fun assertNoMessage() {
        listOf(
            R.string.backup_folder_selected,
            R.string.backup_folder_changed,
            R.string.backup_folder_saved_backup_started,
            R.string.backup_folder_saved_auto_enabled,
            R.string.backup_failed,
            R.string.restore_auto_failed,
            R.string.error_backup_folder_no_picker
        ).forEach { assertShown(it, count = 0) }
    }

    private fun assertShown(id: Int, count: Int = 1) {
        composeRule.onAllNodesWithText(string(id)).assertCountEquals(count)
    }

    private fun clickAction(id: Int) {
        val action = hasText(string(id), substring = true) and hasClickAction()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(action)
        composeRule.onNode(action).performClick()
    }

    private fun string(id: Int): String = composeRule.activity.getString(id)
}
