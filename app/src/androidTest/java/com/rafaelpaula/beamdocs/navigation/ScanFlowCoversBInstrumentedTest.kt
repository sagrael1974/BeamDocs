package com.rafaelpaula.beamdocs.navigation

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanHandoffPreview
import java.io.File
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Slice 2.3c (`docs/design.md` -> Screen opt-in (step 2), invariant 4): the scan-flow covers in the
 * production order of `ScanFlowOverlays`, each alone over an active, clickable page.
 *
 * AC1: under `ScannerAppTheme`, light and dark, the plain covers paint the `redesignB` literals of
 * `docs/design.md` (within 1/255 per channel): page `background`, message card `surface-highest`,
 * text `on-surface`, spinner `primary`, the right message or no card. The review handoff curtain
 * paints PostScan's Redesign B page (`background`, `PostScanTheme` since `postscan-b-screen`), and a
 * ready review without a preview paints nothing.
 *
 * AC2: every message fits its card and the card its viewport in Polish and German at 150% and 200%
 * font scale, 320 dp and 412 dp wide - full text, no ellipsis, no height overflow.
 *
 * AC3: a physical tap (a window-level touch) under each cover. `ScanFlowShell` eats it in every
 * state - without a preview, under the review handoff curtain, while the curtain fades and when the
 * final review is ready without a preview - and so does `PreparingReviewOverlay`. The external
 * capture cover and the exit cover pass it through: the count of 1 was measured on base efdaca9b
 * with this scene before the covers moved to Redesign B, and is pinned here.
 */
