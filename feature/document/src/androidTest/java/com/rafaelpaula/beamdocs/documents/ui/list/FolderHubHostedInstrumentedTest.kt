package com.rafaelpaula.beamdocs.documents.ui.list

import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubTestTags
import com.rafaelpaula.beamdocs.folders.domain.model.FolderException
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.transform
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The `Foldery` hub inside the hosted Dokumenty tab ([DocumentsHostedRouteScene]): open and create
 * (B3, B4), the folder options chain on a library fake that keeps folders and documents together
 * (B6), loading and a failed read (B12, hosted part) and tab reselect (B14). Synthetic names only.
 */
@RunWith(AndroidJUnit4::class)
class FolderHubHostedInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = DocumentsHostedRouteScene(composeRule)

    @After
    fun tearDown() = scene.tearDown()

    @Test
    fun b3ATileOpensItsFolderAndBezFolderuTheNestedListAndBackReturnsToFoldery() {
        showFoldery()
        tile(ALPHA).performClick()
        scene.settle()
        assertEquals(setOf(2L, 4L, 5L), visibleCards())
        assertEquals("the hub is not drawn in the folder", 0, scene.count(hasTestTag(FolderHubTestTags.Grid)))
        scene.back()
        segmentFolders().assertIsSelected()
        tile(ALPHA).assertExists()

        composeRule.onNodeWithTag(FolderHubTestTags.Unfiled).performClick()
        scene.settle()
        assertEquals(DocumentsHostedRouteScene.LIST, scene.currentRoute())
        assertEquals(listOf(DocumentListFilter.UNASSIGNED), scene.openedLists)
        assertEquals(setOf(1L, 3L), visibleCards())
        scene.back()
        assertEquals(DocumentsHostedRouteScene.FOLDERS, scene.currentRoute())
        segmentFolders().assertIsSelected()
        composeRule.onNodeWithTag(FolderHubTestTags.Unfiled).assertExists()
    }

    @Test
    fun b4NowyFolderCreatesOnceOpensTheFolderAndRejectionOrFailureKeepTheHub() {
        showFoldery()
        openCreateSheet()
        scene.dismissSheet()
        assertEquals("a dismissed sheet creates nothing", emptyList<String>(), scene.library.writes)
        assertEquals(0, scene.count(hasSetTextAction()))

        createFolder(GAMMA)
        assertEquals(listOf("create"), scene.library.writes)
        val gamma = FolderFilter.Folder(GAMMA_ID, GAMMA)
        assertEquals("the new folder is open", gamma, scene.viewModel.currentFilter.value)
        assertEquals(0, scene.count(hasTestTag(FolderHubTestTags.Grid)))
        scene.dismissSnackbar()
        scene.back()
        segmentFolders().assertIsSelected()
        tile(GAMMA_ID).assertExists()
        assertEquals("no tile is outlined", 0, scene.count(hasTestTag(FolderHubTestTags.Outline)))

        scene.library.createFailure = FolderException.FolderAlreadyExists(GAMMA)
        createFolder(GAMMA)
        assertTrue(scene.shownMessages.contains(scene.string(R.string.error_folder_already_exists)))
        composeRule.onNodeWithTag(FolderHubTestTags.Grid).assertExists()
        assertEquals(FolderFilter.All, scene.viewModel.currentFilter.value)
        scene.dismissSnackbar()

        scene.library.createFailure = IOException("synthetic write failure")
        createFolder("Synthetic Delta")
        assertTrue(scene.shownMessages.contains(scene.string(R.string.error_folder_create_failed)))
        composeRule.onNodeWithTag(FolderHubTestTags.Grid).assertExists()
        assertEquals(listOf("create", "create", "create"), scene.library.writes)
        assertEquals(FOLDERS.size + 1, scene.library.folders.value.size)
    }

    /**
     * B6 (szukaj-b P3, Rafael 2026-12-17 "Napraw kafle w tym PR"): a press on a tile's three dots held
     * past the long-press timeout still opens that folder's options; only the tile's own long press
     * does nothing (D5).
     */
    @Test
    fun b6ASlowPressOnATilesThreeDotsOpensThatFoldersOptions() {
        showFoldery()
        options(ALPHA).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + SLOW_PRESS_EXTRA_MILLIS)
            up()
        }
        scene.settle()
        scene.assertSheetFor(ALPHA_NAME, documents = 3)
        assertEquals("opening the options writes nothing", emptyList<String>(), scene.library.writes)
        assertEquals("the hub stays under the sheet", DocumentsHostedRouteScene.FOLDERS, scene.currentRoute())
    }

    @Test
    fun b6TheOptionsButtonOpensTheSheetAndOnlyAConfirmedDeleteWrites() {
        showFoldery()
        options(ALPHA).performClick()
        scene.settle()
        assertEquals("opening the options writes nothing", emptyList<String>(), scene.library.writes)
        assertSheet(name = ALPHA_NAME, count = 3, pinLabel = R.string.folder_pin)
        scene.dismissSheet()
        assertEquals("a dismissed sheet leaves nothing pending", 0, sheetCount())

        options(BETA).performClick()
        scene.settle()
        assertSheet(name = BETA_NAME, count = 1, pinLabel = R.string.folder_unpin)
        scene.dismissSheet()

        scene.library.countFailure = IOException("synthetic count failure")
        options(ALPHA).performClick()
        scene.settle()
        assertTrue(scene.shownMessages.contains(scene.string(R.string.error_load_failed)))
        assertEquals("a failed count opens no sheet", 0, sheetCount())
        scene.dismissSnackbar()
        scene.library.countFailure = null

        openSheetAction(ALPHA, R.string.rename)
        composeRule.onNodeWithText(scene.string(R.string.rename_folder_title)).assertExists()
        composeRule.onNodeWithText(scene.string(R.string.cancel)).performClick()
        scene.settle()
        openSheetAction(ALPHA, R.string.delete)
        composeRule.onNodeWithText(scene.string(R.string.delete_folder_title)).assertExists()
        composeRule.onNodeWithText(scene.string(R.string.cancel)).performClick()
        scene.settle()
        assertEquals("cancelling rename or delete writes nothing", emptyList<String>(), scene.library.writes)

        scene.library.deleteFailure = IOException("synthetic delete failure")
        confirmDelete(ALPHA)
        assertTrue(scene.shownMessages.contains(scene.string(R.string.error_delete_failed)))
        tile(ALPHA).assertExists()
        assertEquals(listOf(7L, 7L, 7L), folderOf(2L, 4L, 5L))
        assertTrue(scene.library.folders.value.any { it.id == ALPHA })
        scene.dismissSnackbar()

        scene.library.deleteFailure = null
        confirmDelete(ALPHA)
        assertEquals(listOf("delete-keeping:7", "delete-keeping:7"), scene.library.writes)
        assertEquals(0, scene.count(hasTestTag(FolderHubTestTags.tile(ALPHA))))
        assertEquals(listOf<Long?>(null, null, null), folderOf(2L, 4L, 5L))
        composeRule.onNodeWithTag(FolderHubTestTags.Unfiled).performClick()
        scene.settle()
        assertEquals(setOf(1L, 2L, 3L, 4L, 5L), visibleCards())
    }

    @Test
    fun b12LoadingShowsFourSkeletonTilesInTwoColumnsThenTheGridAndAFailedReadOffersRetry() =
        loadingThenFailedRead(fontScale = 1f, columns = 2)

    @Test
    fun b12LoadingAtFontScale15ShowsFourSkeletonTilesInOneColumn() =
        loadingThenFailedRead(fontScale = 1.5f, columns = 1)

    @Test
    fun b12InDarkTheSkeletonTileStandsOutFromThePageByAtLeast107() {
        // Rafael 2026-12-10, variant b: the hub's skeleton tile is filled with `surface-low`; the
        // check reads the drawn pixels, the tile's centre against the page between the columns.
        showHosted(fontScale = 1f, themeMode = ThemeMode.DARK) { library ->
            library.documents.librarySource = MutableStateFlow(0).transform<Int, List<DocumentItem>> { }
        }
        segmentFolders().performClick()
        scene.settle()
        val tiles = composeRule.onAllNodesWithTag(FolderHubTestTags.Skeleton, useUnmergedTree = true)
            .fetchSemanticsNodes().map { it.boundsInRoot }.sortedWith(compareBy({ it.top }, { it.left }))
        assertEquals(4, tiles.size)
        val (first, second) = tiles[0] to tiles[1]
        assertEquals("two skeletons in the first line", first.top, second.top)
        val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val y = first.center.y.toInt()
        val skeleton = image.getPixel(first.center.x.toInt(), y)
        val page = image.getPixel(((first.right + second.left) / 2f).toInt(), y)
        val ratio = contrastRatio(skeleton, page)
        val raw = "skeleton #%06X, page #%06X, ratio %.3f".format(skeleton and 0xFFFFFF, page and 0xFFFFFF, ratio)
        assertTrue("dark skeleton tile against the page at least 1.07:1 ($raw)", ratio >= 1.07)
        println("S3B3B B12 dark $raw")
    }

    private fun contrastRatio(a: Int, b: Int): Double {
        fun channel(c: Int): Double = (c / 255.0).let { if (it <= 0.03928) it / 12.92 else Math.pow((it + 0.055) / 1.055, 2.4) }
        fun luminance(c: Int): Double =
            0.2126 * channel(AndroidColor.red(c)) + 0.7152 * channel(AndroidColor.green(c)) + 0.0722 * channel(AndroidColor.blue(c))
        val (l1, l2) = luminance(a) to luminance(b)
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    private fun loadingThenFailedRead(fontScale: Float, columns: Int) {
        run {
            val reads = MutableStateFlow<Read>(Read.Hold)
            showHosted(fontScale) { library ->
                library.documents.librarySource = reads.transform { read ->
                    when (read) {
                        is Read.Documents -> emit(read.items)
                        Read.Fail -> throw IOException("synthetic read failure")
                        Read.Hold -> Unit
                    }
                }
            }
            segmentFolders().performClick()
            scene.settle()
            val at = "font scale $fontScale"
            assertEquals("$at: four skeletons", 4, scene.count(hasTestTag(FolderHubTestTags.Skeleton)))
            assertEquals("$at: no folder tile", 0, scene.count(hasTestTag(FolderHubTestTags.tile(ALPHA))))
            assertEquals("$at: no Nowy folder", 0, scene.count(hasTestTag(FolderHubTestTags.NewFolder)))
            val tops = composeRule.onAllNodesWithTag(FolderHubTestTags.Skeleton, useUnmergedTree = true)
                .fetchSemanticsNodes().map { it.boundsInRoot.top }
            assertEquals("$at: $columns per line", 4 / columns, tops.distinct().size)

            reads.value = Read.Documents(seed())
            scene.settle()
            assertEquals("$at: skeletons gone", 0, scene.count(hasTestTag(FolderHubTestTags.Skeleton)))
            tile(ALPHA).assertExists()
            composeRule.onNodeWithTag(FolderHubTestTags.NewFolder).assertExists()

            reads.value = Read.Fail
            scene.settle()
            assertEquals(0, scene.count(hasTestTag(FolderHubTestTags.Skeleton)))
            assertEquals(0, scene.count(hasTestTag(FolderHubTestTags.NewFolder)))
            reads.value = Read.Documents(seed())
            composeRule.onNodeWithText(scene.string(R.string.retry)).performClick()
            scene.settle()
            segmentFolders().assertIsSelected()
            tile(ALPHA).assertExists()
        }
    }

    @Test
    fun b14OneReselectScrollsTheHubToTheTopAndNothingReplays() {
        showFoldery(folders = MANY_FOLDERS, documents = MANY_FOLDERS.map { document(it.id, it.id) })
        scrollHubDown()
        scene.reselect()
        assertEquals("the reselect scrolled to the top", 0f, hubOffset())

        scrollHubDown()
        tile(visibleFolderId()).performClick()
        scene.settle()
        scene.back()
        assertEquals("position after a return (base: $BASE_RETURN_OFFSET)", BASE_RETURN_OFFSET, hubOffset())
        scrollHubDown()
        val scrolled = hubOffset()
        scene.settle()
        assertEquals("scrolling afterwards is not undone", scrolled, hubOffset())

        tile(visibleFolderId()).performClick()
        scene.settle()
        scene.reselect()
        scene.back()
        assertEquals("a reselect in a drill-down does not scroll the hub", BASE_RETURN_OFFSET, hubOffset())
    }

    private sealed interface Read {
        data class Documents(val items: List<DocumentItem>) : Read
        data object Fail : Read
        data object Hold : Read
    }

    private fun showFoldery(folders: List<FolderItem> = FOLDERS, documents: List<DocumentItem> = seed()) {
        scene.start(folders = folders, documents = documents)
        segmentFolders().performClick()
        scene.settle()
    }

    private fun showHosted(
        fontScale: Float,
        themeMode: ThemeMode = ThemeMode.SYSTEM,
        prepare: (FolderLibraryFake) -> Unit
    ) {
        val density = composeRule.activity.resources.displayMetrics.density
        scene.start(folders = FOLDERS, documents = seed(), prepare = prepare) { content ->
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                ScannerAppTheme(themeMode = themeMode) { content() }
            }
        }
    }

    private fun openCreateSheet() {
        composeRule.onNodeWithTag(FolderHubTestTags.NewFolder).performClick()
        scene.settle()
        assertEquals("the create sheet is open", 1, scene.count(hasSetTextAction()))
    }

    private fun createFolder(name: String) {
        openCreateSheet()
        composeRule.onNode(hasSetTextAction()).performTextInput(name)
        composeRule.onNodeWithText(scene.string(R.string.smart_create_folder)).performClick()
        scene.settle()
    }

    private fun assertSheet(name: String, count: Int, pinLabel: Int) {
        assertEquals(1, sheetCount())
        composeRule.onNodeWithText(scene.string(pinLabel)).assertExists()
        composeRule.onNodeWithText(scene.string(R.string.delete)).assertExists()
        assertTrue("$name in the sheet", scene.count(hasText(name)) >= 2)
        assertTrue("its count in the sheet", scene.count(hasText(scene.plural(R.plurals.folder_document_count, count))) >= 2)
    }

    private fun sheetCount(): Int = scene.count(hasText(scene.string(R.string.rename)))

    private fun openSheetAction(folderId: Long, label: Int) {
        options(folderId).performClick()
        scene.settle()
        composeRule.onNodeWithText(scene.string(label)).performClick()
        scene.settle()
    }

    private fun confirmDelete(folderId: Long) {
        openSheetAction(folderId, R.string.delete)
        composeRule.onNodeWithText(scene.string(R.string.delete_folder_action)).performClick()
        scene.settle()
    }

    private fun folderOf(vararg ids: Long): List<Long?> =
        ids.map { id -> scene.library.documents.documents.value.first { it.id == id }.folderId }

    private fun scrollHubDown() {
        composeRule.onNodeWithTag(FolderHubTestTags.Grid).performScrollToIndex(SCROLL_LINE)
        scene.settle()
        assertTrue("scrolled away from the top", hubOffset() > 0f)
    }

    /** The hub list's scroll offset in pixels, from its scroll semantics. */
    private fun hubOffset(): Float =
        composeRule.onNodeWithTag(FolderHubTestTags.Grid).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)!!.value()

    /** The id of a folder tile fully inside the hub's viewport. */
    private fun visibleFolderId(): Long {
        val grid = composeRule.onNodeWithTag(FolderHubTestTags.Grid).fetchSemanticsNode().boundsInRoot
        return MANY_FOLDERS.map { it.id }.first { id ->
            val nodes = composeRule.onAllNodes(hasTestTag(FolderHubTestTags.tile(id))).fetchSemanticsNodes()
            nodes.isNotEmpty() && nodes.single().boundsInRoot.let { it.top >= grid.top && it.bottom <= grid.bottom }
        }
    }

    private fun visibleCards(): Set<Long> =
        (1L..40L).filter { scene.count(hasTestTag(DocumentListTestTags.card(it))) > 0 }.toSet()

    private fun segmentFolders(): SemanticsNodeInteraction = composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders)

    private fun tile(id: Long): SemanticsNodeInteraction = composeRule.onNodeWithTag(FolderHubTestTags.tile(id))

    private fun options(id: Long): SemanticsNodeInteraction = composeRule.onNodeWithTag(FolderHubTestTags.options(id))

    private companion object {
        const val ALPHA = 7L
        const val BETA = 8L
        const val ALPHA_NAME = "Synthetic Alpha"
        const val BETA_NAME = "Synthetic Beta"
        const val SLOW_PRESS_EXTRA_MILLIS = 300L
        const val GAMMA = "Synthetic Gamma"
        const val GAMMA_ID = 9L
        const val SCROLL_LINE = 8

        /**
         * The hub's position after opening a folder and returning: the top. Recorded on the base
         * 09340c8a on D1 (2026-12-10, probe: 30 folders, scrolled to item 12 = 6000.0, then open a
         * folder and Back): 500.0, which is the lazy list's estimate for item 1 at offset 0. Item 0
         * there is the hidden selection bar, zero high, so item 1 is the first row on screen: the
         * visual top. The grid has no zero-high item before the first line, so the same top reads 0.
         */
        const val BASE_RETURN_OFFSET = 0f

        val FOLDERS = listOf(
            FolderItem(ALPHA, ALPHA_NAME, 1L),
            FolderItem(BETA, BETA_NAME, 2L, isPinned = true)
        )
        val MANY_FOLDERS = (1L..30L).map { id -> FolderItem(id, "Synthetic Folder %02d".format(id), id) }

        /** 1 and 3 unfiled; 2, 4 and 5 in Alpha; 6 in Beta. */
        fun seed(): List<DocumentItem> = listOf(
            document(1L, null), document(2L, ALPHA), document(3L, null),
            document(4L, ALPHA), document(5L, ALPHA), document(6L, BETA)
        )

        fun document(id: Long, folderId: Long?): DocumentItem =
            viewModelTestDocument(id = id, thumbnailRef = null, folderId = folderId)
    }
}
