package com.rafaelpaula.beamdocs.navigation

import android.os.Build
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarDuration
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.After
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * AC2 of `start-scan-cancel-offset`: when an activity on top hides the navigation bar (the ML Kit
 * scanner, and the first frames back from it), the bottom shell lays out on the navigation bar
 * ignoring its visibility (`BeamSystemBarInsets.kt`). The slot, the list end it gives, Scan and the
 * shell snackbar stay where they are; the snackbar still clears the keyboard, and without a slot
 * it stands on the stable navigation bar. Below API 30 the shell follows the visible bar by
 * contract, so the test starts at API 30.
 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = Build.VERSION_CODES.R)
class ShellBarVisibilityInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = ShellScene()

    private val onePixel: Float
        get() = 1f / composeRule.activity.resources.displayMetrics.density

    private var navigationBarPx = 0
    private var injectedNavigationBarPx = -1

    /** Runs the indefinite snackbar; cancelled after each test so it never outlives its scene. */
    private val snackbarScope = CoroutineScope(Dispatchers.Main)

    @After
    fun cancelSnackbar() {
        snackbarScope.cancel()
    }

    @Test
    fun hiddenNavigationBarKeepsTheShellWithScanBesideThePill() = assertNavigationBarPulse(fontScale = 1f, scanBeside = true)

    @Test
    fun hiddenNavigationBarKeepsTheShellWithScanAboveThePill() = assertNavigationBarPulse(fontScale = 2f, scanBeside = false)

    private fun assertNavigationBarPulse(fontScale: Float, scanBeside: Boolean) {
        scene.config.value = ShellConfig(fontScale = fontScale)
        startWithSnackbar()
        assertEquals("Scan beside the pill", scanBeside, scene.anchor.barLayout?.scanBeside)
        val before = measure()

        injectInsets(navigationVisible = false)
        assertSame("with the navigation bar hidden", before, measure())

        injectInsets(navigationVisible = true)
        assertSame("after the navigation bar came back", before, measure())

        val keyboardPx = (rootBottomPx() / 2).toInt()
        injectInsets(navigationVisible = true, imeBottomPx = keyboardPx)
        assertTrue(
            "the snackbar ${snackbarBottomPx()} must stand above the keyboard at ${rootBottomPx() - keyboardPx}",
            snackbarBottomPx() <= rootBottomPx() - keyboardPx + 1f
        )
        assertNear("the slot under the keyboard", before.slot, measure().slot)
    }

    @Test
    fun withoutTheSlotTheSnackbarStandsOnTheStableNavigationBarOrTheKeyboard() {
        startWithSnackbar()
        assertEquals("Scan beside the pill", true, scene.anchor.barLayout?.scanBeside)
        val withSlot = snackbarBottomPx()
        val clearance = scene.anchor.clearancePx

        composeRule.runOnIdle { scene.shellPresent.value = false }
        composeRule.waitForIdle()
        val withoutSlot = snackbarBottomPx()
        assertEquals("the slot's gap is gone", clearance.toFloat(), withoutSlot - withSlot, 1f)

        // The snackbar's own distance from what it stands on, read above a keyboard.
        val keyboardPx = (rootBottomPx() / 2).toInt()
        injectInsets(navigationVisible = true, imeBottomPx = keyboardPx)
        val gap = rootBottomPx() - keyboardPx - snackbarBottomPx()

        injectInsets(navigationVisible = true)
        assertEquals("on the navigation bar", rootBottomPx() - navigationBarPx - gap, snackbarBottomPx(), 1f)
        injectInsets(navigationVisible = false)
        assertEquals("on the hidden navigation bar", rootBottomPx() - navigationBarPx - gap, snackbarBottomPx(), 1f)
        injectInsets(navigationVisible = false, imeBottomPx = keyboardPx)
        assertEquals("on the keyboard", rootBottomPx() - keyboardPx - gap, snackbarBottomPx(), 1f)
    }

    private fun startWithSnackbar() {
        composeRule.setContent { ShellOverList(scene) }
        composeRule.waitForIdle()
        // The window's own navigation bar, or a 48 dp one on an image without system UI (ATD).
        navigationBarPx = composeRule.runOnIdle {
            ViewCompat.getRootWindowInsets(composeView())!!
                .getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars()).bottom
                .takeIf { it > 0 } ?: (48 / onePixel).toInt()
        }
        injectInsets(navigationVisible = true)
        snackbarScope.launch {
            scene.snackbar.showSnackbar("Moved", actionLabel = "Show", duration = SnackbarDuration.Indefinite)
        }
        composeRule.waitForIdle()
    }

    /**
     * Gives the Compose view the window's insets with the navigation bar shown or hidden (its
     * height ignoring visibility unchanged) and the keyboard at [imeBottomPx], and checks Compose
     * sees the bar as given.
     */
    private fun injectInsets(navigationVisible: Boolean, imeBottomPx: Int = 0) {
        composeRule.runOnIdle {
            val view = composeView()
            val navigationBars = WindowInsetsCompat.Type.navigationBars()
            val ime = WindowInsetsCompat.Type.ime()
            val bar = Insets.of(0, 0, 0, navigationBarPx)
            val insets = WindowInsetsCompat.Builder(ViewCompat.getRootWindowInsets(view)!!)
                .setInsets(navigationBars, if (navigationVisible) bar else Insets.NONE)
                .setInsetsIgnoringVisibility(navigationBars, bar)
                .setVisible(navigationBars, navigationVisible)
                .setInsets(ime, Insets.of(0, 0, 0, imeBottomPx))
                .setVisible(ime, imeBottomPx > 0)
                .build()
            ViewCompat.dispatchApplyWindowInsets(view, insets)
        }
        injectedNavigationBarPx = if (navigationVisible) navigationBarPx else 0
        composeRule.waitForIdle()
        assertInjectionHolds()
    }

    /** The system may re-send the real insets; every measurement checks Compose still sees the injected ones. */
    private fun assertInjectionHolds() {
        composeRule.runOnIdle { assertEquals("navigation bar seen by Compose", injectedNavigationBarPx, scene.navigationBarPx) }
    }

    private fun composeView(): ViewGroup =
        composeRule.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup

    private data class ShellGeometry(val slot: Rect, val listEnd: Dp, val scan: Rect, val snackbarBottom: Float)

    private fun measure(): ShellGeometry = ShellGeometry(
        slot = boundsPx(composeRule.onNodeWithTag(BottomShellTag)),
        listEnd = scene.listEndPadding,
        scan = boundsPx(composeRule.onNodeWithContentDescription(composeRule.activity.getString(CoreUiR.string.cd_scan_fab))),
        snackbarBottom = snackbarBottomPx()
    )

    private fun assertSame(step: String, expected: ShellGeometry, actual: ShellGeometry) {
        assertNear("$step: slot", expected.slot, actual.slot)
        assertEquals("$step: list end", expected.listEnd, actual.listEnd)
        assertNear("$step: Scan", expected.scan, actual.scan)
        assertEquals("$step: snackbar bottom", expected.snackbarBottom, actual.snackbarBottom, 1f)
    }

    private fun assertNear(what: String, expected: Rect, actual: Rect) {
        val edges = listOf(expected.left to actual.left, expected.top to actual.top, expected.right to actual.right, expected.bottom to actual.bottom)
        assertTrue("$what moved from $expected to $actual", edges.all { (e, a) -> abs(e - a) <= 1f })
    }

    private fun snackbarBottomPx(): Float {
        assertInjectionHolds()
        return boundsPx(composeRule.onNodeWithText("Moved", useUnmergedTree = true)).bottom
    }

    private fun rootBottomPx(): Float = boundsPx(composeRule.onRoot()).bottom

    private fun boundsPx(node: SemanticsNodeInteraction): Rect {
        val bounds = node.getUnclippedBoundsInRoot()
        val scale = 1f / onePixel
        return Rect(bounds.left.value * scale, bounds.top.value * scale, bounds.right.value * scale, bounds.bottom.value * scale)
    }
}
