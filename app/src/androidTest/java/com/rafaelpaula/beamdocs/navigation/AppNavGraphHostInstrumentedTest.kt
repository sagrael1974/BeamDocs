package com.rafaelpaula.beamdocs.navigation

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.documents.ui.contract.ChromeOwnerId
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanHandoffPreview
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The navigation graph survives shell recompositions (DETAIL_ENTRY_SMOOTHNESS_PLAN
 * section 9): a shell recomposition with the same values - and new callback lambdas,
 * as the real shell creates them - neither rebuilds the graph nor composes a visible
 * destination again, a recomposition of the host itself keeps the graph, while a
 * changed value still reaches the destination and every callback reaches the shell's
 * latest lambda.
 */
@RunWith(AndroidJUnit4::class)
class AppNavGraphHostInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val shell = ShellInputs()
    private val probe = DestinationProbe()

    @Test
    fun shellRecompositionWithSameValuesKeepsGraphAndDestination() {
        composeRule.setContent { Host(shell, probe) }
        composeRule.waitForIdle()
        val compositions = probe.compositions
        val builds = probe.graphBuilds

        repeat(3) {
            composeRule.runOnIdle { shell.generation++ }
            composeRule.waitForIdle()
        }

        assertEquals("shell recompositions", 4, shell.hostCompositions)
        assertEquals("graph builds", builds, probe.graphBuilds)
        assertEquals("destination compositions", compositions, probe.compositions)
    }

    @Test
    fun hostRecompositionKeepsGraph() {
        composeRule.setContent { Host(shell, probe) }
        composeRule.waitForIdle()
        val builds = probe.graphBuilds

        repeat(3) {
            composeRule.runOnIdle { shell.hostTag++ }
            composeRule.waitForIdle()
        }

        assertEquals("graph builds", builds, probe.graphBuilds)
    }

    @Test
    fun changedShellValuesReachTheDestination() {
        composeRule.setContent { Host(shell, probe) }
        composeRule.waitForIdle()
        val builds = probe.graphBuilds

        composeRule.runOnIdle { shell.bottomPadding = 72.dp }
        composeRule.waitForIdle()
        assertEquals(PaddingValues(bottom = 72.dp), probe.shellPadding)

        composeRule.runOnIdle { shell.importPdfEnabled = false }
        composeRule.waitForIdle()
        assertEquals(false, probe.importPdfEnabled)

        composeRule.runOnIdle { shell.foldersTabReselectionVersion = 3 }
        composeRule.waitForIdle()
        assertEquals(3, probe.foldersTabReselectionVersion)
        assertEquals("graph builds", builds, probe.graphBuilds)
    }

    @Test
    fun everyCallbackReachesTheShellsLatestLambda() {
        composeRule.setContent { Host(shell, probe) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { shell.generation = 2 }
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            probe.invokeAll()
        }

        assertEquals(
            listOf(
                "scan-2", "import-2", "homeEmpty-2", "searchOverlay-2", "selection-2",
                "appLock-2", "external-2", "firstFrame-2", "welcomeBack-2", "tab-dueDates-2", "menu-2",
                "handoff-2", "contentReady-2", "ready-2", "exitStarted-2", "exitCancelled-2",
                "finished-2"
            ),
            shell.calls
        )
    }
}

private class ShellInputs {
    var generation by mutableIntStateOf(0)
    var bottomPadding: Dp by mutableStateOf(56.dp)
    var importPdfEnabled by mutableStateOf(true)
    var foldersTabReselectionVersion by mutableIntStateOf(0)

    /** Changes only the host's modifier, so the host itself recomposes with the same graph. */
    var hostTag by mutableIntStateOf(0)
    var hostCompositions = 0
    val calls = mutableListOf<String>()
}

private class DestinationProbe {
    var compositions = 0
    var graphBuilds = 0
    var shellPadding: PaddingValues? = null
    var importPdfEnabled: Boolean? = null
    var foldersTabReselectionVersion: Int? = null
    var invokeAll: () -> Unit = {}
}

