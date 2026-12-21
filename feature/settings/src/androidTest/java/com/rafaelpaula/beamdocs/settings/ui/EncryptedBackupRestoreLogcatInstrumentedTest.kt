package com.rafaelpaula.beamdocs.settings.ui

import android.net.Uri
import android.os.Process
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.core.ui.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * B4-AC7: a restore with a wrong password, a dismiss, a recreation with the dialog open and a
 * successful restore log no password, no file name, no folder name and no URI. One marker token
 * sits in the password, the picked file's name and URI path, and the harness folder's name and
 * URI. A probe line with the marker is written and must be found first, then no other line of
 * this process may hold it.
 */
@RunWith(AndroidJUnit4::class)
class EncryptedBackupRestoreLogcatInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = BackupPickHarness(
        folderName = "Folder $MARKER",
        folderUri = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3A$MARKER")
    )

    @Test
    fun wrongPasswordDismissRecreationAndARestoreLogNoPasswordFileOrUri() {
        Log.i(PROBE_TAG, "probe $PASSWORD")
        composeRule.activityRule.scenario.onActivity(harness::setContentOn)
        composeRule.waitForIdle()

        // A wrong password, then a dismiss.
        pick()
        typeAndConfirm()
        answer(EncryptedRestoreError.WRONG_PASSWORD)
        composeRule.onAllNodesWithText(string(R.string.encrypted_restore_wrong_password)).assertCountEquals(1)
        composeRule.onNode(hasText(string(R.string.cancel)) and hasClickAction() and InDialog).performClick()
        composeRule.waitForIdle()

        // A new pick, typed, recreated with the dialog open, then a successful restore.
        pick()
        field().performTextInput(PASSWORD)
        val saved = harness.saveRegistryState()
        composeRule.activityRule.scenario.recreate()
        harness.restoreRegistryState(saved)
        composeRule.activityRule.scenario.onActivity(harness::setContentOn)
        composeRule.waitForIdle()
        typeAndConfirm()
        answer(null)
        composeRule.onAllNodesWithText(string(R.string.encrypted_restore_finished)).assertCountEquals(1)
        assertEquals(2, harness.calls.count { it == "restoreEncryptedBackup" })

        val lines = ownLogcat()
        val probe = lines.indexOfFirst { PROBE_TAG in it && MARKER in it }
        assertTrue("the probe line must be captured first", probe >= 0)
        val leaks = lines.filterIndexed { index, line -> index != probe && MARKER in line }
        assertEquals("lines holding the marker", emptyList<String>(), leaks)
    }

    private fun pick() {
        composeRule.onNode(hasText(string(R.string.backup_beamdocs_restore_action)) and hasClickAction() and !InDialog)
            .performClick()
        composeRule.waitForIdle()
        assertTrue(harness.dispatchPickedFile(harness.launches.last(), FILE))
        composeRule.waitForIdle()
    }

    private fun typeAndConfirm() {
        field().performTextInput(PASSWORD)
        composeRule.mainClock.autoAdvance = false
        composeRule.onNode(hasText(string(R.string.encrypted_restore_action)) and hasClickAction() and InDialog)
            .performClick()
        composeRule.mainClock.advanceTimeBy(FRAMES_MS)
        assertTrue(harness.isRestoreWaiting)
    }

    private fun answer(error: EncryptedRestoreError?) {
        harness.answerRestore(Result.success(EncryptedRestoreResult(restored = if (error == null) 1 else 0, failed = 0, error = error)))
        composeRule.mainClock.advanceTimeBy(FRAMES_MS)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    private fun field() = composeRule.onAllNodes(IsTextField and InDialog).assertCountEquals(1)[0]

    private fun ownLogcat(): List<String> {
        val process = ProcessBuilder("logcat", "-d", "-v", "brief", "--pid=${Process.myPid()}")
            .redirectErrorStream(true)
            .start()
        return process.inputStream.bufferedReader().use { it.readLines() }.also { process.waitFor() }
    }

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private companion object {
        const val PROBE_TAG = "B4LogProbe"
        const val MARKER = "QZB4MARK"
        const val PASSWORD = "Synthetic-$MARKER-0001"
        val FILE: Uri = Uri.parse("content://com.android.providers.downloads.documents/document/$MARKER.bdbak")
    }
}

private const val FRAMES_MS = 300L
