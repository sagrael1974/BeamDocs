package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performTextInput
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.settings.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.settings.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.ui.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Backup screen as rendered: the PDF copies start collapsed and stay as the user left them, the
 * collapsed section still reports automation, runs and failures, and every operation is one expansion
 * away. The per-language 200 % checks live in [SettingsDisclosureLargeTextInstrumentedTest].
 *
 * A click here proves the callback fires. That a backup or restore actually runs is the device smoke.
 */
@RunWith(AndroidJUnit4::class)
class BackupSettingsScreenInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val fixture = BackupScreenFixture()

    @Test
    fun aNewVisitOpensWithThePdfCopiesCollapsed() {
        composeRule.setContent { SettingsTestScene { fixture.Screen() } }

        toggle().assert(hasState(R.string.settings_disclosure_collapsed))
        composeRule.onAllNodesWithText(string(R.string.backup_pdf_copy_now_action)).assertCountEquals(0)
        composeRule.onAllNodesWithText(string(R.string.backup_pdf_restore_action)).assertCountEquals(0)
        showsText(string(R.string.backup_beamdocs_create_action))
        showsText(string(R.string.backup_pdf_copies_desc))
    }

    @Test
    fun collapsedStillShowsWhatTheAutomaticCopiesAreDoing() {
        composeRule.setContent { SettingsTestScene { fixture.Screen() } }
        val lost = configuredBackupSettings().copy(folderAccessState = BackupFolderAccessState.ACCESS_LOST)

        listOf(
            BackupSettings(autoBackupEnabled = true) to string(R.string.backup_auto_choose_folder_first),
            lost.copy(autoBackupEnabled = true) to string(R.string.backup_auto_access_lost_enabled_desc),
            lost to string(R.string.backup_auto_access_lost_desc),
            configuredBackupSettings().copy(autoBackupEnabled = true, initialFullBackupCompleted = false) to
                string(R.string.backup_auto_initial_full_pending),
            configuredBackupSettings().copy(autoBackupEnabled = true) to
                string(R.string.backup_auto_enabled_folder_desc, BACKUP_FOLDER),
            configuredBackupSettings() to string(R.string.backup_auto_disabled_folder_desc, BACKUP_FOLDER)
        ).forEach { (state, expected) ->
            composeRule.runOnIdle { fixture.settings = state }
            showsText(expected)
        }
        toggle().assert(hasState(R.string.settings_disclosure_collapsed))
    }

    @Test
    fun collapsedShowsARunningCopyAndALastCopyThatNeedsAction() {
        composeRule.setContent { SettingsTestScene { fixture.Screen() } }

        composeRule.runOnIdle { fixture.isBackupRunning = true }
        showsText(string(R.string.backup_running))

        composeRule.runOnIdle {
            fixture.isBackupRunning = false
            fixture.settings = configuredBackupSettings().copy(lastOutcome = BackupLastOutcomeState.FAILED)
        }
        showsText(string(R.string.backup_last_failed))
        composeRule.onAllNodesWithText(string(R.string.backup_running)).assertCountEquals(0)

        composeRule.runOnIdle { fixture.settings = backupSettingsWithIssues() }
        showsText(string(R.string.backup_last_completed_with_issues, BACKUP_EXPORTED, BACKUP_SKIPPED, BACKUP_FAILED))

        composeRule.runOnIdle {
            fixture.settings = configuredBackupSettings().copy(lastOutcome = BackupLastOutcomeState.COMPLETED)
        }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(string(R.string.backup_pdf_last_title)).assertCountEquals(0)
        toggle().assert(hasState(R.string.settings_disclosure_collapsed))
    }

    @Test
    fun expandedShowsTheSameRunningCopyAndFailure() {
        composeRule.setContent { SettingsTestScene { fixture.Screen() } }
        toggle().performClick()

        composeRule.runOnIdle { fixture.isBackupRunning = true }
        showsText(string(R.string.backup_running))
        composeRule.onNodeWithText(string(R.string.backup_running)).assertIsNotEnabled()

        composeRule.runOnIdle {
            fixture.isBackupRunning = false
            fixture.settings = configuredBackupSettings().copy(lastOutcome = BackupLastOutcomeState.FAILED)
        }
        showsText(string(R.string.backup_last_failed))
        showsText(string(R.string.backup_pdf_copy_now_action))
        toggle().assert(hasState(R.string.settings_disclosure_expanded))
    }

    @Test
    fun nothingTheSectionReportsOpensItOnItsOwn() {
        fixture.settings = configuredBackupSettings().copy(lastOutcome = BackupLastOutcomeState.FAILED)
        composeRule.setContent { SettingsTestScene { fixture.Screen() } }
        toggle().assert(hasState(R.string.settings_disclosure_collapsed))

        composeRule.runOnIdle {
            fixture.settings = configuredBackupSettings().copy(
                autoBackupEnabled = true,
                folderAccessState = BackupFolderAccessState.ACCESS_LOST,
                lastOutcome = BackupLastOutcomeState.FAILED
            )
            fixture.isBackupRunning = true
        }
        composeRule.waitForIdle()

        toggle().assert(hasState(R.string.settings_disclosure_collapsed))
        composeRule.onAllNodesWithText(string(R.string.backup_pdf_copy_now_action)).assertCountEquals(0)
    }

    @Test
    fun theHeadingIsAButtonThatRevealsAllFourOperations_andCollapsingRunsNothing() {
        composeRule.setContent { SettingsTestScene { fixture.Content() } }

        toggle()
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        toggle().assert(hasState(R.string.settings_disclosure_expanded))

        clickAction(string(R.string.backup_beamdocs_create_action))
        clickAction(string(R.string.backup_beamdocs_restore_action))
        clickAction(string(R.string.backup_pdf_copy_now_action))
        clickAction(string(R.string.backup_pdf_restore_action))
        clickAction(string(R.string.backup_pdf_auto_title))

        list().performScrollToNode(hasText(string(R.string.backup_pdf_copies_title)))
        toggle().performClick()
        toggle().assert(hasState(R.string.settings_disclosure_collapsed))

        composeRule.runOnIdle {
            assertEquals(listOf("create", "restoreFile", "copyNow", "restorePreview", "auto:true"), fixture.calls)
        }
    }

    @Test
    fun anExpandedSectionStaysExpandedAfterRecreation() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { SettingsTestScene { fixture.Screen() } }
        toggle().performClick()

        restoration.emulateSavedInstanceStateRestore()

        toggle().assert(hasState(R.string.settings_disclosure_expanded))
    }

    /**
     * A system file or folder picker covers the activity: it stops and resumes, and the section keeps
     * the user's choice. Leaving the route and coming back is a new visit, so it starts collapsed.
     */
    @Test
    fun returningFromAPickerKeepsTheChoice_butANewVisitStartsCollapsed() {
        lateinit var navController: NavHostController
        composeRule.setContent {
            SettingsTestScene {
                navController = rememberNavController()
                NavHost(navController = navController, startDestination = SETTINGS_ROUTE) {
                    composable(SETTINGS_ROUTE) { Text(SETTINGS_ROUTE) }
                    composable(BACKUP_ROUTE) { fixture.Screen() }
                }
            }
        }
        composeRule.runOnIdle { navController.navigate(BACKUP_ROUTE) }
        toggle().performClick()

        composeRule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        composeRule.waitForIdle()
        toggle().assert(hasState(R.string.settings_disclosure_expanded))

        composeRule.runOnIdle { navController.popBackStack() }
        composeRule.waitForIdle()
        composeRule.runOnIdle { navController.navigate(BACKUP_ROUTE) }
        composeRule.waitForIdle()
        toggle().assert(hasState(R.string.settings_disclosure_collapsed))
    }

    @Test
    fun thePasswordDialogAndTheRestorePreviewOpenOverACollapsedSection() {
        composeRule.setContent { SettingsTestScene { fixture.Screen() } }

        composeRule.runOnIdle { fixture.encryptedState = EncryptedBackupUiState(isPasswordRequested = true) }
        composeRule.onNodeWithText(string(R.string.encrypted_backup_password_title)).assertIsDisplayed()

        composeRule.runOnIdle {
            fixture.encryptedState = EncryptedBackupUiState()
            fixture.autoRestoreState = AutoRestoreUiState(isLoading = true)
        }
        composeRule.onNodeWithText(string(R.string.restore_auto_preview_loading)).assertIsDisplayed()
        toggle().assert(hasState(R.string.settings_disclosure_collapsed))
    }

    /** BK2c: the scope note always; the switch only with a saved signature, off on every open. */
    @Test
    fun theCreateDialogStatesTheScopeAndOffersTheSignatureOnlyWhenOneExists() {
        composeRule.setContent { SettingsTestScene { fixture.Screen() } }

        composeRule.runOnIdle { fixture.encryptedState = EncryptedBackupUiState(isPasswordRequested = true) }
        composeRule.onNodeWithText(string(R.string.encrypted_backup_scope_note)).assertExists()
        composeRule.onAllNodesWithText(string(R.string.encrypted_backup_include_signature)).assertCountEquals(0)
        confirmPassword()
        assertEquals(listOf("confirm:false"), fixture.calls)

        fixture.calls.clear()
        composeRule.runOnIdle { fixture.encryptedState = EncryptedBackupUiState() }
        composeRule.runOnIdle {
            fixture.encryptedState = EncryptedBackupUiState(isPasswordRequested = true, hasSavedSignature = true)
        }
        val switch = composeRule.onNode(hasText(string(R.string.encrypted_backup_include_signature)) and isToggleable())
        switch.assertIsOff()
        switch.performClick()
        switch.assertIsOn()
        confirmPassword()
        assertEquals(listOf("confirm:true"), fixture.calls)

        composeRule.runOnIdle { fixture.encryptedState = EncryptedBackupUiState() }
        composeRule.runOnIdle {
            fixture.encryptedState = EncryptedBackupUiState(isPasswordRequested = true, hasSavedSignature = true)
        }
        composeRule.onNode(hasText(string(R.string.encrypted_backup_include_signature)) and isToggleable()).assertIsOff()
    }

    private fun confirmPassword() {
        val fields = composeRule.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("password123")
        fields[1].performTextInput("password123")
        composeRule.onNode(hasText(string(R.string.encrypted_backup_create_action)) and hasClickAction() and isEnabled() and
            hasAnyAncestor(isDialog()))
            .performClick()
        composeRule.waitForIdle()
    }

    private fun clickAction(label: String) {
        val action = hasText(label) and hasClickAction()
        list().performScrollToNode(action)
        composeRule.onNode(action).performClick()
    }

    private fun showsText(text: String) {
        list().performScrollToNode(hasText(text))
        composeRule.onNodeWithText(text).assertIsDisplayed()
    }

    private fun toggle(): SemanticsNodeInteraction =
        composeRule.onNode(hasText(string(R.string.backup_pdf_copies_title)) and hasClickAction())

    private fun list(): SemanticsNodeInteraction = composeRule.onNode(hasScrollToIndexAction())

    private fun hasState(stateRes: Int): SemanticsMatcher =
        SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, string(stateRes))

    private fun string(id: Int, vararg args: Any): String = composeRule.activity.getString(id, *args)

    private companion object {
        const val SETTINGS_ROUTE = "settings"
        const val BACKUP_ROUTE = "backup"
    }
}
