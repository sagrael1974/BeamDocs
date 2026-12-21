package com.rafaelpaula.beamdocs.settings.ui

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BEAM_DIALOG_CONFIRM_SPINNER_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * B4 on the real [BackupSettingsRoute] and ViewModel (fakes in [BackupPickHarness]), the file
 * delivered through the activity-result registry: AC1 busy while the repository works and a
 * double confirm starts one restore; AC2 a wrong password keeps the dialog with the error under
 * the field, no snackbar, and the next confirm uses the same file; the error stays while typing
 * and is gone once the next confirm starts; AC3 a closing error and a success close the dialog
 * with today's message; AC4 a real recreation (ActivityScenario.recreate) with the dialog open and
 * while restoring, and a dismiss after a wrong password followed by a new pick.
 */
@RunWith(AndroidJUnit4::class)
class EncryptedBackupRestoreRouteInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = BackupPickHarness()

    @Test
    fun aWrongPasswordKeepsTheDialogWithTheErrorAndTheNextConfirmUsesTheSameFile() {
        open()
        pick(FILE_A)
        typeAndConfirm(PASSWORD)
        assertEquals("a double confirm starts one restore", 1, harness.restoreSources.size)
        answer(EncryptedRestoreResult(restored = 0, failed = 0, error = EncryptedRestoreError.WRONG_PASSWORD))
        assertWrongPasswordShown()

        // Typing does not clear the error; the next confirm does, as soon as it starts.
        field().performTextInput(PASSWORD)
        assertErrorShown()
        confirm()
        assertEquals(2, harness.restoreSources.size)
        assertSame("the second try restores the same file", harness.restoreSources[0], harness.restoreSources[1])
        answer(EncryptedRestoreResult(restored = 1, failed = 0, error = null))
        assertClosedWith(R.string.encrypted_restore_finished)
    }

    /** A grant lost between the tries reads as a read failure: it closes, with today's message. */
    @Test
    fun aClosingErrorAfterAWrongPasswordClosesTheDialogWithItsMessage() {
        open()
        pick(FILE_A)
        typeAndConfirm(PASSWORD)
        answer(EncryptedRestoreResult(restored = 0, failed = 0, error = EncryptedRestoreError.WRONG_PASSWORD))
        assertWrongPasswordShown()
        typeAndConfirm(PASSWORD)
        answer(EncryptedRestoreResult(restored = 0, failed = 0, error = EncryptedRestoreError.READ_FAILED))
        assertClosedWith(R.string.encrypted_restore_failed)
        composeRule.onAllNodesWithText(string(R.string.encrypted_restore_wrong_password), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun aDamagedArchiveClosesTheDialogWithItsMessage() {
        open()
        pick(FILE_A)
        typeAndConfirm(PASSWORD)
        answer(EncryptedRestoreResult(restored = 0, failed = 0, error = EncryptedRestoreError.DAMAGED_ARCHIVE))
        assertClosedWith(R.string.encrypted_restore_damaged_archive)
    }

    @Test
    fun aSuccessClosesTheDialogWithTheFinishedMessage() {
        open()
        pick(FILE_A)
        typeAndConfirm(PASSWORD)
        answer(EncryptedRestoreResult(restored = 2, failed = 0, error = null))
        assertClosedWith(R.string.encrypted_restore_finished)
    }

    @Test
    fun aRecreationWithTheDialogOpenKeepsTheFileAndTheErrorAndShowsAnEmptyField() {
        open()
        pick(FILE_A)
        typeAndConfirm(PASSWORD)
        answer(EncryptedRestoreResult(restored = 0, failed = 0, error = EncryptedRestoreError.WRONG_PASSWORD))
        field().performTextInput(MARKER_PASSWORD)

        recreate()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(string(R.string.encrypted_restore_password_title)).assertCountEquals(1)
        assertEquals("", field().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        field().assertIsEnabled()
        assertEquals("unmerged nodes showing the typed password", 0, composeRule.nodesShowing(MARKER_PASSWORD).size)
        assertErrorShown()

        typeAndConfirm(PASSWORD)
        assertEquals(2, harness.restoreSources.size)
        assertSame("the first pick's file survives the recreation", harness.restoreSources[0], harness.restoreSources[1])
        answer(EncryptedRestoreResult(restored = 1, failed = 0, error = null))
        assertClosedWith(R.string.encrypted_restore_finished)
    }

    @Test
    fun aRecreationWhileRestoringShowsTheBusyDialog() {
        open()
        pick(FILE_A)
        typeAndConfirm(PASSWORD)
        recreate()
        composeRule.mainClock.advanceTimeBy(FRAMES_MS)
        assertTrue(harness.isRestoreWaiting)
        assertBusy()
        answer(EncryptedRestoreResult(restored = 1, failed = 0, error = null))
        assertClosedWith(R.string.encrypted_restore_finished)
        assertEquals(1, harness.restoreSources.size)
    }

    @Test
    fun aDismissAfterAWrongPasswordClearsTheAttemptAndANewPickStartsClean() {
        open()
        pick(FILE_A)
        typeAndConfirm(PASSWORD)
        answer(EncryptedRestoreResult(restored = 0, failed = 0, error = EncryptedRestoreError.WRONG_PASSWORD))
        assertWrongPasswordShown()
        composeRule.onNode(hasText(string(R.string.cancel)) and hasClickAction() and InDialog).performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(string(R.string.encrypted_restore_password_title)).assertCountEquals(0)

        pick(FILE_B)
        composeRule.onAllNodesWithText(string(R.string.encrypted_restore_wrong_password), useUnmergedTree = true)
            .assertCountEquals(0)
        typeAndConfirm(PASSWORD)
        assertEquals(2, harness.restoreSources.size)
        assertNotSame("the new pick's file is restored", harness.restoreSources[0], harness.restoreSources[1])
        answer(EncryptedRestoreResult(restored = 1, failed = 0, error = null))
        assertClosedWith(R.string.encrypted_restore_finished)
    }

    private fun open() {
        composeRule.activityRule.scenario.onActivity(harness::setContentOn)
        composeRule.waitForIdle()
    }

    /** The screen's restore button, then the file picker's answer through the registry. */
    private fun pick(file: Uri) {
        composeRule.onNode(hasText(string(R.string.backup_beamdocs_restore_action)) and hasClickAction() and !InDialog)
            .performClick()
        composeRule.waitForIdle()
        assertTrue(harness.dispatchPickedFile(harness.launches.last(), file))
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(string(R.string.encrypted_restore_password_title)).assertCountEquals(1)
    }

    private fun typeAndConfirm(password: String) {
        field().performTextInput(password)
        confirm()
    }

    /** Two clicks in one frame, before anything recomposes; the fake repository then waits. */
    private fun confirm() {
        composeRule.mainClock.autoAdvance = false
        val click = confirmButton().fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        composeRule.runOnUiThread {
            click()
            click()
        }
        composeRule.mainClock.advanceTimeBy(FRAMES_MS)
        assertTrue("the repository holds the restore", harness.isRestoreWaiting)
        assertBusy()
    }

    private fun recreate() {
        val saved = harness.saveRegistryState()
        composeRule.activityRule.scenario.recreate()
        harness.restoreRegistryState(saved)
        composeRule.activityRule.scenario.onActivity(harness::setContentOn)
    }

    private fun answer(result: EncryptedRestoreResult) {
        harness.answerRestore(Result.success(result))
        composeRule.mainClock.advanceTimeBy(FRAMES_MS)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    private fun assertBusy() {
        composeRule.onAllNodesWithText(string(R.string.encrypted_restore_password_title)).assertCountEquals(1)
        composeRule.onNode(hasTestTag(BEAM_DIALOG_CONFIRM_SPINNER_TAG), useUnmergedTree = true).assertExists()
        field().assertIsNotEnabled()
        assertEquals("", field().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        composeRule.onNode(hasText(string(R.string.cancel)) and hasClickAction() and InDialog).assertIsNotEnabled()
        composeRule.onAllNodesWithText(string(R.string.encrypted_restore_wrong_password), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    private fun assertWrongPasswordShown() {
        composeRule.onAllNodesWithText(string(R.string.encrypted_restore_password_title)).assertCountEquals(1)
        field().assertIsEnabled()
        assertEquals("", field().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        assertErrorShown()
    }

    /** The error is under the field, inside the dialog, and nowhere else (no snackbar). */
    private fun assertErrorShown() {
        val wrong = string(R.string.encrypted_restore_wrong_password)
        composeRule.onAllNodes(hasText(wrong) and InDialog, useUnmergedTree = true).assertCountEquals(1)
        composeRule.onAllNodes(hasText(wrong) and !InDialog, useUnmergedTree = true).assertCountEquals(0)
    }

    private fun assertClosedWith(message: Int) {
        composeRule.onAllNodesWithText(string(R.string.encrypted_restore_password_title)).assertCountEquals(0)
        composeRule.onAllNodesWithText(string(message)).assertCountEquals(1)
    }

    private fun field() = composeRule.onAllNodes(IsTextField and InDialog).assertCountEquals(1)[0]

    private fun confirmButton() =
        composeRule.onNode(hasText(string(R.string.encrypted_restore_action)) and hasClickAction() and InDialog)

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private companion object {
        const val PASSWORD = "Synthetic-Marker-0001"
        const val MARKER_PASSWORD = "Synthetic-Marker-0002"
        val FILE_A: Uri = Uri.parse("content://com.android.providers.downloads.documents/document/synthetic-b4-a")
        val FILE_B: Uri = Uri.parse("content://com.android.providers.downloads.documents/document/synthetic-b4-b")
        const val FRAMES_MS = 300L
    }
}
