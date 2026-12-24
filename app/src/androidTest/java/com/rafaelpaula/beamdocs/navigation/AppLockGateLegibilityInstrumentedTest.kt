package com.rafaelpaula.beamdocs.navigation

import android.util.Log
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.security.AppLockGateMode
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The lock gate on a small phone (360 x 640 dp) in Polish and German at 100 / 150 / 200 % text, in
 * both of its states (`applock-no-device-lock`, AC4): no text is cut, the button target is at least
 * 48 dp high, and title and body have at least 4.5:1 on the gate background in light and dark. In a
 * low window (a small phone on its side or a split screen, also in French) the button can always be
 * reached and pressed.
 */
@RunWith(AndroidJUnit4::class)
class AppLockGateLegibilityInstrumentedTest : AppLockGateWindowTest() {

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
        assertEquals("one navy background in light and dark: $backgrounds", 1, backgrounds.size)
        assertEquals("failures", emptyList<String>(), failures)
    }

    @Test
    fun onASmallPhoneOnItsSideTheButtonCanBeReachedAndPressed() =
        assertButtonCanBeReachedAndPressed(640.dp, 360.dp)

    @Test
    fun inALowSplitScreenTheButtonCanBeReachedAndPressed() =
        assertButtonCanBeReachedAndPressed(360.dp, 320.dp)

    @Test
    fun inANarrowSplitScreenTheButtonCanBeReachedAndPressed() =
        assertButtonCanBeReachedAndPressed(320.dp, 360.dp)

    /**
     * The button is whole at once or after a drag. The window is drawn at a density at which all of
     * it is on the screen, so the drags and the tap are real.
     */
    private fun assertButtonCanBeReachedAndPressed(windowWidth: Dp, windowHeight: Dp) {
        val screenWidth = composeRule.activity.resources.displayMetrics.widthPixels
        val dpi = (screenWidth * BASE_DPI / windowWidth.value).toInt()
        showGate(windowWidth, windowHeight, dpi)
        val failures = mutableListOf<String>()
        forEachCell(listOf("pl", "de", "fr")) { what ->
            composeRule.onNodeWithTag(GATE).performTouchInput { swipeDown(startY = height * 0.2f, endY = height * 0.85f) }
            composeRule.waitForIdle()
            val atRest = textProblems(scroll = false) + buttonProblems(dpi)

            val cutTexts = textProblems(scroll = true)
            repeat(2) {
                composeRule.onNodeWithTag(GATE).performTouchInput { swipeUp(startY = height * 0.85f, endY = height * 0.1f) }
                composeRule.waitForIdle()
            }
            val button = buttonProblems(dpi) + clickProblems()

            val verdict = when {
                button.isNotEmpty() -> "unreachable"
                atRest.isNotEmpty() -> "needs scroll"
                else -> "fits"
            }
            Log.i(TAG, "LOW ${windowWidth.value.toInt()}x${windowHeight.value.toInt()} $what: $verdict; ${contentSizes(dpi)} $button $cutTexts")
            failures += (button + cutTexts).map { "$what: $it" }
        }
        assertEquals("failures", emptyList<String>(), failures)
    }

    /** Title and body: whole in their own layout, and whole in the window (after scrolling, if [scroll]). */
    private fun textProblems(scroll: Boolean): List<String> = gateTexts().take(2).flatMap { text ->
        val scrolls = generateSequence(node(hasText(text)).parent) { it.parent }
            .any { SemanticsActions.ScrollBy in it.config }
        if (scroll && scrolls) {
            composeRule.onNode(hasText(text), useUnmergedTree = true).performScrollTo()
            composeRule.waitForIdle()
        }
        val node = node(hasText(text))
        val layout = node.textLayout()
        val name = "\"${text.take(16)}\""
        listOfNotNull(
            "$name is cut".takeIf { layout.didOverflowHeight || layout.size.height > node.size.height },
            "$name is ellipsized".takeIf { (0 until layout.lineCount).any(layout::isLineEllipsized) },
            "$name leaves the window".takeIf { !gateBounds().holds(node.unclippedBounds()) }
        )
    }

    /**
     * The button where it is now. A touch target is padded up to 48 dp even around a squeezed button,
     * so the drawn height and the label count too.
     */
    private fun buttonProblems(dpi: Int): List<String> {
        val density = dpi / BASE_DPI
        val button = buttonNode()
        val label = node(hasText(gateTexts().last()))
        val drawn = button.size.height / density
        val target = button.touchBoundsInRoot.height / density
        return listOfNotNull(
            "button drawn $drawn dp high".takeIf { drawn < 56f - 0.7f },
            "button target $target dp high".takeIf { target < 48f - 0.7f },
            "the button leaves the window".takeIf { !gateBounds().holds(button.unclippedBounds()) },
            "the button label is cut".takeIf {
                label.textLayout().didOverflowHeight || label.textLayout().size.height > label.size.height ||
                    !button.unclippedBounds().holds(label.unclippedBounds())
            }
        )
    }

    private fun clickProblems(): List<String> {
        val before = unlockClicks to setDeviceLockClicks
        val tap = runCatching {
            composeRule.onNode(hasText(gateTexts().last()) and hasClickAction()).performClick()
            composeRule.waitForIdle()
        }
        val expected = when (mode) {
            AppLockGateMode.Unlock -> before.copy(first = before.first + 1)
            AppLockGateMode.DeviceLockRequired -> before.copy(second = before.second + 1)
        }
        return listOfNotNull(
            "the tap does not reach the callback"
                .takeIf { tap.isFailure || unlockClicks to setDeviceLockClicks != expected }
        )
    }

    /** What was measured, in dp, so that a green run shows how much height was left. */
    private fun contentSizes(dpi: Int): String {
        fun Float.inDp() = "%.0f".format(Locale.ROOT, this / (dpi / BASE_DPI))
        val (title, body) = gateTexts().take(2).map { node(hasText(it)) }
        val gate = gateBounds()
        val button = buttonNode().unclippedBounds()
        return "window ${gate.width.inDp()}x${gate.height.inDp()}, " +
            "title ${title.textLayout().lineCount} lines ${title.size.height.toFloat().inDp()}, " +
            "body ${body.textLayout().lineCount} lines ${body.size.height.toFloat().inDp()}, " +
            "button ${button.height.inDp()} high, ${(gate.bottom - button.bottom).inDp()} above the bottom"
    }

    private companion object {
        const val TAG = "AppLockGateLegibility"
    }
}
