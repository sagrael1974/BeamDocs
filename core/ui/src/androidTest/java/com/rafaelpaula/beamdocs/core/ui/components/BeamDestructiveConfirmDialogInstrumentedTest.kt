package com.rafaelpaula.beamdocs.core.ui.components

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.sp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The shared destructive confirmation in Redesign B (`okna-b-usun`): its look (AC1, AC2) and what its
 * buttons, Back and a tap outside do (AC3). Colours are literals of `docs/design.md`. Synthetic text.
 */
@RunWith(AndroidJUnit4::class)
class BeamDestructiveConfirmDialogInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var mode by mutableStateOf(ThemeMode.LIGHT)
    private var shown by mutableStateOf(true)
    private var enabled by mutableStateOf(true)
    private var dismissals = 0
    private var confirmations = 0

    private class Look(
        val mode: ThemeMode, val container: Int, val text: Int, val textSub: Int,
        val error: Int, val onError: Int, val errorCont: Int, val cancelOutline: Int
    )

    private val looks = listOf(
        Look(ThemeMode.LIGHT, 0xFFFFFF, 0x0B1530, 0x3E4A66, 0xB3261E, 0xFFFFFF, 0xF9DEDC, 0xB4C0DE),
        Look(ThemeMode.DARK, 0x1B2030, 0xE8EBF2, 0xA7AEC2, 0xF2B8B5, 0x410E0B, 0x8C1D18, 0x6B7489)
    )

    @Test
    fun theFrameTheTileAndTheButtonsReadTheBRolesInBothModes() {
        show()
        looks.forEach { look ->
            composeRule.runOnIdle { mode = look.mode }
            composeRule.waitForIdle()
            val frame = composeRule.onNode(hasPaneTitle()).fetchSemanticsNode()
            val window = composeRule.onNode(isDialog()).fetchSemanticsNode()
            val image = composeRule.onNode(isDialog()).captureToImage().asAndroidBitmap()
            val left = frame.boundsInRoot.left
            val top = frame.boundsInRoot.top
            fun at(x: Float, y: Float) = image.getPixel((left + px(x)).toInt(), (top + px(y)).toInt()) and RGB

            // AC1: 24 dp from each side, radius 28 (just outside and just inside the arc), container.
            assertEquals("${look.mode} left margin", px(24f), left, 1.5f)
            assertEquals("${look.mode} right margin", px(24f), window.boundsInRoot.right - frame.boundsInRoot.right, 1.5f)
            assertNear("${look.mode} container", look.container, at(100f, 12f))
            assertNear("${look.mode} inside the 28 dp corner", look.container, at(10f, 10f))
            assertTrue("${look.mode} outside the 28 dp corner", !near(look.container, at(7f, 7f)))

            // AC2: the tile starts at the padding; its middle left is fill, its icon is somewhere inside.
            assertNear("${look.mode} tile", look.errorCont, at(24f + 6f, 26f + 26f))
            assertNear("${look.mode} beside the tile", look.container, at(24f + 52f + 3f, 26f + 26f))
            assertNear("${look.mode} tile corner", look.container, at(24f + 3f, 26f + 3f))
            val glyph = pixels(image, left + px(24f + 13f), top + px(26f + 13f), px(26f))
            assertTrue("${look.mode} trash icon", glyph.any { near(look.error, it) })

            assertEquals("${look.mode} title", look.text, style(TITLE).color)
            assertEquals("${look.mode} title size", 24.sp, style(TITLE).size)
            assertEquals("${look.mode} message", look.textSub, style(MESSAGE).color)
            assertEquals("${look.mode} Cancel label", look.text, style(cancelLabel).color)
            assertEquals("${look.mode} confirm label", look.onError, style(CONFIRM).color)

            val cancel = button(cancelLabel).captureToImage().asAndroidBitmap()
            assertNear("${look.mode} Cancel outline", look.cancelOutline, cancel.getPixel(cancel.width / 2, px(1f).toInt()) and RGB)
            assertNear("${look.mode} Cancel fill", look.container, cancel.getPixel(cancel.width / 2, px(6f).toInt()) and RGB)
            val confirm = button(CONFIRM).captureToImage().asAndroidBitmap()
            assertNear("${look.mode} confirm fill", look.error, confirm.getPixel(confirm.width / 2, px(6f).toInt()) and RGB)
            listOf(cancel, confirm).forEach { assertTrue("${look.mode} button ${it.height} px", it.height >= px(52f) - 1.5f) }
        }
    }

    @Test
    fun cancelDismissesOnceAndNeverConfirms() = dismissedOnceBy { button(cancelLabel).performClick() }

    @Test
    fun backDismissesOnceAndNeverConfirms() = dismissedOnceBy { Espresso.pressBack() }

    @Test
    fun aTapOutsideDismissesOnceAndNeverConfirms() = dismissedOnceBy { tapOutside() }

    @Test
    fun confirmFiresOnceAndADisabledConfirmDoesNothing() {
        show()
        composeRule.runOnIdle { enabled = false }
        button(CONFIRM).assertIsNotEnabled().performClick()
        composeRule.runOnIdle { assertEquals("disabled confirm", 0, confirmations) }

        composeRule.runOnIdle { enabled = true }
        button(CONFIRM).performClick()
        composeRule.runOnIdle {
            assertEquals("confirmations", 1, confirmations)
            assertEquals("dismissals", 0, dismissals)
        }
    }

    @Test
    fun cancelStaysBeforeConfirmAndTheTileHasNoLabel() {
        show()
        val cancel = button(cancelLabel).fetchSemanticsNode()
        val confirm = button(CONFIRM).fetchSemanticsNode()
        assertTrue("on screen", cancel.boundsInRoot.right < confirm.boundsInRoot.left)
        val order = composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes().map { it.id }
        assertTrue("for TalkBack", order.indexOf(cancel.id) < order.indexOf(confirm.id))
        composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    private fun dismissedOnceBy(close: () -> Unit) {
        show()
        close()
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals("dismissals", 1, dismissals)
            assertEquals("confirmations", 0, confirmations)
        }
        composeRule.onAllNodes(hasPaneTitle()).assertCountEquals(0)
    }

    private fun show() {
        composeRule.setContent {
            ScannerAppTheme(themeMode = mode) {
                BeamScreenTheme(BeamScreen.Folders) {
                    if (shown) {
                        BeamDestructiveConfirmDialog(
                            title = TITLE,
                            message = MESSAGE,
                            confirmLabel = CONFIRM,
                            onConfirm = { confirmations++ },
                            onDismiss = {
                                dismissals++
                                shown = false
                            },
                            confirmEnabled = enabled
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    /** A real touch beside the dialog, delivered to the window the way a finger's is. */
    private fun tapOutside() {
        composeRule.waitForIdle()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val down = SystemClock.uptimeMillis()
        listOf(MotionEvent.ACTION_DOWN to down, MotionEvent.ACTION_UP to down + 40).forEach { (kind, time) ->
            val event = MotionEvent.obtain(down, time, kind, px(8f), px(80f), 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            check(automation.injectInputEvent(event, true)) { "the tap was not delivered" }
            event.recycle()
        }
    }

    private class LabelStyle(val color: Int, val size: androidx.compose.ui.unit.TextUnit)

    private fun style(text: String): LabelStyle {
        val results = mutableListOf<TextLayoutResult>()
        val node = composeRule.onNode(
            hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true
        ).fetchSemanticsNode()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        val style = results.first().layoutInput.style
        val argb = android.graphics.Color.argb(style.color.alpha, style.color.red, style.color.green, style.color.blue)
        return LabelStyle(argb and RGB, style.fontSize)
    }

    private fun button(label: String): SemanticsNodeInteraction = composeRule.onNode(hasText(label) and hasClickAction())

    private fun hasPaneTitle() = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, TITLE)

    private val cancelLabel: String get() = composeRule.activity.getString(R.string.cancel)

    private fun px(dp: Float): Float = dp * composeRule.density.density

    private fun pixels(image: Bitmap, x: Float, y: Float, size: Float): List<Int> =
        (x.toInt() until (x + size).toInt()).flatMap { column ->
            (y.toInt() until (y + size).toInt()).map { row -> image.getPixel(column, row) and RGB }
        }

    private fun near(expected: Int, actual: Int): Boolean =
        listOf(16, 8, 0).all { shift -> abs((expected shr shift and 0xFF) - (actual shr shift and 0xFF)) <= 2 }

    private fun assertNear(label: String, expected: Int, actual: Int) =
        assertTrue("$label: expected ${"%06X".format(expected)}, was ${"%06X".format(actual)}", near(expected, actual))

    private companion object {
        const val RGB = 0xFFFFFF
        const val TITLE = "Synthetic title"
        const val MESSAGE = "Synthetic message of this confirmation."
        const val CONFIRM = "Remove"
    }
}
