package com.rafaelpaula.beamdocs.navigation

import android.util.Log
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationHost
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationState
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailScreen
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailScreenActions
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailScreenState
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailTelemetryCallbacks
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailViewerCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsCurrentEntry
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.LocalInPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.SelectionToolbarMode
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind
import kotlinx.coroutines.channels.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Detail takes no input once it is not the current entry (BeamDocs_App_Flow.md -> Document
 * Detail, work order item 13): a popped Detail sliding out, or a covered one, takes no touch and
 * exposes no semantics; current again, it takes both; current from its first composed frame.
 *
 * Real production parts: [DocumentDetailScreen] (top bar, page, rail, sheets), the app's Detail
 * motion, [navigateBackFromDocumentDetail], [DocumentDetailListBackHandler],
 * [beginDocumentDetailNavigation], [DocumentTransitionCoordinator], [reportDetailContentDisposed],
 * [documentsCurrentEntry] and [rememberEntryTakesInput], called by the Detail destination here as
 * `DocumentWorkspaceDestinations` calls it (wiring checked by `DetailTakesInputWiringTest`).
 *
 * MODEL, not production: the view model (`BackClick` becomes one `NavigateBack` through a per-entry
 * channel collected in `LaunchedEffect(Unit)`, like `DocumentDetailEvents`; every other action is
 * only recorded) and the signing feature (a fake that records a started session). The real route
 * needs Hilt and the data layer. Logs hold routes, frames and counters only; data is synthetic.
 */
