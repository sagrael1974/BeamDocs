package com.rafaelpaula.beamdocs.navigation

import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.security.AppLockGateMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamLockGate
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The navy look of the lock gate (Options in B, C1, AC1): the real gate under its own theme in a
 * 360 x 640 dp window, light and dark, Polish and German at 100 / 150 / 200 % text, in both of its
 * states. Colours and contrast are read from drawn pixels, positions are never clipped by the
 * window, and what does not fit has to come into view under a real drag. In every language of the
 * app title, body and button label keep their words whole on narrow phones and at larger text.
 */
@RunWith(AndroidJUnit4::class)
class AppLockGateLookInstrumentedTest : AppLockGateWindowTest() {

    @Test
    fun onlyTheTitleIsAHeadingAndTheGateKeepsItsThreeTexts() {
        showGate()
        forEachCell(scales = listOf(1f)) {
            val texts = composeRule.onAllNodes(
                SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true
            ).fetchSemanticsNodes()
            assertEquals(gateTexts(), texts.flatMap { node -> node.config[SemanticsProperties.Text].map { it.text } })
            val heading = node(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
            assertEquals(texts.first().id, heading.id)
            assertEquals(2, composeRule.onAllNodes(hasClickAction(), useUnmergedTree = true).fetchSemanticsNodes().size)
        }
    }

    @Test
    fun theSealFirstAppearsAt48DpOfFreeHeight() {
        showGate(dpi = 320)
        forEachCell(listOf("pl"), listOf(1f)) {
            composeRule.runOnIdle { heightOverride = null }
            composeRule.waitForIdle()
            val title = gateTexts().first()
            val fixed = HEIGHT - (node(hasText(title)).unclippedBounds().top / 2f - 64f).dp
            for (free in listOf(47, 48)) {
                composeRule.runOnIdle { heightOverride = fixed + free.dp }
                composeRule.waitForIdle()
                val pixels = capture()
                val x = pixels.width / 2
                val ink = (64 until 64 + free * 2).any { y ->
                    (x - free until x + free).any { col -> pixels[col, y] != pixels[2, 2] }
                }
                assertEquals("$mode at $free dp", free >= 48, ink)
            }
        }
    }

    @Test
    fun measureDutchSetupAtRest() {
        showGate()
        forEachCell(listOf("nl"), listOf(2f)) {
            if (mode == AppLockGateMode.DeviceLockRequired) {
                val button = buttonNode().unclippedBounds()
                Log.i(TAG, "NL 360x640 200% button=${button.top.inDp()}..${button.bottom.inDp()} dp, " +
                    "whole=${gateBounds().holds(button)}")
            }
        }
    }


    private val failures = mutableListOf<String>()

    @Test
    fun theGateIsTheSameNavyInLightAndDarkAndEverythingStandsOutOnIt() {
        showGate()
        val backgrounds = mutableSetOf<Color>()
        forEachThemeAndCell { what ->
            dragToTop()
            val top = capture()
            val background = top[2, 2]
            backgrounds += background
            listOf(top[top.width - 3, 2], top[2, top.height - 3], top[top.width - 3, top.height - 3])
                .forEach { expect(what, "a corner", background, it) }
            expect(what, "the background", expectedColors.lockGateBackground, background)

            val (title, body) = gateTexts().take(2).map { node(hasText(it)).unclippedBounds() }
            val contrasts = mutableListOf(
                Contrast("title", top.strongestContrast(title, background.luminance()), 4.5f),
                Contrast("body", top.strongestContrast(body, background.luminance()), 4.5f)
            )
            if (what.contains("x1.0")) {
                val icon = Rect(Offset(gateBounds().center.x, title.top / 2), 32.dp.toPx())
                if (!top.holdsColor(icon, expectedColors.lockGateIcon)) failures += "$what: missing lock"
                contrasts += Contrast("lock", top.strongestContrast(icon, background.luminance()), 3f)
            }

            dragToButton()
            val bottom = capture()
            val buttonFill = bottom.at(buttonNode().unclippedBounds().let { Offset(it.center.x, it.top + 3.dp.toPx()) })
            expect(what, "the button", expectedColors.lockGateButtonContainer, buttonFill)
            contrasts += Contrast("label", bottom.strongestContrast(labelBounds(), buttonFill.luminance()), 4.5f)

            Log.i(TAG, "$what: background ${background.hex()}, ${contrasts.joinToString()}")
            contrasts.filter { it.measured < it.needed }.forEach { failures += "$what: $it" }
        }
        assertEquals("one background in light and dark", 1, backgrounds.size)
        assertEquals("failures", emptyList<String>(), failures)
    }

    @Test
    fun nothingIsCutAndTheWholeButtonCanBeReachedAndPressed() {
        showGate()
        forEachThemeAndCell { what ->
            dragToTop()
            val side = (if (what.contains("x1.0")) BeamLockGate.sidePadding else BeamLockGate.sidePaddingCompact).toPx()
            val column = gateBounds().let { Rect(it.left + side, it.top, it.right - side, it.bottom) }
            val texts = gateTexts()
            texts.forEach { text ->
                val node = node(hasText(text))
                val layout = node.textLayout()
                val name = "\"${text.take(16)}\""
                if (layout.didOverflowHeight || layout.size.height > node.size.height) failures += "$what: $name is cut"
                if ((0 until layout.lineCount).any(layout::isLineEllipsized)) failures += "$what: $name is ellipsized"
                val bounds = node.unclippedBounds()
                if (bounds.left < column.left - 1f || bounds.right > column.right + 1f) {
                    failures += "$what: $name leaves the column"
                }
            }
            texts.take(2).forEach {
                val bounds = node(hasText(it)).unclippedBounds()
                val layout = node(hasText(it)).textLayout()
                if ((0 until layout.lineCount).any { line ->
                        abs(bounds.left + layout.getLineLeft(line) - column.left) > 1f
                    }
                ) failures += "$what: text is not start aligned"
            }
            val title = node(hasText(texts.first()))
            title.brokenWords(texts.first()).forEach { failures += "$what: the title breaks inside \"$it\"" }
            texts.take(2).forEach {
                if (!viewport().holds(node(hasText(it)).unclippedBounds())) {
                    failures += "$what: \"${it.take(16)}\" leaves the window"
                }
            }

            val atRest = viewport().holds(buttonNode().unclippedBounds())
            dragToButton()
            val button = buttonNode()
            val drawn = button.unclippedBounds()
            if (abs(drawn.left - column.left) > 1f || abs(drawn.right - column.right) > 1f) {
                failures += "$what: the button does not span the text column"
            }
            if (what.contains("x1.0") && (!atRest || gateBounds().bottom - drawn.bottom > 40.dp.toPx())) {
                failures += "$what: the action is not near the bottom at rest"
            }
            val touch = button.touchBoundsInRoot
            Log.i(
                TAG,
                "$what: ${if (atRest) "fits" else "needs scroll"}, title ${title.textLayout().lineCount} lines at " +
                    "${title.textLayout().layoutInput.style.fontSize}, button ${drawn.width.inDp()} x " +
                    "${drawn.height.inDp()} dp, touch ${touch.width.inDp()} x ${touch.height.inDp()} dp, " +
                    "${(gateBounds().bottom - drawn.bottom).inDp()} dp above the bottom"
            )
            if (!viewport().holds(drawn)) failures += "$what: the button does not come whole into the window"
            if (!drawn.holds(labelBounds())) failures += "$what: the label leaves its button"
            if (drawn.height < 56.dp.toPx() - 1f) failures += "$what: the button is ${drawn.height.inDp()} dp high"
            if (touch.height < 48.dp.toPx() - 1f || touch.width < 48.dp.toPx() - 1f) {
                failures += "$what: touch target ${touch.width.inDp()} x ${touch.height.inDp()} dp"
            }
            if (!tapReachesItsCallback()) failures += "$what: the tap does not reach the callback"
        }
        assertEquals("failures", emptyList<String>(), failures)
    }

    @Test
    fun onAWidePhoneEveryLanguageKeepsItsWordsWhole() = assertWholeWords(412.dp, listOf(1f))

    @Test
    fun onA360DpPhoneEveryLanguageKeepsItsWordsWhole() =
        assertWholeWords(360.dp, listOf(1f, 1.15f, 1.25f, 1.3f, 1.5f, 1.8f, 2f))

    @Test
    fun onA320DpPhoneEveryLanguageKeepsItsWordsWhole() = assertWholeWords(320.dp, listOf(1f, 1.3f, 1.5f))

    /** The one body word that needs the body's second role. */
    @Test
    fun theLongDutchBodyStepsDownAndKeepsItsWordsWhole() {
        showGate(320.dp)
        forEachCell(listOf("nl"), listOf(2f)) { cell ->
            val text = gateTexts()[1]
            val body = node(hasText(text))
            body.brokenWords(text).forEach { failures += "320 dp $cell: a line breaks inside \"$it\"" }
            expect("320 dp $cell", "the body", sizes(expectedType.bodyMedium), sizes(body.textLayout().layoutInput.style))
        }
        assertEquals("failures", emptyList<String>(), failures)
    }

    /** Whole words; body and label step down through their roles, and only when a word needs it. */
    private fun assertWholeWords(width: Dp, scales: List<Float>) {
        showGate(width)
        forEachCell(appLanguages(), scales) { cell ->
            val what = "${width.value.toInt()} dp $cell"
            val texts = gateTexts()
            texts.forEach { text ->
                node(hasText(text)).brokenWords(text).forEach { failures += "$what: a line breaks inside \"$it\"" }
            }
            val (body, label) = texts.drop(1).map { node(hasText(it)).textLayout().layoutInput }
            val bodyRoles = expectedType.run { listOf(bodyLarge, bodyMedium) }.map(::sizes)
            val labelRoles = expectedType.run { listOf(titleMedium, labelLarge, labelMedium) }.map(::sizes)
            if (sizes(body.style) !in bodyRoles) failures += "$what: the body is ${sizes(body.style)}, not one of $bodyRoles"
            if (sizes(label.style) !in labelRoles) failures += "$what: the label is ${sizes(label.style)}, not one of $labelRoles"
            expect(what, "the label's weight", expectedType.titleMedium.fontWeight, label.style.fontWeight)
            if (cell.contains("x1.0") && width >= 360.dp) {
                expect(what, "the body", bodyRoles.first(), sizes(body.style))
                expect(what, "the label", labelRoles.first(), sizes(label.style))
            }
            Log.i(
                TAG,
                "$what: body ${sizes(body.style)} in ${body.constraints.maxWidth.toFloat().inDp()} dp, " +
                    "label ${sizes(label.style)} in ${label.constraints.maxWidth.toFloat().inDp()} dp"
            )
        }
        assertEquals("failures", emptyList<String>(), failures)
    }

    private fun sizes(style: TextStyle) = style.fontSize to style.lineHeight

    @Test
    fun theTitleIsSetInTheBricolageTitleRoles() {
        showGate()
        forEachThemeAndCell { what ->
            val style = node(hasText(gateTexts().first())).textLayout().layoutInput.style
            val role = expectedType.run {
                listOf(displayMedium, displaySmall, headlineLarge, headlineMedium, headlineSmall, titleLarge)
            }.firstOrNull { it.fontSize == style.fontSize && it.lineHeight == style.lineHeight }
            Log.i(TAG, "$what: title ${style.fontSize} / ${style.lineHeight}, ${style.fontWeight}")
            // Bricolage sets the optical size on each role's own font family.
            expect(what, "the title's family", role?.fontFamily, style.fontFamily)
            expect(what, "the title's weight", role?.fontWeight, style.fontWeight)
            if (what.contains("x1.0")) {
                expect(what, "the title", listOf(34.sp, 40.sp, FontWeight(800)), style.run { listOf(fontSize, lineHeight, fontWeight) })
            }
        }
        assertNotEquals("the title family is not the body's", expectedType.bodyLarge.fontFamily, expectedType.displayMedium.fontFamily)
        assertEquals("failures", emptyList<String>(), failures)
    }

    /** The contrast of a disabled label is logged, not required; that it looks disabled is. */
    @Test
    fun whileThePromptIsPendingUnlockIsDisabledAndLooksIt() {
        showGate()
        forEachThemeAndCell { what ->
            if (mode != AppLockGateMode.Unlock) return@forEachThemeAndCell
            val button = composeRule.onNode(hasText(gateTexts().last()) and hasClickAction())
            val (enabled, disabled) = listOf(false, true).map { pending ->
                composeRule.runOnIdle { promptPending = pending }
                if (pending) button.assertIsNotEnabled() else button.assertIsEnabled()
                dragToButton()
                val pixels = capture()
                val fill = pixels.at(buttonNode().unclippedBounds().let { Offset(it.center.x, it.top + 3.dp.toPx()) })
                val onGate = contrast(fill.luminance(), pixels[2, 2].luminance())
                fill to "fill ${fill.hex()}, ${onGate.ratio()} on the gate, label " +
                    pixels.strongestContrast(labelBounds(), fill.luminance()).ratio()
            }
            Log.i(TAG, "$what: enabled ${enabled.second}; disabled ${disabled.second}")
            if (enabled.first == disabled.first) failures += "$what: the disabled button has the enabled fill"
            composeRule.runOnIdle { promptPending = false }
        }
        assertEquals("failures", emptyList<String>(), failures)
    }

    private fun forEachThemeAndCell(check: (String) -> Unit) =
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { drawn ->
            composeRule.runOnIdle { theme = drawn }
            forEachCell { check("$drawn $it") }
        }

    /** Require at least 24 dp clearance from both edges when content is brought into view. */
    private fun viewport(): Rect = gateBounds().let {
        Rect(it.left, it.top + 24.dp.toPx(), it.right, it.bottom - 24.dp.toPx())
    }

    /** Drags only when the part is not whole in the window, so a gate that fits is left alone. */
    private fun dragToTop() {
        if (node(hasText(gateTexts().first())).unclippedBounds().top >= viewport().top - 1f) return
        composeRule.onNodeWithTag(GATE).performTouchInput { swipeDown(startY = height * 0.2f, endY = height * 0.85f) }
        composeRule.waitForIdle()
    }

    private fun dragToButton() {
        if (viewport().holds(buttonNode().unclippedBounds())) return
        composeRule.onNodeWithTag(GATE).performTouchInput { swipeUp(startY = height * 0.85f, endY = height * 0.1f) }
        composeRule.waitForIdle()
    }

    private fun tapReachesItsCallback(): Boolean {
        val before = unlockClicks to setDeviceLockClicks
        composeRule.onNode(hasText(gateTexts().last()) and hasClickAction()).performClick()
        composeRule.waitForIdle()
        val expected = when (mode) {
            AppLockGateMode.Unlock -> before.copy(first = before.first + 1)
            AppLockGateMode.DeviceLockRequired -> before.copy(second = before.second + 1)
        }
        return unlockClicks to setDeviceLockClicks == expected
    }

    private fun labelBounds(): Rect = node(hasText(gateTexts().last())).unclippedBounds()

    private fun capture(): PixelMap = composeRule.onNodeWithTag(GATE).captureToImage().toPixelMap()

    private fun PixelMap.holdsColor(area: Rect, color: Color): Boolean =
        (area.top.toInt() until area.bottom.toInt()).any { y ->
            (area.left.toInt() until area.right.toInt()).any { x -> this[x, y] == color }
        }

    private fun PixelMap.at(point: Offset): Color = this[point.x.toInt(), point.y.toInt()]

    private fun expect(what: String, part: String, expected: Any?, actual: Any?) {
        if (expected != actual) failures += "$what: $part is $actual, not $expected"
    }

    private fun Color.hex(): String = "%08X".format(Locale.ROOT, value.shr(32).toInt())

    private fun Float.inDp(): Int = Math.round(this / composeRule.density.density)

    private fun Dp.toPx(): Float = value * composeRule.density.density

    private data class Contrast(val part: String, val measured: Float, val needed: Float) {
        override fun toString() = "$part ${"%.2f".format(Locale.ROOT, measured)}:1"
    }

    private fun Float.ratio(): String = "%.2f:1".format(Locale.ROOT, this)

    private companion object {
        const val TAG = "AppLockGateLook"
    }
}
