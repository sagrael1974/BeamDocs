package com.rafaelpaula.beamdocs.settings.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BEAM_DIALOG_CONFIRM_SPINNER_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * B3 on the real [BackupSettingsRoute] and ViewModel (fakes in [BackupPickHarness]): AC2 the
 * dialog stays busy while the repository works and is gone with the snackbar text once it answers,
 * for a success and a failure; AC3 a real recreation (ActivityScenario.recreate) while creating
 * shows the busy dialog again with empty fields.
 */
@RunWith(AndroidJUnit4::class)
class EncryptedBackupCreateRouteInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = BackupPickHarness()

    @Test
    fun aSuccessClosesTheBusyDialogAndShowsTheFinishedMessage() {
        startCreate()
        harness.answerCreate(Result.success(EncryptedBackupResult(exported = 1, skipped = 0, error = null)))
        assertClosedWith(R.string.encrypted_backup_finished)
    }

    @Test
    fun aFailureClosesTheBusyDialogAndShowsTheFailedMessage() {
        startCreate()
        harness.answerCreate(Result.failure(IllegalStateException("synthetic create failure")))
        assertClosedWith(R.string.encrypted_backup_failed)
    }

    @Test
    fun aRecreationWhileCreatingShowsTheBusyDialogAgainWithEmptyFields() {
        startCreate()
        val saved = harness.saveRegistryState()
        composeRule.activityRule.scenario.recreate()
        harness.restoreRegistryState(saved)
        composeRule.activityRule.scenario.onActivity(harness::setContentOn)
        composeRule.mainClock.advanceTimeBy(FRAMES_MS)

        assertTrue(harness.isCreateWaiting)
        assertBusy()
        harness.answerCreate(Result.success(EncryptedBackupResult(exported = 1, skipped = 0, error = null)))
        assertClosedWith(R.string.encrypted_backup_finished)
    }

    /** Opens the dialog through a folder pick, types and confirms; the fake repository then waits. */
    private fun startCreate() {
        composeRule.activityRule.scenario.onActivity(harness::setContentOn)
        composeRule.waitForIdle()
        composeRule.runOnUiThread { harness.viewModel.requestEncryptedBackup() }
        composeRule.waitForIdle()
        assertTrue(harness.dispatchPicked(harness.launches.last()))
        composeRule.waitForIdle()
        val fields = composeRule.onAllNodes(IsTextField and InDialog).assertCountEquals(2)
        fields[0].performTextInput(PASSWORD)
        fields[1].performTextInput(PASSWORD)
        composeRule.mainClock.autoAdvance = false
        composeRule.onNode(hasText(string(R.string.encrypted_backup_create_action)) and hasClickAction() and InDialog)
            .performClick()
        composeRule.mainClock.advanceTimeBy(FRAMES_MS)
        assertTrue("the repository holds the create", harness.isCreateWaiting)
        assertBusy()
    }

    private fun assertBusy() {
        composeRule.onAllNodesWithText(string(R.string.encrypted_backup_password_title)).assertCountEquals(1)
        composeRule.onNode(hasTestTag(BEAM_DIALOG_CONFIRM_SPINNER_TAG), useUnmergedTree = true).assertExists()
        val fields = composeRule.onAllNodes(IsTextField and InDialog).assertCountEquals(2)
        repeat(2) { index ->
            fields[index].assertIsNotEnabled()
            assertEquals("", fields[index].fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        }
    }

    private fun assertClosedWith(message: Int) {
        composeRule.mainClock.advanceTimeBy(FRAMES_MS)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(string(R.string.encrypted_backup_password_title)).assertCountEquals(0)
        composeRule.onAllNodesWithText(string(message)).assertCountEquals(1)
        assertTrue(harness.calls.containsAll(listOf("createEncryptedBackup", "updateEncryptedBackupOutcome")))
    }

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private companion object {
        const val PASSWORD = "QZB3ROUTE-pass1"
        const val FRAMES_MS = 300L
    }
}
