package com.rafaelpaula.beamdocs.settings.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.toSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The look of the signature card (`opcje-b-subpages`, P3-AC3) on the real screen: where the buttons
 * stand, that no label or description is cut, and the danger colours on pixels. What the screen does
 * is [SignatureSettingsBehaviourPinInstrumentedTest]; the source sheet is
 * [SignatureSourceSheetLookInstrumentedTest].
 *
 * Every case states the arrangement it expects, and the same arrangement must follow from the widths
 * the shown texts measure and the board's paddings, written out here: never from the production rule.
 */
@RunWith(AndroidJUnit4::class)
class SignatureScreenLookInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = SettingsBScene(composeRule)
    private val density get() = composeRule.density.density
    private var danger = 0

    @Test fun savedPolishAt360() = saved("pl", 360, 1f to true, 1.5f to false, 2f to false)
    @Test fun savedGermanAt360() = saved("de", 360, 1f to false, 1.5f to false, 2f to false)
    @Test fun savedPolishAt411() = saved("pl", 411, 1f to true)

    @Test fun savedGermanAt411() = saved("de", 411, 0.85f to true, 1f to true, 1.15f to false)

    private fun saved(locale: String, widthDp: Int, vararg cases: Pair<Float, Boolean>) {
        scene.localeTag = locale
        scene.widthDp = widthDp
        scene.show { scene.Signature(SIGNATURE) }
        cases.forEach { (scale, sideBySide) ->
            scene.update { scene.fontScale = scale }
            val label = "saved $locale $widthDp dp x$scale"
            preview().performScrollTo().assertIsDisplayed()
            listOf(R.string.settings_signature_saved_local, R.string.premium_status_saved_locally).forEach {
                composeRule.onNode(hasText(scene.string(it))).performScrollTo().assertIsDisplayed()
                assertNull("$label status cut", textNode(it).textCut())
            }
            BUTTONS.forEach { button(it).performScrollTo().assertIsDisplayed() }

            val card = preview().fetchSemanticsNode().unclipped() // as wide as the card's content
            assertEquals("$label card content is centred", widthDp * density, card.left + card.right, 2f)
            val (replace, delete) = BUTTONS.map { button(it).fetchSemanticsNode().unclipped() }
            val widths = BUTTONS.map { singleLine(textNode(it)) + (22 + 20 + 8 + 22) * density }
            val slack = card.width - widths.sum() - 10 * density
            Log.i(TAG, "$label replace ${replace.dp()} delete ${delete.dp()} card ${card.dp()} slack ${slack / density} dp")
            assertRuleAgrees(label, sideBySide, slack)
            if (sideBySide) {
                assertEquals("$label one row", replace.top, delete.top, 1f)
                assertEquals("$label gap", 10 * density, delete.left - replace.right, 1.5f)
                BUTTONS.forEach { assertEquals("$label one line", 1, textNode(it).textLayout().lineCount) }
            } else {
                assertEquals("$label gap", 10 * density, delete.top - replace.bottom, 1.5f)
                listOf(replace, delete).forEach { assertEquals("$label full width", card.width, it.width, 1f) }
            }

            val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
            val fill = image.rgbAt(card.left - 4 * density, replace.center.y)
            assertNotEquals("$label the card is not the page", image.rgbAt(2f, replace.center.y), fill)
            val check = checkWidth(image)
            Log.i(TAG, "$label check ${check / density} dp")
            assertTrue("$label check ${check / density} dp drawn at 24 dp", check / density in 13f..16f)
            BUTTONS.zip(listOf(replace, delete)).forEach { (id, box) ->
                assertButton("$label ${name(id)}", id)
                assertTrue("$label ${name(id)} $box inside the card $card", box.left >= card.left - 1f && box.right <= card.right + 1f)
                assertEquals("$label card under ${name(id)}", fill, image.rgbAt(box.center.x, box.bottom + 5 * density))
            }
        }
    }

    @Test fun emptyPolishAt360() = empty("pl", 360, 1f to true, 1.5f to false, 2f to false)
    @Test fun emptyGermanAt360() = empty("de", 360, 1f to false, 1.5f to false, 2f to false)
    @Test fun emptyPolishAt411() = empty("pl", 411, 1f to true, 1.5f to false, 2f to false)
    @Test fun emptyGermanAt411() = empty("de", 411, 1f to true, 1.5f to false, 2f to false)

    private fun empty(locale: String, widthDp: Int, vararg cases: Pair<Float, Boolean>) {
        scene.localeTag = locale
        scene.widthDp = widthDp
        scene.show { scene.Signature() }
        cases.forEach { (scale, expected) ->
            scene.update { scene.fontScale = scale }
            val label = "empty $locale $widthDp dp x$scale"
            composeRule.onNode(hasText(scene.string(DESCRIPTION))).performScrollTo().assertIsDisplayed()
            button(ADD).performScrollTo().assertIsDisplayed()
            val node = textNode(DESCRIPTION)
            val layout = node.textLayout()
            assertEquals("$label laid out at the scale", scale, layout.layoutInput.density.fontScale)
            assertNull("$label description cut", node.textCut())
            assertTrue("$label description ${layout.size} inside its node ${node.size}", layout.size.height <= node.size.height)

            val text = node.unclipped()
            val add = button(ADD).fetchSemanticsNode().unclipped()
            val start = text.left - (44 + 14) * density // the icon disc and the gap: the content's edge
            val end = widthDp * density - start
            val beside = add.top < text.bottom && add.left >= text.right
            val textWidth = end - start - (44 + 14 + 14 + 22 + 22) * density - singleLine(textNode(ADD))
            val lines = linesAt(node, textWidth)
            Log.i(TAG, "$label beside $beside add ${add.dp()} text ${text.dp()} ${layout.lineCount} lines, would be $lines beside; widest word ${widestWord(node) / density} of ${textWidth / density} dp")
            assertEquals("$label beside", expected, beside)
            assertEquals("$label beside while two lines of whole words", lines <= 2 && widestWord(node) <= textWidth, beside)
            assertEquals("$label button ends at the card's content", end, add.right, 2f)
            if (beside) {
                assertEquals("$label centred on the row", text.center.y, add.center.y, 2f)
                assertTrue("$label at most two lines", layout.lineCount <= 2)
            } else {
                assertEquals("$label under at full width", start, add.left, 2f)
                assertTrue("$label under the text", add.top >= text.bottom)
            }
            assertButton("$label add", ADD)
        }
    }

    /** "Usuń podpis": the label and the outline are the danger role and readable on the card, on pixels. */
    @Test
    fun deleteReadsTheDangerRoleInLightAndDark() {
        scene.localeTag = "pl"
        scene.show {
            danger = BeamColors.current.danger.toArgb() and 0xFFFFFF
            scene.Signature(SIGNATURE)
        }
        val roles = listOf(ThemeMode.LIGHT, ThemeMode.DARK).map { mode ->
            scene.update { scene.mode = mode }
            val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
            val box = button(DELETE).fetchSemanticsNode().unclipped()
            val card = image.rgbAt(box.left - 5 * density, box.center.y)
            assertNotEquals("$mode the card is not the page", image.rgbAt(2f, box.center.y), card)
            val border = (0..3).map { image.rgbAt(box.left + it, box.center.y) }.minBy { distance(it, danger) }
            val text = textNode(DELETE).unclipped()
            val label = (text.top.toInt() until text.bottom.toInt()).flatMap { y ->
                (text.left.toInt() until text.right.toInt()).map { x -> image.rgbAt(x.toFloat(), y.toFloat()) }
            }.minBy { distance(it, danger) }
            Log.i(TAG, "danger $mode ${danger.hex()} border ${border.hex()} ${"%.2f".format(ratio(border, card))} label ${label.hex()} ${"%.2f".format(ratio(label, card))} on ${card.hex()}")
            assertTrue("$mode border ${border.hex()} is danger ${danger.hex()}", distance(border, danger) <= NEAR)
            assertTrue("$mode label ${label.hex()} is danger ${danger.hex()}", distance(label, danger) <= NEAR)
            assertTrue("$mode border below 3:1", ratio(border, card) >= 3.0)
            assertTrue("$mode label below 4.5:1", ratio(label, card) >= 4.5)
            danger
        }
        assertNotEquals("each mode has its own danger", roles[0], roles[1])
    }

    /** The check's drawn width at the middle of its 40 dp disc: 13 of its 24 units and the stroke, so 12.4 dp at 20 dp. */
    private fun checkWidth(image: Bitmap): Int {
        val status = textNode(R.string.settings_signature_saved_local).unclipped()
        val under = textNode(R.string.premium_status_saved_locally).unclipped()
        val x = status.left - (12 + 20) * density
        val y = (status.top + under.bottom) / 2
        val disc = image.rgbAt(x, y - 16 * density)
        val reach = (12 * density).toInt()
        val marked = (-reach..reach).filter { dx -> (-reach..reach).any { dy -> distance(image.rgbAt(x + dx, y + dy), disc) > 60 } }
        return marked.last() - marked.first() + 1
    }

    private fun assertButton(label: String, id: Int) {
        val node = button(id).performScrollTo().fetchSemanticsNode()
        val minimum = 48 * density - 0.5f
        assertTrue("$label touch ${node.touchBoundsInRoot}", node.touchBoundsInRoot.height >= minimum && node.touchBoundsInRoot.width >= minimum)
        assertTrue("$label laid out ${node.size}", node.size.height >= minimum)
        val text = textNode(id)
        assertNull("$label cut", text.textCut())
        val box = node.unclipped()
        val inner = text.unclipped()
        assertTrue("$label text $inner inside $box", inner.left >= box.left && inner.right <= box.right && inner.top >= box.top && inner.bottom <= box.bottom)
    }

    /** The slack must decide clearly: production keeps one dp a button for pixel rounding. */
    private fun assertRuleAgrees(label: String, sideBySide: Boolean, slack: Float) {
        assertTrue("$label is no clear case: $slack px", slack < 0f || slack > 2 * density + 1f)
        assertEquals("$label side by side while both labels fit (slack $slack px)", slack > 0f, sideBySide)
    }

    private fun singleLine(node: SemanticsNode): Float = measured(node, node.textValue(), Constraints()).size.width.toFloat()

    private fun widestWord(node: SemanticsNode): Float =
        node.textValue().split(' ').maxOf { measured(node, it, Constraints()).size.width }.toFloat()

    private fun linesAt(node: SemanticsNode, width: Float): Int =
        measured(node, node.textValue(), Constraints(maxWidth = width.toInt().coerceAtLeast(1))).lineCount

    /** [text] measured in the style, font and density this node was laid out with. */
    private fun measured(node: SemanticsNode, text: String, constraints: Constraints) = node.textLayout().layoutInput.let {
        TextMeasurer(it.fontFamilyResolver, it.density, it.layoutDirection).measure(text, it.style, constraints = constraints)
    }

    private fun preview() = composeRule.onNode(hasContentDescription(scene.string(R.string.cd_signature_preview)) and hasClickAction())
    private fun button(id: Int) = composeRule.onNode(hasText(scene.string(id)) and hasClickAction())
    private fun textNode(id: Int): SemanticsNode =
        composeRule.onNode(hasText(scene.string(id)) and HasTextLayout, useUnmergedTree = true).fetchSemanticsNode()

    private fun name(id: Int) = composeRule.activity.resources.getResourceEntryName(id)
    private fun SemanticsNode.unclipped() = Rect(positionInRoot, size.toSize())
    private fun Rect.dp() = "[%.1f,%.1f %.1fx%.1f]".format(left / density, top / density, width / density, height / density)
    private fun distance(a: Int, b: Int) = listOf(16, 8, 0).maxOf { abs(((a shr it) and 0xFF) - ((b shr it) and 0xFF)) }
    private fun Int.hex() = "%06X".format(this)

    private companion object {
        const val TAG = "SubpageB"
        const val NEAR = 3
        val ADD = R.string.settings_add_signature
        val DELETE = R.string.settings_delete_signature
        val DESCRIPTION = R.string.settings_my_signature_desc
        val BUTTONS = listOf(R.string.settings_replace_signature, DELETE)

        /** A signature drawn here, never a file. */
        val SIGNATURE: Bitmap = Bitmap.createBitmap(300, 100, Bitmap.Config.ARGB_8888).also { bitmap ->
            val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; strokeWidth = 6f }
            Canvas(bitmap).drawLine(20f, 70f, 280f, 30f, ink)
        }
    }
}
