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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.espresso.Espresso
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationHost
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationState
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOriginalDockTag
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The original on the real Detail screen. More offers it only for a document a Fill and sign
 * save changed; it opens as a read-only mode titled Original with exactly two actions - share
 * the original, go back to the current version - and Back returns to the current version
 * before it leaves the document. Sharing the original is its own action, so ordinary Share
 * after it still shares the current file. The route's version switch is a stand-in here.
 */
@RunWith(Parameterized::class)
class DetailOriginalModeInstrumentedTest(
    private val languageTag: String,
    private val fontScale: Float
) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var showsOriginal by mutableStateOf(false)
    private var navigatedBack by mutableIntStateOf(0)
    private val actions = mutableListOf<DocumentDetailAction>()

    private val case: String get() = "$languageTag ${fontScale}x"

    private fun string(id: Int): String =
        localizedContext(composeRule.activity, Locale.forLanguageTag(languageTag)).getString(id)

    @Test
    fun moreOffersTheOriginalOnlyAfterAFillAndSignSave() {
        setScreen(hasOriginal = false)
        railAction(string(R.string.post_scan_more_actions)).performClick()
        composeRule.onNodeWithText(string(R.string.rename)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.detail_action_show_original)).assertDoesNotExist()
    }

    @Test
    fun theOriginalIsReadOnlyWithItsOwnTitleAndTwoActions() {
        setScreen(hasOriginal = true)
        openOriginal()

        composeRule.onNodeWithText(string(R.string.detail_original_title)).assertIsDisplayed()
        composeRule.onNodeWithText(DocumentName).assertDoesNotExist()
        originalAction(string(R.string.detail_action_share_original)).assertIsDisplayed()
        originalAction(string(R.string.detail_action_back_to_current)).assertIsDisplayed()
        // Nothing that would act on the current file under the Original title.
        listOf(
            R.string.cd_share_document,
            R.string.fill_sign_title,
            R.string.post_scan_more_actions
        ).forEach { description ->
            composeRule.onNode(hasContentDescription(string(description)) and hasClickAction()).assertDoesNotExist()
        }
    }

    @Test
    fun sharingTheOriginalIsItsOwnActionAndOrdinaryShareStaysCurrent() {
        setScreen(hasOriginal = true)
        openOriginal()

        originalAction(string(R.string.detail_action_share_original)).performClick()
        composeRule.runOnIdle {
            assertEquals("$case: original share", listOf<DocumentDetailAction>(DocumentDetailAction.ShareOriginalClick), actions)
        }

        originalAction(string(R.string.detail_action_back_to_current)).performClick()
        composeRule.onNodeWithText(DocumentName).assertIsDisplayed()
        railAction(string(R.string.cd_share_document)).performClick()
        composeRule.runOnIdle {
            assertEquals(
                "$case: ordinary share after the original",
                listOf(DocumentDetailAction.ShareOriginalClick, DocumentDetailAction.ShareClick),
                actions
            )
        }
    }

    @Test
    fun backReturnsToTheCurrentVersionBeforeLeaving() {
        setScreen(hasOriginal = true)
        openOriginal()

        Espresso.pressBack()
        composeRule.onNodeWithText(DocumentName).assertIsDisplayed()
        composeRule.runOnIdle { assertEquals("$case: left the document", 0, navigatedBack) }

        openOriginal()
        composeRule.onNode(
            hasContentDescription(string(R.string.detail_action_back_to_current)) and
                hasClickAction() and
                !hasAnyAncestor(hasTestTag(DetailOriginalDockTag))
        ).performClick()
        composeRule.onNodeWithText(DocumentName).assertIsDisplayed()
        composeRule.runOnIdle { assertEquals("$case: top bar left the document", 0, navigatedBack) }
    }

    @Test
    fun theTwoActionsStayWholeAndReachable() {
        setScreen(hasOriginal = true)
        openOriginal()

        listOf(R.string.detail_action_share_original, R.string.detail_action_back_to_current).forEach { id ->
            val label = string(id)
            val node = originalAction(label)
            val bounds = node.getUnclippedBoundsInRoot()
            assertAtLeast("$case: $label width", BeamUi.minTouchTarget, bounds.width)
            assertAtLeast("$case: $label height", BeamUi.minTouchTarget, bounds.height)
            val text = composeRule.onNode(
                hasText(label) and hasAnyAncestor(hasTestTag(DetailOriginalDockTag)),
                useUnmergedTree = true
            )
            assertEquals("$case: $label is cut", false, text.isEllipsized())
        }
    }

    private fun openOriginal() {
        railAction(string(R.string.post_scan_more_actions)).performClick()
        composeRule.onNodeWithText(string(R.string.detail_action_show_original)).performClick()
        composeRule.onNodeWithTag(DetailOriginalDockTag).assertIsDisplayed()
    }

    private fun railAction(description: String) =
        composeRule.onNode(hasContentDescription(description) and hasClickAction())

    private fun originalAction(description: String) = composeRule.onNode(
        hasContentDescription(description) and hasClickAction() and hasAnyAncestor(hasTestTag(DetailOriginalDockTag))
    )

    private fun assertAtLeast(message: String, minimum: Dp, actual: Dp) {
        assertTrue("$message is $actual, under $minimum", actual.value >= minimum.value - 0.5f)
    }

    private fun SemanticsNodeInteraction.isEllipsized(): Boolean {
        val layouts = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        return (0 until layout.lineCount).any(layout::isLineEllipsized)
    }

    private fun setScreen(hasOriginal: Boolean) {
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
                    DetailScreen(hasOriginal)
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun DetailScreen(hasOriginal: Boolean) {
        DocumentDetailScreen(
            state = DocumentDetailScreenState(
                documentId = DocumentId,
                uiState = DocumentDetailUiState.Success(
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
                        hasOriginal = hasOriginal
                    ),
                    isSmartSuggestionHandled = true
                ),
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
                onNavigateBack = { navigatedBack++ },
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

        @JvmStatic
        @Parameterized.Parameters(name = "{0} {1}x")
        fun cases(): List<Array<Any>> = listOf(
            arrayOf("pl", 1f),
            arrayOf("pl", 2f),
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
