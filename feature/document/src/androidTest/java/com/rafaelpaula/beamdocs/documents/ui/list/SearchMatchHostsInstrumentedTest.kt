package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderInteriorTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardMatchTestTags
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * szukaj-b P5 on every Search host ([SearchHost]: Start, Dokumenty Wszystkie and Foldery, a nested
 * list, a folder interior), hosted as the app hosts them. The query is set through the field's
 * semantics, so no soft keyboard is needed. P5-AC3: the title highlight and the recognised-text line
 * in light and dark. P5-AC4: after clear, close, reopen, folder change and return from Detail no card
 * shows or speaks a line, and the first frame of a new Search draws none from the old one.
 * Synthetic documents only; nothing is logged.
 */
@RunWith(Parameterized::class)
internal class SearchMatchHostsInstrumentedTest(private val host: SearchHost, private val dark: Boolean) {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val steps = SearchBackKeySteps(composeRule)
    private val scene = steps.scene

    @After
    fun tearDown() = steps.tearDown()

    /** P5-AC3: one title highlight on the title hit, one line on the text hit, spoken once; nothing on the rest. */
    @Test
    fun p5Ac3TitleHighlightAndTextLineOnEveryHost() {
        start()
        search(QUERY)
        assertEquals("$host: the title hit is highlighted", 1,
            scene.count(hasTestTag(DocumentCardMatchTestTags.TitleHighlight) and hasText(TITLE_HIT, substring = true)))
        assertEquals("$host: one title highlight", 1, scene.count(hasTestTag(DocumentCardMatchTestTags.TitleHighlight)))
        assertEquals("$host: the text hit has its line", 1, scene.count(lineOf(TEXT_HIT)))
        assertEquals("$host: one line per text hit", expectedLines(), lines())
        assertEquals("$host: each line is spoken once", expectedLines(), spokenLines())
    }

    /** P5-AC4: clear, close, a late result on reopen, return from Detail: no line outside the current Search. */
    @Test
    fun p5Ac4NoLineAfterClearCloseReopenAndReturnFromDetail() {
        assumeFalse("the theme does not change what is shown", dark)
        start()
        search(QUERY)
        assertEquals("$host: shown while searching", expectedLines(), lines())
        // A new query revision: the result of the one before is still the latest; its first frame draws none of it.
        steps.field().performTextInput(" zwrotna")
        composeRule.waitForIdle()
        assertNone("on the first frame after the query changed")
        scene.settle()
        assertEquals("$host: the new query draws its own", 1, lines())
        steps.field().performTextReplacement("")
        scene.settle()
        assertNone("after clear")
        steps.field().performTextInput(QUERY)
        scene.settle()
        assertEquals("$host: shown again", expectedLines(), lines())
        // Closed and reopened with the same query before the streams run: the closed Search's result is
        // still the latest one (a late result); the reopened Search's first frame draws no line from it.
        composeRule.onAllNodes(hasContentDescription(scene.string(R.string.cd_search_close)) and hasClickAction()).onFirst().performClick()
        composeRule.waitForIdle()
        assertNone("after close")
        composeRule.onNode(steps.opener(host), useUnmergedTree = host == SearchHost.Start).performClick()
        composeRule.waitForIdle()
        steps.field().performTextInput(QUERY)
        composeRule.waitForIdle()
        assertNone("on the first frame of the reopened Search")
        scene.settle()
        assertEquals("$host: the reopened Search draws its own", expectedLines(), lines())
        if (host in DETAIL_HOSTS) {
            composeRule.onAllNodes(hasClickAction() and hasText(TEXT_HIT, substring = true)).onFirst().performClick()
            scene.settle()
            assertEquals("Detail is open", DocumentsHostedRouteScene.DETAIL, scene.currentRoute())
            scene.back()
            close()
            assertNone("after return from Detail and close")
        } else {
            close()
            assertNone("after the last close")
        }
    }

    /** P5-AC4: the same query in another folder draws no line of the first folder, not even on its first frame. */
    @Test
    fun p5Ac4TheSameQueryInAnotherFolderDrawsNoLineOfTheFirst() {
        assumeTrue("a folder interior", host == SearchHost.FolderInterior)
        assumeFalse(dark)
        start()
        search(QUERY)
        assertEquals("folder one shows its line", 1, scene.count(lineOf(TEXT_HIT)))
        close()
        scene.back()
        steps.clickAndSettle(composeRule.onNode(hasTestTag(FolderHubTestTags.tile(OTHER_FOLDER_ID))))
        assertEquals("the other folder is open", 1, scene.count(hasTestTag(FolderInteriorTestTags.Bar)))
        openField()
        steps.field().performTextInput(QUERY)
        composeRule.waitForIdle()
        assertEquals("first frame: no line of folder one", 0, scene.count(lineOf(TEXT_HIT)))
        scene.settle()
        assertEquals("folder one's document is not listed", 0, scene.count(lineOf(TEXT_HIT)))
        assertEquals("the other folder's text hit has its line", 1, scene.count(lineOf(OTHER_TEXT_HIT)))
    }

