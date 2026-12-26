package com.rafaelpaula.beamdocs.documents.ui.list

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.contract.CreateFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailRenameDialog
import com.rafaelpaula.beamdocs.documents.ui.list.components.RenameFolderDialog
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * `okna-b-pola` AC4: the three dialogs that ask for a name at 360 dp and 200 % text with the
 * keyboard open, in every app language. Both buttons stand above the keyboard, every field and text can
 * be scrolled fully into view and no word is broken. The dialog window reads the activity's
 * configuration, so the test changes that. Synthetic content.
 */
@RunWith(Parameterized::class)
class NameDialogsKeyboardInstrumentedTest(private val languageTag: String) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var originalConfiguration: Configuration? = null
    private val resources get() = composeRule.activity.resources
    private val body
        get() = composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and InDialog)

    @After
    fun restoreConfiguration() {
        val original = originalConfiguration ?: return
        composeRule.runOnUiThread {
            @Suppress("DEPRECATION")
            resources.updateConfiguration(original, resources.displayMetrics)
        }
    }

    @Test
    fun renameDocument() {
        show { DetailRenameDialog(currentName = NAME, onConfirm = {}, onDismiss = {}) }
        assertReachableWithTheKeyboard(R.string.confirm, NAME)
    }

    /** The empty name adds the error text, the longest state of this dialog. */
    @Test
    fun renameDocumentWithoutAName() {
        show { DetailRenameDialog(currentName = NAME, onConfirm = {}, onDismiss = {}) }
        assertReachableWithTheKeyboard(R.string.confirm, "")
    }

    @Test
    fun renameFolder() {
        show { RenameFolderDialog(currentName = NAME, onConfirm = {}, onDismiss = {}) }
        assertReachableWithTheKeyboard(R.string.confirm, NAME)
    }

    @Test
    fun createFolder() {
        show { CreateFolderDialog(onDismiss = {}, onConfirm = {}) }
        assertReachableWithTheKeyboard(R.string.confirm, NAME)
    }

    private fun assertReachableWithTheKeyboard(confirm: Int, vararg typed: String) {
        val fields = composeRule.onAllNodes(hasSetTextAction() and InDialog)
        assertEquals("fields", typed.size, fields.fetchSemanticsNodes().size)
        typed.forEachIndexed { index, text ->
            fields[index].performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString(text)) }
        }
        typed.indices.forEach { index ->
            fields[index].performScrollTo().performClick()
            composeRule.waitUntil(KEYBOARD_TIMEOUT_MS) { keyboardTop() != null }
            composeRule.waitForIdle()
            assertBoxShown("focused field $index", fields[index])
            assertButtonsAboveTheKeyboard(confirm)
        }
        val bodyTexts = composeRule.onAllNodes(IsPlainText and hasAnyAncestor(hasScrollAction()) and InDialog, useUnmergedTree = true)
        val texts = bodyTexts.fetchSemanticsNodes().map { layoutOf(it).layoutInput.text.text }.distinct()
        assertTrue("[$languageTag] the body has texts", texts.isNotEmpty())
        texts.forEach { assertReadableByScrolling(text(it)) }
        typed.indices.forEach { assertBoxShown("field $it", fields[it].also { field -> scrollBodyTo(field) }) }
        val rest = composeRule.onAllNodes(IsPlainText and InDialog, useUnmergedTree = true)
        // The title and the button labels do not scroll.
        rest.fetchSemanticsNodes().map { layoutOf(it).layoutInput.text.text }.filterNot { it in texts }
            .also { assertEquals("[$languageTag] title and labels $it", 3, it.size) }
            .forEach { assertWhole(text(it)) }
        assertButtonsAboveTheKeyboard(confirm)
    }

    /**
     * Brings the start of [node], moved down by [hidden], to the top of the body. Not `performScrollTo`: a
     * text field has a scroll action of its own, which that would use for the field's error.
     */
    private fun scrollBodyTo(node: SemanticsNodeInteraction, hidden: Float = 0f) {
        val distance = node.fetchSemanticsNode().positionInRoot.y + hidden - body.fetchSemanticsNode().positionInRoot.y
        body.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, distance) }
        composeRule.waitForIdle()
    }

    /** Its start and then its end can be scrolled into view: one text can be taller than the body. */
    private fun assertReadableByScrolling(node: SemanticsNodeInteraction) {
        val room = body.fetchSemanticsNode().size.height.toFloat()
        val height = node.fetchSemanticsNode().size.height
        listOf(false, true).forEach { end ->
            scrollBodyTo(node, hidden = if (end) (height - room).coerceAtLeast(0f) else 0f)
            val text = node.fetchSemanticsNode()
            val edge = text.positionInRoot.y + if (end) height else 0
            val seen = text.boundsInRoot
            assertTrue(
                "[$languageTag] ${if (end) "the end" else "the start"} of '${layoutOf(text).layoutInput.text}' is cut: $edge, visible $seen",
                abs((if (end) seen.bottom else seen.top) - edge) <= SLACK_PX &&
                    seen.height >= minOf(height.toFloat(), room) - SLACK_PX &&
                    abs(seen.width - text.size.width) <= SLACK_PX
            )
        }
        assertNoBrokenWord(node)
    }

    private fun assertButtonsAboveTheKeyboard(confirm: Int) {
        val keyboard = checkNotNull(keyboardTop()) { "the keyboard closed" }
        listOf(R.string.cancel, confirm).forEach { id ->
            val button = composeRule.onNode(hasText(string(id)) and hasClickAction() and InDialog)
            assertShown(string(id), button)
            val node = button.fetchSemanticsNode()
            val bottom = node.positionOnScreen.y + node.size.height
            assertTrue("[$languageTag] '${string(id)}' ends at $bottom, keyboard at $keyboard", bottom <= keyboard + SLACK_PX)
        }
    }

    /** The keyboard's top edge on the screen, or null while it is closed. */
    private fun keyboardTop(): Int? = composeRule.runOnUiThread<Int?> {
        val decor = composeRule.activity.window.decorView
        val height = ViewCompat.getRootWindowInsets(decor)?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0
        if (height > 0) decor.height - height else null
    }

    /** The whole text is on screen, and every line ends at a space or a hyphen the text has itself. */
    private fun assertWhole(node: SemanticsNodeInteraction) {
        assertShown("'${layoutOf(node.fetchSemanticsNode()).layoutInput.text}'", node)
        assertNoBrokenWord(node)
    }

    private fun assertNoBrokenWord(node: SemanticsNodeInteraction) {
        val layout = layoutOf(node.fetchSemanticsNode())
        val text = layout.layoutInput.text.text
        (0 until layout.lineCount - 1).forEach { line ->
            val end = layout.getLineEnd(line)
            assertTrue(
                "[$languageTag] a word breaks: '${text.substring(0, end)}|${text.substring(end)}'",
                text[end - 1].isWhitespace() || text[end - 1] == '-'
            )
        }
    }

    /**
     * The box is what stands between the label and the error or counter. Together the three can be taller
     * than the body (Spanish, empty name), so the texts are checked one by one in [assertReadableByScrolling].
     */
    private fun assertBoxShown(what: String, interaction: SemanticsNodeInteraction) {
        composeRule.waitForIdle()
        val field = interaction.fetchSemanticsNode()
        val texts = composeRule.onAllNodes(IsPlainText and InDialog, useUnmergedTree = true).fetchSemanticsNodes()
            .filter { text -> generateSequence(text) { it.parent }.any { it.id == field.id } }
            .sortedBy { it.positionInRoot.y }
        val top = texts.first().let { it.positionInRoot.y + it.size.height }
        val bottom = texts.getOrNull(1)?.positionInRoot?.y ?: (field.positionInRoot.y + field.size.height)
        val visible = field.boundsInRoot
        assertTrue("[$languageTag] $what has a box", bottom - top >= MIN_BOX_DP * resources.displayMetrics.density)
        assertTrue(
            "[$languageTag] the box of $what is cut: $top..$bottom, visible $visible",
            top >= visible.top - SLACK_PX && bottom <= visible.bottom + SLACK_PX
        )
    }

    /** `boundsInRoot` is clipped by the scrolling body and the window, the node's own size is not. */
    private fun assertShown(what: String, interaction: SemanticsNodeInteraction) {
        composeRule.waitForIdle()
        val node = interaction.fetchSemanticsNode()
        val visible = node.boundsInRoot
        assertTrue(
            "[$languageTag] $what is cut: size ${node.size}, visible $visible",
            abs(visible.height - node.size.height) <= SLACK_PX && abs(visible.width - node.size.width) <= SLACK_PX
        )
    }

    private fun show(content: @Composable () -> Unit) {
        composeRule.runOnUiThread {
            // As in the app, whose activity reads the keyboard's height from its insets.
            composeRule.activity.enableEdgeToEdge()
            originalConfiguration = Configuration(resources.configuration)
            val narrow = Configuration(resources.configuration).apply {
                fontScale = 2f
                densityDpi = (resources.displayMetrics.widthPixels * BASELINE_DPI / WIDTH_DP).roundToInt()
                screenWidthDp = WIDTH_DP
                setLocale(Locale.forLanguageTag(languageTag))
            }
            @Suppress("DEPRECATION")
            resources.updateConfiguration(narrow, resources.displayMetrics)
        }
        composeRule.setContent { ScannerAppTheme { BeamScreenTheme(BeamScreen.Folders) { content() } } }
        composeRule.waitForIdle()
        val window = composeRule.onNode(isDialog()).fetchSemanticsNode()
        assertEquals("window width in dp", WIDTH_DP.toFloat(), window.size.width / resources.displayMetrics.density, 1f)
        val scale = layoutOf(text(string(R.string.cancel)).fetchSemanticsNode()).layoutInput.density.fontScale
        assertEquals("font scale", 2f, scale, 0.01f)
    }

    private fun text(text: String): SemanticsNodeInteraction =
        composeRule.onNode(hasText(text) and IsPlainText and InDialog, useUnmergedTree = true)

    private fun layoutOf(node: SemanticsNode): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.first()
    }

    private fun string(id: Int): String = resources.getString(id)

    companion object {
        private const val WIDTH_DP = 360
        private const val BASELINE_DPI = 160f
        private const val SLACK_PX = 1f
        private const val MIN_BOX_DP = 56
        private const val KEYBOARD_TIMEOUT_MS = 15_000L
        private val IsPlainText = SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult) and
            SemanticsMatcher.keyNotDefined(SemanticsProperties.EditableText)
        private const val NAME = "Synthetic name"
        private val InDialog = hasAnyAncestor(isDialog())

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun languages(): List<String> = listOf("en", "de", "pl", "fr", "es", "it", "nl", "pt")
    }
}
