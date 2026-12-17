package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.ThumbnailCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubActions
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubContent
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubData
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubFilterInput
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchInput
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubShowFilter
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderUiSort
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The `Foldery` hub grid as a component (S3-B3b): [FolderHubContent] with synthetic folders, a
 * forced width, font scale and locale, and recording actions. Criteria B1, B2, B5, B7-B11, B16.
 */
@RunWith(AndroidJUnit4::class)
class FolderHubGridInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private data class Scene(
        val folders: List<FolderItem>,
        val documents: List<DocumentUiModel>,
        val showFilters: Set<FolderHubShowFilter> = emptySet(),
        val width: Int = 412,
        val scale: Float = 1f,
        val locale: String = "pl"
    )

    private var scene by mutableStateOf<Scene?>(null)
    private val folderClicks = mutableListOf<Long>()
    private val optionClicks = mutableListOf<Long>()
    private val otherActions = mutableListOf<String>()

    @Test
    fun b1TheTilesRunBezFolderuPinnedAZTheRestAZAndNowyFolderWithoutHeadings() {
        show(Scene(SIX_FOLDERS, documentsIn(SIX_FOLDERS) + unfiled(2)))
        val expected = listOf(FolderHubTestTags.Unfiled) +
            listOf(2L, 1L, 4L, 6L, 3L, 5L).map(FolderHubTestTags::tile) + FolderHubTestTags.NewFolder
        assertEquals(expected, expected.sortedWith(compareBy({ bounds(it).top }, { bounds(it).left })))
        composeRule.onAllNodes(isHeading()).assertCountEquals(0)

        show(Scene(SIX_FOLDERS, documentsIn(SIX_FOLDERS)))
        composeRule.onAllNodes(hasTestTag(FolderHubTestTags.Unfiled)).assertCountEquals(0)
        assertEquals(bounds(FolderHubTestTags.tile(2L)).top, bounds(FolderHubTestTags.tile(1L)).top)
    }

    @Test
    fun b2TwoColumnsUpTo13OneFrom15EqualLineHeightAndAnEllipsisedLongName() {
        val folders = listOf(folder(7L, LONG_NAME), folder(8L, "Dom"))
        listOf(360, 412).forEach { width ->
            listOf("pl", "de").forEach { locale ->
                listOf(1f, 1.3f, 1.5f, 2f).forEach { scale ->
                    show(Scene(folders, documentsIn(folders), width = width, scale = scale, locale = locale))
                    val at = "$width dp / $locale / $scale"
                    val long = bounds(FolderHubTestTags.tile(7L))
                    val dom = bounds(FolderHubTestTags.tile(8L))
                    if (scale < 1.5f) {
                        assertEquals("$at: one line", long.top, dom.top)
                        assertEquals("$at: one height", long.height, dom.height, 0.5f)
                    } else {
                        assertTrue("$at: one column", dom.top >= long.bottom)
                        assertEquals("$at: full width", long.width, dom.width, 0.5f)
                    }
                    if (scale == 1f) {
                        val longName = nameLayout(7L)
                        assertEquals("$at: two lines", 2, longName.lineCount)
                        assertTrue("$at: ellipsis", longName.isLineEllipsized(1))
                        assertEquals("$at: Dom in one line", 1, nameLayout(8L).lineCount)
                    }
                }
            }
        }
    }

    @Test
    fun b2ATileKeepsTheSheetGapAboveTheNameAndTheCountDirectlyUnderItAtTheBottom() {
        // Sheet R8 b: squircle at the top, at least 12 dp (the probe's spacer) to the name, name
        // and count one block at the bottom of the tile; the tile is never under 104 dp.
        val folders = listOf(folder(8L, "Dom"), folder(9L, "Auto"), folder(7L, LONG_NAME), folder(10L, "Praca"))
        show(Scene(folders, documentsIn(folders), width = 360, scale = 1f))
        fun content(id: Long) =
            12f + 36f + 12f + part(FolderHubTestTags.Name, id).height + part(FolderHubTestTags.Count, id).height + 12f
        listOf(8L, 9L, 7L, 10L).forEach { id ->
            val name = part(FolderHubTestTags.Name, id)
            val count = part(FolderHubTestTags.Count, id)
            val tile = bounds(FolderHubTestTags.tile(id))
            assertTrue("tile $id: at least 104 dp (${tile.height})", tile.height >= 104f - 0.5f)
            val gap = name.top - (tile.top + 12f + 36f)
            assertTrue("tile $id: squircle -> name at least 12 dp ($gap)", gap >= 12f - 0.5f)
            assertEquals("tile $id: count top = name bottom", name.bottom, count.top, 0.5f)
            assertEquals("tile $id: block at the bottom (padding 12)", tile.bottom - 12f, count.bottom, 0.5f)
        }
        // Name A-Z: Auto | Dokumenty..., then Dom | Praca. A one-line tile is padding, squircle,
        // gap, name, count, padding (or the minimum); the two-line name grows its line by one name
        // line and Auto follows it.
        val dom = bounds(FolderHubTestTags.tile(8L))
        assertEquals("one-line tile at 360 dp / 1.0", maxOf(104f, content(8L)), dom.height, 0.5f)
        assertEquals(1, nameLayout(8L).lineCount)
        val long = bounds(FolderHubTestTags.tile(7L))
        assertEquals(2, nameLayout(7L).lineCount)
        assertEquals("two-line tile = padding, squircle, 12 dp, name, count, padding", content(7L), long.height, 0.5f)
        assertTrue("two-line tile above the one-line tile", long.height > dom.height)
        assertEquals(long.height, bounds(FolderHubTestTags.tile(9L)).height, 0.5f)
        assertEquals(dom.height, bounds(FolderHubTestTags.tile(10L)).height, 0.5f)
    }

    private fun part(tag: String, folderId: Long): Rect = composeRule.onNode(
        hasTestTag(tag) and hasAnyAncestor(hasTestTag(FolderHubTestTags.tile(folderId))),
        useUnmergedTree = true
    ).fetchSemanticsNode().boundsInRoot

    @Test
    fun b5TheOptionsButtonCallsTheOptionsOnceAndNeverOpensTheFolder() {
        show(Scene(SIX_FOLDERS, documentsIn(SIX_FOLDERS) + unfiled(2)))
        val options = composeRule.onNodeWithTag(FolderHubTestTags.options(3L))
        val target = options.getUnclippedBoundsInRoot()
        assertTrue("48 dp target", (target.right - target.left) >= 48.dp && (target.bottom - target.top) >= 48.dp)
        options.performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(3L), optionClicks)
        assertEquals(emptyList<Long>(), folderClicks)
        val optionsLabel = string(R.string.cd_folder_options)
        listOf(FolderHubTestTags.Unfiled, FolderHubTestTags.NewFolder).forEach { tag ->
            composeRule.onAllNodes(
                hasContentDescription(optionsLabel) and hasAnyAncestor(hasTestTag(tag)),
                useUnmergedTree = true
            ).assertCountEquals(0)
            assertTrue(composeRule.onNodeWithTag(tag).fetchSemanticsNode().config
                .getOrNull(SemanticsActions.CustomActions).isNullOrEmpty())
        }
    }

    @Test
    fun b7LongPressAndSwipeOnATileDoNothing() {
        show(Scene(SIX_FOLDERS, documentsIn(SIX_FOLDERS) + unfiled(2)))
        val tag = FolderHubTestTags.tile(4L)
        val before = bounds(tag)
        val nodesBefore = composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
            .fetchSemanticsNodes().size
        assertFalse(
            "a tile has no long click",
            SemanticsActions.OnLongClick in composeRule.onNodeWithTag(tag).fetchSemanticsNode().config
        )
        // The folder tile, `Bez folderu` and `Nowy folder` (szukaj-b P3, 2026-12-17): all three ignore
        // a long hold and a sideways drag, so a guard moved behind `clickable` misses none of them.
        val tags = listOf(tag, FolderHubTestTags.Unfiled, FolderHubTestTags.NewFolder)
        val restingBounds = tags.associateWith(::bounds)
        tags.forEach { target ->
            composeRule.onNodeWithTag(target).performTouchInput { longClick() }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag(target).performTouchInput { swipeLeft() }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag(target).performTouchInput { swipeRight() }
            composeRule.waitForIdle()
        }
        assertEquals(emptyList<Long>(), folderClicks)
        assertEquals(emptyList<Long>(), optionClicks)
        assertEquals(emptyList<String>(), otherActions)
        assertEquals("the tile stays in place", before, bounds(tag))
        assertEquals("no tile moves", restingBounds, tags.associateWith(::bounds))
        assertEquals(
            "no selection bar and no reveal appear",
            nodesBefore,
            composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)).fetchSemanticsNodes().size
        )
    }

    @Test
    fun b8APinnedTileShowsThePinBeforeItsCountAndReadsPinned() {
        show(Scene(SIX_FOLDERS, documentsIn(SIX_FOLDERS)))
        val pinned = string(R.string.folder_pinned)
        val pin = pinGlyph(1L)
        pin.assertCountEquals(1)
        val count = composeRule.onNode(
            hasTestTag(FolderHubTestTags.Count) and hasAnyAncestor(hasTestTag(FolderHubTestTags.tile(1L))),
            useUnmergedTree = true
        ).fetchSemanticsNode().boundsInRoot
        assertTrue("pin before the count", pin.fetchSemanticsNodes().single().boundsInRoot.right <= count.left)
        assertTrue(description(FolderHubTestTags.tile(1L)).endsWith(", $pinned"))
        pinGlyph(3L).assertCountEquals(0)
        assertFalse(description(FolderHubTestTags.tile(3L)).contains(pinned))
    }

    @Test
    fun b9OneButtonNodePerTileWithTheFullNameCountAndAnOptionsAction() {
        val folders = listOf(folder(7L, LONG_NAME), folder(8L, "Dom"))
        listOf("pl", "de").forEach { locale ->
            folderClicks.clear()
            optionClicks.clear()
            show(Scene(folders, documentsIn(folders), width = 360, scale = 2f, locale = locale))
            val tile = composeRule.onNodeWithTag(FolderHubTestTags.tile(7L))
            val config = tile.fetchSemanticsNode().config
            assertEquals(Role.Button, config.getOrNull(SemanticsProperties.Role))
            val count = plural(R.plurals.folder_document_count, 1, locale)
            assertEquals("$LONG_NAME, $count", description(FolderHubTestTags.tile(7L)))
            val optionsLabel = string(R.string.cd_folder_options, locale)
            assertEquals(
                listOf(optionsLabel),
                composeRule.onNodeWithTag(FolderHubTestTags.options(7L)).fetchSemanticsNode().config
                    .getOrNull(SemanticsProperties.ContentDescription)
            )
            val action = config.getOrNull(SemanticsActions.CustomActions).orEmpty().single()
            assertEquals(optionsLabel, action.label)
            composeRule.runOnIdle { action.action() }
            assertEquals(listOf(7L), optionClicks)
            assertEquals(emptyList<Long>(), folderClicks)
            // TalkBack's activation is the node's click action; the tile's pointer filter
            // (no click after a long hold or a drag) must not stand in its way.
            tile.performSemanticsAction(SemanticsActions.OnClick)
            composeRule.waitForIdle()
            assertEquals("accessibility click opens the folder", listOf(7L), folderClicks)
            assertEquals(listOf(7L), optionClicks)
            val target =composeRule.onNodeWithTag(FolderHubTestTags.options(7L)).getUnclippedBoundsInRoot()
            listOf(FolderHubTestTags.Name, FolderHubTestTags.Count).forEach { part ->
                val text = composeRule.onNode(
                    hasTestTag(part) and hasAnyAncestor(hasTestTag(FolderHubTestTags.tile(7L))),
                    useUnmergedTree = true
                ).getUnclippedBoundsInRoot()
                val overlaps = text.left < target.right && target.left < text.right &&
                    text.top < target.bottom && target.top < text.bottom
                assertFalse("$locale: options target overlaps $part", overlaps)
            }
        }
    }

    @Test
    fun b10TheStatusLineShowsWhileAFilterIsActiveAndResets() {
        show(Scene(SIX_FOLDERS, documentsIn(SIX_FOLDERS) + unfiled(2), showFilters = setOf(FolderHubShowFilter.PINNED_ONLY)))
        val status = composeRule.onNodeWithTag(FolderHubTestTags.Status)
        status.assertExistsWithText(plural(R.plurals.folders_active_filters_status, 1, "pl"))
        status.performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("reset"), otherActions)

        show(Scene(SIX_FOLDERS, documentsIn(SIX_FOLDERS) + unfiled(2)))
        composeRule.onAllNodes(hasTestTag(FolderHubTestTags.Status)).assertCountEquals(0)

        // Every folder holds a document, so "empty folders" hides them all.
        show(Scene(SIX_FOLDERS, documentsIn(SIX_FOLDERS) + unfiled(2), showFilters = setOf(FolderHubShowFilter.EMPTY_FOLDERS)))
        SIX_FOLDERS.forEach { composeRule.onAllNodes(hasTestTag(FolderHubTestTags.tile(it.id))).assertCountEquals(0) }
        composeRule.onNodeWithTag(FolderHubTestTags.Unfiled).assertExistsNow()
        composeRule.onNodeWithTag(FolderHubTestTags.NewFolder).assertExistsNow()
        composeRule.onAllNodes(hasTestTag(FolderHubTestTags.Empty)).assertCountEquals(0)
        composeRule.onAllNodes(hasText(string(R.string.folders_empty_no_documents_title))).assertCountEquals(0)
    }

    @Test
    fun b11TheEmptyHubOffersOneCreateActionWithBezFolderuAboveItWhenUnfiledExist() {
        show(Scene(emptyList(), unfiled(3)))
        composeRule.onAllNodes(hasTestTag(FolderHubTestTags.NewFolder)).assertCountEquals(0)
        val unfiled = bounds(FolderHubTestTags.Unfiled)
        val title = composeRule.onNodeWithText(string(R.string.folders_empty_no_documents_title))
        assertTrue("Bez folderu above the empty hub", unfiled.bottom <= title.fetchSemanticsNode().boundsInRoot.top)
        composeRule.onNodeWithText(string(R.string.folders_empty_body)).assertExistsNow()
        composeRule.onNodeWithText(string(R.string.folders_empty_create_first_folder)).performClick()
        // The create sheet opens: its title is the only text of that key on screen (no dashed tile).
        composeRule.waitUntil(5_000) {
            // The sheet is its own window; match its title in the forced and the device locale.
            listOf(string(R.string.new_folder_title), composeRule.activity.getString(R.string.new_folder_title))
                .any { title ->
                    composeRule.onAllNodes(hasText(title), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
                }
        }

        show(Scene(emptyList(), emptyList()))
        composeRule.onAllNodes(hasTestTag(FolderHubTestTags.Unfiled)).assertCountEquals(0)
        composeRule.onNodeWithTag(FolderHubTestTags.Empty).assertExistsNow()
    }

    @Test
    fun b16ColumnsFollowTheWidthClassAndTheFontScale() {
        val expected = mapOf(1f to listOf(2, 3, 3, 4), 1.5f to listOf(1, 2, 2, 2), 2f to listOf(1, 2, 2, 2))
        expected.forEach { (scale, columns) ->
            listOf(599, 600, 839, 840).zip(columns).forEach { (width, count) ->
                show(Scene(SIX_FOLDERS, documentsIn(SIX_FOLDERS) + unfiled(2), width = width, scale = scale))
                val first = bounds(FolderHubTestTags.Unfiled)
                val inFirstLine = listOf(2L, 1L, 4L, 6L).count { boundsOrNull(FolderHubTestTags.tile(it))?.top == first.top }
                assertEquals("$width dp at $scale", count, 1 + inFirstLine)
            }
        }
    }

    private fun show(next: Scene) {
        folderClicks.clear()
        optionClicks.clear()
        otherActions.clear()
        if (scene == null) {
            scene = next
            composeRule.setContent { Host() }
        } else {
            composeRule.runOnIdle { scene = next }
        }
        composeRule.waitForIdle()
    }

    @androidx.compose.runtime.Composable
    private fun Host() {
        val current = scene ?: return
        DeviceConfigurationOverride(
            DeviceConfigurationOverride.FontScale(current.scale) then
                DeviceConfigurationOverride.Locales(LocaleList(current.locale))
        ) {
            // The width is forced at one pixel per dp: `ForcedSize` scales the density to fit
            // 840 dp on the emulator and lands a fraction under 840 dp, in the Medium class.
            val fontScale = LocalDensity.current.fontScale
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
            Box(Modifier.requiredSize(current.width.dp, 900.dp)) {
            ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
                BeamScreenTheme(BeamScreen.Folders) {
                    Box(Modifier.background(BeamColors.current.bg)) {
                        FolderHubContent(
                            data = FolderHubData(current.documents, current.folders, emptyList(), isLoading = false),
                            search = FolderHubSearchInput("", FolderHubSearchUiState(), false, null, 0),
                            filters = FolderHubFilterInput(null, FolderUiSort.NAME_ASC, current.showFilters),
                            actions = actions,
                            bottomContentPadding = 0.dp
                        )
                    }
                }
            }
            }
            }
        }
    }

    private val actions = FolderHubActions(
        onResetFolderFilters = { otherActions += "reset" },
        onFilterActionAvailableChanged = {},
        onSearchClose = { otherActions += "searchClose" },
        onQuickFilterSelected = { otherActions += "quickFilter" },
        onDocumentListFilterSelected = { otherActions += "list:$it" },
        onDocumentPressStart = { otherActions += "press" },
        onDocumentAction = { otherActions += "document" },
        thumbnails = ThumbnailCallbacks(),
        onFolderClick = { folderClicks += it.id },
        onFolderOptionsClick = { optionClicks += it.id },
        onCreateFolder = { otherActions += "create" },
        onCreateFolderFromSearch = { otherActions += "createFromSearch" }
    )

    private fun bounds(tag: String): Rect = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun boundsOrNull(tag: String): Rect? =
        composeRule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().firstOrNull()?.boundsInRoot

    private fun pinGlyph(folderId: Long) = composeRule.onAllNodes(
        hasTestTag(FolderHubTestTags.Pin) and hasAnyAncestor(hasTestTag(FolderHubTestTags.tile(folderId))),
        useUnmergedTree = true
    )

    private fun description(tag: String): String =
        composeRule.onNodeWithTag(tag).fetchSemanticsNode().config
            .getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()

    private fun nameLayout(folderId: Long): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNode(
            hasTestTag(FolderHubTestTags.Name) and hasAnyAncestor(hasTestTag(FolderHubTestTags.tile(folderId))),
            useUnmergedTree = true
        ).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    private fun SemanticsNodeInteraction.assertExistsWithText(text: String) {
        assertExistsNow()
        assertTrue(composeRule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty())
    }

    private fun SemanticsNodeInteraction.assertExistsNow() {
        fetchSemanticsNode()
    }

    private fun resources(locale: String) = composeRule.activity.createConfigurationContext(
        Configuration(composeRule.activity.resources.configuration).apply { setLocale(Locale.forLanguageTag(locale)) }
    ).resources

    private fun string(id: Int, locale: String = "pl"): String = resources(locale).getString(id)

    private fun plural(id: Int, count: Int, locale: String): String =
        resources(locale).getQuantityString(id, count, count)

    private companion object {
        const val LONG_NAME = "Dokumenty podatkowe za rok 2025!"

        val SIX_FOLDERS = listOf(
            folder(1L, "Zeta", pinned = true),
            folder(2L, "Alpha", pinned = true),
            folder(3L, "Delta"),
            folder(4L, "Bravo"),
            folder(5L, "Echo"),
            folder(6L, "Charlie")
        )

        fun folder(id: Long, name: String, pinned: Boolean = false) =
            FolderItem(id = id, name = name, createdAt = id, isPinned = pinned)

        fun documentsIn(folders: List<FolderItem>) = folders.map { document(100L + it.id, it.id, it.name) }

        fun unfiled(count: Int) = (1..count).map { document(200L + it, null, null) }

        fun document(id: Long, folderId: Long?, folderName: String?) = DocumentUiModel(
            id = id,
            fileName = "Synthetic $id.pdf",
            displayName = "Synthetic $id",
            createdAtMillis = id,
            formattedDate = "1.01.2026",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "file:///synthetic/$id.pdf",
            formattedSize = "1 KB",
            ocrStatus = OcrStatus.NONE,
            extractedText = null,
            folderId = folderId,
            folderName = folderName
        )
    }
}
