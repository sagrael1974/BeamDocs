package com.rafaelpaula.beamdocs.navigation

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.applock.AppLockGate
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.security.AppLockGateMode
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The lock gate on a small phone (360 x 640 dp) in Polish and German at 100 / 150 / 200 % text, in
 * both of its states (`applock-no-device-lock`, AC4): no text is cut, the button target is at least
 * 48 dp high, and title and body have at least 4.5:1 on the gate background in light and dark.
 */
@RunWith(AndroidJUnit4::class)
class AppLockGateLegibilityInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var cell by mutableStateOf(ShellConfig(width = WIDTH))
    private var mode by mutableStateOf(AppLockGateMode.Unlock)
    private var theme by mutableStateOf(ThemeMode.LIGHT)

    @Test
    fun everyTextFitsAndTheButtonTargetIsLargeEnough() {
        showGate()
        val failures = mutableListOf<String>()
        forEachCell { what ->
            val window = node(hasTestTag(GATE)).boundsInRoot
            val texts = gateTexts().map { it to node(hasText(it)) }
            texts.forEach { (text, node) ->
                val layout = node.textLayout()
                val lines = (0 until layout.lineCount).map {
                    text.substring(layout.getLineStart(it), layout.getLineEnd(it)).trim()
                }
                Log.i(TAG, "$what: $lines")
                if (layout.didOverflowHeight) failures += "$what: \"$text\" is cut in height"
                // Not `didOverflowWidth`: it reports overflow for wrap-content text that fits.
                if (lines.indices.any(layout::isLineEllipsized)) failures += "$what: \"$text\" is ellipsized"
                if (!window.holds(node.boundsInRoot)) failures += "$what: \"$text\" leaves the window"
                if (layout.size.height > node.size.height) failures += "$what: \"$text\" is taller than its node"
            }
            val button = buttonNode()
            val height = button.touchBoundsInRoot.height / composeRule.density.density
            Log.i(TAG, "$what: button target $height dp")
            if (height < 48f - 0.5f) failures += "$what: button target $height dp high"
            if (!window.holds(button.boundsInRoot)) failures += "$what: the button leaves the window"
            if (!button.boundsInRoot.holds(texts.last().second.boundsInRoot)) {
                failures += "$what: the button label leaves its button"
            }
        }
        assertEquals("failures", emptyList<String>(), failures)
    }

    /**
     * Measured on the drawn pixels: the strongest pixel of a text against the gate background. Edge
     * pixels are blends of the two, so the strongest one never overstates the text colour.
     */
    @Test
    fun titleAndBodyStandOutInLightAndDark() {
        showGate()
        val failures = mutableListOf<String>()
        val backgrounds = mutableSetOf<Float>()
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { drawn ->
            composeRule.runOnIdle { theme = drawn }
            forEachCell { what ->
                val pixels = composeRule.onNodeWithTag(GATE).captureToImage().toPixelMap()
                val origin = node(hasTestTag(GATE)).boundsInRoot.topLeft
                val background = pixels[2, 2].luminance()
                backgrounds += background
                gateTexts().take(2).forEach { text ->
                    val bounds = node(hasText(text)).boundsInRoot.translate(-origin.x, -origin.y)
                    val contrast = pixels.strongestContrast(bounds, background)
                    Log.i(TAG, "$drawn $what: ${"%.2f".format(Locale.ROOT, contrast)}:1 for \"${text.take(24)}\"")
                    if (contrast < 4.5f) failures += "$drawn $what: $contrast:1 for \"$text\""
                }
            }
        }
        assertEquals("light and dark backgrounds", 2, backgrounds.size)
        assertEquals("failures", emptyList<String>(), failures)
    }

    private fun showGate() = composeRule.setContent {
        val base = LocalContext.current
        val context = remember(base, cell) { configuredContext(base, cell) }
        CompositionLocalProvider(
            LocalContext provides context,
            LocalConfiguration provides context.resources.configuration,
            LocalDensity provides Density(context)
        ) {
            ScannerAppTheme(themeMode = theme) {
                Box(Modifier.fillMaxSize().wrapContentSize(Alignment.TopStart, unbounded = true)) {
                    Box(Modifier.size(WIDTH, HEIGHT).testTag(GATE)) {
                        AppLockGate(
                            isLocked = true,
                            mode = mode,
                            authenticationPromptPending = false,
                            onUnlockClick = {},
                            onSetDeviceLockClick = {}
                        )
                    }
                }
            }
        }
    }

    private fun forEachCell(check: (String) -> Unit) {
        listOf("pl", "de").forEach { language ->
            listOf(1f, 1.5f, 2f).forEach { scale ->
                AppLockGateMode.entries.forEach { state ->
                    composeRule.runOnIdle {
                        cell = ShellConfig(width = WIDTH, fontScale = scale, locale = Locale.forLanguageTag(language))
                        mode = state
                    }
                    composeRule.waitForIdle()
                    check("$language x$scale $state")
                }
            }
        }
    }

    /** Title, body and button label of the current cell, in the cell's language. */
    private fun gateTexts(): List<String> {
        val context = configuredContext(composeRule.activity, cell)
        val (body, action) = when (mode) {
            AppLockGateMode.Unlock ->
                CoreUiR.string.app_lock_locked_body to CoreUiR.string.app_lock_unlock_action
            AppLockGateMode.DeviceLockRequired ->
                CoreUiR.string.app_lock_device_lock_required to CoreUiR.string.app_lock_set_device_lock_action
        }
        return listOf(CoreUiR.string.app_lock_locked_title, body, action).map(context::getString)
    }

    private fun buttonNode(): SemanticsNode {
        val (title, _, action) = gateTexts()
        val nodes = composeRule.onAllNodes(hasText(action) and hasClickAction() and !hasText(title))
            .fetchSemanticsNodes()
        assertEquals("one button \"$action\"", 1, nodes.size)
        return nodes.single()
    }

    private fun node(matcher: SemanticsMatcher): SemanticsNode {
        val nodes = composeRule.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals("one ${matcher.description}", 1, nodes.size)
        return nodes.single()
    }

    private fun Rect.holds(inner: Rect): Boolean = inflate(1f).let {
        inner.left >= it.left && inner.top >= it.top && inner.right <= it.right && inner.bottom <= it.bottom
    }

    private fun PixelMap.strongestContrast(bounds: Rect, background: Float): Float {
        var strongest = 1f
        for (y in bounds.top.toInt() until min(bounds.bottom.toInt(), height)) {
            for (x in bounds.left.toInt() until min(bounds.right.toInt(), width)) {
                val ink = this[x, y].luminance()
                strongest = max(strongest, (max(ink, background) + 0.05f) / (min(ink, background) + 0.05f))
            }
        }
        return strongest
    }

    private companion object {
        const val TAG = "AppLockGateLegibility"
        const val GATE = "gate_window"
        val WIDTH = 360.dp
        val HEIGHT = 640.dp
    }
}
