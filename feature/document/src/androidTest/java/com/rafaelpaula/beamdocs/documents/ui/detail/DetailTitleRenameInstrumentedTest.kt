package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.test.espresso.Espresso
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationHost
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationState
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DocumentDetailTopBar
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The Detail top-bar name is the rename entry for a loaded document, and "Rename" is the
 * first row of More. Only the loaded document's name acts: Original mode, Loading and a
 * hidden bar leave it plain text.
 */
@RunWith(Parameterized::class)
class DetailTitleRenameInstrumentedTest(
    private val languageTag: String,
    private val fontScale: Float
) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var uiState by mutableStateOf<DocumentDetailUiState>(loaded())
    private var showsOriginal by mutableStateOf(false)
    private val actions = mutableListOf<DocumentDetailAction>()

    private val case: String get() = "$languageTag ${fontScale}x"

    private fun string(id: Int): String =
        localizedContext(composeRule.activity, Locale.forLanguageTag(languageTag)).getString(id)

    @Test
    fun tappingTheNameOpensRenameAndConfirmDispatchesIt() {
        setScreen()
        composeRule.onNodeWithText(DocumentName).performClick()

        composeRule.onNodeWithText(string(R.string.rename_dialog_title)).assertIsDisplayed()
        composeRule.onNode(hasSetTextAction()).assertTextContains(DocumentName)
        composeRule.onNode(hasSetTextAction()).performTextReplacement(NewName)
        Espresso.closeSoftKeyboard()
        composeRule.onNodeWithText(string(R.string.confirm)).performClick()
        Espresso.closeSoftKeyboard()
        composeRule.runOnIdle {
            assertEquals(
                "$case: rename dispatch",
                listOf<DocumentDetailAction>(DocumentDetailAction.RenameConfirm(NewName)),
                actions
            )
        }
    }

    @Test
    fun theNameIsAButtonThatTalkBackCallsRename() {
        setScreen()
        val node = composeRule.onNodeWithText(DocumentName).assertIsDisplayed().fetchSemanticsNode()
        assertEquals("$case: role", Role.Button, node.config[SemanticsProperties.Role])
        assertEquals(
            "$case: click label",
            string(R.string.rename),
            node.config[SemanticsActions.OnClick].label
        )
        assertEquals(
            "$case: text",
            DocumentName,
            node.config[SemanticsProperties.Text].joinToString("") { it.text }
        )
    }

    @Test
    fun theOriginalTitleHasNoClickAction() {
        setScreen(original = true)
        composeRule.onNodeWithText(string(R.string.detail_original_title))
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
        composeRule.onNodeWithText(string(R.string.detail_original_title)).performClick()
        composeRule.onNodeWithText(string(R.string.rename_dialog_title)).assertDoesNotExist()
    }

    @Test
    fun theLoadingTitleHasNoClickAction() {
        setScreen(loading = true)
        val title = string(R.string.detail_title)
        composeRule.onNodeWithText(title)
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
        composeRule.onNodeWithText(title).performClick()
        composeRule.onNodeWithText(string(R.string.rename_dialog_title)).assertDoesNotExist()
    }

    @Test
    fun aHiddenBarLeavesTheNameInert() {
        var taps = 0
        composeRule.setContent {
            ScannerAppTheme {
                DocumentDetailTopBar(
                    title = DocumentName,
                    detailChromeVisible = false,
                    detailChromeAlpha = 1f,
                    onBack = {},
                    onTitleClick = { taps++ }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasText(DocumentName).and(hasClickAction()), useUnmergedTree = true).assertDoesNotExist()
        composeRule.onRoot().performTouchInput { click(center) }
        composeRule.runOnIdle { assertEquals("$case: taps on a hidden bar", 0, taps) }
    }

    @Test
    fun renameIsTheFirstRowOfMore() {
        setScreen()
        composeRule.onNode(hasContentDescription(string(R.string.post_scan_more_actions)) and hasClickAction())
            .performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(20_000) {
            composeRule.onAllNodesWithText(string(R.string.rename)).fetchSemanticsNodes().isNotEmpty()
        }
        val rename = composeRule.onNodeWithText(string(R.string.rename)).getUnclippedBoundsInRoot()
        val rows = listOf(
            R.string.move_to_folder,
            R.string.post_scan_action_document_info,
            R.string.document_type_picker_action,
            R.string.detail_action_open_externally,
            R.string.post_scan_action_print,
            R.string.delete
        )
        rows.forEach { id ->
            val bounds = composeRule.onNodeWithText(string(id)).getUnclippedBoundsInRoot()
            assertTrue("$case: Rename is not above ${string(id)}", rename.top < bounds.top)
        }
    }

    private fun loaded() = DocumentDetailUiState.Success(
        document = DocumentDetailUiModel(
            id = DocumentId,
            fileName = "$DocumentName.pdf",
            displayName = DocumentName,
            formattedDate = "14 Sep 2026, 12:00",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "",
            ocrStatus = OcrStatus.DONE,
            extractedText = null,
            hasOriginal = true
        ),
        isSmartSuggestionHandled = true
    )

    private fun setScreen(original: Boolean = false, loading: Boolean = false) {
        if (loading) uiState = DocumentDetailUiState.Loading
        showsOriginal = original
        composeRule.setContent {
            ScannerAppTheme {
                val baseContext = LocalContext.current
                val context = remember(baseContext) {
                    localizedContext(baseContext, Locale.forLanguageTag(languageTag))
                }
                val base = LocalDensity.current
                CompositionLocalProvider(
                    LocalContext provides context,
                    LocalConfiguration provides context.resources.configuration,
                    LocalResources provides context.resources,
                    LocalDensity provides Density(base.density, fontScale)
                ) {
                    DetailScreen()
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun DetailScreen() {
        DocumentDetailScreen(
            state = DocumentDetailScreenState(
                documentId = DocumentId,
                uiState = uiState,
                pdfViewerState = PdfViewerUiState(pageCount = 1),
                folders = emptyList(),
                showsOriginal = showsOriginal
            ),
            viewerCallbacks = DocumentDetailViewerCallbacks(
                onVisiblePageChanged = { _, _ -> },
                onPageNeedsRender = { _, _ -> },
                onRetryPage = { _, _ -> },
                onEditingChanged = {}
            ),
            telemetry = DocumentDetailTelemetryCallbacks(),
            actions = DocumentDetailScreenActions(
                onSharePress = {},
                onNavigateBack = {},
                onAction = { actions += it },
                onShowOriginal = { showsOriginal = true },
                onShowCurrent = { showsOriginal = false }
            ),
            reminderNotificationHost = ReminderNotificationHost(
                state = { ReminderNotificationState.Available },
                requestPermission = { it() },
                openSettings = {}
            ),
            snackbarHostState = remember { SnackbarHostState() }
        )
    }

    companion object {
        private const val DocumentId = 1L
        private const val DocumentName = "Synthetic"
        private const val NewName = "Synthetic renamed"

        @JvmStatic
        @Parameterized.Parameters(name = "{0} {1}x")
        fun cases(): List<Array<Any>> = listOf(
            arrayOf("pl", 1f),
            arrayOf("de", 2f)
        )

        private fun localizedContext(base: Context, locale: Locale): Context {
            val configuration = Configuration(base.resources.configuration).apply { setLocale(locale) }
            val localized: Resources = base.createConfigurationContext(configuration).resources
            return object : ContextWrapper(base) {
                override fun getResources(): Resources = localized
            }
        }
    }
}
