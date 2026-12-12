package com.rafaelpaula.beamdocs.documents.ui.reminders

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Terminy title on the real route in Redesign B (`terminy-b`, scope AC5 (a), (b)): eight locales
 * x 360 / 412 dp x 100 / 150 / 200 %, locale, width and font scale given by the composition (never the
 * emulator's settings). Each cell has exactly one heading node holding the title, on one line, never
 * ellipsized, starting 4 dp inside the cards' edge. Failing cells are listed together, so a 200 %
 * ellipsis is reported with its exact cells.
 */
@RunWith(AndroidJUnit4::class)
class DocumentRemindersTitleMatrixInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = DocumentRemindersBScene(composeRule)

    @After
    fun tearDown() = scene.tearDown()

    @Test
    fun theTitleIsOneHeadingNeverEllipsizedAndInsetBy4Dp() {
        scene.show(
            DocumentRemindersBScene.boardItems(),
            DocumentRemindersBScene.BOARD_FOLDERS,
            DocumentRemindersBScene.boardReminders()
        )
        val density = composeRule.density.density
        val failures = mutableListOf<String>()
        val log = StringBuilder()
        LOCALES.forEach { locale ->
            WIDTHS.forEach { width ->
                SCALES.forEach { scale ->
                    scene.update { scene.localeTag = locale; scene.widthDp = width; scene.fontScale = scale }
                    val label = "$locale ${width}dp ${(scale * 100).toInt()}%"
                    val title = scene.string(R.string.reminders_screen_title)
                    val nodes = composeRule.onAllNodes(hasText(title), useUnmergedTree = true).fetchSemanticsNodes()
                    val headings = composeRule.onAllNodes(
                        SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading) and hasText(title)
                    ).fetchSemanticsNodes()
                    val node = composeRule.onNodeWithText(title, useUnmergedTree = true).fetchSemanticsNode()
                    val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                    node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
                    val layout = layouts.first()
                    val ellipsized = (0 until layout.lineCount).any { layout.isLineEllipsized(it) }
                    val card = composeRule.onNode(
                        androidx.compose.ui.test.hasClickAction() and hasText("Faktura", substring = true)
                    ).fetchSemanticsNode().boundsInRoot
                    val inset = (node.boundsInRoot.left - card.left) / density
                    log.append("$label title='$title' lines=${layout.lineCount} ellipsized=$ellipsized inset=${"%.2f".format(inset)}dp\n")
                    if (nodes.size != 1 || headings.size != 1) failures += "$label: title nodes ${nodes.size}, heading nodes ${headings.size}"
                    if (ellipsized || layout.lineCount != 1) failures += "$label: ELLIPSIS/lines=${layout.lineCount} ellipsized=$ellipsized"
                    if (kotlin.math.abs(inset - 4f) > 1f / density) failures += "$label: inset $inset dp"
                }
            }
        }
        println("TERMINY_TITLE_MATRIX\n$log")
        assertEquals("cells:\n$log", emptyList<String>(), failures)
        assertTrue(log.isNotEmpty())
    }

    private companion object {
        val LOCALES = listOf("en-US", "de-DE", "es-ES", "fr-FR", "it-IT", "nl-NL", "pl-PL", "pt-PT")
        val WIDTHS = listOf(360, 412)
        val SCALES = listOf(1f, 1.5f, 2f)
    }
}
