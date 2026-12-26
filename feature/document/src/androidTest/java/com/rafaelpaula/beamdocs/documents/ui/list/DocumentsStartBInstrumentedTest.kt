package com.rafaelpaula.beamdocs.documents.ui.list

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import com.rafaelpaula.beamdocs.documents.ui.list.home.HOME_SKELETON_DELAY_MS
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeLatestScan
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderSummary
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Start in Redesign B (step 2 slice 2.1): the production `DocumentsScreen` of Start inside its
 * `BeamScreenTheme(BeamScreen.Start)` under the default root theme, with a controlled state.
 * Emulator `BeamDocs_D1` only, synthetic documents. Every expected colour is a hex literal from
 * `docs/design.md` (`redesignB`, the page under Search included), never read from
 * the registry or a palette, so a wrong pick cannot move the expectation.
 *
 * Points per AC1, light and dark: the page background beside a card, the card's `surface`, its
 * `border-soft` outline (equal to `divider`) and the page-coloured gap above it (S3-B2b), the fill of
 * a selected card (`BeamStateLayer.selectedContainerSoft`: `surface` blended halfway to
 * `selected-container`) and the due-date tile (2.2); the card-shaped skeleton (`groupInset` with its
 * alpha on the page), the empty state and the error state with exactly one `RetryClick`; the Search
 * overlay over Start in Redesign B, its visibility report, and no "no results" message
 * while the query result is loading or failed. Text and links read `primary-label` (D4d), not the
 * `primary` fill: the "view all" link of the recent section and the empty Start's Import PDF label.
 */
