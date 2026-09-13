package com.rafaelpaula.beamdocs.settings.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.privacy.PersistedSafPermissionToken
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * The Backup screen as rendered: the PDF copies start collapsed and stay as the user left them, the
 * collapsed section still reports automation, runs and failures, every operation is one expansion
 * away, and at twice the font size nothing is cut or out of reach in Polish or German.
 *
 * A click here proves the callback fires. That a backup or restore actually runs is the device smoke.
 */
@RunWith(AndroidJUnit4::class)
class BackupSettingsScreenInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var settings by mutableStateOf(configured())
    private var isBackupRunning by mutableStateOf(false)
    private var encryptedState by mutableStateOf(EncryptedBackupUiState())
    private var autoRestoreState by mutableStateOf(AutoRestoreUiState())
    private val calls = mutableListOf<String>()
    private var localizedResources: Resources? = null

    @Test
    fun aNewVisitOpensWithThePdfCopiesCollapsed() {
        composeRule.setContent { Scene { Screen() } }

        toggle().assert(hasState(R.string.settings_disclosure_collapsed))
        composeRule.onAllNodesWithText(string(R.string.backup_pdf_copy_now_action)).assertCountEquals(0)
        composeRule.onAllNodesWithText(string(R.string.backup_pdf_restore_action)).assertCountEquals(0)
        showsText(string(R.string.backup_beamdocs_create_action))
        showsText(string(R.string.backup_pdf_copies_desc))
    }

    @Test
    fun collapsedStillShowsWhatTheAutomaticCopiesAreDoing() {
        composeRule.setContent { Scene { Screen() } }

        listOf(
            BackupSettings(autoBackupEnabled = true) to string(R.string.backup_auto_choose_folder_first),
            configured().copy(autoBackupEnabled = true, folderAccessState = BackupFolderAccessState.ACCESS_LOST) to
                string(R.string.backup_auto_access_lost_desc),
            configured().copy(autoBackupEnabled = true, initialFullBackupCompleted = false) to
                string(R.string.backup_auto_initial_full_pending),
            configured().copy(autoBackupEnabled = true) to string(R.string.backup_auto_enabled_folder_desc, FOLDER),
            configured() to string(R.string.backup_auto_disabled_folder_desc, FOLDER)
        ).forEach { (state, expected) ->
            composeRule.runOnIdle { settings = state }
            showsText(expected)
        }
        toggle().assert(hasState(R.string.settings_disclosure_collapsed))
    }

    @Test
    fun collapsedShowsARunningCopyAndALastCopyThatNeedsAction() {
        composeRule.setContent { Scene { Screen() } }

        composeRule.runOnIdle { isBackupRunning = true }
        showsText(string(R.string.backup_running))

        composeRule.runOnIdle {
            isBackupRunning = false
            settings = configured().copy(lastOutcome = BackupLastOutcomeState.FAILED)
        }
        showsText(string(R.string.backup_last_failed))
        composeRule.onAllNodesWithText(string(R.string.backup_running)).assertCountEquals(0)

        composeRule.runOnIdle { settings = withIssues() }
        showsText(issuesText())

        composeRule.runOnIdle { settings = configured().copy(lastOutcome = BackupLastOutcomeState.COMPLETED) }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(string(R.string.backup_pdf_last_title)).assertCountEquals(0)
        toggle().assert(hasState(R.string.settings_disclosure_collapsed))
    }

    @Test
    fun expandedShowsTheSameRunningCopyAndFailure() {
        composeRule.setContent { Scene { Screen() } }
        toggle().performClick()

        composeRule.runOnIdle { isBackupRunning = true }
        showsText(string(R.string.backup_running))
        composeRule.onNodeWithText(string(R.string.backup_running)).assertIsNotEnabled()

        composeRule.runOnIdle {
            isBackupRunning = false
            settings = configured().copy(lastOutcome = BackupLastOutcomeState.FAILED)
        }
        showsText(string(R.string.backup_last_failed))
        showsText(string(R.string.backup_pdf_copy_now_action))
        toggle().assert(hasState(R.string.settings_disclosure_expanded))
    }

    @Test
    fun nothingTheSectionReportsOpensItOnItsOwn() {
        settings = configured().copy(lastOutcome = BackupLastOutcomeState.FAILED)
        composeRule.setContent { Scene { Screen() } }
        toggle().assert(hasState(R.string.settings_disclosure_collapsed))

        composeRule.runOnIdle {
            settings = configured().copy(
                autoBackupEnabled = true,
                folderAccessState = BackupFolderAccessState.ACCESS_LOST,
                lastOutcome = BackupLastOutcomeState.FAILED
            )
            isBackupRunning = true
        }
        composeRule.waitForIdle()

        toggle().assert(hasState(R.string.settings_disclosure_collapsed))
        composeRule.onAllNodesWithText(string(R.string.backup_pdf_copy_now_action)).assertCountEquals(0)
    }

    @Test
    fun theHeadingIsAButtonThatRevealsAllFourOperations_andCollapsingRunsNothing() {
        composeRule.setContent { Scene { Content() } }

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
            assertEquals(listOf("create", "restoreFile", "copyNow", "restorePreview", "auto:true"), calls)
        }
    }

    @Test
    fun anExpandedSectionStaysExpandedAfterRecreation() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Scene { Screen() } }
        toggle().performClick()

        restoration.emulateSavedInstanceStateRestore()

        toggle().assert(hasState(R.string.settings_disclosure_expanded))
    }

    @Test
    fun thePasswordDialogAndTheRestorePreviewOpenOverACollapsedSection() {
        composeRule.setContent { Scene { Screen() } }

        composeRule.runOnIdle { encryptedState = EncryptedBackupUiState(isPasswordRequested = true) }
        composeRule.onNodeWithText(string(R.string.encrypted_backup_password_title)).assertIsDisplayed()

        composeRule.runOnIdle {
            encryptedState = EncryptedBackupUiState()
            autoRestoreState = AutoRestoreUiState(isLoading = true)
        }
        composeRule.onNodeWithText(string(R.string.restore_auto_preview_loading)).assertIsDisplayed()
        toggle().assert(hasState(R.string.settings_disclosure_collapsed))
    }

    @Test
    fun atTwiceTheFontScaleInPolishNoTextIsCutAndEveryActionIsReachable() =
        assertLargeText(Locale.forLanguageTag("pl-PL"))

    @Test
    fun atTwiceTheFontScaleInGermanNoTextIsCutAndEveryActionIsReachable() =
        assertLargeText(Locale.forLanguageTag("de-DE"))

    private fun assertLargeText(locale: Locale) {
        localizedResources = localizedContext(composeRule.activity, locale).resources
        // The longest collapsed lines: a lost folder under a switched-on mirror and an incomplete copy.
        settings = withIssues().copy(
            autoBackupEnabled = true,
            folderAccessState = BackupFolderAccessState.ACCESS_LOST
        )
        composeRule.setContent { Scene(locale = locale, fontScale = 2f) { Content() } }

        assertNoTextCut(
            mustInclude = listOf(
                string(R.string.backup_pdf_copies_desc),
                string(R.string.backup_auto_access_lost_desc),
                issuesText(),
                string(R.string.backup_android_folder_note)
            )
        )
        assertReachable(
            listOf(
                string(R.string.backup_choose_folder_again),
                string(R.string.backup_beamdocs_create_action),
                string(R.string.backup_beamdocs_restore_action),
                string(R.string.backup_pdf_copies_title)
            )
        )

        toggle().performClick()

        assertNoTextCut(
            mustInclude = listOf(
                string(R.string.backup_pdf_copy_now_action),
                string(R.string.backup_pdf_restore_action)
            )
        )
        assertReachable(
            listOf(
                string(R.string.backup_pdf_auto_title),
                string(R.string.backup_pdf_copy_now_action),
                string(R.string.backup_pdf_restore_action)
            )
        )
    }

    /**
     * Walks every list item and checks each rendered text. `hasVisualOverflow` is not usable: a
     * wrap-content `Text` reads as overflowing when it fits. Cut means an ellipsized line, a line past
     * the laid-out width, or lines past `maxLines`/the height, which `didOverflowHeight` reports.
     * [mustInclude] keeps the walk honest: a text that never rendered, or rendered in the wrong
     * language, fails instead of passing unchecked.
     */
    private fun assertNoTextCut(mustInclude: List<String>) {
        val seen = mutableSetOf<String>()
        val cut = linkedSetOf<String>()
        repeat(LIST_ITEMS) { index ->
            list().performScrollToIndex(index)
            composeRule.onAllNodes(HasTextLayout, useUnmergedTree = true).fetchSemanticsNodes().forEach { node ->
                val text = node.config.getOrElse(SemanticsProperties.Text) { emptyList() }.joinToString(" ")
                seen += text
                val layouts = mutableListOf<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
                val layout = layouts.single()
                // The width of the line's glyphs, not its right edge: the semantics layout is rebuilt
                // at the incoming max width, so an end-aligned label that fits reports a right edge far
                // past its own box (measured on A065: "Zalecane" 272 px wide at left 1659, right 1931).
                // One pixel of slack, because that rebuilt layout rounds differently from the box: a
                // one-line "Utwórz backup" measured 469 px of glyphs in its 468 px box.
                val cutLine = (0 until layout.lineCount).firstOrNull { line ->
                    layout.isLineEllipsized(line) ||
                        layout.getLineRight(line) - layout.getLineLeft(line) > layout.size.width + 1f
                }
                if (cutLine != null || layout.didOverflowHeight) {
                    cut += "'$text': line $cutLine (left ${cutLine?.let(layout::getLineLeft)}, right " +
                        "${cutLine?.let(layout::getLineRight)}), ${layout.lineCount} lines, height overflow " +
                        "${layout.didOverflowHeight}, size ${layout.size}"
                }
            }
        }
        assertTrue("cut texts:\n${cut.joinToString("\n")}", cut.isEmpty())
        val missing = mustInclude.filterNot(seen::contains)
        assertTrue("never rendered: $missing", missing.isEmpty())
    }

    private fun assertReachable(labels: List<String>) {
        labels.forEach { label ->
            val action = hasText(label) and hasClickAction()
            list().performScrollToNode(action)
            val height = composeRule.onNode(action)
                .assertIsDisplayed()
                .assertIsEnabled()
                .getUnclippedBoundsInRoot()
                .height
            assertTrue("'$label' is only $height tall", height >= MinTouchTarget)
        }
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

    private fun string(id: Int, vararg args: Any): String =
        (localizedResources ?: composeRule.activity.resources).getString(id, *args)

    private fun issuesText(): String =
        string(R.string.backup_last_completed_with_issues, EXPORTED, SKIPPED, FAILED)

    private fun withIssues(): BackupSettings = configured().copy(
        lastOutcome = BackupLastOutcomeState.COMPLETED_WITH_ISSUES,
        lastExportedCount = EXPORTED,
        lastSkippedCount = SKIPPED,
        lastFailedCount = FAILED
    )

    private fun configured(): BackupSettings = BackupSettings(
        treeUri = PersistedSafPermissionToken.fromRawToken(TREE),
        folderDisplayName = FOLDER,
        folderAccessState = BackupFolderAccessState.AVAILABLE,
        initialFullBackupCompleted = true
    )

    private fun binding(): BackupSettingsBinding = BackupSettingsBinding(
        settings = settings,
        folder = BackupFolderBinding(
            pendingIntent = null,
            onPickerConsumed = {},
            onFolderPicked = { _, _, _ -> },
            onChangeFolder = { calls += "changeFolder" }
        ),
        encrypted = BackupEncryptedBinding(
            state = encryptedState,
            onRequestBackup = { calls += "create" },
            onDismissPassword = {},
            onCreate = {},
            onRestore = { _, _ -> }
        ),
        pdfCopies = BackupPdfCopiesBinding(
            isBackupRunning = isBackupRunning,
            onAutoBackupToggleRequested = { calls += "auto:$it" },
            onBackupNow = { calls += "copyNow" }
        ),
        autoRestore = BackupAutoRestoreBinding(
            state = autoRestoreState,
            onRestoreFromBackupFolder = { calls += "restorePdf" },
            onPreviewSelected = {},
            onRunRestore = {},
            onDismiss = {}
        )
    )

    @Composable
    private fun Screen() {
        BackupSettingsScreen(
            binding = binding(),
            snackbarHostState = remember { SnackbarHostState() },
            onNavigateBack = {}
        )
    }

    /** The content without the screen's launchers, so restoring from a file records a call instead of opening the system picker. */
    @Composable
    private fun Content() {
        BackupSettingsContent(
            binding = binding(),
            modifier = Modifier.fillMaxSize(),
            onFolderClick = { calls += "folder" },
            onRestoreFromFile = { calls += "restoreFile" },
            onOpenRestorePreview = { calls += "restorePreview" }
        )
    }

    @Composable
    private fun Scene(
        locale: Locale? = null,
        fontScale: Float? = null,
        content: @Composable () -> Unit
    ) {
        ScannerAppTheme {
            val baseContext = LocalContext.current
            val context = remember(baseContext, locale) {
                locale?.let { localizedContext(baseContext, it) } ?: baseContext
            }
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalContext provides context,
                LocalConfiguration provides context.resources.configuration,
                LocalResources provides context.resources,
                LocalDensity provides Density(base.density, fontScale ?: base.fontScale)
            ) {
                content()
            }
        }
    }

    private companion object {
        const val TREE = "content://com.android.externalstorage.documents/tree/primary%3ABackup"
        const val FOLDER = "Backup"
        const val EXPORTED = 12
        const val SKIPPED = 3
        const val FAILED = 2
        /** Encrypted section, PDF copies, safety note. [assertNoTextCut] fails if one is never seen. */
        const val LIST_ITEMS = 3
        val MinTouchTarget = 48.dp
        val HasTextLayout = SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
    }
}

/**
 * The activity with its resources swapped for another locale. It stays a wrapper around the activity
 * so the result registry the screen's launchers look up is still found.
 */
private fun localizedContext(base: Context, locale: Locale): Context {
    val configuration = Configuration(base.resources.configuration).apply { setLocale(locale) }
    val localized = base.createConfigurationContext(configuration).resources
    return object : ContextWrapper(base) {
        override fun getResources(): Resources = localized
    }
}