@RunWith(AndroidJUnit4::class)
class ScanFlowCoversBInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = CoverScene()

    private class Literals(val page: Color, val card: Color, val text: Color, val spinner: Color, val curtain: Color)

    private val light = Literals(
        page = Color(0xFFF2F5FC), card = Color(0xFFDBE2F2), text = Color(0xFF0B1530), spinner = Color(0xFF1D4ED8),
        curtain = Color(0xFFF2F5FC)
    )

    private val dark = Literals(
        page = Color(0xFF0C0F17), card = Color(0xFF212739), text = Color(0xFFE8EBF2), spinner = Color(0xFF3D6BF0),
        curtain = Color(0xFF0C0F17)
    )

    @Test
    fun lightCoversAreRedesignB() = assertCovers(ThemeMode.LIGHT, light)

    @Test
    fun darkCoversAreRedesignB() = assertCovers(ThemeMode.DARK, dark)

    private class Case(val name: String, val message: String?, val page: Color, val cover: @Composable () -> Unit)

    private fun assertCovers(mode: ThemeMode, expected: Literals) {
        scene.mode = mode
        val activity = composeRule.activity
        val preview = syntheticPreview()
        val scanning = activity.getString(CoreUiR.string.scanner_loading)
        val scan = activity.getString(R.string.preparing_review_scan)
        val import = activity.getString(R.string.preparing_review_import)
        val longer = activity.getString(R.string.preparing_review_taking_longer)
        val cases = listOf(
            Case("scanner_loading", scanning, expected.page) { ScanFlowShell(ScanFlowStage.LaunchingScanner, null, scan, false, PreparingReviewSource.Scan) },
            Case("waiting", scanning, expected.page) { ScanFlowShell(ScanFlowStage.WaitingForResult, null, scan, false, PreparingReviewSource.Scan) },
            Case("scan preparing", scan, expected.page) { ScanFlowShell(ScanFlowStage.PreparingReview, null, scan, false, PreparingReviewSource.Scan) },
            Case("import preparing", import, expected.page) { ScanFlowShell(ScanFlowStage.PreparingReview, null, import, false, PreparingReviewSource.Import) },
            Case("route loading", import, expected.page) { ScanFlowShell(ScanFlowStage.ReviewRouteLoading, null, import, false, PreparingReviewSource.Import) },
            Case("preparing overlay", null, expected.page) {
                PreparingReviewOverlay(PreparingReviewTransition(source = PreparingReviewSource.Import))
            },
            Case("taking_longer", longer, expected.page) {
                PreparingReviewOverlay(PreparingReviewTransition(source = PreparingReviewSource.Import, tookLong = true))
            },
            Case("external capture", null, expected.page) { ExternalCaptureCover() },
            Case("exit_cover", null, expected.page) { PostScanExitCover() },
            Case("curtain preparing", null, expected.curtain) { ScanFlowShell(ScanFlowStage.PreparingReview, preview, scan, false, PreparingReviewSource.Scan) },
            Case("curtain route loading", null, expected.curtain) {
                ScanFlowShell(ScanFlowStage.ReviewRouteLoading, preview, scan, false, PreparingReviewSource.Scan)
            },
            Case("final ready", null, CoverPageColor) { ScanFlowShell(ScanFlowStage.ReviewRouteLoading, null, scan, true, PreparingReviewSource.Scan) }
        )
        composeRule.setContent { scene.Content() }
        cases.forEach { case ->
            composeRule.runOnIdle { scene.cover.value = case.cover }
            composeRule.waitForIdle()
            val what = "$mode ${case.name}"
            val pixels = composeRule.onRoot().captureToImage().toPixelMap()
            pixels.assertNear("$what page top end", case.page, pixels.width - 3, 3)
            if (!case.name.startsWith("curtain")) pixels.assertNear("$what page bottom start", case.page, 3, pixels.height - 3)
            val cards = composeRule.onAllNodesWithTag(ScanCoverMessageTag, useUnmergedTree = true).fetchSemanticsNodes()
            if (case.message == null) {
                assertEquals("$what has no message card", 0, cards.size)
            } else {
                assertCard(what, case.message, expected, pixels)
            }
            captureForAc8("${case.name}_${mode.name.lowercase()}")
        }
    }

    private fun assertCard(what: String, message: String, expected: Literals, pixels: PixelMap) {
        val card = composeRule.onNodeWithTag(ScanCoverMessageTag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        pixels.assertNear("$what card", expected.card, card.left.toInt() + 4.dp.px(), card.center.y.toInt())
        val text = composeRule.onNodeWithText(message, useUnmergedTree = true).fetchSemanticsNode()
        assertEquals("$what text", expected.text, text.textLayout().layoutInput.style.color)
        val spinner = composeRule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate), useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val ink = (spinner.left.toInt() until spinner.right.toInt()).flatMap { x ->
            (spinner.top.toInt() until spinner.bottom.toInt()).map { y -> pixels[x, y] }
        }.maxBy { abs(it.red - expected.card.red) + abs(it.green - expected.card.green) + abs(it.blue - expected.card.blue) }
        assertColorNear("$what spinner", expected.spinner, ink)
    }

    @Test
    fun messagesFitAt150Percent() = assertMessagesFit(1.5f)

    @Test
    fun messagesFitAt200Percent() = assertMessagesFit(2.0f)

    private fun assertMessagesFit(scale: Float) {
        composeRule.setContent { scene.Content() }
        val window = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        listOf("pl", "de").forEach { language ->
            listOf(320.dp, 412.dp).forEach { width ->
                val config = ShellConfig(width = width, fontScale = scale, locale = Locale.forLanguageTag(language))
                val context = configuredContext(composeRule.activity, config)
                val scan = context.getString(R.string.preparing_review_scan)
                val import = context.getString(R.string.preparing_review_import)
                listOf<Pair<String, @Composable () -> Unit>>(
                    context.getString(CoreUiR.string.scanner_loading) to {
                        ScanFlowShell(ScanFlowStage.LaunchingScanner, null, scan, false, PreparingReviewSource.Scan)
                    },
                    scan to { ScanFlowShell(ScanFlowStage.PreparingReview, null, scan, false, PreparingReviewSource.Scan) },
                    import to { ScanFlowShell(ScanFlowStage.PreparingReview, null, import, false, PreparingReviewSource.Import) },
                    context.getString(R.string.preparing_review_taking_longer) to {
                        PreparingReviewOverlay(PreparingReviewTransition(source = PreparingReviewSource.Import, tookLong = true))
                    }
                ).forEachIndexed { index, (message, cover) ->
                    composeRule.runOnIdle {
                        scene.config.value = config
                        scene.cover.value = cover
                    }
                    composeRule.waitForIdle()
                    val what = "$language ${width.value.toInt()} dp x$scale message $index"
                    val text = composeRule.onNodeWithText(message, useUnmergedTree = true).fetchSemanticsNode()
                    val layout = text.textLayout()
                    assertEquals("$what full text", message, layout.layoutInput.text.text)
                    assertFalse("$what height overflow", layout.didOverflowHeight)
                    assertTrue("$what ellipsis", (0 until layout.lineCount).none { layout.isLineEllipsized(it) })
                    val card = composeRule.onNodeWithTag(ScanCoverMessageTag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                    val viewport = composeRule.onNodeWithTag(CoverViewportTag).fetchSemanticsNode().boundsInRoot
                    assertInside("$what text in card", card, text.boundsInRoot)
                    assertInside("$what card in viewport", viewport, card)
                    assertInside("$what card in window", window, card)
                    if (index == 2 && width == 412.dp && scale == 2.0f) captureForAc8("import_preparing_200_$language")
                }
            }
        }
    }

    private fun assertInside(what: String, outer: Rect, inner: Rect) {
        val slack = 0.5f
        assertTrue(
            "$what: $inner outside $outer",
            inner.left >= outer.left - slack && inner.top >= outer.top - slack &&
                inner.right <= outer.right + slack && inner.bottom <= outer.bottom + slack
        )
    }

    private fun androidx.compose.ui.unit.Dp.px(): Int = with(composeRule.density) { roundToPx() }

    private fun PixelMap.assertNear(what: String, expected: Color, x: Int, y: Int) = assertColorNear("$what at ($x, $y)", expected, this[x, y])

    private fun assertColorNear(what: String, expected: Color, actual: Color) {
        val channels = listOf(expected.red to actual.red, expected.green to actual.green, expected.blue to actual.blue)
        assertTrue("$what: expected $expected, was $actual", channels.all { (e, a) -> abs(e - a) <= CHANNEL_TOLERANCE })
    }

    /** AC8 renders, only when the run passes `scanCoverCaptures=true`; synthetic content only. */
    private fun captureForAc8(name: String) {
        if (InstrumentationRegistry.getArguments().getString("scanCoverCaptures") != "true") return
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val directory = File(composeRule.activity.getExternalFilesDir(null), "scan-covers-ac8").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun theShellEatsATapInEveryState() {
        val preview = syntheticPreview()
        val states = listOf<Pair<String, @Composable () -> Unit>>(
            "launching" to { ScanFlowShell(ScanFlowStage.LaunchingScanner, null, "Preparing", false, PreparingReviewSource.Scan) },
            "waiting" to { ScanFlowShell(ScanFlowStage.WaitingForResult, null, "Preparing", false, PreparingReviewSource.Scan) },
            "preparing without preview" to { ScanFlowShell(ScanFlowStage.PreparingReview, null, "Preparing", false, PreparingReviewSource.Scan) },
            "curtain" to { ScanFlowShell(ScanFlowStage.PreparingReview, preview, "Preparing", false, PreparingReviewSource.Scan) },
            "final ready without preview" to { ScanFlowShell(ScanFlowStage.ReviewRouteLoading, null, "Preparing", true, PreparingReviewSource.Scan) }
        )
        composeRule.setContent { scene.Content() }
        states.forEach { (name, cover) ->
            assertEquals("tap under the shell, $name", 0, tapsUnder(EATING_TAPS, cover))
        }
    }

    @Test
    fun theShellEatsATapWhileTheCurtainFades() {
        val preview = syntheticPreview()
        val ready = mutableStateOf(false)
        scene.cover.value = { ScanFlowShell(ScanFlowStage.ReviewRouteLoading, preview, "Preparing", ready.value, PreparingReviewSource.Scan) }
        composeRule.setContent { scene.Content() }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { ready.value = true }
        composeRule.mainClock.advanceTimeBy(REVIEW_HANDOFF_CLEAR_AFTER_MILLIS / 2)
        EATING_TAPS.forEach { physicalTap(it) }
        assertEquals("tap during the curtain's fade", 0, scene.taps)
        composeRule.mainClock.advanceTimeBy(REVIEW_HANDOFF_CLEAR_AFTER_MILLIS)
        EATING_TAPS.forEach { physicalTap(it) }
        assertEquals("tap after the curtain's fade", 0, scene.taps)
    }

    @Test
    fun thePreparingOverlayEatsATap() {
        composeRule.setContent { scene.Content() }
        listOf(false, true).forEach { tookLong ->
            val transition = PreparingReviewTransition(source = PreparingReviewSource.Import, tookLong = tookLong)
            assertEquals("tap under the preparing overlay, tookLong=$tookLong", 0, tapsUnder(EATING_TAPS) { PreparingReviewOverlay(transition) })
        }
    }

    /** Measured on base efdaca9b with this scene and a centre tap: both covers let the tap through (1 each). */
    @Test
    fun theExternalCaptureAndExitCoversKeepTheirBaseTouchResult() {
        composeRule.setContent { scene.Content() }
        assertEquals("tap on the page without a cover", 1, tapsUnder { })
        assertEquals("tap under the external capture cover", BASE_PASS_THROUGH_TAPS, tapsUnder { ExternalCaptureCover() })
        assertEquals("tap under the exit cover", BASE_PASS_THROUGH_TAPS, tapsUnder { PostScanExitCover() })
    }

    /**
     * Taps at [points] (fractions of the content view) under [cover]. A cover that eats taps is also
     * tapped beside its message card, because the card's own surface blocks a tap at the centre.
     */
    private fun tapsUnder(points: List<Pair<Float, Float>> = listOf(CENTRE), cover: @Composable () -> Unit): Int {
        composeRule.runOnIdle {
            scene.cover.value = cover
            scene.taps = 0
        }
        composeRule.waitForIdle()
        points.forEach { physicalTap(it) }
        return composeRule.runOnIdle { scene.taps }
    }

    /** A down and up injected into the window at [at] (fractions of the content view), as a finger would. */
    private fun physicalTap(at: Pair<Float, Float> = CENTRE) {
        val location = IntArray(2)
        val size = IntArray(2)
        composeRule.runOnUiThread {
            val content = composeRule.activity.findViewById<ViewGroup>(android.R.id.content)
            content.getLocationOnScreen(location)
            size[0] = content.width
            size[1] = content.height
        }
        val x = location[0] + size[0] * at.first
        val y = location[1] + size[1] * at.second
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val down = SystemClock.uptimeMillis()
        listOf(MotionEvent.ACTION_DOWN to down, MotionEvent.ACTION_UP to down + 40).forEach { (action, time) ->
            val event = MotionEvent.obtain(down, time, action, x, y, 0)
            instrumentation.sendPointerSync(event)
            event.recycle()
        }
    }

    private fun syntheticPreview(): PostScanHandoffPreview {
        val bitmap = Bitmap.createBitmap(120, 170, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE) }
        return PostScanHandoffPreview(bitmap = bitmap, pageIndex = 0, pageCount = 1, documentName = "Synthetic")
    }

    private companion object {
        const val BASE_PASS_THROUGH_TAPS = 1
        val CENTRE = 0.5f to 0.5f
        val EATING_TAPS = listOf(CENTRE, 0.08f to 0.92f)

        /** 1/255 per channel, plus float rounding. */
        const val CHANNEL_TOLERANCE = 1.5f / 255f
    }
}