@RunWith(AndroidJUnit4::class)
class DetailExitInputBlockInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var nav: NavHostController
    private val coordinator = DocumentTransitionCoordinator()
    private val eventChannels = mutableMapOf<String, Channel<Unit>>()
    private val actions = mutableListOf<DocumentDetailAction>()
    private val foldersCurrent = mutableMapOf<String, DocumentsCurrentEntry>()
    private var sharePresses = 0
    private var returnCalls = 0
    private var detailDisposals = 0
    private var signingSessions = 0

    /** Off for a control run: the Detail entry composed next takes input whatever its entry. */
    private var blockEnabled = true
    private var detailLoading = false

    private enum class Exit { SystemBack, TopBarBack }

    private enum class Target(val labelId: Int) {
        Share(R.string.cd_share_document),
        More(R.string.post_scan_more_actions),
        Sign(R.string.fill_sign_title),
        TopBarBack(R.string.cd_back_button)
    }

    // T3 (X1): a popped Detail sliding out over Folders takes no touch on any of its actions.
    @Test fun systemBackLeavesShareBlocked() = assertExitBlocks(Exit.SystemBack, Target.Share)
    @Test fun systemBackLeavesMoreBlocked() = assertExitBlocks(Exit.SystemBack, Target.More)
    @Test fun systemBackLeavesSignBlocked() = assertExitBlocks(Exit.SystemBack, Target.Sign)
    @Test fun systemBackLeavesTopBarBackBlocked() = assertExitBlocks(Exit.SystemBack, Target.TopBarBack)
    @Test fun topBarBackLeavesShareBlocked() = assertExitBlocks(Exit.TopBarBack, Target.Share)
    @Test fun topBarBackLeavesMoreBlocked() = assertExitBlocks(Exit.TopBarBack, Target.More)
    @Test fun topBarBackLeavesSignBlocked() = assertExitBlocks(Exit.TopBarBack, Target.Sign)
    @Test fun topBarBackLeavesTopBarBackBlocked() = assertExitBlocks(Exit.TopBarBack, Target.TopBarBack)

    /**
     * T3, X1 boundary: the shield is installed in the frame after the commit. A tap in the commit
     * frame itself keeps its old target (a stated exception); it is recorded, not judged.
     */
    @Test
    fun theBlockStartsInTheFrameAfterTheCommit() {
        setHost()
        openFolders()
        openDetail()
        val share = place(Target.Share)

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.onRoot().performTouchInput { click(share) }
        val commitFrameTapReached = composeRule.runOnIdle { DocumentDetailAction.ShareClick in actions }
        var shieldFrame = -1
        for (frame in 1..MaxFrames) {
            composeRule.mainClock.advanceTimeByFrame()
            if (!targetInTree(Target.Share)) {
                shieldFrame = frame
                break
            }
        }
        // Touch too, not only the tree: one frame into the exit Share has moved a few pixels at most,
        // so its place at rest is still on it.
        val sharesBefore = composeRule.runOnIdle { actions.count { it == DocumentDetailAction.ShareClick } }
        composeRule.onRoot().performTouchInput { click(share) }
        composeRule.mainClock.advanceTimeByFrame()
        val shieldFrameTapReached =
            composeRule.runOnIdle { actions.count { it == DocumentDetailAction.ShareClick } } > sharesBefore
        finishMotion()

        Log.i(
            LogTag,
            "boundary shieldFrame=$shieldFrame commitFrameTapReached=$commitFrameTapReached " +
                "shieldFrameTapReached=$shieldFrameTapReached"
        )
        assertEquals("the block is in place one frame after the commit", 1, shieldFrame)
        assertFalse("a tap in that frame takes no Share", shieldFrameTapReached)
    }

    /** T4 (X1, X2): covered while the cover enters, Detail takes nothing; uncovered, it takes both again. */
    @Test
    fun aCoveredDetailTakesNoInputUntilTheCoverIsPopped() {
        setHost()
        openFolders()
        val detailId = openDetail()
        val share = place(Target.Share)

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { nav.navigate(CoverRoute) }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(ExitOffsetsMillis[1])
        composeRule.runOnIdle {
            assertEquals(CoverRoute, nav.currentDestination?.route)
            assertTrue("covered Detail still composed", coordinator.detailOnScreen)
        }
        assertFalse("covered Detail exposes no Share", targetInTree(Target.Share))
        assertFalse("covered Detail exposes no title", composeRule.onAllNodes(hasText(DocumentName)).fetchSemanticsNodes().isNotEmpty())
        composeRule.onRoot().performTouchInput { click(share) }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.runOnIdle {
            assertEquals("actions on the covered Detail", emptyList<DocumentDetailAction>(), actions)
            assertEquals("share presses on the covered Detail", 0, sharePresses)
        }
        finishMotion()

        composeRule.runOnIdle { nav.popBackStack() }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals("the same Detail entry", detailId, nav.currentBackStackEntry?.id) }
        assertTrue("Share's action is back", targetInTree(Target.Share))
        composeRule.onRoot().performTouchInput { click(place(Target.Share)) }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals("Share takes a touch again", listOf(DocumentDetailAction.ShareClick), actions)
        }
    }

    /** T5 (X3): Detail held in Loading takes a tap on its top bar Back on its first composed frame. */
    @Test
    fun aLoadingDetailTakesInputFromItsFirstComposedFrame() {
        detailLoading = true
        setHost()
        val foldersId = openFolders()

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { beginDetail() }
        var frames = 0
        while (!composeRule.runOnIdle { coordinator.detailOnScreen } && frames < MaxFrames) {
            composeRule.mainClock.advanceTimeByFrame()
            frames++
        }
        assertTrue("top bar Back in the tree on frame $frames", targetInTree(Target.TopBarBack))
        composeRule.onRoot().performTouchInput { click(place(Target.TopBarBack)) }
        composeRule.mainClock.advanceTimeByFrame()
        finishMotion()

        Log.i(LogTag, "loading firstFrame=$frames returns=$returnCalls")
        assertEquals("one return from the first frame's tap", 1, returnCalls)
        assertCurrent(Routes.FOLDERS, foldersId)
    }

    /**
     * T6 (X4): a predictive Back the navigation host owns (Detail entered from a non-list route),
     * cancelled midway, leaves the same Detail taking touch and exposing semantics. A committed one
     * keeps Detail composed during its motion, then disposes it once, clears the handoff and
     * restores list chrome.
     */
    @Test
    fun aCancelledHostBackKeepsDetailInteractiveAndACommittedOneLeavesOnce() {
        setHost()
        composeRule.runOnIdle { nav.navigate(SourceRoute) }
        composeRule.waitForIdle()
        val sourceId = currentEntryId()
        val detailId = openDetail(TopLevelDestinationKey.Home)
        val dispatcher = composeRule.activity.onBackPressedDispatcher

        composeRule.runOnIdle {
            dispatcher.dispatchOnBackStarted(backEvent(progress = 0f))
            dispatcher.dispatchOnBackProgressed(backEvent(progress = 0.5f))
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals("Detail current during the gesture", detailId, currentEntryIdNow()) }
        assertTrue("Share in the tree during the gesture", targetInTree(Target.Share))
        composeRule.runOnIdle { dispatcher.dispatchOnBackCancelled() }
        composeRule.waitForIdle()

        assertCurrent(Routes.DOCUMENT_DETAIL, detailId)
        assertTrue("Share in the tree after the cancel", targetInTree(Target.Share))
        composeRule.onRoot().performTouchInput { click(place(Target.Share)) }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals("Share takes a touch after the cancel", listOf(DocumentDetailAction.ShareClick), actions)
        }

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle {
            dispatcher.dispatchOnBackStarted(backEvent(progress = 0f))
            dispatcher.dispatchOnBackProgressed(backEvent(progress = 0.5f))
            dispatcher.onBackPressed()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.runOnIdle {
            assertEquals(SourceRoute, nav.currentDestination?.route)
            assertTrue("Detail composed during the motion", coordinator.detailOnScreen)
            assertEquals("no disposal during the motion", 0, detailDisposals)
        }
        finishMotion()

        assertCurrent(SourceRoute, sourceId)
        composeRule.runOnIdle {
            assertEquals("one disposal", 1, detailDisposals)
            assertFalse("Detail disposed", coordinator.detailOnScreen)
            assertNull("handoff cleared", coordinator.thumbnailHandoffFor(DocumentId))
            assertEquals("list chrome restored", DocumentFlowChromeState.List, coordinator.chromeState)
        }
    }

    /**
     * T7: the real [documentsCurrentEntry] of the Folders entry under Detail is not current during
     * a Back gesture's progress or after its cancel, and the same entry is current again on return.
     */
    @Test
    fun theListEntryUnderDetailIsCurrentOnlyAgainOnReturn() {
        setHost()
        val foldersId = openFolders()
        openDetail()
        val folders = foldersCurrent.getValue(foldersId)
        val dispatcher = composeRule.activity.onBackPressedDispatcher
        composeRule.runOnIdle { assertFalse("under Detail", folders.isCurrent()) }

        composeRule.runOnIdle {
            dispatcher.dispatchOnBackStarted(backEvent(progress = 0f))
            dispatcher.dispatchOnBackProgressed(backEvent(progress = 0.6f))
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertFalse("during the gesture", folders.isCurrent()) }
        composeRule.runOnIdle { dispatcher.dispatchOnBackCancelled() }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertFalse("after the cancel", folders.isCurrent()) }

        composeRule.runOnIdle { dispatcher.onBackPressed() }
        composeRule.waitForIdle()
        assertCurrent(Routes.FOLDERS, foldersId)
        composeRule.runOnIdle {
            assertTrue("the same entry is current on return", folders.isCurrent())
            assertTrue("and its signal after recomposition", foldersCurrent.getValue(foldersId).isCurrent())
        }
    }

    private class TapResult(
        val place: Offset,
        val routeAtTap: String?,
        val detailComposedAtTap: Boolean,
        val actionsFromTap: List<DocumentDetailAction>,
        val sharePressesFromTap: Int,
        val sheetShown: Boolean,
        val signingOpened: Boolean,
        val returns: Int,
        val finalRoute: String?,
        val finalEntryId: String?
    ) {
        fun reached(target: Target): Boolean = when (target) {
            Target.Share -> DocumentDetailAction.ShareClick in actionsFromTap
            Target.More -> sheetShown
            Target.Sign -> signingOpened
            Target.TopBarBack -> DocumentDetailAction.BackClick in actionsFromTap
        }
    }

    /**
     * Per offset, a fresh Detail entry over the same Folders entry: first a control run with the
     * block off, whose tap at [target]'s place for that frame must reach it, then the same exit and
     * the same coordinate on an entry with the block on (paused clock, deterministic motion).
     */
    private fun assertExitBlocks(exit: Exit, target: Target) {
        setHost()
        val foldersId = openFolders()
        ExitOffsetsMillis.forEach { offset ->
            blockEnabled = false
            val control = tapDuringExit(exit, target, offset, at = null)
            blockEnabled = true
            val blocked = tapDuringExit(exit, target, offset, at = control.place)
            val case = "$exit $target +1 frame +${offset}ms"
            Log.i(
                LogTag,
                "$case control=${control.reached(target)} blocked=${blocked.reached(target)} " +
                    "blockedActions=${blocked.actionsFromTap} returns=${blocked.returns}"
            )

            assertTrue("control $case reaches the target", control.reached(target))
            assertEquals("$case route at the tap", Routes.FOLDERS, blocked.routeAtTap)
            assertTrue("$case Detail composed at the tap", blocked.detailComposedAtTap)
            assertEquals("$case actions", emptyList<DocumentDetailAction>(), blocked.actionsFromTap)
            assertEquals("$case share presses", 0, blocked.sharePressesFromTap)
            assertFalse("$case sheet", blocked.sheetShown)
            assertFalse("$case editor", blocked.signingOpened)
            assertEquals("$case returns", 1, blocked.returns)
            assertEquals("$case final route", Routes.FOLDERS, blocked.finalRoute)
            assertEquals("$case same Folders entry", foldersId, blocked.finalEntryId)
        }
    }

    private fun tapDuringExit(exit: Exit, target: Target, offsetMillis: Long, at: Offset?): TapResult {
        openDetail()
        val returnsBefore = returnCalls
        composeRule.runOnIdle {
            actions.clear()
            sharePresses = 0
            signingSessions = 0
        }

        composeRule.mainClock.autoAdvance = false
        when (exit) {
            Exit.SystemBack -> composeRule.runOnUiThread {
                composeRule.activity.onBackPressedDispatcher.onBackPressed()
            }
            Exit.TopBarBack -> node(Target.TopBarBack).performClick()
        }
        // The commit: the top bar's Back reaches navigation through the modelled event collector.
        var frames = 0
        while (composeRule.runOnIdle { nav.currentDestination?.route } != Routes.FOLDERS && frames < MaxFrames) {
            composeRule.mainClock.advanceTimeByFrame()
            frames++
        }
        composeRule.mainClock.advanceTimeByFrame()
        if (offsetMillis > 0) composeRule.mainClock.advanceTimeBy(offsetMillis)

        val (routeAtTap, composedAtTap) = composeRule.runOnIdle {
            nav.currentDestination?.route to coordinator.detailOnScreen
        }
        val place = at ?: place(target)
        val actionsBefore = composeRule.runOnIdle { actions.size }
        composeRule.onRoot().performTouchInput { click(place) }
        composeRule.mainClock.advanceTimeByFrame()
        val actionsFromTap = composeRule.runOnIdle { actions.drop(actionsBefore) }
        val sharePressesFromTap = composeRule.runOnIdle { sharePresses }
        val sheetShown = composeRule.onAllNodes(hasText(string(R.string.rename))).fetchSemanticsNodes().isNotEmpty()
        val signingOpened = composeRule.runOnIdle { signingSessions > 0 }
        finishMotion()

        val (finalRoute, finalEntryId) = composeRule.runOnIdle {
            nav.currentDestination?.route to nav.currentBackStackEntry?.id
        }
        return TapResult(
            place = place,
            routeAtTap = routeAtTap,
            detailComposedAtTap = composedAtTap,
            actionsFromTap = actionsFromTap,
            sharePressesFromTap = sharePressesFromTap,
            sheetShown = sheetShown,
            signingOpened = signingOpened,
            returns = returnCalls - returnsBefore,
            finalRoute = finalRoute,
            finalEntryId = finalEntryId
        )
    }

    private fun finishMotion() {
        composeRule.mainClock.advanceTimeBy(FinishMillis)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    private fun node(target: Target) =
        composeRule.onNode(hasContentDescription(string(target.labelId)) and hasClickAction())

    private fun targetInTree(target: Target): Boolean =
        composeRule.onAllNodes(hasContentDescription(string(target.labelId)) and hasClickAction())
            .fetchSemanticsNodes().isNotEmpty()

    private fun place(target: Target): Offset = node(target).fetchSemanticsNode().boundsInRoot.center

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun openFolders(): String {
        composeRule.runOnIdle { nav.navigate(Routes.FOLDERS) }
        composeRule.waitForIdle()
        return currentEntryId()
    }

    private fun beginDetail(originKey: TopLevelDestinationKey = TopLevelDestinationKey.Folders) {
        beginDocumentDetailNavigation(
            navController = nav,
            documentTransitionCoordinator = coordinator,
            documentId = DocumentId,
            thumbnailUri = ThumbnailUri,
            originKey = originKey
        )
    }

    private fun openDetail(originKey: TopLevelDestinationKey = TopLevelDestinationKey.Folders): String {
        composeRule.runOnIdle { beginDetail(originKey) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals(Routes.DOCUMENT_DETAIL, nav.currentDestination?.route) }
        return currentEntryId()
    }

    private fun currentEntryId(): String = composeRule.runOnIdle { currentEntryIdNow()!! }

    private fun currentEntryIdNow(): String? = nav.currentBackStackEntry?.id

    private fun assertCurrent(expectedRoute: String, expectedEntryId: String) {
        val (route, id) = composeRule.runOnIdle { nav.currentDestination?.route to nav.currentBackStackEntry?.id }
        Log.i(LogTag, "returns=$returnCalls route=$route sameEntry=${id == expectedEntryId}")
        assertEquals("route", expectedRoute, route)
        assertEquals("same entry", expectedEntryId, id)
    }

    private fun backEvent(progress: Float) = BackEventCompat(
        touchX = 10f,
        touchY = 500f,
        progress = progress,
        swipeEdge = BackEventCompat.EDGE_LEFT
    )

    private fun setHost() {
        val motion = DocumentDetailMotion(reducedMotion = false, shiftPx = ShiftPx)
        composeRule.setContent {
            ScannerAppTheme {
                CompositionLocalProvider(LocalInPlaceSigningUi provides signingUi) {
                    nav = rememberNavController()
                    NavHost(navController = nav, startDestination = Routes.DOCUMENTS) {
                        composable(
                            route = Routes.DOCUMENTS,
                            exitTransition = { documentDetailSourceExit(motion) },
                            popEnterTransition = { documentDetailSourcePopEnter(motion) }
                        ) { Text("start") }
                        composable(
                            route = Routes.FOLDERS,
                            exitTransition = { documentDetailSourceExit(motion) },
                            popEnterTransition = { documentDetailSourcePopEnter(motion) }
                        ) { entry ->
                            val current = nav.documentsCurrentEntry(entry)
                            SideEffect { foldersCurrent[entry.id] = current }
                            Text("folders")
                        }
                        composable(SourceRoute) { Text("source") }
                        composable(
                            route = CoverRoute,
                            enterTransition = { fadeIn(tween(CoverEnterMillis)) }
                        ) { Text("cover") }
                        composable(
                            route = Routes.DOCUMENT_DETAIL,
                            arguments = listOf(navArgument("id") { type = NavType.LongType }),
                            enterTransition = { documentDetailEnter(motion) },
                            popExitTransition = { documentDetailPopExit(motion) }
                        ) { entry -> DetailDestination(entry) }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    /** The Detail destination of `DocumentWorkspaceDestinations`, with the view model modelled. */
    @Composable
    private fun DetailDestination(entry: NavBackStackEntry) {
        val id = entry.arguments!!.getLong("id")
        val onNavigateBack = {
            returnCalls += 1
            navigateBackFromDocumentDetail(
                navController = nav,
                documentTransitionCoordinator = coordinator,
                documentId = id,
                detailEntryId = entry.id
            )
        }
        DisposableEffect(entry.id) {
            coordinator.onDetailContentComposed(entry.id)
            onDispose {
                detailDisposals += 1
                reportDetailContentDisposed(nav, coordinator, entry.id)
            }
        }
        val previousRoute = remember(entry.id) { nav.previousBackStackEntry?.destination?.route }
        DocumentDetailListBackHandler(previousRoute = previousRoute) { onNavigateBack() }
        val events = remember(entry.id) {
            Channel<Unit>(Channel.UNLIMITED).also { eventChannels[entry.id] = it }
        }
        LaunchedEffect(Unit) {
            for (event in events) onNavigateBack()
        }
        val blocks = remember(entry.id) { blockEnabled }
        val takesInput = if (blocks) nav.rememberEntryTakesInput(entry) else ControlTakesInput
        DocumentDetailScreen(
            state = DocumentDetailScreenState(
                documentId = DocumentId,
                uiState = if (detailLoading) DocumentDetailUiState.Loading else loadedState,
                pdfViewerState = PdfViewerUiState(pageCount = 1),
                folders = emptyList(),
                navigationOwnsCollapsedBack = true,
                takesInput = takesInput
            ),
            viewerCallbacks = DocumentDetailViewerCallbacks(
                onVisiblePageChanged = { _, _ -> },
                onPageNeedsRender = { _, _ -> },
                onRetryPage = { _, _ -> },
                onEditingChanged = {}
            ),
            telemetry = DocumentDetailTelemetryCallbacks(),
            actions = DocumentDetailScreenActions(
                onSharePress = { sharePresses += 1 },
                onNavigateBack = { onNavigateBack() },
                onAction = { action ->
                    actions += action
                    if (action == DocumentDetailAction.BackClick) eventChannels.getValue(entry.id).trySend(Unit)
                }
            ),
            reminderNotificationHost = ReminderNotificationHost(
                state = { ReminderNotificationState.Available },
                requestPermission = { it() },
                openSettings = {}
            ),
            snackbarHostState = remember { SnackbarHostState() }
        )
    }

    private val loadedState = DocumentDetailUiState.Success(
        document = DocumentDetailUiModel(
            id = DocumentId,
            fileName = "$DocumentName.pdf",
            displayName = DocumentName,
            formattedDate = "14 Sep 2026, 12:00",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "",
            ocrStatus = OcrStatus.DONE,
            extractedText = null
        ),
        isSmartSuggestionHandled = true
    )

    /** Records that the editor started a session; draws nothing of its own. */
    private val signingUi = object : InPlaceSigningUi {
        private val session = object : InPlaceSigningSession {
            override val isLoading: Boolean = false
            override val isUnavailable: Boolean = false
            override val canSave: Boolean = false
            override val isSaving: Boolean = false
            override val canAddElement: Boolean = true
            override val armedTool: SigningAddKind? = null
            override val isEditingText: Boolean = false
            override fun onPageChanged(pageIndex: Int) = Unit
            override fun armTool(kind: SigningAddKind) = Unit
            override fun save() = Unit
            override fun close() = Unit
        }

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun rememberSession(
            documentId: Long,
            currentPageIndex: Int?,
            snackbarHostState: SnackbarHostState,
            onExit: () -> Unit,
            onRevisionSaved: (Long) -> Unit
        ): InPlaceSigningSession {
            SideEffect { signingSessions += 1 }
            return session
        }

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun PageOverlay(session: InPlaceSigningSession, pageIndex: Int, scale: Float) = Unit

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun SourceSheetContent(session: InPlaceSigningSession, onSourceChosen: () -> Unit, modifier: Modifier) = Unit

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun SelectionToolbar(
            session: InPlaceSigningSession,
            mode: SelectionToolbarMode,
            onChangeSignature: () -> Unit,
            modifier: Modifier
        ) = Unit

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun ContextRow(session: InPlaceSigningSession, modifier: Modifier) = Unit
    }
}

/** A control run's Detail: takes input whatever its entry, to find where a tap lands. */
private val ControlTakesInput: () -> Boolean = { true }
private const val DocumentId = 7L
private const val DocumentName = "Synthetic"
private const val ShiftPx = 120
private const val ThumbnailUri = "content://test/thumbnail"
private const val LogTag = "DetailExitInputBlock"
private const val MaxFrames = 5
private const val FinishMillis = 400L
private const val CoverEnterMillis = 300

/** Into the exit after its first frame: at once, early and late in the 220 ms motion. */
private val ExitOffsetsMillis = listOf(0L, 48L, 176L)

/** Stand-in for a destination that covers Detail, such as the paywall. */
private const val CoverRoute = "cover"

/** A non-list route Detail can be entered from: the navigation host then owns Back. */
private const val SourceRoute = "source"
