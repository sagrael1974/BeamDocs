package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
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

    private fun setHost(startSigning: Boolean = false, openReminderSheet: Boolean = false) {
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
                            pdfViewerState = PdfViewerUiState(pageCount = 1),
                            folders = emptyList(),
                            openReminderSheet = openReminderSheet,
                            startSigning = startSigning,
                            navigationOwnsCollapsedBack = true
                        ),
                        viewerCallbacks = DocumentDetailViewerCallbacks(
                            onVisiblePageChanged = { _, _ -> },
                            onPageNeedsRender = { _, _ -> },
                            onRetryPage = { _, _ -> },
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
                            onSharePress = {},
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

    private fun success(isSmartSuggestionHandled: Boolean = false) = DocumentDetailUiState.Success(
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
        isSmartSuggestionHandled = isSmartSuggestionHandled
    )

    private fun string(id: Int): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private companion object {
        const val DocumentId = 1L
        const val ErrorMessage = "Synthetic load error"
        const val PendingMessage = "Synthetic waiting message"
    }
}
