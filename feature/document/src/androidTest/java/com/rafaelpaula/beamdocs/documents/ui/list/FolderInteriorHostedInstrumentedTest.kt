package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamFolderTone
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderInteriorTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubTestTags
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The folder interior's hero and empty folder in the hosted Dokumenty tab ([DocumentsHostedRouteScene]),
 * S3-B3c C2 (light and dark) and C8. Synthetic names only.
 */
@RunWith(AndroidJUnit4::class)
class FolderInteriorHostedInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = DocumentsHostedRouteScene(composeRule)

    /** The tone pairs as the hosted screens' themes resolve them. */
    private var dom = Color.Unspecified to Color.Unspecified
    private var neutral = Color.Unspecified to Color.Unspecified

    @After
    fun tearDown() = scene.tearDown()

    @Test
    fun c2HeroInLight() = c2Hero(ThemeMode.LIGHT)

    @Test
    fun c2HeroInDark() = c2Hero(ThemeMode.DARK)

    /**
     * C2: a folder holding 2 of 9 documents shows its name and `2 dokumenty` in its pair; nested
     * `Bez folderu` with 3 unfiled shows the neutral pair and `3 dokumenty`; an empty folder `0`; no
     * fraction, no pin mark, no folder option anywhere.
     */
    private fun c2Hero(mode: ThemeMode) {
        start(mode)
        tile(DOM).performClick()
        scene.settle()
        assertHero(name = DOM_NAME, count = 2, pair = dom)
        assertEquals("the folder's cards", setOf(1L, 2L), visibleCards())
        assertNoFolderOptionsNorFraction()

        scene.back()
        composeRule.onNodeWithTag(FolderHubTestTags.Unfiled).performClick()
        scene.settle()
        assertEquals(DocumentsHostedRouteScene.LIST, scene.currentRoute())
        assertHero(name = scene.string(R.string.unfiled_documents), count = 3, pair = neutral)
        assertNoFolderOptionsNorFraction()

        scene.back()
        tile(EMPTY).performClick()
        scene.settle()
        assertHero(name = EMPTY_NAME, count = 0, pair = null)
        assertNoFolderOptionsNorFraction()
    }

    /**
     * C8: the empty folder's tonal button clears the query, the folder, the category and the quick
     * filter and shows the root `Foldery` in the same entry.
     */
    @Test
    fun c8TheEmptyFolderButtonResetsAllFourFiltersAndShowsFoldery() {
        start(ThemeMode.LIGHT)
        tile(EMPTY).performClick()
        scene.settle()
        composeRule.runOnUiThread {
            scene.viewModel.onAction(DocumentsAction.SetCategoryFilter("receipt"))
            scene.viewModel.onAction(DocumentsAction.SetQuickFilter(QuickFilter.Recent))
        }
        scene.settle()
        hero().assertExists()
        assertHeroCount(0)
        val body = composeRule.activity.getString(
            R.string.empty_folder_body,
            scene.string(R.string.detail_action_move_short)
        )
        assertEquals("the title", 1, scene.count(hasText(scene.string(R.string.empty_folder_title))))
        assertEquals("the body", 1, scene.count(hasText(body)))
        val button = composeRule.onNodeWithTag(FolderInteriorTestTags.ViewAllButton, useUnmergedTree = true)
        assertEquals(1, scene.count(hasText(scene.string(R.string.empty_folder_view_all_documents))))

        button.performClick()
        scene.settle()
        assertEquals(FolderFilter.All, scene.viewModel.currentFilter.value)
        assertEquals("", scene.viewModel.searchQuery.value)
        assertNull(scene.viewModel.categoryFilter.value)
        assertNull(scene.viewModel.quickFilter.value)
        assertEquals("same entry", DocumentsHostedRouteScene.FOLDERS, scene.currentRoute())
        composeRule.onNodeWithTag(FolderHubTestTags.Grid).assertExists()
        assertEquals("no hero on the hub", 0, scene.count(hasTestTag(FolderInteriorTestTags.Hero)))
    }

    /** C8: a search with no hits inside a folder keeps `clear_search`, and no view-all button. */
    @Test
    fun c8ANoHitSearchInsideAFolderKeepsClearSearch() {
        start(ThemeMode.LIGHT)
        tile(DOM).performClick()
        scene.settle()
        composeRule.onNode(hasContentDescription(scene.string(R.string.search_documents_pro))).performClick()
        scene.settle()
        composeRule.onNode(hasSetTextAction()).performTextInput("zzqx no hit")
        scene.settle()
        assertEquals("P12: no hero during inline Search", 0, scene.count(hasTestTag(FolderInteriorTestTags.Hero)))
        assertEquals(1, scene.count(hasText(scene.string(R.string.clear_search))))
        assertEquals(0, scene.count(hasTestTag(FolderInteriorTestTags.ViewAllButton)))
        assertEquals(0, scene.count(hasTestTag(FolderInteriorTestTags.EmptyFolder)))
    }

    /** C8: an empty nested `Bez folderu` keeps its own sentence under the neutral hero; no reset (rule M1). */
    @Test
    fun c8AnEmptyNestedBezFolderuKeepsItsSentenceUnderTheNeutralHero() {
        start(ThemeMode.LIGHT, documents = seed().filter { it.folderId != null })
        composeRule.runOnUiThread { scene.nav.navigate("list/${DocumentListFilter.UNASSIGNED.routeKey}") }
        scene.settle()
        assertHero(name = scene.string(R.string.unfiled_documents), count = 0, pair = neutral)
        assertEquals(1, scene.count(hasText(scene.string(R.string.empty_unassigned_documents))))
        assertEquals(0, scene.count(hasTestTag(FolderInteriorTestTags.ViewAllButton)))
        assertEquals("no view_all link", 0, scene.count(hasText(scene.string(R.string.view_all))))
    }

    private fun start(mode: ThemeMode, documents: List<DocumentItem> = seed()) {
        scene.start(folders = FOLDERS, documents = documents) { content ->
            ScannerAppTheme(themeMode = mode) {
                BeamScreenTheme(BeamScreen.Folders) { dom = BeamFolderTone.Dom.container to BeamFolderTone.Dom.content }
                BeamScreenTheme(BeamScreen.DocumentList) {
                    neutral = BeamFolderTone.Neutral.container to BeamFolderTone.Neutral.content
                }
                content()
            }
        }
        composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders).performClick()
        scene.settle()
    }

    /** Name and count in the hero; with [pair], its fill and the squircle sampled in that pair. */
    private fun assertHero(name: String, count: Int, pair: Pair<Color, Color>?) {
        val heroName = composeRule.onNodeWithTag(FolderInteriorTestTags.HeroName, useUnmergedTree = true)
        assertEquals(name, heroName.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text)?.joinToString())
        assertHeroCount(count)
        if (pair == null) return
        val pixels = hero().captureToImage().toPixelMap()
        val density = composeRule.activity.resources.displayMetrics.density
        val mid = pixels.height / 2
        val fill = pixels[(8 * density).toInt(), mid]
        val squircle = pixels[((20 + 8) * density).toInt(), mid]
        assertTrue("hero fill $fill, expected ${pair.first}", close(fill, pair.first))
        assertTrue("squircle $squircle, expected ${pair.second}", close(squircle, pair.second))
    }

    private fun assertHeroCount(count: Int) {
        val countNode = composeRule.onNodeWithTag(FolderInteriorTestTags.HeroCount, useUnmergedTree = true)
        assertEquals(
            scene.plural(R.plurals.folder_document_count, count),
            countNode.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text)?.joinToString()
        )
    }

    private fun assertNoFolderOptionsNorFraction() {
        assertEquals("no fraction", 0, scene.count(hasText(" / ", substring = true)))
        assertEquals("no pin mark", 0, scene.count(hasTestTag(FolderHubTestTags.Pin)))
        listOf(R.string.folder_pin, R.string.folder_unpin, R.string.rename, R.string.delete).forEach { label ->
            assertEquals("no ${scene.string(label)}", 0, scene.count(hasText(scene.string(label))))
        }
        assertEquals(0, scene.count(hasContentDescription(scene.string(R.string.cd_folder_options))))
    }

    private fun hero(): SemanticsNodeInteraction = composeRule.onNodeWithTag(FolderInteriorTestTags.Hero)

    private fun tile(id: Long): SemanticsNodeInteraction = composeRule.onNodeWithTag(FolderHubTestTags.tile(id))

    private fun visibleCards(): Set<Long> =
        (1L..9L).filter { scene.count(hasTestTag(DocumentListTestTags.card(it))) > 0 }.toSet()

    private fun close(a: Color, b: Color): Boolean =
        abs(a.red - b.red) < TOLERANCE && abs(a.green - b.green) < TOLERANCE && abs(a.blue - b.blue) < TOLERANCE

    private companion object {
        const val TOLERANCE = 0.03f
        const val DOM = 1L
        const val EMPTY = 3L
        const val OTHER = 5L
        const val DOM_NAME = "Dom"
        const val EMPTY_NAME = "Synthetic Empty"

        val FOLDERS = listOf(
            FolderItem(DOM, DOM_NAME, 1L, isPinned = true),
            FolderItem(EMPTY, EMPTY_NAME, 2L),
            FolderItem(OTHER, "Synthetic Other", 3L)
        )

        /** Nine documents: 1, 2 in Dom; 3, 4, 5 unfiled; 6-9 in Other. */
        fun seed(): List<DocumentItem> =
            listOf(1L to DOM, 2L to DOM, 3L to null, 4L to null, 5L to null, 6L to OTHER, 7L to OTHER, 8L to OTHER, 9L to OTHER)
                .map { (id, folderId) -> viewModelTestDocument(id = id, thumbnailRef = null, folderId = folderId) }
    }
}