/** A clickable page under one cover, in the given theme, width, font scale and language. */
internal class CoverScene {
    var mode: ThemeMode = ThemeMode.LIGHT
    val config = mutableStateOf(ShellConfig())
    val cover = mutableStateOf<@Composable () -> Unit>({})
    var taps = 0

    @Composable
    fun Content() {
        val base = LocalContext.current
        val current = config.value
        val context = remember(base, current) { configuredContext(base, current) }
        CompositionLocalProvider(
            LocalContext provides context,
            LocalConfiguration provides context.resources.configuration,
            LocalDensity provides Density(context)
        ) {
            ScannerAppTheme(themeMode = mode) {
                val width = current.width
                // A width wider than the window still lays out at that width, from the start edge.
                val outer = if (width == null) Modifier.fillMaxSize() else Modifier.fillMaxSize().wrapContentWidth(Alignment.Start, unbounded = true)
                Box(outer) {
                    Box((if (width == null) Modifier.fillMaxSize() else Modifier.width(width).fillMaxHeight()).testTag(CoverViewportTag)) {
                        Box(Modifier.fillMaxSize().background(CoverPageColor).clickable { taps++ })
                        cover.value()
                    }
                }
            }
        }
    }
}

internal const val CoverViewportTag = "cover_viewport"
internal val CoverPageColor = Color(0xFF7A1FA2)
