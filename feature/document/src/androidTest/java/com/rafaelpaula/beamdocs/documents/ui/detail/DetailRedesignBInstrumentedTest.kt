package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposableTarget
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.cancel
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.down
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationHost
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationState
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailDockCapsuleTag
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailDockColors
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailDockSideMargin
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailEditorToolbarTag
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailFavoriteStarTag
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailTopBarTag
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailTopBarTitleTag
import com.rafaelpaula.beamdocs.documents.ui.detail.components.detailDockColors
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.LocalInPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.SelectionToolbarMode
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Detail in Redesign B (`podglad-b-screen` P2), hosted as `DocumentWorkspaceDestinations.kt` hosts it: the
 * screen inside `BeamScreenTheme(BeamScreen.Detail)` under the app theme, light and dark (P2-AC1), with the
 * dock of P2-AC3 and the dock geometry of P2-AC6 (scope F33) and the top bar of P2-AC2 (F09). Colours are
 * read from the rendered pixels; the B values come from the palette the wrapper provides. Synthetic data only.
 */
@RunWith(Parameterized::class)
class DetailRedesignBInstrumentedTest(private val dark: Boolean) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var uiState by mutableStateOf<DocumentDetailUiState>(loaded())
    private var preparingShare by mutableStateOf(false)
    private var startSigning by mutableStateOf(false)
    private var showsOriginal by mutableStateOf(false)
    private val actions = mutableListOf<DocumentDetailAction>()
    private var sharePresses = 0
    private var backs = 0
    private val signingUi = FakeSigningUi()
    private lateinit var palette: BeamPalette
    private lateinit var dockColors: DetailDockColors
    private var navigationInsetPx = 0
    private var statusInsetPx = 0
    private var fontScale = 1f
    private val pageBitmap = Bitmap.createBitmap(300, 424, Bitmap.Config.ARGB_8888)
        .apply { eraseColor(android.graphics.Color.WHITE) }

    private val case: String get() = if (dark) "dark" else "light"
    private val density get() = composeRule.density

    /** P2-AC1: every load state paints the B screen background behind the top bar. */
    @Test
    fun everyLoadStateRendersRedesignB() {
        setScreen()
        assertEquals("$case: the wrapper provides B", expectedBSurfaceLow(), if (dark) palette.surface else palette.surfaceLow)
        listOf(
            "Loading" to DocumentDetailUiState.Loading,
            "Success" to loaded(),
            "Error" to DocumentDetailUiState.Error(SyntheticError),
            "FileNotFound" to DocumentDetailUiState.FileNotFound
        ).forEach { (name, state) ->
            composeRule.runOnIdle { uiState = state }
            composeRule.waitForIdle()
            val back = backButton().fetchSemanticsNode().boundsInRoot
            val root = composeRule.onRoot().captureToImage().toPixelMap()
            val probe = root[root.width - 4, back.center.y.toInt()]
            assertNear("$case $name: screen background", expectedBSurfaceLow(), probe)
        }
    }

    /** P2-AC1: the editor, entered by "Wypełnij" and by the card's "Podpisz", renders B and gives the dock back. */
    @Test
    fun theEditorFromBothEntriesRendersBAndReturnsToTheReadingChrome() {
        setScreen()
        composeRule.onNode(hasContentDescription(string(R.string.fill_sign_title)) and hasClickAction()).performClick()
        assertEditorRendersBThenExit("Wypełnij")

        composeRule.runOnIdle { startSigning = true }
        composeRule.waitForIdle()
        assertEditorRendersBThenExit("Podpisz")
    }

    /** wypelnij-b A, criterion 1: the page has the same bounds before, in and after the editor, within 1 px. */
    @Test
    fun uprightThePageKeepsItsBoundsThroughTheEditor() =
        assertThePageKeepsItsBounds(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, Configuration.ORIENTATION_PORTRAIT)

    @Test
    fun inLandscapeThePageKeepsItsBoundsThroughTheEditor() =
        assertThePageKeepsItsBounds(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_LANDSCAPE)

    private fun assertThePageKeepsItsBounds(request: Int, orientation: Int) {
        composeRule.activityRule.scenario.onActivity { it.requestedOrientation = request }
        composeRule.waitUntil(OrientationTimeoutMillis) {
            composeRule.activity.resources.configuration.orientation == orientation
        }
        setScreen()
        val reading = pageBounds()
        composeRule.runOnIdle { startSigning = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(DetailEditorToolbarTag).fetchSemanticsNode()
        assertSameBounds("$case: in the editor", reading, pageBounds())
        composeRule.runOnIdle {
            startSigning = false
            signingUi.exit()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(DetailEditorToolbarTag).assertDoesNotExist()
        assertSameBounds("$case: after the editor", reading, pageBounds())
    }

    /** The page's bitmap as the viewer draws it. */
    private fun pageBounds(): Rect =
        composeRule.onAllNodesWithContentDescription(string(R.string.cd_document_thumbnail), useUnmergedTree = true)
            .fetchSemanticsNodes().first().boundsInRoot

    private fun assertSameBounds(message: String, expected: Rect, actual: Rect) {
        assertTrue("$message: page is empty $expected", expected.width > 1f && expected.height > 1f)
        listOf(
            expected.left to actual.left, expected.top to actual.top,
            expected.right to actual.right, expected.bottom to actual.bottom
        ).forEach { (a, b) -> assertTrue("$message: $expected -> $actual", abs(a - b) <= 1f) }
    }

    /** P2-AC3: order, targets, emphasis on Udostępnij only, contrast on the rendered fills, the owner's fill. */
    @Test
    fun theDockKeepsItsOrderTargetsEmphasisAndContrast() {
        setScreen()
        val items = DockDescriptions.map { id -> dockAction(string(id)).fetchSemanticsNode().boundsInRoot }
        items.zipWithNext().forEach { (a, b) -> assertTrue("$case: dock order", a.center.x < b.center.x) }
        val minimum = with(density) { MinTarget.toPx() }
        items.forEach { assertTrue("$case: target $it", it.width >= minimum - 1 && it.height >= minimum - 1) }

        val capsuleNode = composeRule.onNodeWithTag(DetailDockCapsuleTag, useUnmergedTree = true)
        val capsule = capsuleNode.fetchSemanticsNode().boundsInRoot
        val pixels = capsuleNode.captureToImage().toPixelMap()
        val fill = pixels[pixels.width - with(density) { 4.toDpPx() }, pixels.height / 2]
        assertNear("$case: capsule fill is the tab pill's", palette.bottomNavContainer, fill)
        val fills = items.map { item ->
            val x = (item.left - capsule.left + with(density) { 6.toDpPx() }).toInt()
            pixels[x, (item.center.y - capsule.top).toInt()]
        }
        assertNear("$case: Udostępnij is emphasised", dockColors.emphasisContainer, fills[0])
        fills.drop(1).forEachIndexed { index, color -> assertNear("$case: item ${index + 2} sits on the capsule", fill, color) }
        assertTrue("$case: ink ${contrast(dockColors.content, fill)}", contrast(dockColors.content, fill) >= TextContrast)
        assertTrue(
            "$case: emphasised ink ${contrast(dockColors.emphasisContent, fills[0])}",
            contrast(dockColors.emphasisContent, fills[0]) >= TextContrast
        )
    }

    /** P2-AC3 + F10: one tap = one press and one share; a cancelled press shares nothing; none while preparing or opening. */
    @Test
    fun shareDispatchesOncePerTapAndNeverWhilePreparingOrOpening() {
        setScreen()
        val share = dockAction(string(R.string.cd_share_document))
        share.performClick()
        composeRule.runOnIdle { assertEquals("$case: one tap", 1 to 1, sharePresses to shares()) }

        share.performTouchInput {
            down(center)
            moveBy(androidx.compose.ui.geometry.Offset(0f, -height * 3f))
            cancel()
        }
        composeRule.runOnIdle { assertEquals("$case: cancelled press shares nothing", 1, shares()) }
        share.performClick()
        composeRule.runOnIdle { assertEquals("$case: the next tap works", 2, shares()) }

        composeRule.runOnIdle { preparingShare = true }
        dockAction(string(R.string.cd_share_document)).performClick()
        composeRule.runOnIdle { assertEquals("$case: none while preparing", 2, shares()) }

        composeRule.runOnIdle {
            preparingShare = false
            uiState = DocumentDetailUiState.Loading
        }
        composeRule.waitForIdle()
        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val dockMiddle = rootBounds.bottom - navigationInsetPx - with(density) { (20 + 40).toDpPx() }
        composeRule.onRoot().performTouchInput { click(androidx.compose.ui.geometry.Offset(width * 0.18f, dockMiddle)) }
        composeRule.runOnIdle { assertEquals("$case: none from the placeholder", 2 to 3, shares() to sharePresses) }
    }

    /** P2-AC6 (dock) + F33: 12 dp from the sides, 20 dp above the inset, at least 80 dp; opening and loaded equal. */
    @Test
    fun theCapsuleFloatsAtItsGeometryAndTheOpeningDockMatchesIt() {
        setScreen()
        val loaded = capsuleExtent()
        val rootWidth = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.width
        val rootHeight = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.height
        val px = { dp: Int -> with(density) { dp.toDpPx() }.toFloat() }
        assertTrue("$case: left ${loaded.left}", abs(loaded.left - px(12)) <= Tolerance)
        assertTrue("$case: right ${loaded.right}", abs(rootWidth - loaded.right - px(12)) <= Tolerance)
        assertTrue("$case: bottom ${loaded.bottom}", abs(rootHeight - navigationInsetPx - px(20) - loaded.bottom) <= Tolerance)
        assertTrue("$case: height ${loaded.height}", loaded.height >= px(80) - Tolerance)

        composeRule.runOnIdle { uiState = DocumentDetailUiState.Loading }
        composeRule.waitForIdle()
        val opening = capsuleExtent()
        listOf(loaded.left to opening.left, loaded.top to opening.top, loaded.right to opening.right, loaded.bottom to opening.bottom)
            .forEach { (a, b) -> assertTrue("$case: opening $opening vs loaded $loaded", abs(a - b) <= Tolerance) }
    }

    /** P2-AC2 + F09: Back names, Back while opening leaves once, a one-letter name is still a 48 dp target on the left. */
    @Test
    fun theTopBarNamesBackPerModeAndKeepsTheNameTargetWhole() {
        uiState = loaded(name = "A")
        setScreen()
        val back = backButton().fetchSemanticsNode().boundsInRoot
        val title = composeRule.onNodeWithTag(DetailTopBarTitleTag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val minimum = with(density) { MinTarget.toPx() }
        assertTrue("$case: name target $title", title.width >= minimum - 1 && title.height >= minimum - 1)
        assertTrue("$case: name on the left, after Back", title.left >= back.right && title.left < composeRule.onRoot().fetchSemanticsNode().boundsInRoot.width / 2)

        composeRule.runOnIdle { uiState = DocumentDetailUiState.Loading }
        backButton().performClick()
        composeRule.runOnIdle { assertEquals("$case: Back while opening leaves once", 1, backs) }

        composeRule.runOnIdle {
            uiState = loaded()
            showsOriginal = true
        }
        backButton(R.string.detail_action_back_to_current).performClick()
        composeRule.runOnIdle {
            assertEquals("$case: Original Back restores the current version", false, showsOriginal)
            assertEquals("$case: Original Back does not leave", 1, backs)
        }
    }

    private fun assertEditorRendersBThenExit(entry: String) {
        composeRule.waitForIdle()
        val toolbar = composeRule.onNodeWithTag(DetailEditorToolbarTag).fetchSemanticsNode().boundsInRoot
        val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        // The shell tab pill's 72 dp (Rafael 2026-12-26), grown only by a label line taller than 16 dp.
        val expectedBar = with(density) { maxOf(BeamUi.shellNavBarMinHeight, 56.dp + 16.sp.toDp()).toPx() }
        val sideMargin = with(density) { DetailDockSideMargin.toPx() }
        assertTrue("$case $entry: the tool bar floats in the dock's capsule", abs(toolbar.left - sideMargin) <= Tolerance)
        assertTrue("$case $entry: capsule width ${toolbar.width}", abs(root.width - 2 * sideMargin - toolbar.width) <= Tolerance)
        assertTrue("$case $entry: capsule height ${toolbar.height} vs $expectedBar", abs(toolbar.height - expectedBar) <= Tolerance)
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        assertNear("$case $entry: editor background is Detail's", expectedBSurfaceLow(), pixels[2, statusInsetPx + with(density) { 32.toDpPx() }])
        // P3-AC4: the editor's own top bar has no favourite star.
        assertEquals(
            "$case $entry: star in the editor",
            0,
            composeRule.onAllNodesWithTag(DetailFavoriteStarTag, useUnmergedTree = true).fetchSemanticsNodes().size
        )
        composeRule.runOnIdle {
            startSigning = false
            signingUi.exit()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(DetailDockCapsuleTag, useUnmergedTree = true).fetchSemanticsNode()
        backButton().fetchSemanticsNode()
    }

    /** The capsule's extent, scanned on the centre column (the gap between the middle actions) and the middle row. */
    private fun capsuleExtent(): Rect {
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        val x = pixels.width / 2
        val fill = palette.bottomNavContainer
        var bottom = pixels.height - 1 - navigationInsetPx
        while (bottom > 0 && !pixels[x, bottom].isNear(fill, ScanTolerance)) bottom--
        var top = bottom
        while (top > 0 && pixels[x, top - 1].isNear(fill, ScanTolerance)) top--
        val y = (top + bottom) / 2
        var left = 0
        while (left < x && !pixels[left, y].isNear(fill, ScanTolerance)) left++
        var right = pixels.width - 1
        while (right > x && !pixels[right, y].isNear(fill, ScanTolerance)) right--
        return Rect(left.toFloat(), top.toFloat(), (right + 1).toFloat(), (bottom + 1).toFloat())
    }


    private fun shares(): Int = actions.count { it == DocumentDetailAction.ShareClick }

    private fun backButton(description: Int = R.string.cd_back_button): SemanticsNodeInteraction =
        composeRule.onNode(
            hasContentDescription(string(description)) and hasClickAction() and hasAnyAncestor(hasTestTag(DetailTopBarTag))
        )

    private fun dockAction(description: String): SemanticsNodeInteraction =
        composeRule.onNode(hasContentDescription(description) and hasClickAction())

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun expectedBSurfaceLow(): Color = if (dark) Color(0xFF151924) else Color(0xFFE6EBF5)

    private fun Int.toDpPx(): Int = with(density) { this@toDpPx.dp.roundToPx() }

    private fun Color.isNear(other: Color, tolerance: Float = ColorTolerance): Boolean =
        abs(red - other.red) <= tolerance && abs(green - other.green) <= tolerance &&
            abs(blue - other.blue) <= tolerance

    private fun assertNear(message: String, expected: Color, actual: Color) =
        assertTrue("$message: expected $expected, was $actual", actual.isNear(expected))

    private fun contrast(a: Color, b: Color): Float {
        val la = a.luminance() + 0.05f
        val lb = b.luminance() + 0.05f
        return max(la, lb) / min(la, lb)
    }

    private fun setScreen() {
        composeRule.setContent {
            ScannerAppTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
                BeamScreenTheme(BeamScreen.Detail) {
                    palette = BeamColors.current
                    dockColors = detailDockColors()
                    navigationInsetPx = WindowInsets.navigationBars.getBottom(LocalDensity.current)
                    statusInsetPx = WindowInsets.statusBars.getTop(LocalDensity.current)
                    fontScale = LocalDensity.current.fontScale
                    CompositionLocalProvider(LocalInPlaceSigningUi provides signingUi) {
                        DetailScreen()
                    }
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
                pdfViewerState = PdfViewerUiState(pageCount = 4, slots = mapOf(0 to PdfViewerPageSlot.Ready(pageBitmap))),
                folders = emptyList(),
                isPreparingShare = preparingShare,
                startSigning = startSigning,
                navigationOwnsCollapsedBack = true,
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
                onSharePress = { sharePresses++ },
                onNavigateBack = { backs++ },
                onAction = { actions += it },
                onShowOriginal = { showsOriginal = true },
                onShowCurrent = { showsOriginal = false },
                onOpenReminderSheetConsumed = {},
                onStartSigningConsumed = {}
            ),
            reminderNotificationHost = ReminderNotificationHost(
                state = { ReminderNotificationState.Available },
                requestPermission = { it() },
                openSettings = {}
            ),
            snackbarHostState = remember { SnackbarHostState() }
        )
    }

    private fun loaded(name: String = SyntheticName) = DocumentDetailUiState.Success(
        document = DocumentDetailUiModel(
            id = DocumentId,
            fileName = "$name.pdf",
            displayName = name,
            formattedDate = "15 Dec 2026, 12:00",
            pageCount = 4,
            thumbnailUri = null,
            fileUri = "",
            ocrStatus = OcrStatus.DONE,
            extractedText = null,
            hasOriginal = true
        ),
        isSmartSuggestionHandled = true
    )

    /** A loaded, editable stand-in session; [exit] leaves the editor as the session would. */
    private class FakeSigningUi : InPlaceSigningUi {
        private var onExit: () -> Unit = {}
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
            override fun close() = onExit()
        }

        fun exit() = onExit()

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun rememberSession(
            documentId: Long,
            currentPageIndex: Int?,
            snackbarHostState: SnackbarHostState,
            onExit: () -> Unit,
            onRevisionSaved: (Long) -> Unit
        ): InPlaceSigningSession {
            this.onExit = onExit
            return session
        }

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun PageOverlay(session: InPlaceSigningSession, pageIndex: Int, scale: Float) = Unit

        @Composable
        @ComposableTarget("androidx.compose.ui.UiComposable")
        override fun SourceSheetContent(session: InPlaceSigningSession, onSourceChosen: () -> Unit, modifier: Modifier) {
            TextButton(onClick = onSourceChosen, modifier = modifier) { Text("Synthetic source") }
        }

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
        override fun ContextRow(session: InPlaceSigningSession, modifier: Modifier) {
            Text("Synthetic context", modifier = modifier.testTag("synthetic_context_row"))
        }
    }

    companion object {
        private const val DocumentId = 1L
        private const val SyntheticName = "Umowa najmu – mieszkanie"
        private const val SyntheticError = "Synthetic error"
        private const val ColorTolerance = 0.03f
        private const val OrientationTimeoutMillis = 10_000L
        // Dark `surface` and the dark capsule differ by 2-3 of 255 per channel: the edge scan needs exact matches.
        private const val ScanTolerance = 0.006f
        private const val Tolerance = 3f
        private const val TextContrast = 4.5f
        private val MinTarget = androidx.compose.ui.unit.Dp(48f)
        private val DockDescriptions = listOf(
            R.string.cd_share_document,
            R.string.fill_sign_title,
            R.string.post_scan_action_add_reminder,
            R.string.post_scan_more_actions
        )

        @JvmStatic
        @Parameterized.Parameters(name = "dark={0}")
        fun cases(): List<Array<Any>> = listOf(arrayOf(false), arrayOf(true))
    }
}
