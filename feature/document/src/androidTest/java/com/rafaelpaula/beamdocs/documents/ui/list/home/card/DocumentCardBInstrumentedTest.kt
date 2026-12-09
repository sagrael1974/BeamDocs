package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentCardBFixtures
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListDateContext
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListGrouping
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.buildDocumentListItems
import com.rafaelpaula.beamdocs.documents.ui.list.components.DocumentListGroupHeader
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.home.HOME_SKELETON_DELAY_MS
import com.rafaelpaula.beamdocs.documents.ui.list.home.HOME_SKELETON_BAR_TAG
import com.rafaelpaula.beamdocs.documents.ui.list.home.HOME_SKELETON_TRAY_TAG
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeLoadingContent
import com.rafaelpaula.beamdocs.documents.ui.list.documentListGapBefore
import com.rafaelpaula.beamdocs.documents.ui.list.components.spacing
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * S3-B2b: the shared B document card (container, 48x58 tray, row-end star and menu, heading edge,
 * Start skeleton) next to the Quiet Professional row it replaces only under Redesign B. Synthetic
 * documents, Compose instrumentation on `BeamDocs_D1` / `BeamDocs_D2`; the font scale is an override
 * of the density (`FontScale`), the system scale is the capture test's business.
 */
@RunWith(AndroidJUnit4::class)
class DocumentCardBInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private class Roles(
        val bg: Color,
        val surface: Color,
        val surfaceRaised: Color,
        val borderSoft: Color,
        val selectedSoft: Color,
        val primary: Color
    )

    private var mode by mutableStateOf(ThemeMode.LIGHT)
    private var useB by mutableStateOf(true)
    private var fontScale by mutableStateOf(1f)
    private var content by mutableStateOf<@Composable () -> Unit>({})
    private lateinit var roles: Roles
    private val density: Float get() = composeRule.density.density
    private val Dp.px: Float get() = value * density

    private val clicks = mutableListOf<String>()
    private val actions = mutableListOf<DocumentsAction>()
    private val menuStates = mutableListOf<Boolean>()

    private val context get() = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
    private val fixtures get() = DocumentCardBFixtures.entries(context)

    private fun setScene() {
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                ScannerAppTheme(themeMode = mode) {
                    if (useB) {
                        BeamScreenTheme(BeamScreen.Folders) { Page() }
                    } else {
                        Page()
                    }
                }
            }
        }
    }

    @Composable
    private fun Page() {
        val palette = BeamColors.current
        val primary = MaterialTheme.colorScheme.primary
        val soft = BeamStateLayer.current.selectedContainerSoft
        SideEffect {
            roles = Roles(palette.bg, palette.surface, palette.surfaceRaised, palette.borderSoft, soft, primary)
        }
        Box(modifier = Modifier.fillMaxSize().background(palette.bg)) {
            Column(modifier = Modifier.padding(horizontal = PAGE_MARGIN)) { content() }
        }
    }

    private fun show(dark: Boolean = false, b: Boolean = true, scale: Float = 1f, body: @Composable () -> Unit) {
        mode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT
        useB = b
        fontScale = scale
        content = body
        if (!composeRuleStarted) {
            setScene()
            composeRuleStarted = true
        }
        composeRule.waitForIdle()
    }

    private var composeRuleStarted = false

    @Composable
    private fun Card(
        document: DocumentUiModel,
        tag: String,
        selected: Boolean = false,
        selectionMode: Boolean = false,
        gapAbove: Boolean = false,
        presentation: DocumentCardPresentation = DocumentCardPresentation.Standard,
        reminder: DocumentReminderUiModel? = null
    ) {
        HomeDocumentCard(
            document = document,
            callbacks = DocumentCardCallbacks(
                onClick = { clicks += "open-${document.id}" },
                onLongClick = { clicks += "select-${document.id}" },
                onAction = { actions += it },
                onMenuExpandedChange = { menuStates += it }
            ),
            selection = DocumentCardSelection(isSelected = selected, isSelectionMode = selectionMode),
            reminder = reminder,
            presentation = presentation,
            showSeparatorAbove = gapAbove,
            modifier = Modifier.testTag(tag)
        )
    }

    // ---- B1 -----------------------------------------------------------------------------------

    @Test
    fun theSameStandardCardIsAContainerUnderBAndARowUnderQuietProfessional() {
        listOf(false, true).forEach { dark ->
            val doc = fixtures[3].doc.copy(isFavorite = false)
            show(dark = dark, b = true) { Card(doc, "a"); Card(doc.copy(id = 99), "b", gapAbove = true) }
            val a = bounds("a")
            val second = bounds("b")
            val image = capture()
            val label = if (dark) "dark" else "light"
            // Minimum 78 dp, and a one-line card is exactly the minimum; the gap above the second is 8 dp.
            // The design's literals, not the tokens: a changed token must turn this red.
            assertDp("B $label one-line card height", 78.dp, a.height)
            assertDp("B $label second card plus gap", 86.dp, second.height)
            assertPixel("B $label surface", roles.surface, image, a.left + 64.dp.px, a.center.y)
            assertTrue("B $label outline", near(roles.borderSoft, column(image, a.left + 40.dp.px, a.top)))
            assertPixel("B $label radius cuts the corner", roles.bg, image, a.left + 1, a.top + 1)
            assertPixel("B $label gap is page", roles.bg, image, second.left + 40.dp.px, second.top + 3.dp.px)
            assertTrue(
                "B $label second outline below the gap",
                near(roles.borderSoft, column(image, second.left + 40.dp.px, second.top + 8.dp.px))
            )

            show(dark = dark, b = false) { Card(doc, "a"); Card(doc.copy(id = 99), "b", gapAbove = true) }
            val row = bounds("a")
            val rowImage = capture()
            assertDp("QP $label one-line row height", DocumentCardMetrics().outerMinHeight, row.height)
            // Between the 80 dp thumbnail and the text column (92 dp): the row has no fill of its own.
            assertPixel("QP $label no container fill", roles.bg, rowImage, row.left + 86.dp.px, row.center.y)
            assertPixel("QP $label no outline", roles.bg, rowImage, row.left + 40.dp.px, row.top + 1)
            assertTrue("QP row minimum is the 96 dp row", DocumentCardMetrics().outerMinHeight.value == 96f)
        }
    }

    @Test
    fun aRemindersListCardKeepsOnlyItsDueDateActionsUnderB() {
        val entry = fixtures[1]
        show { Card(entry.doc, "r", presentation = DocumentCardPresentation.RemindersList, reminder = entry.reminder) }
        composeRule.onNodeWithContentDescription(string(R.string.cd_document_options), useUnmergedTree = true).performClick()
        composeRule.onNodeWithText(string(R.string.reminder_edit_title)).assertExists()
        composeRule.onNodeWithText(string(R.string.reminder_delete)).assertExists()
        listOf(R.string.action_sign_now, R.string.action_share, R.string.action_delete, R.string.detail_action_move_short)
            .forEach { composeRule.onNodeWithText(string(it)).assertDoesNotExist() }
    }

    // ---- B2 -----------------------------------------------------------------------------------

    @Test
    fun geometryHoldsOnOneAndSeveralLinesAt100And200Percent() {
        val long = fixtures[0].doc.copy(isFavorite = true)
        val short = fixtures[3].doc.copy(isFavorite = false)
        listOf(1f, 2f).forEach { scale ->
            listOf(false, true).forEach { dark ->
                show(dark = dark, scale = scale) { Card(short, "short"); Card(long, "long", gapAbove = true) }
                waitForPages("short")
                val image = capture()
                listOf("short", "long").forEach { tag ->
                    val label = "$tag@$scale ${if (dark) "dark" else "light"}"
                    val card = bounds(tag).let { if (tag == "long") it.copy(top = it.top + 8.dp.px) else it }
                    val tray = bounds(DOCUMENT_CARD_TRAY_TAG, within = tag)
                    assertDp("$label tray width", 48.dp, tray.width)
                    assertDp("$label tray height", 58.dp, tray.height)
                    assertNear("$label tray centred in the card", card.center.y, tray.center.y)
                    assertTrue("$label card at least the minimum", card.height >= 78.dp.px - 1)
                    assertNear("$label tray starts after the 10 dp padding", card.left + 10.dp.px, tray.left)
                    val page = pageBox(image, tray)
                    assertDp("$label page width", 40.dp, page.width, 1.5f)
                    assertDp("$label page height", 52.dp, page.height, 1.5f)
                    assertNear("$label page bottom-aligned in the tray", tray.bottom, page.bottom, 1.5f * density)
                    val menu = unmerged(string(R.string.cd_document_options), within = tag)
                    assertDp("$label menu width", 48.dp, menu.width)
                    assertDp("$label menu height", 48.dp, menu.height)
                    assertNear("$label menu centred", card.center.y, menu.center.y)
                    assertNear("$label menu ends 6 dp before the card edge", card.right - 6.dp.px, menu.right)
                }
                val star = unmerged(string(R.string.favorites), within = "long")
                val menu = unmerged(string(R.string.cd_document_options), within = "long")
                val card = bounds("long").let { it.copy(top = it.top + 8.dp.px) }
                assertDp("star size", 22.dp, star.width)
                assertNear("star centred", card.center.y, star.center.y)
                assertNear("star 2 dp before the menu", menu.left - 2.dp.px, star.right)
                // The short, non-favorite card has no star at all.
                composeRule.onNodeWithTag("short").assertExists()
                assertEquals(
                    "only the favorite shows the star",
                    1,
                    composeRule.onAllNodesWithContentDescriptionCount(string(R.string.favorites))
                )
            }
        }
    }

    @Test
    fun aSelectedCardFillsInsideItsShapeKeepsTheOutlineAndShowsA20DpCheck() {
        listOf(false, true).forEach { dark ->
            val doc = fixtures[3].doc.copy(isFavorite = false)
            show(dark = dark) { Card(doc, "c", selected = true, selectionMode = true) }
            waitForPages("c")
            val image = capture()
            val label = if (dark) "dark" else "light"
            val card = bounds("c")
            assertPixel("$label selected fill", roles.selectedSoft, image, card.left + 64.dp.px, card.center.y, 2)
            assertTrue("$label outline stays", near(roles.borderSoft, column(image, card.left + 40.dp.px, card.top)))
            assertPixel("$label fill stays inside the shape", roles.bg, image, card.left + 1, card.top + 1)
            val tray = bounds(DOCUMENT_CARD_TRAY_TAG, within = "c")
            val check = colourBox(image, tray, roles.primary)
            // 20 dp circle = 2 dp surface ring + 16 dp primary, 2 dp inside the tray's bottom end.
            assertTrue("$label check fills 14-17 dp ${check.width / density}", check.width / density in 14f..17f)
            assertNear("$label check right edge", tray.right - (2.dp + 2.dp).px, check.right, 2f)
            assertNear("$label check bottom edge", tray.bottom - (2.dp + 2.dp).px, check.bottom, 2f)
            // Selection hides the menu and disables it.
            unmergedNode(string(R.string.cd_document_options), "c").assertIsNotEnabled()
        }
    }

    // ---- B3 -----------------------------------------------------------------------------------

    @Test
    fun tapOpensLongPressSelectsAndTheMenuOpensOnlyTheMenu() {
        val doc = fixtures[3].doc
        show { Card(doc, "c") }
        composeRule.onNodeWithTag("c").performClick()
        assertEquals(listOf("open-4"), clicks)
        composeRule.onNodeWithTag("c").performTouchInput { longClick() }
        assertEquals(listOf("open-4", "select-4"), clicks)

        clicks.clear()
        unmergedNode(string(R.string.cd_document_options), "c").performClick()
        composeRule.waitForIdle()
        assertEquals("the menu tap never reaches the card", emptyList<String>(), clicks)
        assertEquals("the host sees the menu open", true, menuStates.last())
        Espresso.pressBack()
        composeRule.waitForIdle()
        assertEquals("closed after Back", false, menuStates.last())
        assertTrue("no document action fired", actions.isEmpty())
    }

    @Test
    fun aMenuOpenWhenTheRowLeavesTheCompositionReportsClosedAndFiresNothing() {
        val doc = fixtures[3].doc
        var present by mutableStateOf(true)
        show { if (present) Card(doc, "c") }
        unmergedNode(string(R.string.cd_document_options), "c").performClick()
        composeRule.waitForIdle()
        assertEquals(true, menuStates.last())
        composeRule.runOnIdle { present = false }
        composeRule.waitForIdle()
        assertEquals("the host sees closed once the row is gone", false, menuStates.last())
        assertTrue("no document action fired", actions.isEmpty())
    }

    @Test
    fun selectionModeDisablesTheMenuAndATapTogglesTheCard() {
        val doc = fixtures[3].doc
        show { Card(doc, "c", selectionMode = true) }
        unmergedNode(string(R.string.cd_document_options), "c").assertIsNotEnabled()
        composeRule.onNodeWithTag("c").performClick()
        assertEquals(listOf("open-4"), clicks)
        assertFalse("no menu opened", menuStates.lastOrNull() == true)
    }

    // ---- B4 -----------------------------------------------------------------------------------

    @Test
    fun onlyFailedOcrShowsAMarkerOnTheThumbnailAtTheTopStartAwayFromTheCheck() {
        val running = string(R.string.ocr_status_running)
        val failed = string(R.string.ocr_status_failed)
        listOf(true, false).forEach { b ->
            val design = if (b) "B" else "QP"
            val base = fixtures[3].doc.copy(thumbnailUri = "file:///synthetic/missing.png", isFavorite = false)
            // FAILED: one marker, 14 dp, at the thumbnail's top start; the selected check does not overlap it.
            show(b = b) { Card(base.copy(ocrStatus = OcrStatus.FAILED), "c", selected = true, selectionMode = true) }
            settle()
            assertEquals("$design failed marker count", 1, composeRule.onAllNodesWithContentDescriptionCount(failed))
            val marker = unmerged(failed, within = "c")
            val card = bounds("c")
            assertDp("$design marker width", 14.dp, marker.width)
            assertDp("$design marker height", 14.dp, marker.height)
            if (b) {
                val tray = bounds(DOCUMENT_CARD_TRAY_TAG, within = "c")
                assertNear("$design marker inset x", tray.left + 2.dp.px, marker.left, 2f)
                assertNear("$design marker inset y", tray.top + 2.dp.px, marker.top, 2f)
            } else {
                // The square thumbnail starts inside the row; the marker is 4 dp in from its corner.
                assertTrue("$design marker at the row's top start", marker.left < card.left + 40.dp.px && marker.top < card.top + 40.dp.px)
            }
            val check = colourBox(capture(), card, roles.primary)
            assertTrue("$design marker and check do not overlap", marker.bottom <= check.top || marker.right <= check.left)
            // PENDING and PROCESSING: nothing at all.
            listOf(OcrStatus.PENDING, OcrStatus.PROCESSING).forEach { status ->
                show(b = b) { Card(base.copy(ocrStatus = status), "c") }
                settle()
                assertEquals("$design $status no running description", 0, composeRule.onAllNodesWithContentDescriptionCount(running))
                assertEquals("$design $status no failed marker", 0, composeRule.onAllNodesWithContentDescriptionCount(failed))
            }
        }
    }

    private fun settle() {
        composeRule.waitForIdle()
        Thread.sleep(600)
        composeRule.waitForIdle()
    }

    // ---- B6 -----------------------------------------------------------------------------------

    @Test
    fun headingTextStartsFourDpInsideTheCardsAndCardsOfAGroupAreEightDpApart() {
        val docs = (1..3).map { fixtures[3].doc.copy(id = it.toLong(), isFavorite = false, createdAtMillis = DocumentCardBFixtures.BASE_MILLIS - it) }
        val context = DocumentListDateContext(LocalDate.of(2026, 12, 8), ZoneOffset.UTC)
        listOf(DocumentListGrouping.DateAdded, DocumentListGrouping.UndatedDocumentDate, DocumentListGrouping.None)
            .forEach { grouping ->
                listOf(true, false).forEach { b ->
                    show(b = b) { ListItems(buildDocumentListItems(docs, grouping, context)) }
                    val label = "$grouping ${if (b) "B" else "QP"}"
                    val first = bounds("card-1")
                    val second = bounds("card-2")
                    val third = bounds("card-3")
                    val expectedGap = if (b) 8.dp.px else 0.5f.dp.px
                    assertNear("$label second card carries the gap", first.height + expectedGap, second.height, 1.5f)
                    assertNear("$label third card carries the gap", first.height + expectedGap, third.height, 1.5f)
                    val headings = composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
                        .fetchSemanticsNodes()
                    if (grouping == DocumentListGrouping.None) {
                        assertTrue("$label has no heading", headings.isEmpty())
                    } else {
                        assertEquals("$label one heading", 1, headings.size)
                        val inset = if (b) 4.dp.px else 0f
                        assertNear("$label heading text start", first.left + inset, headings.single().boundsInRoot.left, 1.5f)
                    }
                }
            }
    }

    @Composable
    private fun ListItems(items: List<DocumentListItem>) {
        items.forEachIndexed { index, item ->
            val kind = documentListGapBefore(items.getOrNull(index - 1), item)
            when (item) {
                is DocumentListItem.Header -> Box(Modifier.padding(top = kind.spacing)) { DocumentListGroupHeader(item) }
                is DocumentListItem.Document -> Box(Modifier.padding(top = kind.spacing)) {
                    Card(item.document, "card-${item.document.id}", gapAbove = kind == com.rafaelpaula.beamdocs.documents.ui.list.DocumentListGap.BetweenRows)
                }
            }
        }
    }

    @Test
    fun theStartSkeletonRowMatchesTheLoadedCardAndTheLoadingDelayIsKept() {
        composeRule.mainClock.autoAdvance = false
        val doc = fixtures[3].doc.copy(isFavorite = false)
        var loaded by mutableStateOf(false)
        show {
            if (loaded) Card(doc, "loaded") else HomeLoadingContent(leaving = false)
        }
        // Blank until the delay, then the skeleton.
        assertEquals(
            "blank before the delay",
            0,
            composeRule.onAllNodesWithTagCount(DocumentListTestTags.HomeLoadingSkeletonRow)
        )
        composeRule.mainClock.advanceTimeBy(HOME_SKELETON_DELAY_MS + 32)
        val rows = composeRule.onAllNodesWithTagCount(DocumentListTestTags.HomeLoadingSkeletonRow)
        assertTrue("skeleton rows shown after the delay", rows > 0)
        val skeleton = firstBounds(DocumentListTestTags.HomeLoadingSkeletonRow)
        val skeletonTray = firstBounds(HOME_SKELETON_TRAY_TAG)
        composeRule.runOnIdle { loaded = true }
        composeRule.mainClock.advanceTimeBy(64)
        val card = bounds("loaded")
        val cardTray = bounds(DOCUMENT_CARD_TRAY_TAG, within = "loaded")
        // The skeleton sits in Start's padded column, the card in this test's: compare size, the tray
        // slot's size and its offset inside the container, each within 1 dp.
        assertDp("skeleton height equals the loaded card", card.height.toDp(), skeleton.height, 1f)
        assertDp("tray slot width", cardTray.width.toDp(), skeletonTray.width, 1f)
        assertDp("tray slot height", cardTray.height.toDp(), skeletonTray.height, 1f)
        assertDp("tray offset x", (cardTray.left - card.left).toDp(), skeletonTray.left - skeleton.left, 1f)
        assertDp("tray offset y", (cardTray.top - card.top).toDp(), skeletonTray.top - skeleton.top, 1f)
    }

    @Test
    fun theStartSkeletonBlocksOnACardTakeTheTrayRoleAndStandOutFromTheCardInLightAndDark() {
        listOf(false, true).forEach { dark ->
            val label = if (dark) "dark" else "light"
            show(dark = dark) { HomeLoadingContent(leaving = false) }
            composeRule.mainClock.advanceTimeBy(HOME_SKELETON_DELAY_MS + 350)
            composeRule.waitForIdle()
            val image = capture()
            val tray = firstBounds(HOME_SKELETON_TRAY_TAG)
            val bar = firstBounds(HOME_SKELETON_BAR_TAG)
            // The loaded card's tray fill, on the same pixels the card's own surface surrounds.
            assertPixel("$label skeleton tray slot", roles.surfaceRaised, image, tray.center.x, tray.center.y)
            assertPixel("$label skeleton text bar", roles.surfaceRaised, image, bar.center.x, bar.center.y)
            val ratio = contrast(roles.surfaceRaised, roles.surface)
            // The dark ladder keeps a 1.07 floor between these two roles (RedesignBPaletteContractTest).
            assertTrue("$label block against card contrast $ratio", ratio >= 1.07)
            println("S3B2B skeleton contrast $label ${"%.3f".format(ratio)}")
        }
    }

    // ---- helpers ------------------------------------------------------------------------------

    private fun Float.toDp(): Dp = (this / density).dp

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun bounds(tag: String, within: String? = null): Rect = tagNode(tag, within).fetchSemanticsNode().boundsInRoot

    private fun firstBounds(tag: String): Rect = composeRule.onAllNodes(
        androidx.compose.ui.test.hasTestTag(tag),
        useUnmergedTree = true
    )[0].fetchSemanticsNode().boundsInRoot

    private fun tagNode(tag: String, within: String?): SemanticsNodeInteraction =
        if (within == null) {
            composeRule.onNodeWithTag(tag, useUnmergedTree = true)
        } else {
            composeRule.onNode(
                androidx.compose.ui.test.hasTestTag(tag) and androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag(within)),
                useUnmergedTree = true
            )
        }

    private fun unmergedNode(description: String, within: String): SemanticsNodeInteraction = composeRule.onNode(
        androidx.compose.ui.test.hasContentDescription(description) and
            androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag(within)),
        useUnmergedTree = true
    )

    private fun unmerged(description: String, within: String): Rect =
        unmergedNode(description, within).fetchSemanticsNode().boundsInRoot

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithContentDescriptionCount(text: String): Int =
        onAllNodes(androidx.compose.ui.test.hasContentDescription(text), useUnmergedTree = true).fetchSemanticsNodes().size

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTagCount(tag: String): Int =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().size

    private fun capture(): Bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()

    /** Waits until the generated page image replaced the tray's fill at its centre. */
    private fun waitForPages(card: String) {
        composeRule.waitUntil(5_000) {
            val tray = bounds(DOCUMENT_CARD_TRAY_TAG, within = card)
            val image = capture()
            val pixel = Color(image.getPixel(tray.center.x.toInt(), tray.center.y.toInt()))
            !close(pixel, trayFill(image, tray), 3)
        }
    }

    /**
     * The tray's own fill, read in its 4 dp side band beside the page: the folder tone since S3-B3a1
     * (`DocumentCardFolderToneInstrumentedTest` asserts which tone).
     */
    private fun trayFill(image: Bitmap, tray: Rect): Color =
        Color(image.getPixel((tray.left + 2.dp.px).toInt(), tray.center.y.toInt()))

    /** The box of pixels in [tray] that differ from the tray fill, outside its rounded corners: the page preview. */
    private fun pageBox(image: Bitmap, tray: Rect): Rect {
        var left = Float.MAX_VALUE
        var top = Float.MAX_VALUE
        var right = 0f
        var bottom = 0f
        val radius = 12.dp.px
        val fill = trayFill(image, tray)
        // Two pixels in from the tray's own edge, where its anti-aliased boundary lies.
        for (y in tray.top.toInt() + 2 until tray.bottom.toInt() - 2) for (x in tray.left.toInt() + 2 until tray.right.toInt() - 2) {
            val dx = maxOf(tray.left + radius - x, x - (tray.right - radius), 0f)
            val dy = maxOf(tray.top + radius - y, y - (tray.bottom - radius), 0f)
            // Anti-aliased arc pixels differ from the fill too: stay 3 px inside the arc.
            val inner = radius - 3f
            if (dx * dx + dy * dy > inner * inner) continue
            if (!close(Color(image.getPixel(x, y)), fill, 3)) {
                left = minOf(left, x.toFloat()); right = maxOf(right, x + 1f)
                top = minOf(top, y.toFloat()); bottom = maxOf(bottom, y + 1f)
            }
        }
        return Rect(left, top, right, bottom)
    }

    private fun colourBox(image: Bitmap, region: Rect, colour: Color): Rect {
        var left = Float.MAX_VALUE
        var top = Float.MAX_VALUE
        var right = 0f
        var bottom = 0f
        for (y in region.top.toInt() until region.bottom.toInt()) for (x in region.left.toInt() until region.right.toInt()) {
            if (close(Color(image.getPixel(x, y)), colour, 2)) {
                left = minOf(left, x.toFloat()); right = maxOf(right, x + 1f)
                top = minOf(top, y.toFloat()); bottom = maxOf(bottom, y + 1f)
            }
        }
        assertTrue("no ${hex(colour)} pixel in $region", right > 0f)
        return Rect(left, top, right, bottom)
    }

    private fun column(image: Bitmap, x: Float, top: Float): List<Int> =
        (top.toInt() - 1..top.toInt() + 3).filter { it in 0 until image.height }.map { image.getPixel(x.toInt(), it) }

    private fun near(colour: Color, pixels: List<Int>): Boolean = pixels.any { close(Color(it), colour, 2) }

    private fun close(a: Color, b: Color, tolerance: Int): Boolean {
        val x = a.toArgb()
        val y = b.toArgb()
        return listOf(16, 8, 0).all { abs((x shr it and 0xFF) - (y shr it and 0xFF)) <= tolerance }
    }

    private fun assertPixel(label: String, expected: Color, image: Bitmap, x: Float, y: Float, tolerance: Int = 1) {
        val actual = Color(image.getPixel(x.toInt(), y.toInt()))
        assertTrue("$label: ${hex(actual)} expected ${hex(expected)}", close(actual, expected, tolerance))
    }

    private fun assertDp(label: String, expected: Dp, actualPx: Float, tolerance: Float = 1f) =
        assertNear(label, expected.px, actualPx, tolerance * density)

    private fun assertNear(label: String, expected: Float, actual: Float, tolerancePx: Float = 1.5f) =
        assertTrue("$label: $actual px, expected $expected (+-$tolerancePx)", abs(actual - expected) <= tolerancePx)

    private fun contrast(a: Color, b: Color): Double {
        val x = a.luminance().toDouble()
        val y = b.luminance().toDouble()
        return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
    }

    private fun hex(c: Color) = "#%06X".format(c.toArgb() and 0xFFFFFF)

    private companion object {
        val PAGE_MARGIN = 16.dp
    }
}