@RunWith(AndroidJUnit4::class)
class DocumentsStartBInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var mode by mutableStateOf(ThemeMode.LIGHT)
    private var uiState by mutableStateOf<DocumentsUiState>(success())
    private var selectedIds by mutableStateOf(emptySet<Long>())
    private var query by mutableStateOf("")
    private var hosted by mutableStateOf(true)
    private val actions = mutableListOf<DocumentsAction>()
    private val overlayReports = mutableListOf<Boolean>()

    private val density: Float get() = composeRule.density.density

    @Test
    fun resultPointsAreRedesignBInBothModes() {
        setScene()
        MODES.forEach { (chosen, dark) ->
            update { mode = chosen; selectedIds = emptySet() }
            val b = if (dark) B_DARK else B_LIGHT
            val rows = rows()
            val image = capture()
            val third = rows[2]
            // A card (S3-B2b): the page margin beside it is page background, its inside is `surface`,
            // its top edge is the 1 dp `border-soft` outline, and the 8 dp gap above it (part of the
            // row's own bounds) is page background again: no hairline between cards.
            assertPixel("$chosen page background", b.background, image, third.left - 2.dp.px, third.center.y)
            assertPixel("$chosen card surface", b.surface, image, third.left + CARD_SAMPLE_X.px, third.center.y)
            val gapTop = third.top
            assertPixel("$chosen gap between cards", b.background, image, third.left + CARD_SAMPLE_X.px, gapTop + 4.dp.px)
            val outlineRows = column(image, third.left + CARD_SAMPLE_X.px, gapTop + CARD_GAP.px)
            assertTrue(
                "$chosen card outline ${outlineRows.map(::hex)} has no ${hex(b.divider.toArgb())}",
                b.divider.toArgb() in outlineRows
            )
            val due = bounds(composeRule.onNodeWithTag(DocumentListTestTags.HomeTileDueDates))
            assertPixel("$chosen due-date tile", b.dueTile, image, due.left + 12.dp.px, due.center.y)

            update { selectedIds = setOf(1L) }
            val selected = rows().first()
            assertPixel(
                "$chosen selected row",
                lerp(b.surface, b.selectedContainer, 0.5f),
                capture(),
                // The gap between the tray and the text column, inside the card fill.
                selected.left + CARD_SAMPLE_X.px,
                selected.center.y,
                tolerance = 2
            )
        }
    }

    @Test
    fun theViewAllLinkReadsThePrimaryLabelRoleInBothModes() {
        uiState = success(total = Documents.size + 1)
        setScene()
        MODES.forEach { (chosen, dark) ->
            update { mode = chosen }
            val b = if (dark) B_DARK else B_LIGHT
            val link = composeRule.onNode(hasText(string(R.string.home_view_all_short)), useUnmergedTree = true)
            assertTrue("$chosen view all link in ${hex(b.primaryLabel.toArgb())}", contains(link, b.primaryLabel))
            val heading = composeRule.onNode(hasText(string(R.string.recent_documents)), useUnmergedTree = true)
            assertTrue("$chosen section heading in on-surface", contains(heading, b.onSurface))
            val title = composeRule.onNode(hasText("BeamDocs") and hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar)))
            assertTrue("$chosen BeamDocs mark in on-surface", contains(title, b.onSurface))
        }
    }

    /**
     * AC5 of slice 2.2: each bento tile, the search field and the `Dodaj plik` square read their B role
     * (`last-scan-tile-container`, the due-date tile per mode, `surface` with `border-soft`, the
     * `bez-folderu` circle, `primary-container`), light and dark.
     */
    @Test
    fun bentoSearchFieldAndAddFileReadRedesignBRolesInBothModes() {
        uiState = bentoSuccess()
        setScene()
        MODES.forEach { (chosen, dark) ->
            update { mode = chosen }
            val b = if (dark) B_DARK else B_LIGHT
            val image = capture()
            val scan = bounds(composeRule.onNodeWithTag(DocumentListTestTags.HomeTileLastScan))
            assertPixel("$chosen last-scan tile", b.lastScanTile, image, scan.left + 12.dp.px, scan.bottom - 6.dp.px)
            val due = bounds(composeRule.onNodeWithTag(DocumentListTestTags.HomeTileDueDates))
            assertPixel("$chosen due-date tile", b.dueTile, image, due.left + 12.dp.px, due.center.y)
            val phone = bounds(composeRule.onNodeWithTag(DocumentListTestTags.HomeTileOnThisPhone))
            assertPixel("$chosen on-this-phone tile", b.surface, image, phone.left + 12.dp.px, phone.center.y)
            assertTrue("$chosen on-this-phone outline", b.divider.toArgb() in column(image, phone.center.x, phone.top))
            val unfiled = bounds(composeRule.onNodeWithTag(DocumentListTestTags.HomeTileUnfiled))
            assertPixel("$chosen unfiled tile", b.surface, image, unfiled.left + 12.dp.px, unfiled.center.y)
            assertPixel("$chosen unfiled arrow circle", b.unfiledCircle, image, unfiled.right - 16.dp.px, unfiled.center.y - 12.dp.px)
            val field = bounds(composeRule.onNodeWithTag(DocumentListTestTags.HomeSearchField))
            assertPixel("$chosen search field", b.surface, image, field.right - 12.dp.px, field.center.y)
            val add = bounds(composeRule.onNodeWithContentDescription(string(R.string.home_add_file)))
            assertPixel("$chosen add file square", b.primaryContainer, image, add.left + 6.dp.px, add.center.y)
        }
    }

    @Test
    fun skeletonEmptyAndErrorAreRedesignBAndRetrySendsOneAction() {
        composeRule.mainClock.autoAdvance = false
        uiState = DocumentsUiState.Loading
        setScene()
        MODES.forEach { (chosen, dark) ->
            val b = if (dark) B_DARK else B_LIGHT
            mode = chosen
            uiState = DocumentsUiState.Loading
            composeRule.mainClock.advanceTimeBy(HOME_SKELETON_DELAY_MS + FRAME_MILLIS)
            val row = bounds(composeRule.onAllNodesWithTag(DocumentListTestTags.HomeLoadingSkeletonRow)[0])
            // The tray-sized slot of the card-shaped skeleton row (S3-B2b), at its centre: on a card the
            // block is opaque `surfaceRaised`, the loaded card's tray role (e7f163c1).
            val block = b.surfaceRaised
            assertPixel(
                "$chosen skeleton block", block, capture(),
                row.left + SKELETON_TRAY_CENTER_X.px, row.center.y, tolerance = 2
            )

            uiState = DocumentsUiState.Empty()
            composeRule.mainClock.advanceTimeBy(SETTLE_MILLIS)
            assertTrue("$chosen empty title", contains(composeRule.onNodeWithText(string(R.string.no_documents_title)), b.onSurface))
            assertTrue("$chosen empty body", contains(composeRule.onNodeWithText(string(R.string.empty_welcome_body)), b.textSub))
            val importLabel = composeRule.onNode(hasText(string(R.string.import_pdf)), useUnmergedTree = true)
            assertTrue("$chosen empty import label", contains(importLabel, b.onPrimaryContainer))
            val emptyTitle = bounds(composeRule.onNodeWithText(string(R.string.no_documents_title)))
            assertPixel("$chosen empty background", b.background, capture(), 2.dp.px, emptyTitle.center.y)

            uiState = DocumentsUiState.Error(R.string.error_load_failed)
            composeRule.mainClock.advanceTimeBy(SETTLE_MILLIS)
            val retry = composeRule.onNodeWithText(string(R.string.retry))
            val button = bounds(retry)
            val image = capture()
            assertPixel("$chosen retry button", b.primary, image, button.left + 6.dp.px, button.center.y)
            assertPixel("$chosen error background", b.background, image, 2.dp.px, button.center.y)
            actions.clear()
            retry.performClick()
            composeRule.mainClock.advanceTimeBy(SETTLE_MILLIS)
            assertEquals("$chosen retry actions", listOf<DocumentsAction>(DocumentsAction.RetryClick), actions.toList())
        }
    }

    @Test
    fun searchOverStartRendersRedesignBAndReportsItsVisibility() {
        setScene()
        MODES.forEach { (chosen, dark) ->
            update { mode = chosen; hosted = true; query = "" }
            composeRule.onNodeWithTag(DocumentListTestTags.HomeSearchField).performClick()
            composeRule.waitForIdle()
            assertEquals("$chosen open report", true, overlayReports.last())
            // With the keyboard up the first Back only hides it (szukaj-b P4), so the keyboard window
            // (which a root capture cannot copy) leaves while the overlay and its query stay. Without
            // a keyboard there is nothing to hide, and a Back would close Search.
            if (keyboardShown()) {
                composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
                composeRule.waitUntil(KEYBOARD_TIMEOUT_MILLIS) { !imeVisibleNow() }
            }
            composeRule.onNodeWithTag(DocumentListTestTags.SearchOverlay).assertExists()
            assertEquals("$chosen report with the keyboard hidden", true, overlayReports.last())
            val overlay = bounds(composeRule.onNodeWithTag(DocumentListTestTags.SearchOverlay))
            // Search renders Redesign B since `szukaj-b-screen` (2026-12-17).
            val expected = (if (dark) B_DARK else B_LIGHT).background
            assertPixel("$chosen overlay background", expected, capture(), overlay.center.x, overlay.bottom - 24.dp.px)

            update { hosted = false }
            assertEquals("$chosen report after the host left", false, overlayReports.last())
        }
    }

    /** Whether the soft keyboard is up, waiting a moment for one that is still coming up. */
    private fun keyboardShown(): Boolean =
        runCatching { composeRule.waitUntil(KEYBOARD_TIMEOUT_MILLIS) { imeVisibleNow() } }.isSuccess

    private fun imeVisibleNow(): Boolean {
        var shown = false
        composeRule.activityRule.scenario.onActivity { activity ->
            shown = ViewCompat.getRootWindowInsets(activity.window.decorView)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }
        return shown
    }

    @Test
    fun aLoadingOrFailedQueryShowsTheFieldWithoutANoResultsFlash() {
        composeRule.mainClock.autoAdvance = false
        query = QUERY
        setScene()
        listOf(DocumentsUiState.Loading, DocumentsUiState.Error(R.string.error_load_failed)).forEach { state ->
            uiState = state
            repeat(FRAMES_TO_WATCH) {
                composeRule.mainClock.advanceTimeByFrame()
                composeRule.onNodeWithTag(DocumentListTestTags.SearchOverlay).assertExists()
                composeRule.onNode(hasSetTextAction()).assertExists()
                composeRule.onNode(hasText(string(R.string.search_empty_for_query, QUERY), substring = true)).assertDoesNotExist()
            }
            assertEquals("$state report", true, overlayReports.last())
            val overlay = bounds(composeRule.onNodeWithTag(DocumentListTestTags.SearchOverlay))
            assertPixel("$state overlay background", B_LIGHT.background, capture(), overlay.center.x, overlay.bottom - 24.dp.px)
        }
    }

    private fun setScene() {
        composeRule.setContent { StartScene() }
    }

    @Composable
    private fun StartScene() {
        ScannerAppTheme(themeMode = mode) {
            Box(modifier = Modifier.size(width = 360.dp, height = 760.dp)) {
                if (hosted) {
                    BeamScreenTheme(BeamScreen.Start) {
                        val binding = binding(query)
                        DocumentsScreen(
                            binding = binding,
                            page = DocumentsPresentedPage(uiState = uiState, filters = binding.filters),
                            selectedIds = selectedIds,
                            overlays = DocumentsOverlayState(isScanning = false, isSaving = false),
                            onSearchOverlayChanged = { overlayReports += it }
                        )
                    }
                }
            }
        }
    }

    private fun update(block: () -> Unit) {
        composeRule.runOnIdle(block)
        composeRule.waitForIdle()
    }

    private fun rows(): List<Rect> = composeRule.onAllNodesWithTag(DocumentListTestTags.HomeRecentCard)
        .fetchSemanticsNodes().map { it.boundsInRoot }.sortedBy { it.top }
        .also { assertTrue("expected three rows, got ${it.size}", it.size == 3) }

    private fun bounds(node: androidx.compose.ui.test.SemanticsNodeInteraction): Rect = node.fetchSemanticsNode().boundsInRoot

    /** The pixels of [x] from two above [top] to two below it: a one-pixel outline lies among them. */
    private fun column(image: Bitmap, x: Float, top: Float): List<Int> =
        (top.toInt() - 2..top.toInt() + 2).map { image.getPixel(x.toInt(), it) }

    private fun capture(): Bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()

    private fun contains(node: androidx.compose.ui.test.SemanticsNodeInteraction, color: Color): Boolean {
        val image = node.captureToImage().asAndroidBitmap()
        val wanted = color.toArgb()
        for (y in 0 until image.height) for (x in 0 until image.width) if (image.getPixel(x, y) == wanted) return true
        return false
    }

    private fun assertPixel(label: String, expected: Color, image: Bitmap, x: Float, y: Float, tolerance: Int = 0) {
        val actual = image.getPixel(x.toInt(), y.toInt())
        val want = expected.toArgb()
        val distance = listOf(16, 8, 0).maxOf { shift -> abs((actual shr shift and 0xFF) - (want shr shift and 0xFF)) }
        assertTrue("$label: ${hex(actual)}, expected ${hex(want)} (tolerance $tolerance)", distance <= tolerance)
    }

    private fun hex(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun string(id: Int, value: String): String = composeRule.activity.getString(id, value)

    private val Dp.px: Float get() = value * density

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

    /** The `redesignB` roles the points read, written out from `docs/design.md`. */
    private class Roles(
        val background: Color,
        val surface: Color,
        val surfaceLow: Color,
        val surfaceMuted: Color,
        val surfaceRaised: Color,
        val divider: Color,
        val selectedContainer: Color,
        val onSurface: Color,
        val textSub: Color,
        val primary: Color,
        val primaryLabel: Color,
        val primaryContainer: Color,
        val onPrimaryContainer: Color,
        val lastScanTile: Color,
        val dueTile: Color,
        val unfiledCircle: Color
    )

    private companion object {
        const val FRAME_MILLIS = 16L
        const val SETTLE_MILLIS = 1_000L
        const val FRAMES_TO_WATCH = 30
        const val QUERY = "synthetic"

        val MODES = listOf(ThemeMode.LIGHT to false, ThemeMode.DARK to true)

        /** Inside a card, between the 48 dp tray (10 dp in) and the text column 14 dp after it. */
        val CARD_SAMPLE_X = 64.dp

        /** The 8 dp gap above every card after the first of a group. */
        val CARD_GAP = 8.dp

        /** The centre of the skeleton's tray slot: 10 dp padding plus half of 48 dp. */
        val SKELETON_TRAY_CENTER_X = 34.dp

        val B_LIGHT = Roles(
            background = Color(0xFFF2F5FC),
            surface = Color(0xFFFFFFFF),
            surfaceLow = Color(0xFFE6EBF5),
            surfaceMuted = Color(0xFFE6EBF5),
            surfaceRaised = Color(0xFFE6EBF5),
            divider = Color(0xFFDBE2F2),
            selectedContainer = Color(0xFFD6E2FF),
            onSurface = Color(0xFF0B1530),
            textSub = Color(0xFF3E4A66),
            primary = Color(0xFF1D4ED8),
            primaryLabel = Color(0xFF1D4ED8),
            primaryContainer = Color(0xFFD6E2FF),
            onPrimaryContainer = Color(0xFF0F2B80),
            lastScanTile = Color(0xFF1D4ED8),
            dueTile = Color(0xFFFFD43B),
            unfiledCircle = Color(0xFFCDD3E0)
        )
        val B_DARK = Roles(
            background = Color(0xFF0C0F17),
            surface = Color(0xFF151924),
            surfaceLow = Color(0xFF1B2030),
            surfaceMuted = Color(0xFF1B2030),
            surfaceRaised = Color(0xFF1B2030),
            divider = Color(0xFF252B3A),
            selectedContainer = Color(0xFF1E2C57),
            onSurface = Color(0xFFE8EBF2),
            textSub = Color(0xFFA7AEC2),
            primary = Color(0xFF3D6BF0),
            primaryLabel = Color(0xFF9DB8FF),
            primaryContainer = Color(0xFF1E2C57),
            onPrimaryContainer = Color(0xFFC9D6F2),
            lastScanTile = Color(0xFF1C2A52),
            dueTile = Color(0xFF151924),
            unfiledCircle = Color(0xFF262B38)
        )


        /** [total] above the three rows makes the recent section offer "view all". */
        fun success(total: Int = Documents.size) = DocumentsUiState.Success(
            documents = Documents,
            homeViewCounts = HomeViewCounts(all = total),
            reminderSummary = ReminderSummary(count = 2, mostUrgent = Reminder)
        )

        /** Every tile present: a scan outside the rows, due dates, the total and documents in no folder. */
        fun bentoSuccess() = success(total = 12).copy(
            homeViewCounts = HomeViewCounts(all = 12, unfiled = 4),
            homeLatestScan = HomeLatestScan(
                document = Documents.first().copy(id = 40L, displayName = "Synthetic scan"),
                day = DocumentListItem.DateAddedHeader(
                    java.time.LocalDate.of(2026, 11, 30),
                    DocumentListRelativeDay.Today
                )
            )
        )

        val Documents: List<DocumentUiModel> = (1..3).map { index ->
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

        val Reminder = DocumentReminderUiModel(
            reminderId = "reminder-1",
            documentId = 1L,
            title = "Synthetic reminder",
            documentName = "Synthetic document 1",
            dueDateIso = "2026-12-03",
            formattedDueDate = "3 Dec 2026",
            compactDueDate = "03.12",
            status = ReminderStatus.LATER
        )
    }
}

/** How long the soft keyboard may take to come up or go. */
private const val KEYBOARD_TIMEOUT_MILLIS = 3_000L
