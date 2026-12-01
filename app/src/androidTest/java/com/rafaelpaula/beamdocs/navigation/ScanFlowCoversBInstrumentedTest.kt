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
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanHandoffPreview
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Slice 2.3c (`docs/design.md` -> Screen opt-in (step 2), invariant 4): the scan-flow covers in the
 * production order of `ScanFlowOverlays`, each alone over an active, clickable page.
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

    @Test
    fun theShellEatsATapInEveryState() {
        val preview = syntheticPreview()
        val states = listOf<Pair<String, @Composable () -> Unit>>(
            "launching" to { ScanFlowShell(ScanFlowStage.LaunchingScanner, null, "Preparing", false) },
            "waiting" to { ScanFlowShell(ScanFlowStage.WaitingForResult, null, "Preparing", false) },
            "preparing without preview" to { ScanFlowShell(ScanFlowStage.PreparingReview, null, "Preparing", false) },
            "curtain" to { ScanFlowShell(ScanFlowStage.PreparingReview, preview, "Preparing", false) },
            "final ready without preview" to { ScanFlowShell(ScanFlowStage.ReviewRouteLoading, null, "Preparing", true) }
        )
        composeRule.setContent { scene.Content() }
        states.forEach { (name, cover) ->
            assertEquals("tap under the shell, $name", 0, tapsUnder(cover))
        }
    }

    @Test
    fun theShellEatsATapWhileTheCurtainFades() {
        val preview = syntheticPreview()
        val ready = mutableStateOf(false)
        scene.cover.value = { ScanFlowShell(ScanFlowStage.ReviewRouteLoading, preview, "Preparing", ready.value) }
        composeRule.setContent { scene.Content() }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { ready.value = true }
        composeRule.mainClock.advanceTimeBy(REVIEW_HANDOFF_CLEAR_AFTER_MILLIS / 2)
        physicalTap()
        assertEquals("tap during the curtain's fade", 0, scene.taps)
        composeRule.mainClock.advanceTimeBy(REVIEW_HANDOFF_CLEAR_AFTER_MILLIS)
        physicalTap()
        assertEquals("tap after the curtain's fade", 0, scene.taps)
    }

    @Test
    fun thePreparingOverlayEatsATap() {
        composeRule.setContent { scene.Content() }
        listOf(false, true).forEach { tookLong ->
            val transition = PreparingReviewTransition(source = PreparingReviewSource.Import, tookLong = tookLong)
            assertEquals("tap under the preparing overlay, tookLong=$tookLong", 0, tapsUnder { PreparingReviewOverlay(transition) })
        }
    }

    /** Measured on base efdaca9b with this scene: both covers let the tap through (1 each). */
    @Test
    fun theExternalCaptureAndExitCoversKeepTheirBaseTouchResult() {
        composeRule.setContent { scene.Content() }
        assertEquals("tap on the page without a cover", 1, tapsUnder { })
        assertEquals("tap under the external capture cover", BASE_PASS_THROUGH_TAPS, tapsUnder { ExternalCaptureCover() })
        assertEquals("tap under the exit cover", BASE_PASS_THROUGH_TAPS, tapsUnder { PostScanExitCover() })
    }

    private fun tapsUnder(cover: @Composable () -> Unit): Int {
        composeRule.runOnIdle {
            scene.cover.value = cover
            scene.taps = 0
        }
        composeRule.waitForIdle()
        physicalTap()
        return composeRule.runOnIdle { scene.taps }
    }

    /** A down and up injected into the window at the centre of the content view, as a finger would. */
    private fun physicalTap() {
        val location = IntArray(2)
        val size = IntArray(2)
        composeRule.runOnUiThread {
            val content = composeRule.activity.findViewById<ViewGroup>(android.R.id.content)
            content.getLocationOnScreen(location)
            size[0] = content.width
            size[1] = content.height
        }
        val x = location[0] + size[0] / 2f
        val y = location[1] + size[1] / 2f
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val down = SystemClock.uptimeMillis()
        instrumentation.sendPointerSync(MotionEvent.obtain(down, down, MotionEvent.ACTION_DOWN, x, y, 0))
        instrumentation.sendPointerSync(MotionEvent.obtain(down, down + 40, MotionEvent.ACTION_UP, x, y, 0))
    }

    private fun syntheticPreview(): PostScanHandoffPreview {
        val bitmap = Bitmap.createBitmap(120, 170, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE) }
        return PostScanHandoffPreview(bitmap = bitmap, pageIndex = 0, pageCount = 1, documentName = "Synthetic")
    }

    private companion object {
        const val BASE_PASS_THROUGH_TAPS = 1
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