/** Stands in for the shell: every recomposition passes new callback lambdas. */
@Composable
private fun Host(shell: ShellInputs, probe: DestinationProbe) {
    val generation = shell.generation
    SideEffect { shell.hostCompositions++ }
    val calls = shell.calls
    val snackbarHostState = remember { SnackbarHostState() }
    val inputs = rememberAppNavShellInputs(
        chrome = AppNavHostChrome(
            shellPadding = PaddingValues(bottom = shell.bottomPadding),
            snackbarHostState = snackbarHostState,
            onScanClick = { calls += "scan-$generation" },
            onImportPdfClick = { calls += "import-$generation" },
            importPdfEnabled = shell.importPdfEnabled,
            onHomeEmptyChanged = { calls += "homeEmpty-$generation" },
            onSearchOverlayChanged = { _, _ -> calls += "searchOverlay-$generation" },
            onDocumentSelectionChromeChanged = { _, _ -> calls += "selection-$generation" },
            foldersTabReselectionVersion = shell.foldersTabReselectionVersion
        ),
        callbacks = AppNavHostCallbacks(
            onAppLockConfirmed = { calls += "appLock-$generation" },
            onTrustedExternalActivityStarted = { calls += "external-$generation" },
            onDocumentsFirstFrame = { calls += "firstFrame-$generation" },
            onWelcomeBack = { calls += "welcomeBack-$generation" },
            onTopLevelDestinationSelected = { route -> calls += "tab-$route-$generation" },
            onDocumentMenuExpandedChange = { calls += "menu-$generation" }
        ),
        postScanReview = PostScanReviewCallbacks(
            onSessionHandoffPreviewReady = { _, _ -> calls += "handoff-$generation" },
            onSessionFinalContentReady = { calls += "contentReady-$generation" },
            onSessionReady = { calls += "ready-$generation" },
            onExitStarted = { calls += "exitStarted-$generation" },
            onExitCancelled = { calls += "exitCancelled-$generation" },
            onFinished = { calls += "finished-$generation" }
        )
    )
    AppNavGraphHost(
        navController = rememberNavController(),
        startDestination = ListRoute,
        graph = inputs,
        modifier = Modifier.testTag("host-${shell.hostTag}")
    ) { graph ->
        probe.graphBuilds++
        composable(ListRoute) {
            val chrome = graph.chrome
            SideEffect {
                probe.compositions++
                probe.shellPadding = chrome.shellPadding
                probe.importPdfEnabled = chrome.importPdfEnabled
                probe.foldersTabReselectionVersion = chrome.foldersTabReselectionVersion
                probe.invokeAll = {
                    chrome.onScanClick()
                    chrome.onImportPdfClick()
                    chrome.onHomeEmptyChanged(true)
                    chrome.onSearchOverlayChanged(ChromeOwnerIdForTest, true)
                    chrome.onDocumentSelectionChromeChanged(ChromeOwnerIdForTest, null)
                    graph.callbacks.onAppLockConfirmed()
                    graph.callbacks.onTrustedExternalActivityStarted()
                    graph.callbacks.onDocumentsFirstFrame()
                    graph.callbacks.onWelcomeBack()
                    graph.callbacks.onTopLevelDestinationSelected(Routes.DUE_DATES)
                    graph.callbacks.onDocumentMenuExpandedChange(true)
                    graph.postScanReview.onSessionHandoffPreviewReady("s", HandoffPreviewForTest)
                    graph.postScanReview.onSessionFinalContentReady("s")
                    graph.postScanReview.onSessionReady("s")
                    graph.postScanReview.onExitStarted()
                    graph.postScanReview.onExitCancelled()
                    graph.postScanReview.onFinished(null)
                }
            }
        }
    }
}

private const val ListRoute = "list"
private val ChromeOwnerIdForTest = ChromeOwnerId("test")
private val HandoffPreviewForTest = PostScanHandoffPreview(
    bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888),
    pageIndex = 0,
    pageCount = 1,
    documentName = "Test"
)
