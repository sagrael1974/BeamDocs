package com.rafaelpaula.beamdocs.settings.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.ui.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A backup picker that no app on the device can open. The controller must clear its pending
 * selection and tell the user, so a later pick is not routed to the failed request; the screen
 * must show one current message and open nothing. Runs on a device because
 * [ActivityNotFoundException] is a stub on the JVM.
 *
 * The screen cases use the device's own missing picker (BeamDocs_D1 has no documents app) and
 * are skipped on a device that has one.
 */
@RunWith(AndroidJUnit4::class)
class BackupPickerNoHandlerInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val pending = mutableListOf<BackupFolderSelectionIntent?>()
    private val calls = mutableListOf<String>()

    @Test
    fun folderPickerWithoutHandlerClearsThePendingSelectionAndReportsOnce() {
        val controller = controller(launch = { throw ActivityNotFoundException("synthetic: no picker") })

        controller.launch(BackupFolderSelectionIntent.ChangeFolder)

        assertEquals(listOf(BackupFolderSelectionIntent.ChangeFolder, null), pending)
        assertEquals(listOf("launch", "onNoHandler"), calls)
    }

    @Test
    fun otherFolderPickerFailurePropagatesAndKeepsThePendingSelection() {
        val failure = IllegalStateException("synthetic launch failure")
        val controller = controller(launch = { throw failure })

        try {
            controller.launch(BackupFolderSelectionIntent.ManualBackup)
            fail("The launch failure must propagate")
        } catch (thrown: IllegalStateException) {
            assertSame(failure, thrown)
        }

        // Not translated, so not cleaned up either: the failure is the caller's, as before.
        assertEquals(listOf<BackupFolderSelectionIntent?>(BackupFolderSelectionIntent.ManualBackup), pending)
        assertEquals(listOf("launch"), calls)
    }

    @Test
    fun folderPickerThatOpensKeepsThePendingSelectionForItsResult() {
        val controller = controller(launch = {})

        controller.launch(BackupFolderSelectionIntent.RestoreAuto)

        assertEquals(listOf<BackupFolderSelectionIntent?>(BackupFolderSelectionIntent.RestoreAuto), pending)
        assertEquals(listOf("launch"), calls)
    }

    @Test
    fun restoreFromFileWithoutPickerShowsOneCurrentMessageAndOpensNothing() {
        assumeNoHandler(
            Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
        )
        val hostState = SnackbarHostState()
        val fixture = BackupScreenFixture()
        setScreen(fixture, hostState)
        val message = string(R.string.error_backup_file_no_picker)

        repeat(RAPID_TAPS) { clickAction(string(R.string.backup_beamdocs_restore_action)) }

        composeRule.onAllNodesWithText(message).assertCountEquals(1)
        composeRule.onAllNodesWithText(string(R.string.encrypted_restore_password_title))
            .assertCountEquals(0)
        assertTrue(fixture.calls.isEmpty())

        composeRule.runOnIdle { hostState.currentSnackbarData?.dismiss() }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(message).assertCountEquals(0)
        assertEquals(null, hostState.currentSnackbarData)
    }

    @Test
    fun choosingTheFirstFolderWithoutPickerShowsTheFolderMessageAndChangesNothing() {
        assumeNoHandler(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE))
        val hostState = SnackbarHostState()
        val fixture = BackupScreenFixture().apply { settings = BackupSettings() }
        setScreen(fixture, hostState)

        // Since B1 the folder row's tonal action owns the tap, not the row.
        clickAction(string(R.string.backup_choose_folder_action))

        composeRule.onAllNodesWithText(string(R.string.error_backup_folder_no_picker))
            .assertCountEquals(1)
        assertTrue(fixture.calls.isEmpty())
    }

    private fun controller(launch: () -> Unit) = BackupFolderPickerController(
        launchPicker = {
            calls += "launch"
            launch()
        },
        setPendingIntent = { pending += it },
        onNoHandler = { calls += "onNoHandler" }
    )

    private fun setScreen(fixture: BackupScreenFixture, hostState: SnackbarHostState) {
        composeRule.setContent {
            SettingsTestScene {
                BackupSettingsScreen(
                    binding = fixture.binding(),
                    snackbarHostState = hostState,
                    onNavigateBack = {}
                )
            }
        }
    }

    private fun assumeNoHandler(intent: Intent) {
        val handlers = composeRule.activity.packageManager.queryIntentActivities(intent, 0)
        assumeTrue("This device has an app for the picker", handlers.isEmpty())
    }

    private fun clickAction(label: String) {
        val action = hasText(label, substring = true) and hasClickAction()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(action)
        composeRule.onNode(action).performClick()
    }

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private companion object {
        const val RAPID_TAPS = 3
    }
}
