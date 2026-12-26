package com.rafaelpaula.beamdocs.core.ui.components

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The neutral dialog and its text field in Redesign B (`okna-b-pola`): buttons and tile (AC1), the
 * field's states (AC2), and what is announced (AC5). Colours are literals of `docs/design.md`.
 * Synthetic text.
 */
@RunWith(AndroidJUnit4::class)
class BeamDialogInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var mode by mutableStateOf(ThemeMode.LIGHT)
    private var confirmEnabled by mutableStateOf(true)
    private var busy by mutableStateOf(false)
    private var fieldEnabled by mutableStateOf(true)
    private var error by mutableStateOf<String?>(null)
    private var asDescription by mutableStateOf(false)
    private var originalConfiguration: Configuration? = null

    private class Look(
        val mode: ThemeMode, val container: Int, val text: Int, val textSub: Int, val primary: Int,
        val primaryLabel: Int, val tile: Int, val tileIcon: Int, val disabledFill: Int, val disabledText: Int,
        val outlineStrong: Int, val focused: Int, val error: Int, val background: Int, val borderSoft: Int
    )

    // The disabled fill is on-surface at 12% over the container.
    private val looks = listOf(
        Look(ThemeMode.LIGHT, 0xFFFFFF, 0x0B1530, 0x3E4A66, 0x1D4ED8, 0x1D4ED8, 0xD6E2FF, 0x0F2B80, 0xE2E3E6, 0x8A93AD,
            0x7480A3, 0x1D4ED8, 0xB3261E, 0xF2F5FC, 0xDBE2F2),
        Look(ThemeMode.DARK, 0x1B2030, 0xE8EBF2, 0xA7AEC2, 0x3D6BF0, 0x9DB8FF, 0x1E2C57, 0xC9D6F2, 0x343847, 0x626A80,
            0x6B7489, 0x3D6BF0, 0xF2B8B5, 0x0C0F17, 0x252B3A)
    )

    @After
    fun restoreConfiguration() {
        val original = originalConfiguration ?: return
        composeRule.runOnUiThread { configure(original) }
    }

    @Test
    fun theTileAndTheButtonsReadTheBRolesInBothModes() {
        show()
        looks.forEach { look ->
            composeRule.runOnIdle { mode = look.mode }
            composeRule.waitForIdle()
            val frame = frame()
            val image = composeRule.onNode(isDialog()).captureToImage().asAndroidBitmap()
            fun at(x: Float, y: Float) =
                image.getPixel((frame.boundsInRoot.left + px(x)).toInt(), (frame.boundsInRoot.top + px(y)).toInt()) and RGB

            // A 48 dp circle at the padding (24, 26): filled at its middle left, not in its corner or beside it.
            assertNear("${look.mode} tile", look.tile, at(24f + 5f, 26f + 24f))
            assertNear("${look.mode} tile corner", look.container, at(24f + 4f, 26f + 4f))
            assertNear("${look.mode} beside the tile", look.container, at(24f + 48f + 3f, 26f + 24f))
            val glyph = pixels(image, frame.boundsInRoot.left + px(24f + 13f), frame.boundsInRoot.top + px(26f + 13f), px(22f))
            assertTrue("${look.mode} tile icon", glyph.any { near(look.tileIcon, it) })
            assertEquals("${look.mode} title under the tile", px(26f + 48f + 16f), text(TITLE).boundsInRoot.top - frame.boundsInRoot.top, 1.5f)

            assertStyle("${look.mode} Cancel", look.primaryLabel, 15.sp, cancelLabel)
            assertStyle("${look.mode} confirm", 0xFFFFFF, 15.sp, CONFIRM)
            assertNear("${look.mode} Cancel has no fill", look.container, fillOf(cancelLabel))
            assertNear("${look.mode} confirm fill", look.primary, fillOf(CONFIRM))
            assertTrue("${look.mode} confirm height", button(CONFIRM).fetchSemanticsNode().size.height >= px(52f) - 1.5f)
            assertTrue("${look.mode} Cancel height", button(cancelLabel).fetchSemanticsNode().size.height >= px(48f) - 1.5f)
            assertEquals(
                "${look.mode} confirm side padding", px(24f),
                text(CONFIRM).boundsInRoot.left - button(CONFIRM).fetchSemanticsNode().boundsInRoot.left, 1.5f
            )

            composeRule.runOnIdle { confirmEnabled = false }
            button(CONFIRM).assertIsNotEnabled()
            assertNear("${look.mode} disabled fill", look.disabledFill, fillOf(CONFIRM))
            assertStyle("${look.mode} disabled confirm", look.disabledText, 15.sp, CONFIRM)
            composeRule.runOnIdle { confirmEnabled = true }
        }
    }

    @Test
    fun aBusyConfirmKeepsItsFillAndShowsTheSpinnerBeforeItsLabel() {
        show()
        // The spinner never idles: drive the clock.
        composeRule.mainClock.autoAdvance = false
        try {
            looks.forEach { look ->
                mode = look.mode
                busy = true
                composeRule.mainClock.advanceTimeBy(FRAMES_MS)
                button(CONFIRM).assertIsNotEnabled()
                button(cancelLabel).assertIsNotEnabled()
                assertNear("${look.mode} busy fill", look.primary, fillOf(CONFIRM))
                assertStyle("${look.mode} busy confirm", 0xFFFFFF, 15.sp, CONFIRM)
                assertStyle("${look.mode} busy Cancel", look.disabledText, 15.sp, cancelLabel)
                val spinner = composeRule.onNode(hasTestTag(BEAM_DIALOG_CONFIRM_SPINNER_TAG), useUnmergedTree = true).fetchSemanticsNode()
                assertTrue("spinner before the label", spinner.boundsInRoot.right < text(CONFIRM).boundsInRoot.left)
            }
        } finally {
            busy = false
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun theFieldsFourStatesReadTheBRolesInBothModes() {
        show()
        looks.forEach { look ->
            composeRule.runOnIdle { mode = look.mode }
            assertField("${look.mode} rest", look.outlineStrong, look.container, look.textSub, border = 1.5f)

            field().performSemanticsAction(SemanticsActions.RequestFocus)
            assertField("${look.mode} focused", look.focused, look.container, look.textSub, border = 2f)

            composeRule.runOnIdle { error = ERROR }
            assertField("${look.mode} error", look.error, look.container, look.error, border = 2f)
            assertStyle("${look.mode} error text", look.error, 13.sp, ERROR)
            assertStyle("${look.mode} counter", look.error, 12.sp, COUNTER)
            assertTrue("${look.mode} the field says it is wrong", field().fetchSemanticsNode().config.contains(SemanticsProperties.Error))

            composeRule.runOnIdle {
                error = null
                fieldEnabled = false
            }
            assertField("${look.mode} disabled", look.borderSoft, look.background, look.textSub, border = 1.5f)
            assertStyle("${look.mode} idle counter", look.textSub, 12.sp, COUNTER)
            composeRule.runOnIdle { fieldEnabled = true }
        }
    }

    @Test
    fun theLabelIsAnnouncedOnceWithTheFieldAndTheTileHasNoLabel() {
        show()
        listOf(false, true).forEach { description ->
            composeRule.runOnIdle { asDescription = description }
            composeRule.waitForIdle()
            val nodes = composeRule.onAllNodes(hasAnyAncestor(isDialog())).fetchSemanticsNodes()
            val announcing = nodes.filter { it.announces(LABEL) }
            assertEquals("description=$description", 1, announcing.size)
            assertTrue("announced by the field", announcing.single().config.contains(SemanticsProperties.EditableText))
            val described = nodes.flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
            assertEquals("descriptions", if (description) listOf(LABEL) else emptyList<String>(), described)
        }
    }

    /** The header does not scroll, so at 200% text it gives its place to the body. */
    @Test
    fun theTileIsLeftOutWhenTheWindowIsTooShortForTheTextSize() {
        composeRule.runOnUiThread {
            val resources = composeRule.activity.resources
            originalConfiguration = Configuration(resources.configuration)
            configure(Configuration(resources.configuration).apply { fontScale = 2f })
        }
        show()
        assertEquals("title at the top padding", px(26f), text(TITLE).boundsInRoot.top - frame().boundsInRoot.top, 1.5f)
    }

    private fun assertField(name: String, line: Int, fill: Int, label: Int, border: Float) {
        composeRule.waitForIdle()
        val node = field().fetchSemanticsNode()
        val image = composeRule.onNode(isDialog()).captureToImage().asAndroidBitmap()
        // The box starts 6 dp under the label, which is the field's first line.
        val top = text(LABEL).boundsInRoot.bottom + px(6f)
        val left = node.boundsInRoot.left
        val middle = node.boundsInRoot.center.x.toInt()
        val column = (top.toInt() - 1..(top + px(6f)).toInt()).map { image.getPixel(middle, it) and RGB }
        assertTrue("$name outline ${column.map { "%06X".format(it) }}", column.any { near(line, it) })
        assertEquals("$name outline width", px(border), column.count { near(line, it) }.toFloat(), 1f)
        assertNear("$name fill", fill, column.last())
        assertEquals("$name box height", px(56f), text(COUNTER).boundsInRoot.top - px(6f) - top, 2f)
        // Radius 16: the box's own corner is still the dialog, and the arc has ended 17 dp in.
        val container = looks.first { it.mode == mode }.container
        assertNear("$name corner", container, image.getPixel((left + px(2f)).toInt(), (top + px(2f)).toInt()) and RGB)
        assertNear("$name after the arc", line, image.getPixel((left + px(17f)).toInt(), top.toInt() + 1) and RGB)
        assertStyle("$name label", label, 14.sp, LABEL)
    }

    private fun show() {
        composeRule.setContent {
            ScannerAppTheme(themeMode = mode) {
                BeamScreenTheme(BeamScreen.Settings) {
                    BeamDialog(
                        title = TITLE,
                        icon = BeamIcons.Lock,
                        onDismissRequest = {},
                        dismissEnabled = !busy,
                        confirm = BeamDialogAction(CONFIRM, onClick = {}, enabled = confirmEnabled, busy = busy)
                    ) {
                        BeamDialogTextField(
                            value = VALUE,
                            onValueChange = {},
                            label = LABEL,
                            enabled = fieldEnabled,
                            status = BeamDialogFieldStatus(errorText = error, counter = COUNTER),
                            input = BeamDialogFieldInput(
                                visualTransformation = if (asDescription) PasswordVisualTransformation() else VisualTransformation.None,
                                labelAsDescription = asDescription
                            )
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun configure(configuration: Configuration) {
        val resources = composeRule.activity.resources
        @Suppress("DEPRECATION")
        resources.updateConfiguration(configuration, resources.displayMetrics)
    }

    /** What a screen reader reads for this node: its description, or its text unless hidden. */
    private fun SemanticsNode.announces(label: String): Boolean =
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().contains(label) ||
            (!config.contains(SemanticsProperties.HideFromAccessibility) &&
                config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == label })

    private fun assertStyle(name: String, color: Int, size: TextUnit, text: String) {
        val results = mutableListOf<TextLayoutResult>()
        text(text).config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        val style = results.first().layoutInput.style
        val argb = android.graphics.Color.argb(style.color.alpha, style.color.red, style.color.green, style.color.blue)
        assertEquals("$name colour", "%06X".format(color), "%06X".format(argb and RGB))
        assertEquals("$name size", size, style.fontSize)
    }

    /** The button's own colour, read above its label. */
    private fun fillOf(label: String): Int {
        val image = button(label).captureToImage().asAndroidBitmap()
        return image.getPixel(image.width / 2, px(6f).toInt()) and RGB
    }

    private fun text(text: String): SemanticsNode = composeRule.onNode(
        hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult) and hasAnyAncestor(isDialog()),
        useUnmergedTree = true
    ).fetchSemanticsNode()

    private fun field(): SemanticsNodeInteraction =
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText) and hasAnyAncestor(isDialog()))

    private fun button(label: String): SemanticsNodeInteraction = composeRule.onNode(hasText(label) and hasClickAction())

    private fun frame(): SemanticsNode =
        composeRule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, TITLE)).fetchSemanticsNode()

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
        const val FRAMES_MS = 800L
        const val TITLE = "Synthetic title"
        const val LABEL = "Synthetic label"
        const val VALUE = "Synthetic value"
        const val ERROR = "Synthetic error"
        const val COUNTER = "15/50"
        const val CONFIRM = "Apply"
    }
}
