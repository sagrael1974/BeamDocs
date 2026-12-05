package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput

import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailWorkspaceTestTags
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationHost
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Detail from Loading to its loaded states, through the host the route composes.
 * The screen has to stay one composition — its scaffold is not swapped while
 * Detail slides in — and nothing that needs a loaded document may run before
 * Loading ends.
 */
class DetailRouteHostInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var uiState by mutableStateOf<DocumentDetailUiState>(DocumentDetailUiState.Loading)
    private val snackbarHostState = SnackbarHostState()
    private lateinit var scope: CoroutineScope

    private var screenMounts = 0
    private var screenDisposals = 0
    private var loadedEffectMounts = 0
    private var navigateBackCalls = 0
    private var backTaps = 0
    private val actions = mutableListOf<DocumentDetailAction>()
    private var signingConsumed = 0
    private var reminderConsumed = 0
    private var shellFirstDraws = 0
    private var openingPanelFirstDraws = 0
    private var successComposed = 0
    private val previewArtifacts = mutableListOf<String>()
    private var sharePresses = 0
    private var pageRetries = 0

    @Test
    fun loadingToSuccessKeepsOneScreen() {
        setHost()
        val loadingBackNode = backButtonNodeId()
        composeRule.runOnIdle {
            assertEquals("loaded effects during Loading", 0, loadedEffectMounts)
            uiState = success()
        }

        composeRule.runOnIdle {
            assertEquals("screen mounts", 1, screenMounts)
            assertEquals("screen disposals", 0, screenDisposals)
            assertEquals("loaded effects after Loading", 1, loadedEffectMounts)
            uiState = success(isSmartSuggestionHandled = true)
        }
        assertEquals("top bar node", loadingBackNode, backButtonNodeId())
        composeRule.runOnIdle {
            assertEquals("screen mounts after another loaded state", 1, screenMounts)
            assertEquals("loaded effects after another loaded state", 1, loadedEffectMounts)
        }
    }

    @Test
    fun backWhileLoadingNavigatesDirectly() {
        setHost()

        backButton().performClick()

        composeRule.runOnIdle {
            assertEquals("navigations", 1, navigateBackCalls)
            assertEquals("back taps reported", 1, backTaps)
            assertTrue("view model actions $actions", actions.isEmpty())
            uiState = success()
        }
        backButton().performClick()
        composeRule.runOnIdle {
            assertEquals("loaded Back goes through the view model", listOf(DocumentDetailAction.BackClick), actions)
            assertEquals("navigations after loading", 1, navigateBackCalls)
        }
    }

    @Test
    fun entryRequestsWaitForTheLoadedDocument() {
        setHost(startSigning = true, openReminderSheet = true)

        composeRule.runOnIdle {
            assertEquals("signing consumed during Loading", 0, signingConsumed)
            assertEquals("reminder consumed during Loading", 0, reminderConsumed)
            uiState = success()
        }
        composeRule.runOnIdle { uiState = success(isSmartSuggestionHandled = true) }

        composeRule.runOnIdle {
            assertEquals("signing consumed", 1, signingConsumed)
            assertEquals("reminder consumed", 1, reminderConsumed)
        }
    }

    @Test
    fun loadingReportsItsShellAndSuccessOnlyOnceLoaded() {
        setHost()

        composeRule.runOnIdle {
            assertTrue("shell first draw during Loading", shellFirstDraws > 0)
            assertTrue("opening panel first draw during Loading", openingPanelFirstDraws > 0)
            assertEquals("first preview artifact", "placeholder", previewArtifacts.first())
            assertEquals("success composed during Loading", 0, successComposed)
            uiState = success()
        }

        composeRule.runOnIdle { assertTrue("success composed", successComposed > 0) }
    }

    @Test
    fun loadingToErrorShowsTheMessageAndBackGoesThroughTheViewModel() {
        setHost()

        composeRule.runOnIdle { uiState = DocumentDetailUiState.Error(ErrorMessage) }

        composeRule.onNodeWithText(ErrorMessage).assertIsDisplayed()
        backButton().performClick()
        composeRule.runOnIdle {
            assertEquals(listOf(DocumentDetailAction.BackClick), actions)
            assertEquals("direct navigations", 0, navigateBackCalls)
            assertEquals("loaded effects", 1, loadedEffectMounts)
        }
    }

    @Test
    fun loadingToFileNotFoundOffersBack() {
        setHost()

        composeRule.runOnIdle { uiState = DocumentDetailUiState.FileNotFound }

        composeRule.onNodeWithText(string(R.string.error_file_missing)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.back)).performClick()
        composeRule.runOnIdle {
            assertEquals(listOf(DocumentDetailAction.BackClick), actions)
            assertEquals("loaded effects", 1, loadedEffectMounts)
        }
    }

    /**
     * While the shown document is being deleted the whole workspace keeps its look and place but
     * takes no touch and leaves the accessibility tree; once the delete fails it takes both again.
     * The blocked controls cannot be found by node, so their places are measured without the flag
     * and touched by coordinate, and the same touches without the flag prove they would land. The
     * document area is touched on its page's Retry button, the one control a page offers here.
     */
    @Test
    fun deletingBlocksEveryTouchUntilTheDeleteFails() {
        uiState = success()
        setHost(pageSlots = mapOf(0 to PdfViewerPageSlot.Error(PdfViewerPageRenderError.RENDER_FAILED)))
        val back = boundsOf(backButton())
        val share = boundsOf(shareButton())
        val preview = boundsOf(previewArea())
        val retry = boundsOf(retryButton())

        composeRule.runOnIdle { uiState = success(isDeleting = true) }
        composeRule.runOnIdle { resetTouchCounters() }
        backButton().assertDoesNotExist()
        shareButton().assertDoesNotExist()
        previewArea().assertDoesNotExist()
        retryButton().assertDoesNotExist()
        touchEverywhere(back, share, retry)
        composeRule.runOnIdle {
            assertEquals("actions while deleting", emptyList<DocumentDetailAction>(), actions)
            assertEquals("share presses while deleting", 0, sharePresses)
            assertEquals("direct navigations while deleting", 0, navigateBackCalls)
            assertEquals("page retries while deleting", 0, pageRetries)
            uiState = success()
        }

        assertEquals("back bounds after the failed delete", back, boundsOf(backButton()))
        assertEquals("share bounds after the failed delete", share, boundsOf(shareButton()))
        assertEquals("preview bounds after the failed delete", preview, boundsOf(previewArea()))
        assertEquals("retry bounds after the failed delete", retry, boundsOf(retryButton()))
        composeRule.runOnIdle { resetTouchCounters() }
        touchEverywhere(back, share, retry)
        composeRule.runOnIdle {
            assertEquals(
                "actions after the failed delete",
                listOf(
                    DocumentDetailAction.BackClick,
                    DocumentDetailAction.BackClick,
                    DocumentDetailAction.ShareClick,
                    DocumentDetailAction.ShareClick
                ),
                actions
            )
            assertEquals("share presses after the failed delete", 2, sharePresses)
            assertEquals("page retries after the failed delete", 2, pageRetries)
        }
    }

    private fun resetTouchCounters() {
        actions.clear()
        sharePresses = 0
        navigateBackCalls = 0
        pageRetries = 0
    }

    /** A quick tap (down, up) and a tap with a move in between, on each control. */
    private fun touchEverywhere(vararg controls: Rect) {
        controls.map { it.center }.forEach { position ->
            composeRule.onRoot().performTouchInput {
                down(position)
                up()
            }
            composeRule.waitForIdle()
            composeRule.onRoot().performTouchInput { click(position) }
            composeRule.waitForIdle()
        }
    }

    private fun boundsOf(node: SemanticsNodeInteraction): Rect = node.fetchSemanticsNode().boundsInRoot

    private fun shareButton() =
        composeRule.onNodeWithContentDescription(string(R.string.cd_share_document))

    private fun previewArea() = composeRule.onNodeWithTag(DetailWorkspaceTestTags.Preview)

    private fun retryButton() = composeRule.onNodeWithText(string(R.string.retry))

    @Test
    fun aWaitingMessageShowsOnceLoaded() = assertWaitingMessageShowsAfter(success())

    @Test
    fun aWaitingMessageShowsOnError() = assertWaitingMessageShowsAfter(DocumentDetailUiState.Error(ErrorMessage))

    @Test
    fun aWaitingMessageShowsOnFileNotFound() = assertWaitingMessageShowsAfter(DocumentDetailUiState.FileNotFound)

    private fun assertWaitingMessageShowsAfter(loaded: DocumentDetailUiState) {
        setHost()
        composeRule.runOnIdle {
            scope.launch {
                snackbarHostState.showSnackbar(PendingMessage, duration = SnackbarDuration.Indefinite)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(PendingMessage).assertDoesNotExist()

        composeRule.runOnIdle { uiState = loaded }

        composeRule.onNodeWithText(PendingMessage).assertIsDisplayed()
    }

    private fun setHost(
        startSigning: Boolean = false,
        openReminderSheet: Boolean = false,
        pageSlots: Map<Int, PdfViewerPageSlot> = emptyMap()
    ) {
        composeRule.setContent {
            scope = rememberCoroutineScope()
            ScannerAppTheme {
                DocumentDetailRouteHost(
                    uiState = uiState,
                    loadedEffects = {
                        DisposableEffect(Unit) {
                            loadedEffectMounts++
                            onDispose { }
                        }
                    }
                ) {
                    DisposableEffect(Unit) {
                        screenMounts++
                        onDispose { screenDisposals++ }
                    }
                    DocumentDetailScreen(
                        state = DocumentDetailScreenState(
                            documentId = DocumentId,
                            uiState = uiState,
                            pdfViewerState = PdfViewerUiState(pageCount = 1, slots = pageSlots),
                            folders = emptyList(),
                            openReminderSheet = openReminderSheet,
                            startSigning = startSigning,
                            navigationOwnsCollapsedBack = true
                        ),
                        viewerCallbacks = DocumentDetailViewerCallbacks(
                            onVisiblePageChanged = { _, _ -> },
                            onPageNeedsRender = { _, _ -> },
                            onRetryPage = { _, _ -> pageRetries++ },
                            onEditingChanged = {}
                        ),
                        telemetry = DocumentDetailTelemetryCallbacks(
                            onShellFirstDraw = { shellFirstDraws++ },
                            onPreviewArtifactShown = { previewArtifacts += it },
                            onOpeningControlPanelFirstDraw = { openingPanelFirstDraws++ },
                            onDetailSuccessComposed = { successComposed++ },
                            onDetailBackTap = { backTaps++ }
                        ),
                        actions = DocumentDetailScreenActions(
                            onSharePress = { sharePresses++ },
                            onNavigateBack = { navigateBackCalls++ },
                            onAction = { actions += it },
                            onOpenReminderSheetConsumed = { reminderConsumed++ },
                            onStartSigningConsumed = { signingConsumed++ }
                        ),
                        reminderNotificationHost = ReminderNotificationHost(
                            state = { ReminderNotificationState.Available },
                            requestPermission = { it() },
                            openSettings = {}
                        ),
                        snackbarHostState = snackbarHostState
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun backButton() =
        composeRule.onNodeWithContentDescription(string(R.string.cd_back_button))

    private fun backButtonNodeId(): Int = backButton().fetchSemanticsNode().id

    private fun success(
        isSmartSuggestionHandled: Boolean = false,
        isDeleting: Boolean = false
    ) = DocumentDetailUiState.Success(
        document = DocumentDetailUiModel(
            id = DocumentId,
            fileName = "Synthetic.pdf",
            displayName = "Synthetic",
            formattedDate = "14 Sep 2026, 12:00",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "",
            ocrStatus = OcrStatus.DONE,
            extractedText = null
        ),
        isSmartSuggestionHandled = isSmartSuggestionHandled,
        isDeleting = isDeleting
    )

    private fun string(id: Int): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private companion object {
        const val DocumentId = 1L
        const val ErrorMessage = "Synthetic load error"
        const val PendingMessage = "Synthetic waiting message"
    }
}
