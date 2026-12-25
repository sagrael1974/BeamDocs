package com.rafaelpaula.beamdocs.documents.ui.list

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDestructiveConfirmDialog
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.list.components.DeleteConfirmDialog
import com.rafaelpaula.beamdocs.documents.ui.list.components.DeleteFolderConfirmDialog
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
 * `okna-b-usun` AC4: at 360 dp and 200 % text, in every app language, the delete confirmations with
 * the longest texts keep their title, their whole message (scrolled when needed) and both buttons
 * readable, and no word is broken. The dialog window reads the activity's configuration, so the test
 * changes that and not only the composition. Synthetic folder name.
 */
@RunWith(Parameterized::class)
class DestructiveDialogsLargeTextInstrumentedTest(private val languageTag: String) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var originalConfiguration: Configuration? = null
    private val resources get() = composeRule.activity.resources

    @After
    fun restoreConfiguration() {
        val original = originalConfiguration ?: return
        composeRule.runOnUiThread {
            @Suppress("DEPRECATION")
            resources.updateConfiguration(original, resources.displayMetrics)
        }
    }

    /** The question of Detail (`DocumentDetailOverlays`). */
    @Test
    fun deleteDocumentStaysReadable() {
        show {
            BeamDestructiveConfirmDialog(
                title = stringResource(R.string.delete_confirm_title),
                message = stringResource(R.string.delete_confirm_message),
                confirmLabel = stringResource(R.string.delete),
                onConfirm = {},
                onDismiss = {}
            )
        }
        assertReadable(
            title = string(R.string.delete_confirm_title),
            body = listOf(string(R.string.delete_confirm_message)),
            confirm = string(R.string.delete)
        )
    }

    @Test
    fun deleteDocumentsFromTheListStaysReadable() {
        show { DeleteConfirmDialog(count = COUNT, onConfirm = {}, onDismiss = {}) }
        assertReadable(
            title = resources.getQuantityString(R.plurals.delete_documents_confirm_title, COUNT, COUNT),
            body = emptyList(),
            confirm = null
        )
    }

    @Test
    fun deleteFolderWithKeptDocumentsStaysReadable() {
        show { DeleteFolderConfirmDialog(folderName = FOLDER_NAME, documentCount = COUNT, onConfirm = {}, onDismiss = {}) }
        assertReadable(
            title = string(R.string.delete_folder_title),
            body = listOf(
                "${string(R.string.delete_folder_confirm_prefix)} '$FOLDER_NAME' ${string(R.string.delete_folder_confirm_suffix)}",
                resources.getQuantityString(R.plurals.documents_kept_explanation_count, COUNT, COUNT)
            ),
            confirm = string(R.string.delete_folder_action)
        )
    }

    private fun assertReadable(title: String, body: List<String>, confirm: String?) {
        assertWhole("title", text(title))
        // Every text of the scrolling body, whichever the dialog shows; [body] must be among them.
        val shown = composeRule.onAllNodes(HasTextLayout and hasAnyAncestor(hasScrollAction()) and InDialog, useUnmergedTree = true)
        val texts = shown.fetchSemanticsNodes().map { textOf(it) }
        assertTrue("[$languageTag] body $texts", texts.isNotEmpty() && texts.containsAll(body))
        texts.forEach { assertWhole("body", text(it).performScrollTo()) }

        val buttons = composeRule.onAllNodes(hasClickAction() and InDialog).fetchSemanticsNodes()
        assertEquals("[$languageTag] buttons", 2, buttons.size)
        buttons.forEach { assertFullyShown("button", it) }
        val labels = composeRule.onAllNodes(HasTextLayout and hasAnyAncestor(hasClickAction()) and InDialog, useUnmergedTree = true)
            .fetchSemanticsNodes().map { textOf(it) }
        assertEquals("[$languageTag] first button", string(R.string.cancel), labels.first())
        confirm?.let { assertEquals("[$languageTag] second button", it, labels.last()) }
        labels.forEach { label ->
            assertWhole("button label", composeRule.onNode(
                hasText(label) and HasTextLayout and hasAnyAncestor(hasClickAction()) and InDialog, useUnmergedTree = true
            ))
        }
    }

    /** The whole text is on screen and every line ends at a space or a hyphen the text has itself. */
    private fun assertWhole(what: String, node: SemanticsNodeInteraction) {
        composeRule.waitForIdle()
        val semantics = node.fetchSemanticsNode()
        assertFullyShown(what, semantics)
        val layout = layoutOf(semantics)
        val text = layout.layoutInput.text.text
        (0 until layout.lineCount - 1).forEach { line ->
            val end = layout.getLineEnd(line)
            assertTrue(
                "[$languageTag] $what breaks a word: '${text.substring(0, end)}|${text.substring(end)}'",
                text[end - 1].isWhitespace() || text[end - 1] == '-'
            )
        }
    }

    private fun assertFullyShown(what: String, node: SemanticsNode) {
        val window = composeRule.onNode(isDialog()).fetchSemanticsNode().boundsInRoot
        val visible = node.boundsInRoot
        assertTrue(
            "[$languageTag] $what is cut: size ${node.size}, visible $visible, window $window",
            abs(visible.height - node.size.height) <= SLACK_PX && abs(visible.width - node.size.width) <= SLACK_PX &&
                visible.top >= window.top - SLACK_PX && visible.bottom <= window.bottom + SLACK_PX
        )
    }

    private fun show(content: @Composable () -> Unit) {
        composeRule.runOnUiThread {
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
        composeRule.setContent {
            ScannerAppTheme { BeamScreenTheme(BeamScreen.Folders) { content() } }
        }
        composeRule.waitForIdle()
        val window = composeRule.onNode(isDialog()).fetchSemanticsNode()
        assertEquals("window width in dp", WIDTH_DP.toFloat(), window.size.width / resources.displayMetrics.density, 1f)
        val scale = layoutOf(window.let { text(string(R.string.cancel)).fetchSemanticsNode() }).layoutInput.density.fontScale
        assertEquals("font scale", 2f, scale, 0.01f)
    }

    private fun text(text: String): SemanticsNodeInteraction =
        composeRule.onNode(hasText(text) and HasTextLayout and InDialog, useUnmergedTree = true)

    private fun layoutOf(node: SemanticsNode): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.first()
    }

    private fun textOf(node: SemanticsNode): String = layoutOf(node).layoutInput.text.text

    private fun string(id: Int): String = resources.getString(id)

    companion object {
        private const val WIDTH_DP = 360
        private const val BASELINE_DPI = 160f
        private const val SLACK_PX = 1f
        private const val COUNT = 12
        private const val FOLDER_NAME = "Synthetic folder name of tests"
        private val HasTextLayout = SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        private val InDialog = hasAnyAncestor(isDialog())

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun languages(): List<String> = listOf("en", "de", "pl", "fr", "es", "it", "nl", "pt")
    }
}
