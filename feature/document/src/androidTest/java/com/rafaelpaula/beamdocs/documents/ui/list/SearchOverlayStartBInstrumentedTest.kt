package com.rafaelpaula.beamdocs.documents.ui.list

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchResultCount
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Szukaj in B over Start (P2-AC2, AC3, AC5, SR-29): the field's geometry, inner padding and colours, the card menu over
 * the results, the count
 * line and its Polish plurals, the flat dated cards with Start's tap rules, the OCR hint of the
 * results shown, and the no-results block without a create button. Start's production screen
 * inside `BeamScreenTheme(BeamScreen.Start)` over a stubbed state. Synthetic names only.
 */
@RunWith(AndroidJUnit4::class)
class SearchOverlayStartBInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var mode by mutableStateOf(ThemeMode.LIGHT)
    private var uiState by mutableStateOf<DocumentsUiState>(results(QUERY))
    private var selectedIds by mutableStateOf(emptySet<Long>())
    private var query by mutableStateOf(QUERY)
    private val actions = mutableListOf<DocumentsAction>()
    private val density: Float get() = composeRule.density.density

    @Test
    fun theFieldIsA60DpPillWithAVisibleClearCircleInBothModes() {
        composeRule.setContent { StartScene() }
        listOf(ThemeMode.LIGHT to B_LIGHT, ThemeMode.DARK to B_DARK).forEach { (chosen, b) ->
            update { mode = chosen }
            val field = bounds(composeRule.onNodeWithTag(DocumentListTestTags.SearchField))
            assertTrue("$chosen field height ${field.height / density}", field.height >= 60.dp.px - 1)
            val clear = bounds(composeRule.onNodeWithContentDescription(string(R.string.cd_search_clear)))
            assertTrue("$chosen clear target", clear.width >= 48.dp.px - 1 && clear.height >= 48.dp.px - 1)
            // The board's inner padding: the arrow's target 8 dp in, the X's target 6 dp before the pill's end.
            val arrow = bounds(composeRule.onNodeWithContentDescription(string(R.string.cd_search_close)))
            assertEquals("$chosen arrow inset", 8f, (arrow.left - field.left) / density, 0.6f)
            assertEquals("$chosen X inset", 6f, (field.right - clear.right) / density, 0.6f)
            val image = capture()
            // 11 dp right of the X's centre: inside the 28 dp circle, outside the 14 dp X.
            assertPixel("$chosen clear circle", b.surfaceVariant, image, clear.center.x + 11.dp.px, clear.center.y, 2)
            assertPixel("$chosen field beside the circle", b.surface, image, clear.center.x + 16.dp.px, clear.top + 4.dp.px, 2)
            val outline = image.getPixel((field.left + 0.5f.dp.px).toInt(), field.center.y.toInt())
            assertTrue("$chosen outline differs from page and field", far(outline, b.background) && far(outline, b.surface))
        }
    }

    @Test
    fun theCountLineReadsPolishPlurals() {
        val activity = composeRule.activity
        val polish = activity.createConfigurationContext(
            Configuration(activity.resources.configuration).apply { setLocale(Locale.forLanguageTag("pl-PL")) }
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalContext provides polish, LocalConfiguration provides polish.resources.configuration) {
                ScannerAppTheme { Column { listOf(1, 3, 5).forEach { SearchResultCount(count = it) } } }
            }
        }
        listOf("1 dokument", "3 dokumenty", "5 dokumentów").forEach { text ->
            assertEquals(text, 1, count(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)))
        }
    }

    @Test
    fun resultsAreFlatDatedAndKeepStartsTapRules() {
        composeRule.setContent { StartScene() }
        assertEquals("count line", 1, inOverlay(hasText(countLine(DOCUMENTS.size))))
        val today = string(R.string.document_list_today).lowercase(Locale.getDefault())
        assertEquals("a date on every card", DOCUMENTS.size, inOverlay(hasText(today, substring = true)))

        composeRule.onNodeWithTag(DocumentListTestTags.card(1L)).performClick()
        composeRule.onNodeWithTag(DocumentListTestTags.card(2L)).performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertEquals(
            listOf(DocumentsAction.DocumentClick(DOCUMENTS[0]), DocumentsAction.ToggleSelection(2L)),
            actions.toList()
        )
        actions.clear()
        update { selectedIds = setOf(2L) }
        // While one is selected, a tap toggles instead of opening (the second tap).
        composeRule.onNodeWithTag(DocumentListTestTags.card(3L)).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf<DocumentsAction>(DocumentsAction.ToggleSelection(3L)), actions.toList())
    }

    @Test
    fun theOcrHintBelongsToTheResultsShown() {
        val waiting = DOCUMENTS.map { it.copy(ocrStatus = OcrStatus.PENDING) }
        // The first keystroke, before the debounced result: the state still holds the blank query's documents.
        uiState = DocumentsUiState.Success(documents = waiting, identity = identity(""))
        composeRule.setContent { StartScene() }
        val hint = hasText(string(R.string.ocr_search_hint))
        assertEquals("no hint over the older state", 0, inOverlay(hint))
        assertEquals("no block over the older state", 0, inOverlay(hasText(headline(QUERY), substring = true)))

        update { uiState = results(QUERY, waiting) }
        assertEquals("the hint under the results", 1, inOverlay(hint))
    }

    @Test
    fun aNoHitShowsTheBlockWithoutACreateButtonAndTheXClearsKeepingFocus() {
        uiState = DocumentsUiState.Success(documents = emptyList(), identity = identity(NO_HIT))
        query = NO_HIT
        composeRule.setContent { StartScene() }
        assertEquals("block", 1, inOverlay(hasText(headline(NO_HIT), substring = true)))
        assertEquals("tile to headline", 20f, tileToHeadlineGap(B_LIGHT), 0.6f)
        assertEquals("no create button on Start", 0, inOverlay(hasText(
            composeRule.activity.getString(R.string.folders_search_create_folder_from_query, NO_HIT), substring = true
        )))
        update { query = "${NO_HIT}a" }
        assertEquals("the block leaves with a newer query", 0, inOverlay(hasText(headline(NO_HIT), substring = true)))

        composeRule.onNodeWithContentDescription(string(R.string.cd_search_clear)).performClick()
        composeRule.waitForIdle()
        assertEquals(DocumentsAction.SearchQueryChanged(""), actions.last())
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchField))).assertIsFocused()
    }

    @Test
    fun theCardMenuOpensOverTheResultsAndTheQueryStays() {
        composeRule.setContent { StartScene() }
        composeRule.onAllNodesWithContentDescription(string(R.string.cd_document_options), useUnmergedTree = true)
            .onFirst()
            .performClick()
        composeRule.waitForIdle()
        assertEquals("the card menu is open", 1, composeRule.onAllNodes(isPopup()).fetchSemanticsNodes().size)
        assertEquals("the overlay stays", 1, count(hasTestTag(DocumentListTestTags.SearchOverlay)))
        assertEquals("the results stay", 1, inOverlay(hasText(countLine(DOCUMENTS.size))))
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchField)))
            .assertTextEquals(QUERY)
        assertTrue("no query change", actions.none { it is DocumentsAction.SearchQueryChanged })
    }

    /** dp between the magnifier tile's last row and the headline's top, read from the pixels above the headline. */
    private fun tileToHeadlineGap(b: Roles): Float {
        val headline = bounds(composeRule.onNode(hasText(headline(NO_HIT), substring = true), useUnmergedTree = true))
        val image = capture()
        var y = headline.top.toInt() - 1
        while (y > 0 && distance(image.getPixel(headline.center.x.toInt(), y), b.surfaceVariant.toArgb()) > 2) y--
        return (headline.top - (y + 1)) / density
    }

    @Composable
    private fun StartScene() {
        ScannerAppTheme(themeMode = mode) {
            Box(modifier = Modifier.size(width = 360.dp, height = 760.dp)) {
                BeamScreenTheme(BeamScreen.Start) {
                    val binding = binding(query)
                    DocumentsScreen(
                        binding = binding,
                        page = DocumentsPresentedPage(uiState = uiState, filters = binding.filters),
                        selectedIds = selectedIds,
                        overlays = DocumentsOverlayState(isScanning = false, isSaving = false),
                        onSearchOverlayChanged = {}
                    )
                }
            }
        }
    }

    private fun update(block: () -> Unit) {
        composeRule.runOnIdle(block)
        composeRule.waitForIdle()
    }

    private fun inOverlay(matcher: SemanticsMatcher): Int =
        count(matcher and hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchOverlay)))

    private fun count(matcher: SemanticsMatcher): Int =
        composeRule.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().size

    private fun bounds(node: androidx.compose.ui.test.SemanticsNodeInteraction): Rect = node.fetchSemanticsNode().boundsInRoot

    private fun capture(): Bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()

    private fun far(argb: Int, color: Color): Boolean = distance(argb, color.toArgb()) > 16

    private fun distance(actual: Int, want: Int): Int =
        listOf(16, 8, 0).maxOf { shift -> abs((actual shr shift and 0xFF) - (want shr shift and 0xFF)) }

    private fun assertPixel(label: String, expected: Color, image: Bitmap, x: Float, y: Float, tolerance: Int) {
        val actual = image.getPixel(x.toInt(), y.toInt())
        assertTrue("$label: #%06X, expected #%06X".format(actual and 0xFFFFFF, expected.toArgb() and 0xFFFFFF),
            distance(actual, expected.toArgb()) <= tolerance)
    }

    private fun countLine(n: Int): String = composeRule.activity.resources.getQuantityString(R.plurals.folder_document_count, n, n)

    private fun headline(query: String): String = string(R.string.search_empty_for_query).substringBefore("%1\$s") + query

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private val androidx.compose.ui.unit.Dp.px: Float get() = value * density

    private fun binding(searchQuery: String) = DocumentsScreenBinding(
        topLevelMode = DocumentsTopLevelMode.Home,
        forceDocumentList = false,
        sortOrder = SortOrder.DATE_DESC,
        folders = emptyList(),
        filters = DocumentsFilterBinding(
            searchQuery = searchQuery,
            documentListFilter = null,
            currentFilter = FolderFilter.All,
            categoryFilter = null,
            quickFilter = null,
            sortOrder = SortOrder.DATE_DESC
        ),
        importAction = DocumentsImportAction(enabled = true, onClick = {}),
        folderSearch = FolderHubSearchBinding(
            query = "",
            uiState = FolderHubSearchUiState(),
            createdFromSearch = null,
            tabReselectionVersion = 0,
            onQueryChange = {}
        ),
        callbacks = DocumentsListCallbacks(
            onAction = { actions += it },
            onDocumentPressStart = {},
            thumbnails = ThumbnailCallbacks(),
            onDocumentMenuExpandedChange = {}
        ),
        canNavigateBackFromDocumentList = false,
        onNavigateBack = {}
    )

    private class Roles(val background: Color, val surface: Color, val surfaceVariant: Color)

    private companion object {
        const val QUERY = "synthetic"
        const val NO_HIT = "zzq"

        /** `redesignB` background, surface and surface-variant, written out from `docs/design.md`. */
        val B_LIGHT = Roles(Color(0xFFF2F5FC), Color(0xFFFFFFFF), Color(0xFFE6EBF5))
        val B_DARK = Roles(Color(0xFF0C0F17), Color(0xFF151924), Color(0xFF1B2030))

        val DOCUMENTS: List<DocumentUiModel> = (1..3).map { index ->
            DocumentUiModel(
                id = index.toLong(),
                fileName = "document-$index.pdf",
                displayName = "Synthetic document $index",
                formattedDate = "1. Jan 2026",
                pageCount = 1,
                thumbnailUri = null,
                fileUri = "file:///document-$index.pdf",
                formattedSize = "1 MB",
                ocrStatus = OcrStatus.DONE,
                extractedText = null
            )
        }

        fun identity(query: String) = DocumentsResultIdentity.Library(
            topLevelMode = DocumentsTopLevelMode.Home,
            folder = FolderFilter.All,
            quickFilter = null,
            categoryFilter = null,
            searchQuery = query,
            sortOrder = SortOrder.DATE_DESC
        )

        fun results(query: String, documents: List<DocumentUiModel> = DOCUMENTS) = DocumentsUiState.Success(
            documents = documents,
            searchResultItems = documents.map {
                DocumentListItem.Document(it, cardDate = DocumentCardDate(LocalDate.now(), DocumentListRelativeDay.Today))
            },
            identity = identity(query)
        )
    }
}
