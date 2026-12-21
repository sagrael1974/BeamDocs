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
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.core.ui.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * B3-AC8: a create, a cancel, a recreation while creating and a failed create log no password, no
 * folder name and no folder URI. One marker token sits in the password, the synthetic folder's
 * name and its URI (the archive's file name is chosen inside the repository and never reaches
 * Settings). A probe line with the marker is written and must be found first, then no other line
 * of this process may hold it.
 */
@RunWith(AndroidJUnit4::class)
class EncryptedBackupCreateLogcatInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = BackupPickHarness(
        folderName = "Folder $MARKER",
        folderUri = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3A$MARKER")
    )

    @Test
    fun createCancelRecreationAndAFailedCreateLogNoPasswordFolderOrUri() {
        Log.i(PROBE_TAG, "probe $PASSWORD")
        composeRule.activityRule.scenario.onActivity(harness::setContentOn)

        // Create, recreated while it runs, then it succeeds.
        openTypeAnd(confirm = true)
        val saved = harness.saveRegistryState()
        composeRule.activityRule.scenario.recreate()
        harness.restoreRegistryState(saved)
        composeRule.activityRule.scenario.onActivity(harness::setContentOn)
        composeRule.mainClock.advanceTimeBy(FRAMES_MS)
        harness.answerCreate(Result.success(EncryptedBackupResult(exported = 1, skipped = 0, error = null)))
        settle()
        composeRule.onAllNodesWithText(string(R.string.encrypted_backup_finished)).assertCountEquals(1)

        // Cancel.
        openTypeAnd(confirm = false)
        composeRule.onNode(hasText(string(R.string.cancel)) and hasClickAction() and InDialog).performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(string(R.string.encrypted_backup_password_title)).assertCountEquals(0)

        // A failed create.
        openTypeAnd(confirm = true)
        harness.answerCreate(Result.failure(IllegalStateException("synthetic create failure")))
        settle()
        composeRule.onAllNodesWithText(string(R.string.encrypted_backup_failed)).assertCountEquals(1)
        assertEquals(2, harness.calls.count { it == "createEncryptedBackup" })

        val lines = ownLogcat()
        val probe = lines.indexOfFirst { PROBE_TAG in it && MARKER in it }
        assertTrue("the probe line must be captured first", probe >= 0)
        val leaks = lines.filterIndexed { index, line -> index != probe && MARKER in line }
        assertEquals("lines holding the marker", emptyList<String>(), leaks)
    }

    private fun openTypeAnd(confirm: Boolean) {
        composeRule.waitForIdle()
        composeRule.runOnUiThread { harness.viewModel.requestEncryptedBackup() }
        composeRule.waitForIdle()
        assertTrue(harness.dispatchPicked(harness.launches.last()))
        composeRule.waitForIdle()
        val fields = composeRule.onAllNodes(IsTextField and InDialog).assertCountEquals(2)
        fields[0].performTextInput(PASSWORD)
        fields[1].performTextInput(PASSWORD)
        if (!confirm) return
        composeRule.mainClock.autoAdvance = false
        composeRule.onNode(hasText(string(R.string.encrypted_backup_create_action)) and hasClickAction() and InDialog)
            .performClick()
        composeRule.mainClock.advanceTimeBy(FRAMES_MS)
        assertTrue(harness.isCreateWaiting)
    }

    private fun settle() {
        composeRule.mainClock.advanceTimeBy(FRAMES_MS)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    private fun ownLogcat(): List<String> {
        val process = ProcessBuilder("logcat", "-d", "-v", "brief", "--pid=${Process.myPid()}")
            .redirectErrorStream(true)
            .start()
        return process.inputStream.bufferedReader().use { it.readLines() }.also { process.waitFor() }
    }

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private companion object {
        const val PROBE_TAG = "B3LogProbe"
        const val MARKER = "QZB3MARK"
        const val PASSWORD = "pass-$MARKER-01"
        const val FRAMES_MS = 300L
    }
}