    private fun start() {
        val wrap: @androidx.compose.runtime.Composable (@androidx.compose.runtime.Composable () -> Unit) -> Unit = { content ->
            ScannerAppTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) { content() }
        }
        when (host) {
            SearchHost.Start, SearchHost.NestedList ->
                scene.start(folders = emptyList(), documents = DOCUMENTS, startOnHome = true, wrap = wrap)
            else -> scene.start(folders = FOLDERS, documents = DOCUMENTS, folderSearch = true, wrap = wrap)
        }
        when (host) {
            SearchHost.NestedList -> scene.openList(DocumentListFilter.ALL)
            SearchHost.DokumentyFolders -> steps.clickAndSettle(composeRule.onNode(hasTestTag(DocumentListTestTags.SegmentFolders)))
            SearchHost.FolderInterior -> {
                steps.clickAndSettle(composeRule.onNode(hasTestTag(DocumentListTestTags.SegmentFolders)))
                steps.clickAndSettle(composeRule.onNode(hasTestTag(FolderHubTestTags.tile(SearchBackKeySteps.FOLDER_ID))))
            }
            else -> Unit
        }
    }

    /** The text hits on [host]: the folder interior lists only the first folder's documents. */
    private fun expectedLines(): Int = if (host == SearchHost.FolderInterior) 1 else 2

    private fun openField() {
        steps.clickAndSettle(composeRule.onNode(steps.opener(host), useUnmergedTree = host == SearchHost.Start))
    }

    private fun search(query: String) {
        openField()
        steps.field().performTextInput(query)
        scene.settle()
    }

    private fun close() {
        steps.clickAndSettle(composeRule.onAllNodes(hasContentDescription(scene.string(R.string.cd_search_close)) and hasClickAction()).onFirst())
    }

    private fun lineOf(title: String): SemanticsMatcher =
        hasTestTag(DocumentCardMatchTestTags.TextLine) and hasAnyAncestor(hasClickAction() and hasAnyDescendant(hasText(title, substring = true)))

    private fun lines(): Int = scene.count(hasTestTag(DocumentCardMatchTestTags.TextLine))

    private fun spokenLines(): Int {
        val prefix = scene.string(R.string.search_text_match_spoken).substringBefore("%").trim()
        return scene.count(SemanticsMatcher("speaks a recognised-text line") { node ->
            node.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription)
                .orEmpty().any { it.startsWith(prefix) }
        })
    }

    private fun assertNone(step: String) {
        assertEquals("$host $step: no line", 0, lines())
        assertEquals("$host $step: no highlight", 0, scene.count(hasTestTag(DocumentCardMatchTestTags.TitleHighlight)))
        assertEquals("$host $step: no spoken line", 0, spokenLines())
    }

    companion object {
        private const val QUERY = "kaucja"
        private const val TITLE_HIT = "Kaucja alpha"
        private const val TEXT_HIT = "Synthetic note"
        private const val OTHER_TEXT_HIT = "Synthetic other"
        private const val OTHER_FOLDER_ID = 11L
        private val DETAIL_HOSTS = setOf(SearchHost.Start, SearchHost.NestedList, SearchHost.FolderInterior)
        private val FOLDERS = listOf(
            FolderItem(SearchBackKeySteps.FOLDER_ID, SearchBackKeySteps.FOLDER_NAME, 1L),
            FolderItem(OTHER_FOLDER_ID, "Synthetic Beta", 2L)
        )

        /** Newest first; 1 and 2 in the first folder, 3 in the other; synthetic text only. */
        private val DOCUMENTS = listOf(
            viewModelTestDocument(id = 3L, thumbnailRef = null, folderId = OTHER_FOLDER_ID)
                .copy(fileName = "$OTHER_TEXT_HIT.pdf", extractedText = "Druga strona. Kaucja w innym folderze."),
            viewModelTestDocument(id = 2L, thumbnailRef = null, folderId = SearchBackKeySteps.FOLDER_ID)
                .copy(fileName = "$TEXT_HIT.pdf", extractedText = "Strona umowy.\n§ 5. Kaucja zwrotna w wysokości czynszu."),
            viewModelTestDocument(id = 1L, thumbnailRef = null, folderId = SearchBackKeySteps.FOLDER_ID)
                .copy(fileName = "$TITLE_HIT.pdf", extractedText = "Potwierdzenie wpłaty.")
        )

        @JvmStatic
        @Parameterized.Parameters(name = "{0}-dark={1}")
        fun hosts(): List<Array<Any>> = SearchHost.entries.flatMap { host -> listOf(false, true).map { arrayOf<Any>(host, it) } }
    }
}
