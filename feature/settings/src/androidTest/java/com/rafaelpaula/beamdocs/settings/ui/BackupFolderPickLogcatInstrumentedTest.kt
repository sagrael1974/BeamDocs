package com.rafaelpaula.beamdocs.settings.ui

import android.net.Uri
import android.os.Process
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * B2-AC4: a folder pick, a cancelled pick and a failed folder save log no folder name and no
 * folder URI. The synthetic folder's name and URI carry a marker token; a probe line with the
 * marker is written and must be found first, so the capture of this process's logcat is proven to
 * work, and then no other line of this process may hold the marker.
 */
@RunWith(AndroidJUnit4::class)
class BackupFolderPickLogcatInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun pickCancelAndFailedSaveLogNoFolderNameOrUri() {
        val harness = BackupPickHarness(
            folderName = "Folder $MARKER",
            folderUri = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3A$MARKER")
        )
        Log.i(PROBE_TAG, "probe $MARKER")
        composeRule.activityRule.scenario.onActivity(harness::setContentOn)
        composeRule.waitForIdle()

        // Pick: granted and saved, the password dialog opens; closed again without a backup.
        assertTrue(harness.dispatchPicked(launchCreatePick(harness)))
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(string(R.string.encrypted_backup_password_title)).assertCountEquals(1)
        composeRule.runOnUiThread { harness.viewModel.dismissEncryptedBackupPassword() }

        // Cancel.
        assertTrue(harness.dispatchCancelled(launchCreatePick(harness)))
        composeRule.waitForIdle()

        // Failed save.
        harness.failSaves = true
        assertTrue(harness.dispatchPicked(launchCreatePick(harness)))
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(string(R.string.backup_failed)).assertCountEquals(1)
        assertEquals(
            listOf("persistBackupFolderAccess", "saveBackupFolder", "persistBackupFolderAccess", "saveBackupFolder"),
            harness.calls
        )

        val lines = ownLogcat()
        val probe = lines.indexOfFirst { PROBE_TAG in it && MARKER in it }
        assertTrue("the probe line must be captured first", probe >= 0)
        val leaks = lines.filterIndexed { index, line -> index != probe && MARKER in line }
        assertEquals("lines holding the folder marker", emptyList<String>(), leaks)
    }

    private fun launchCreatePick(harness: BackupPickHarness): Int {
        val before = harness.launches.size
        composeRule.runOnUiThread { harness.viewModel.requestEncryptedBackup() }
        composeRule.waitForIdle()
        assertEquals(before + 1, harness.launches.size)
        return harness.launches.last()
    }

    private fun ownLogcat(): List<String> {
        val process = ProcessBuilder("logcat", "-d", "-v", "brief", "--pid=${Process.myPid()}")
            .redirectErrorStream(true)
            .start()
        return process.inputStream.bufferedReader().use { it.readLines() }.also { process.waitFor() }
    }

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private companion object {
        const val PROBE_TAG = "B2LogProbe"
        const val MARKER = "QZB2MARK"
    }
}
