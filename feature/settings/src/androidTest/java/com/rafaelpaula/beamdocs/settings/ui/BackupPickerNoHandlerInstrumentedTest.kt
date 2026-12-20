package com.rafaelpaula.beamdocs.settings.ui

import android.content.ActivityNotFoundException
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A backup picker that no app on the device can open. The controller must clear its pending
 * selection and tell the user, so a later pick is not routed to the failed request; the screen
 * must show one current message and open nothing. Runs on a device because
 * [ActivityNotFoundException] is a stub on the JVM.
 *
 * The screen cases run on a controlled result registry whose launches throw
 * [ActivityNotFoundException], as the platform does when no app can pick, so they hold on every
 * device. They used to ask the device whether it had a picker, but package visibility hides the
 * documents app from that query on API 30+ while the launch still opens it (BeamDocs_D2): the
 * picker then covered the screen and the cases failed with "No compose hierarchies found".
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
        val hostState = SnackbarHostState()
        val fixture = BackupScreenFixture().apply { settings = BackupSettings() }
        setScreen(fixture, hostState)

        // Since B1 the folder row's tonal action owns the tap, not the row.
        clickAction(string(R.string.backup_choose_folder_action))

        composeRule.onAllNodesWithText(string(R.string.error_backup_folder_no_picker))
            .assertCountEquals(1)
        assertTrue(fixture.calls.isEmpty())
    }

    /**
     * B2-AC1: "Create backup" with no folder and no app that can pick one. The launch throws as the
     * platform does (controlled registry, so it runs on every device): today's no-picker message,
     * no password dialog, nothing saved. A later valid pick then opens the dialog exactly once.
     */
    @Test
    fun createBackupWithoutPickerShowsTheFolderMessageThenAValidPickOpensTheDialogOnce() {
        val harness = BackupPickHarness().apply {
            launchFailure = { ActivityNotFoundException("synthetic: no picker") }
        }
        composeRule.activityRule.scenario.onActivity(harness::setContentOn)
        composeRule.waitForIdle()
        val dialogTitle = string(R.string.encrypted_backup_password_title)

        composeRule.runOnUiThread { harness.viewModel.requestEncryptedBackup() }
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText(string(R.string.error_backup_folder_no_picker)).assertCountEquals(1)
        composeRule.onAllNodesWithText(dialogTitle).assertCountEquals(0)
        assertTrue(harness.launches.isEmpty())
        assertTrue(harness.calls.isEmpty())

        harness.launchFailure = null
        composeRule.runOnUiThread { harness.viewModel.requestEncryptedBackup() }
        composeRule.waitForIdle()
        assertTrue(harness.dispatchPicked(harness.launches.single()))
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText(dialogTitle).assertCountEquals(1)
        assertEquals(listOf("persistBackupFolderAccess", "saveBackupFolder"), harness.calls)
        composeRule.onAllNodesWithText(string(R.string.backup_folder_selected)).assertCountEquals(0)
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
        val noPicker = ControlledResultRegistry(mutableListOf()) {
            { ActivityNotFoundException("synthetic: no picker") }
        }
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = noPicker
        }
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                SettingsTestScene {
                    BackupSettingsScreen(
                        binding = fixture.binding(),
                        snackbarHostState = hostState,
                        onNavigateBack = {}
                    )
                }
            }
        }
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
