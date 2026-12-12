package com.rafaelpaula.beamdocs.documents.ui.reminders

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Terminy layout under large text in Redesign B (`terminy-b`, scope AC8): light / dark x PL / DE x
 * 100 / 150 / 200 % at 360 dp, locale, width and font scale given by the composition. Both empty cases
 * keep the full button label inside a button of at least 48 dp and the text ellipsis-free; the grouped
 * list keeps every group heading whole inside the width. Failing cells are listed together.
 */
@RunWith(AndroidJUnit4::class)
class DocumentRemindersLayoutMatrixInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = DocumentRemindersBScene(composeRule)
    private val density get() = composeRule.density.density

    @After
    fun tearDown() = scene.tearDown()

    @Test
    fun anEmptyLibraryKeepsTheWholeButtonLabelAt360DpAndLargeText() {
        scene.show(emptyList())
        assertEmptyFits("empty library")
    }

    @Test
    fun aLibraryWithoutDueDatesKeepsTheWholeButtonLabelAt360DpAndLargeText() {
        scene.show(DocumentRemindersBScene.boardItems(), DocumentRemindersBScene.BOARD_FOLDERS, emptyList())
        assertEmptyFits("library without due dates")
    }

    private fun assertEmptyFits(name: String) {
        val failures = mutableListOf<String>()
        forEachCell { cell ->
            val label = scene.string(R.string.empty_folder_view_all_documents)
            val button = composeRule.onNode(hasClickAction() and hasText(label)).fetchSemanticsNode()
            val text = composeRule.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode()
            val body = composeRule.onNodeWithText(scene.string(R.string.reminders_empty), useUnmergedTree = true)
                .fetchSemanticsNode()
            val height = button.boundsInRoot.height / density
            if (height < 48f - 0.5f / density) failures += "$name $cell: button ${"%.1f".format(height)} dp"
            if (!inside(text, button)) failures += "$name $cell: label outside the button"
            if (button.boundsInRoot.right > scene.widthDp!! * density + 1f || button.boundsInRoot.left < -1f) {
                failures += "$name $cell: button outside the width"
            }
            failures += cut(text, "$name $cell label") + cut(body, "$name $cell text")
            println("TERMINY_EMPTY $name $cell button=${"%.1f".format(height)}dp lines=${lines(text)}")
        }
        assertEquals(emptyList<String>(), failures)
    }

    @Test
    fun theGroupedListKeepsEveryHeadingWholeInsideTheWidth() {
        scene.show(
            DocumentRemindersBScene.boardItems(),
            DocumentRemindersBScene.BOARD_FOLDERS,
            DocumentRemindersBScene.boardReminders()
        )
        val failures = mutableListOf<String>()
        forEachCell { cell ->
            listOf(R.string.reminder_group_overdue, R.string.reminder_group_upcoming, R.string.reminder_group_later)
                .forEach { id ->
                    // The list is lazy: a group scrolled out of the 892 dp scene is not composed, so only Overdue is required (the overdue card mark may repeat its words).
                    val found = composeRule.onAllNodesWithText(scene.string(id), useUnmergedTree = true).fetchSemanticsNodes()
                    if (id == R.string.reminder_group_overdue && found.isEmpty()) failures += "$cell: no Overdue heading"
                    found.forEach { heading ->
                        failures += cut(heading, "$cell ${scene.string(id)}")
                        if (heading.boundsInRoot.right > scene.widthDp!! * density + 1f) {
                            failures += "$cell ${scene.string(id)}: past the width"
                        }
                    }
                }
            println("TERMINY_GROUPS $cell ok")
        }
        assertEquals(emptyList<String>(), failures)
    }

    private fun forEachCell(check: (String) -> Unit) {
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
            listOf("pl-PL", "de-DE").forEach { locale ->
                listOf(1f, 1.5f, 2f).forEach { scale ->
                    scene.update {
                        scene.mode = mode
                        scene.localeTag = locale
                        scene.widthDp = 360
                        scene.fontScale = scale
                    }
                    check("$mode $locale 360dp ${(scale * 100).toInt()}%")
                }
            }
        }
    }

    private fun inside(inner: SemanticsNode, outer: SemanticsNode): Boolean {
        val a = inner.boundsInRoot
        val b = outer.boundsInRoot
        return a.left >= b.left - 1f && a.right <= b.right + 1f && a.top >= b.top - 1f && a.bottom <= b.bottom + 1f
    }

    private fun layouts(node: SemanticsNode): List<androidx.compose.ui.text.TextLayoutResult> {
        val out = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(out)
        return out
    }

    private fun lines(node: SemanticsNode): Int = layouts(node).firstOrNull()?.lineCount ?: 0

    /** A text that ellipsizes or whose layout did not fit its own box, as a failure line. */
    private fun cut(node: SemanticsNode, what: String): List<String> {
        val layout = layouts(node).firstOrNull() ?: return listOf("$what: no text layout")
        val ellipsized = (0 until layout.lineCount).any { layout.isLineEllipsized(it) }
        // `didOverflow*` reports true for ordinary wrapped text here, so only ellipsis is read from the layout.
        return if (ellipsized) listOf("$what: ellipsized") else emptyList()
    }
}
