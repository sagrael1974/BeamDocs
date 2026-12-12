package com.rafaelpaula.beamdocs.documents.ui.postscan

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceCallbacks
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * The screen a session reads as gone on - among others a session whose document row is gone - and,
 * for contrast, the failed state that still offers a retry. The second case proves the checks
 * below can see a retry button and a back press that asks.
 *
 * System back is observed through a handler composed before the screen: the screen's own handler
 * is composed later and wins whenever it is enabled, so the outer one only counts a back press the
 * screen let through.
 */
class PostScanReviewSessionScreenInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val retryText get() = composeRule.activity.getString(R.string.retry)
    private val discardTitle get() = composeRule.activity.getString(R.string.post_scan_discard_title)

    @Test
    fun aSessionThatReadsAsGoneOffersNoRetryAndLeavesWithoutAsking() {
        val counts = show(PostScanReviewSessionUiState(isLoading = false, error = PostScanReviewSessionError.NotFound))

        composeRule.onNodeWithText(composeRule.activity.getString(R.string.error_file_missing)).assertExists()
        composeRule.onNodeWithText(retryText).assertDoesNotExist()

        composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.cd_back_button))
            .performClick()
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(discardTitle).assertDoesNotExist()
        assertEquals(1, counts.topBarBack)
        assertEquals(1, counts.systemBack)
        assertEquals(0, counts.retry)
    }

    @Test
    fun aFailedSessionStillOffersRetryAndAsksBeforeLeaving() {
        val counts = show(
            PostScanReviewSessionUiState(
                isLoading = false,
                session = PostScanReviewSessionSummary(
                    sessionId = "session-1",
                    sourceType = PendingScanSessionSourceType.SCAN,
                    displayName = "Scan.pdf",
                    pageCount = 1,
                    requiresSignature = false,
                    status = PendingScanSessionStatus.FINALIZE_FAILED,
                    documentId = null
                ),
                mode = PostScanReviewSessionMode.FinalizeFailed
            )
        )

        composeRule.onNodeWithText(retryText).assertExists()
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(discardTitle).assertExists()
        assertEquals(0, counts.systemBack)
    }

    private fun show(uiState: PostScanReviewSessionUiState): Counts {
        val counts = Counts()
        composeRule.setContent {
            ScannerAppTheme {
                BeamScreenTheme(BeamScreen.PostScan) {
                    errorColor = MaterialTheme.colorScheme.error
                    BackHandler { counts.systemBack += 1 }
                    PostScanReviewSessionScreen(
                        uiState = uiState,
                        snackbarHostState = remember { SnackbarHostState() },
                        previewCallbacks = PdfWorkspaceCallbacks(onVisiblePageChanged = { _, _ -> }),
                        onBack = { counts.topBarBack += 1 },
                        onRetryFinalize = { counts.retry += 1 },
                        onDiscard = { counts.discard += 1 }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        return counts
    }

    private class Counts {
        var topBarBack = 0
        var systemBack = 0
        var retry = 0
        var discard = 0
    }

    private var errorColor = Color.Unspecified

    /**
     * P2-AC4 after the M8 move, in PostScan's B design: a failed finalization retries once, keeps
     * Save disabled, and every way to Discard asks first; dismissing the question discards nothing
     * and asks nothing more; toolbar Back asks once and does not navigate.
     */
    @Test
    fun aFailedSessionRetriesOnceAndEveryDiscardAsksFirst() {
        val counts = show(failedSession())
        composeRule.onNodeWithText(retryText).performClick()
        assertEquals(1, counts.retry)
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.post_scan_save)).assertIsNotEnabled()

        composeRule.onNodeWithText(composeRule.activity.getString(R.string.post_scan_action_discard)).performClick()
        composeRule.onAllNodesWithText(discardTitle).assertCountEquals(1)
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.cancel)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(discardTitle).assertDoesNotExist()
        assertEquals(0, counts.discard)

        composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.cd_back_button)).performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(discardTitle).assertCountEquals(1)
        assertEquals(0, counts.topBarBack)
        assertEquals(0, counts.discard)
    }

    @Test
    fun aMissingSessionSaysSoInTheBErrorRoleUnderTheNeutralTitle() {
        show(PostScanReviewSessionUiState(isLoading = false, error = PostScanReviewSessionError.NotFound))
        val node = composeRule.onNodeWithText(composeRule.activity.getString(R.string.error_file_missing)).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        assertEquals(errorColor, results.single().layoutInput.style.color)
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.post_scan_review_short_title)).assertExists()
    }

    /**
     * P2-AC4 hosted events: the route's own event handler next to the recovery screen, fed a
     * failed discard and then a failed cleanup. Each shows its existing message and neither
     * navigates nor finishes the review.
     */
    @Test
    fun aFailedDiscardAndAFailedCleanupOnlyShowTheirMessages() {
        val events = Channel<PostScanReviewSessionEvent>(Channel.UNLIMITED)
        val nav = Counts()
        var finished = 0
        composeRule.setContent {
            ScannerAppTheme {
                BeamScreenTheme(BeamScreen.PostScan) {
                    val snackbar = remember { SnackbarHostState() }
                    PostScanSessionEvents(
                        events = events.receiveAsFlow(),
                        navigation = PostScanReviewNavigation(
                            onNavigateBack = { nav.topBarBack += 1 },
                            onNavigateToDocuments = { nav.systemBack += 1 },
                            onNavigateToPaywall = { nav.retry += 1 }
                        ),
                        lifecycle = PostScanReviewLifecycle(onFinished = { finished += 1 }),
                        snackbarHostState = snackbar
                    )
                    PostScanReviewSessionScreen(
                        uiState = failedSession(),
                        snackbarHostState = snackbar,
                        previewCallbacks = PdfWorkspaceCallbacks(onVisiblePageChanged = { _, _ -> }),
                        onBack = { nav.topBarBack += 1 },
                        onRetryFinalize = {},
                        onDiscard = { nav.discard += 1 }
                    )
                }
            }
        }
        listOf(
            PostScanReviewSessionEvent.DiscardFailed to R.string.error_delete_failed,
            PostScanReviewSessionEvent.CleanupFailed to R.string.error_save_changes_failed
        ).forEach { (event, message) ->
            val text = composeRule.activity.getString(message)
            events.trySend(event)
            composeRule.waitUntil(SNACKBAR_TIMEOUT_MS) {
                composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitUntil(SNACKBAR_TIMEOUT_MS) {
                composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
            }
        }
        composeRule.runOnIdle {
            assertEquals("no navigation", 0, nav.topBarBack + nav.systemBack + nav.retry + nav.discard)
            assertEquals("the review is not finished", 0, finished)
        }
    }

    private companion object {
        const val SNACKBAR_TIMEOUT_MS = 15_000L
    }

    private fun failedSession() = PostScanReviewSessionUiState(
        isLoading = false,
        session = PostScanReviewSessionSummary(
            sessionId = "session-2",
            sourceType = PendingScanSessionSourceType.SCAN,
            displayName = "Scan 2",
            pageCount = 2,
            requiresSignature = false,
            status = PendingScanSessionStatus.FINALIZE_FAILED,
            documentId = null
        ),
        mode = PostScanReviewSessionMode.FinalizeFailed
    )
}
