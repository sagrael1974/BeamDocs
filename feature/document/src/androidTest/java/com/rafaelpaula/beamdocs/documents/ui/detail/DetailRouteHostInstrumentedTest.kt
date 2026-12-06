package com.rafaelpaula.beamdocs.documents.ui.detail

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.text.AnnotatedString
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
 * The screen has to stay one composition â€” its scaffold is not swapped while
 * Detail slides in â€” and nothing that needs a loaded document may run before
 * Loading ends. While the route is not the current entry (its `takesInput` is
 * false, driven here by the test) the screen takes no input, as while deleting.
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
    private val copiedTexts = mutableListOf<String>()
    private var snackbarActions = 0
    private var takesInput by mutableStateOf(true)
    /** The route's current-entry signal, driven by the test; one instance, as the host keeps it. */
    private val takesInputSignal: () -> Boolean = { takesInput }
    private val clipboard = object : ClipboardManager {
        override fun getText(): AnnotatedString? = null
        override fun setText(annotatedString: AnnotatedString) {
            copiedTexts += annotatedString.text
        }
    }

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

    /**
     * X1/X2 (App Flow "Detail takes no input once it is not the current entry"), loaded with the
     * recognized-text panel collapsed: the top bar, the page and the dock.
     */
    @Test
    fun aDetailThatIsNotCurrentBlocksEveryTouchAndComesBackOnTheLoadedScreen() {
        uiState = success()
        setHost(pageSlots = mapOf(0 to PdfViewerPageSlot.Error(PdfViewerPageRenderError.RENDER_FAILED)))

        assertNotCurrentBlocksEveryTouchAndComesBack(
            controls = listOf(
                Control("top bar Back", ::backButton) { actions.count { it == DocumentDetailAction.BackClick } },
                Control("dock Share", ::shareButton) { actions.count { it == DocumentDetailAction.ShareClick } },
                Control("page Retry", ::retryButton) { pageRetries }
            ),
            passiveLabels = listOf(DocumentName),
            workspace = ::previewArea
        )
    }

    /** The same with the recognized-text panel open (the dock is already off there): its Copy action. */
    @Test
    fun aDetailThatIsNotCurrentBlocksEveryTouchAndComesBackWithTheTextPanelOpen() {
        uiState = success(extractedText = SyntheticText)
        setHost()
        composeRule.onNode(
            hasContentDescription(string(R.string.ocr_text_show), substring = true) and hasClickAction()
        ).performClick()
        composeRule.waitForIdle()
        // At Half the panel's actions sit below the screen; expanded, they are on it.
        val expand = composeRule.onNodeWithContentDescription(string(R.string.ocr_text_title)).fetchSemanticsNode()
            .config[SemanticsActions.CustomActions].single { it.label == string(R.string.ocr_panel_expand) }
        composeRule.runOnIdle { expand.action() }
        composeRule.waitForIdle()

        assertNotCurrentBlocksEveryTouchAndComesBack(
            controls = listOf(
                Control("panel Copy", { composeRule.onNodeWithText(string(R.string.ocr_text_copy_all)) }) {
                    copiedTexts.size
                }
            ),
            passiveLabels = listOf(string(R.string.ocr_text_title)),
            // The open panel takes the page out of the tree itself; its title keeps its place.
            workspace = { composeRule.onNodeWithText(string(R.string.ocr_text_title)) }
        )
    }

    /** A snackbar with an action, shown above the dock. */
    @Test
    fun aDetailThatIsNotCurrentBlocksEveryTouchAndComesBackOnASnackbarAction() {
        uiState = success()
        setHost()
        showActionSnackbar()

        assertNotCurrentBlocksEveryTouchAndComesBack(
            controls = listOf(
                Control("snackbar action", { composeRule.onNodeWithText(SnackbarActionLabel) }) { snackbarActions }
            ),
            passiveLabels = listOf(PendingMessage),
            workspace = ::previewArea,
            rearm = ::showActionSnackbar
        )
    }

    /** `FileNotFound`: its Delete entry and Back, and the top bar Back. */
    @Test
    fun aDetailThatIsNotCurrentBlocksEveryTouchAndComesBackOnFileNotFound() {
        uiState = DocumentDetailUiState.FileNotFound
        setHost()

        assertNotCurrentBlocksEveryTouchAndComesBack(
            controls = listOf(
                Control("Delete entry", { composeRule.onNodeWithText(string(R.string.delete_entry)) }) {
                    actions.count { it == DocumentDetailAction.DeleteOrphanClick }
                },
                Control("Back", { composeRule.onNodeWithText(string(R.string.back)) }) {
                    actions.count { it == DocumentDetailAction.BackClick }
                }
            ),
            passiveLabels = listOf(string(R.string.error_file_missing)),
            workspace = ::backButton
        )
    }

    /** Loading: the top bar Back, which navigates directly. */
    @Test
    fun aDetailThatIsNotCurrentBlocksEveryTouchAndComesBackWhileLoading() {
        setHost()

        assertNotCurrentBlocksEveryTouchAndComesBack(
            controls = listOf(Control("Loading Back", ::backButton) { navigateBackCalls }),
            passiveLabels = listOf(string(R.string.detail_title)),
            workspace = ::backButton
        )
    }

    /** X4: a failed own delete while not current clears `isDeleting`, but the screen stays blocked. */
    @Test
    fun aFailedDeleteWhileNotCurrentStaysBlockedUntilCurrentAgain() {
        uiState = success()
        setHost()
        val back = boundsOf(backButton())
        val share = boundsOf(shareButton())

        composeRule.runOnIdle { takesInput = false }
        composeRule.runOnIdle { uiState = success(isDeleting = true) }
        composeRule.runOnIdle { uiState = success() }
        composeRule.runOnIdle { resetTouchCounters() }
        backButton().assertDoesNotExist()
        shareButton().assertDoesNotExist()
        touchEverywhere(back, share)
        composeRule.runOnIdle {
            assertEquals("effects after the failed delete, not current", NoEffects, effects())
            takesInput = true
        }

        assertEquals("back bounds when current again", back, boundsOf(backButton()))
        touchEverywhere(back, share)
        composeRule.runOnIdle {
            assertEquals("back taps when current again", 2, actions.count { it == DocumentDetailAction.BackClick })
            assertEquals("share taps when current again", 2, actions.count { it == DocumentDetailAction.ShareClick })
        }
    }

    /** A control of the screen and the count of its observable result. */
    private class Control(val name: String, val node: () -> SemanticsNodeInteraction, val reached: () -> Int)

    /**
     * First each control takes a touch at its place while the route is current. Then, not current:
     * the controls and [passiveLabels] leave the accessibility tree, [workspace] keeps its place,
     * and touches at the controls' places (by coordinate, not through semantics) change nothing.
     * Current again: labels, controls and touch come back at the same places. [rearm] restores a
     * control its own tap removed (a snackbar the action dismissed).
     */
    private fun assertNotCurrentBlocksEveryTouchAndComesBack(
        controls: List<Control>,
        passiveLabels: List<String>,
        workspace: () -> SemanticsNodeInteraction,
        rearm: () -> Unit = {}
    ) {
        val places = controls.map { boundsOf(it.node()) }
        val workspaceBounds = boundsOf(workspace())
        controls.forEachIndexed { index, control ->
            val before = composeRule.runOnIdle { control.reached() }
            tap(places[index])
            composeRule.runOnIdle { assertEquals("${control.name} while current", before + 1, control.reached()) }
        }
        rearm()
        val lookWhileCurrent = captureScreen()

        composeRule.runOnIdle {
            resetTouchCounters()
            takesInput = false
        }
        // The blocked screen leaves the tree, so its look and place are checked in its pixels.
        assertTrue("the same look and place while not current", lookWhileCurrent.sameAs(captureScreen()))
        passiveLabels.forEach { composeRule.onAllNodesWithText(it).assertCountEquals(0) }
        controls.forEach { it.node().assertDoesNotExist() }
        touchEverywhere(*places.toTypedArray())
        composeRule.runOnIdle {
            assertEquals("effects while not current", NoEffects, effects())
            takesInput = true
        }

        passiveLabels.forEach { label ->
            assertTrue("$label back in the tree", composeRule.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty())
        }
        assertEquals("workspace bounds", workspaceBounds, boundsOf(workspace()))
        controls.forEachIndexed { index, control ->
            assertEquals("${control.name} bounds", places[index], boundsOf(control.node()))
            val before = composeRule.runOnIdle { control.reached() }
            tap(places[index])
            composeRule.runOnIdle { assertEquals("${control.name} when current again", before + 1, control.reached()) }
        }
    }

    private fun captureScreen(): Bitmap {
        composeRule.waitForIdle()
        return composeRule.onRoot().captureToImage().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
    }

    private fun tap(place: Rect) {
        composeRule.onRoot().performTouchInput { click(place.center) }
        composeRule.waitForIdle()
    }

    private fun showActionSnackbar() {
        composeRule.runOnIdle {
            scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = PendingMessage,
                    actionLabel = SnackbarActionLabel,
                    duration = SnackbarDuration.Indefinite
                )
                if (result == SnackbarResult.ActionPerformed) snackbarActions++
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(SnackbarActionLabel).assertIsDisplayed()
    }

    /** Everything a touch on the screen could change, for "nothing happened". */
    private fun effects() = listOf(
        actions.toList(),
        sharePresses,
        navigateBackCalls,
        pageRetries,
        copiedTexts.size,
        snackbarActions
    )

    private fun resetTouchCounters() {
        actions.clear()
        sharePresses = 0
        navigateBackCalls = 0
        pageRetries = 0
        copiedTexts.clear()
        snackbarActions = 0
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
                CompositionLocalProvider(LocalClipboardManager provides clipboard) {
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
                                navigationOwnsCollapsedBack = true,
                                takesInput = takesInputSignal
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
        }
        composeRule.waitForIdle()
    }

    private fun backButton() =
        composeRule.onNodeWithContentDescription(string(R.string.cd_back_button))

    private fun backButtonNodeId(): Int = backButton().fetchSemanticsNode().id

    private fun success(
        isSmartSuggestionHandled: Boolean = false,
        isDeleting: Boolean = false,
        extractedText: String? = null
    ) = DocumentDetailUiState.Success(
        document = DocumentDetailUiModel(
            id = DocumentId,
            fileName = "Synthetic.pdf",
            displayName = DocumentName,
            formattedDate = "14 Sep 2026, 12:00",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "",
            ocrStatus = OcrStatus.DONE,
            extractedText = extractedText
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
        const val DocumentName = "Synthetic"
        const val SyntheticText = "Synthetic recognized text"
        const val SnackbarActionLabel = "Synthetic action"
        val NoEffects = listOf(emptyList<DocumentDetailAction>(), 0, 0, 0, 0, 0)
    }
}
