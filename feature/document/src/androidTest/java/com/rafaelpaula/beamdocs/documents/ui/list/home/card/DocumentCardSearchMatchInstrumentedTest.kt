package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchMatch
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchMatchFinder
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchMatcher
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchTextLine
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.toUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.viewModelTestDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** The card's Search match drawn alone (szukaj-b P5): semantics (AC6), ordinary cards, contrast (AC3). */
internal class DocumentCardSearchMatchInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var clicks = 0
    private var longClicks = 0

    /** P5-AC6: title, then the recognised-text sentence once; the menu apart; click and long press as today. */
    @Test
    fun p5Ac6ACardSpeaksTitleThenTheRecognisedTextOnceAndKeepsMenuAndGestures() {
        val match = requireNotNull(matchOf(TITLE, TEXT, "kaucja"))
        val line = requireNotNull(match.textLine)
        setCard(match)
        val spoken = composeRule.activity.getString(R.string.search_text_match_spoken, spokenLineText(line))
        val order = mutableListOf<String>()
        walk(composeRule.onNode(hasTestTag(CARD), useUnmergedTree = true).fetchSemanticsNode()) { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.forEach { order += "text:" + it.text }
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.forEach { order += "cd:$it" }
        }
        val titleAt = order.indexOfFirst { it.startsWith("text:") && it.contains(TITLE) }
        val spokenAt = order.indexOf("cd:$spoken")
        assertTrue("the title is spoken", titleAt >= 0)
        assertTrue("the sentence follows the title", spokenAt > titleAt)
        assertEquals("the sentence is spoken once", 1, order.count { it.contains(spokenLineText(line)) })
        assertTrue("the menu is its own control", composeRule.onAllNodes(
            hasClickAction() and hasAnyAncestor(hasTestTag(CARD))).fetchSemanticsNodes().isNotEmpty())
        composeRule.onNode(hasTestTag(CARD)).performClick()
        composeRule.onNode(hasTestTag(CARD)).performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertEquals("one click", 1, clicks)
        assertEquals("one long press", 1, longClicks)
    }

    /** P5-AC3 / "no line outside Search": a card without a match draws and speaks neither element. */
    @Test
    fun anOrdinaryCardShowsAndSpeaksNoLineAndNoHighlight() {
        setCard(match = null)
        val prefix = composeRule.activity.getString(R.string.search_text_match_spoken, "").trim()
        assertEquals(0, count(hasTestTag(DocumentCardMatchTestTags.TextLine)))
        assertEquals(0, count(hasTestTag(DocumentCardMatchTestTags.TitleHighlight)))
        assertEquals(0, count(SemanticsMatcher("speaks the line") { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { it.startsWith(prefix) }
        }))
    }

    /** P5-AC3: the highlight and the line keep >= 4.5:1 in light and dark (Search, Redesign B). */
    @Test
    fun p5Ac3HighlightAndLineTextMeetContrastInLightAndDark() {
        val pairs = mutableMapOf<String, Double>()
        var seen: List<Pair<String, Double>> = emptyList()
        composeRule.setContent {
            ScannerAppTheme(themeMode = themeMode.value) {
                BeamScreenTheme(BeamScreen.Search) {
                    val scheme = MaterialTheme.colorScheme
                    val surface = BeamColors.current.surface
                    seen = listOf(
                        "on-primary-container/primary-container" to contrast(scheme.onPrimaryContainer, scheme.primaryContainer),
                        "on-surface-variant/card surface" to contrast(scheme.onSurfaceVariant, surface)
                    )
                }
            }
        }
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
            composeRule.runOnUiThread { themeMode.value = mode }
            composeRule.waitForIdle()
            seen.forEach { (name, ratio) -> pairs["$mode $name"] = ratio }
        }
        pairs.forEach { (name, ratio) -> Log.i(LOG_TAG, "RECORD contrast $name = ${"%.2f".format(ratio)}") }
        assertEquals("four pairs measured", 4, pairs.size)
        pairs.forEach { (name, ratio) -> assertTrue("$name is $ratio", ratio >= 4.5) }
    }

    private val themeMode = androidx.compose.runtime.mutableStateOf(ThemeMode.LIGHT)

    private fun contrast(foreground: Color, background: Color): Double =
        ColorUtils.calculateContrast(foreground.toArgb(), ColorUtils.compositeColors(background.toArgb(), android.graphics.Color.WHITE))

    private fun count(matcher: SemanticsMatcher) =
        composeRule.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().size

    private fun setCard(match: DocumentSearchMatch?) {
        composeRule.setContent {
            ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
                BeamScreenTheme(BeamScreen.Search) {
                    HomeDocumentCard(
                        document = document(TITLE, TEXT),
                        callbacks = DocumentCardCallbacks(onClick = { clicks++ }, onLongClick = { longClicks++ }, onAction = {}),
                        status = DocumentCardStatus(searchMatch = match),
                        modifier = Modifier.testTag(CARD)
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    companion object {
        const val CARD = "match_card"
        const val LOG_TAG = "DocumentCardSearchMatch"
        const val TITLE = "Umowa najmu garażu"
        const val TEXT = "Strona pierwsza umowy najmu lokalu.\n\n§ 5. Kaucja zwrotna w wysokości dwóch czynszów."

        fun matchOf(title: String, text: String, query: String): DocumentSearchMatch? =
            DocumentSearchMatchFinder.find(title, text, DocumentSearchMatcher.queryTokens(query))

        fun document(title: String, text: String): DocumentUiModel =
            viewModelTestDocument(id = 2L, thumbnailRef = null).copy(fileName = "$title.pdf", extractedText = text).toUiModel()

        fun walk(node: SemanticsNode, visit: (SemanticsNode) -> Unit) {
            visit(node)
            node.children.forEach { walk(it, visit) }
        }
    }
}

/**
 * P5-AC3 width cutting on 360 dp: Polish and German text, a long unbroken token and mixed script at
 * 100 / 150 / 200 % font scale. The match start is visible; words before it are dropped first.
 */
@RunWith(Parameterized::class)
internal class DocumentCardSearchMatchFitInstrumentedTest(private val case: FitCase, private val fontScale: Float) {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun p5Ac3TheMatchStartIsVisibleAndWordsBeforeItAreDroppedFirst() {
        val match = requireNotNull(DocumentCardSearchMatchInstrumentedTest.matchOf(case.title, case.text, case.query)) { "no match" }
        val owned = requireNotNull(match.textLine) { "no line" }
        composeRule.setContent {
            ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
                BeamScreenTheme(BeamScreen.Search) {
                    val density = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                        Box(Modifier.width(360.dp)) {
                            HomeDocumentCard(
                                document = DocumentCardSearchMatchInstrumentedTest.document(case.title, case.text),
                                callbacks = DocumentCardCallbacks(onClick = {}, onLongClick = {}, onAction = {}),
                                status = DocumentCardStatus(searchMatch = match)
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val node = composeRule.onNode(SemanticsMatcher.keyIsDefined(DrawnTextMatchLine), useUnmergedTree = true).fetchSemanticsNode()
        val drawn = node.config[DrawnTextMatchLine]
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        val dropped = (0..owned.wordsBeforeMatch).firstOrNull { owned.droppingWordsBeforeMatch(it) == drawn }
        assertTrue("$case $fontScale: the drawn line is the owner's line with leading words dropped", dropped != null)
        val start = layout.getBoundingBox(drawn.matchStart)
        assertTrue("$case $fontScale: the match starts inside the line", start.left >= 0f && start.right <= layout.size.width)
        assertTrue("$case $fontScale: the match is not behind the ellipsis",
            !layout.isLineEllipsized(0) || layout.getLineEnd(0, visibleEnd = true) > drawn.matchStart)
        // Words before the match go first: the match is cut at the end only once none of them is left.
        val matchEnd = drawn.highlights.first { it.start == drawn.matchStart }.end
        val matchCut = layout.isLineEllipsized(0) && layout.getLineEnd(0, visibleEnd = true) < matchEnd
        assertTrue("$case $fontScale: the match is cut while words before it remain",
            !matchCut || dropped == owned.wordsBeforeMatch)
        Log.i(DocumentCardSearchMatchInstrumentedTest.LOG_TAG, "RECORD fit ${case.name} scale=$fontScale dropped=$dropped of ${owned.wordsBeforeMatch}")
        if (case.matchWiderThanLine) {
            assertEquals("$case: a match wider than the line starts at the line's start", DocumentSearchTextLine.Ellipsis.length, drawn.matchStart)
        }
    }

    enum class FitCase(val title: String, val text: String, val query: String, val expectsDrop: Boolean, val matchWiderThanLine: Boolean) {
        Polish(
            "Umowa najmu garażu",
            "Strona pierwsza umowy najmu lokalu mieszkalnego położonego w Warszawie przy ulicy Długiej. § 5. Kaucja zwrotna w wysokości dwóch czynszów zostanie zwrócona w ciągu trzydziestu dni.",
            "kaucja", true, false
        ),
        German(
            "Mietvertrag Wohnung",
            "Zwischen den Vertragsparteien wird folgende ausführliche Vereinbarung über die Überlassung geschlossen: Die Mietsicherheit beträgt drei Monatsmieten.",
            "mietsicherheit", true, false
        ),
        LongToken(
            "Bescheid",
            "Seite eins Grundstücksverkehrsgenehmigungszuständigkeitsübertragungsverordnungsänderungsgesetz Ende des Textes.",
            "grundstucksverkehrsgenehmigungszustandigkeitsubertragungsverordnungsanderungsgesetz", true, true
        ),
        MixedScript(
            "Rechnung",
            "Документ 契約書 مرحبا بالعالم ΑΒΓ Rechnung Nummer sieben Kaucja zwrotna ΔΕΖ end",
            "kaucja", false, false
        )
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}-{1}")
        fun cases(): List<Array<Any>> = FitCase.entries.flatMap { case ->
            listOf(1f, 1.5f, 2f).map { arrayOf<Any>(case, it) }
        }
    }
}
