package com.rafaelpaula.beamdocs.documents.ui.reminders

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DOCUMENT_CARD_TRAY_TAG
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DOCUMENT_FOLDER_BADGE_TAG
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Terminy in Redesign B (`terminy-b`, scope AC2-AC5 (a)), reached through the production
 * `DocumentRemindersRoute` over the shared fixture's `DocumentsViewModel` ([DocumentRemindersBScene]).
 * Colours are read against the `redesignB` literals of `docs/design.md` (page `#F2F5FC` / `#0C0F17`,
 * and so on), from pixels where the colour is a fill and from the text style where it is a text
 * colour. Synthetic names only.
 */
@RunWith(AndroidJUnit4::class)
class DocumentRemindersBInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = DocumentRemindersBScene(composeRule)
    private val density get() = composeRule.density.density

    @After
    fun tearDown() = scene.tearDown()

    private class Look(
        val mode: ThemeMode,
        val page: Int, val surface: Int, val text: Int, val textSub: Int, val primary: Int, val tonal: Int, val onTonal: Int,
        val error: Int, val overdue: Int, val border: Int, val raised: Int, val dialog: Int
    )

    private val light = Look(ThemeMode.LIGHT, 0xF2F5FC, 0xFFFFFF, 0x0B1530, 0x3E4A66, 0x1D4ED8, 0xD6E2FF, 0x0F2B80, 0xB3261E, 0x4D3A00, 0xDBE2F2, 0xE6EBF5, 0xFFFFFF)
    private val dark = Look(ThemeMode.DARK, 0x0C0F17, 0x151924, 0xE8EBF2, 0xA7AEC2, 0x3D6BF0, 0x1E2C57, 0xC9D6F2, 0xF2B8B5, 0xFFB89C, 0x252B3A, 0x1B2030, 0x1B2030)
    private val looks = listOf(light, dark)

    private fun board(mode: ThemeMode = ThemeMode.LIGHT) {
        scene.mode = mode
        scene.show(
            items = DocumentRemindersBScene.boardItems(),
            folders = DocumentRemindersBScene.BOARD_FOLDERS,
            saved = DocumentRemindersBScene.boardReminders()
        )
    }

    private fun inMode(look: Look) = scene.update { scene.mode = look.mode }

    // ---- AC2 (a) page ------------------------------------------------------------------------

    @Test
    fun ac2aThePageIsTheRedesignBBackground() {
        board()
        looks.forEach { look ->
            inMode(look)
            val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
            assertNear("${look.mode} page", look.page, image.getPixel(2, image.height / 2), 0)
            assertNear("${look.mode} page under the header", look.page, image.getPixel(2, image.height / 8), 0)
        }
    }

    // ---- AC2 (b) loading and error -----------------------------------------------------------

    @Test
    fun ac2bLoadingShowsASpinnerInPrimaryThenTheSeededContent() {
        composeRule.mainClock.autoAdvance = false
        try {
            // The spinner animates forever: the clock is stepped by hand, never waited idle.
            val held = MutableSharedFlow<List<com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem>>(extraBufferCapacity = 1)
            scene.show(DocumentRemindersBScene.boardItems(), DocumentRemindersBScene.BOARD_FOLDERS, DocumentRemindersBScene.boardReminders(), held)
            frames()
            looks.forEach { look ->
                inMode(look)
                frames()
                val spinner = composeRule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))
                spinner.assertExists()
                val image = spinner.captureToImage().asAndroidBitmap()
                val best = (0 until image.width).minOf { x -> (0 until image.height).minOf { y -> distance(image.getPixel(x, y), look.primary) } }
                assertTrue("${look.mode} spinner draws B primary, nearest pixel distance $best", best <= 8)
                composeRule.onNodeWithText(scene.string(R.string.empty_folder_view_all_documents)).assertDoesNotExist()
            }
            assertTrue("the held read had a subscriber", held.subscriptionCount.value > 0)
            held.tryEmit(DocumentRemindersBScene.boardItems())
            scene.settle()
            frames()
            composeRule.onAllNodesWithText(scene.string(R.string.reminder_group_overdue)).onFirst().assertExists()
            composeRule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertDoesNotExist()
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun ac2bAFailingReadShowsTheLocalizedErrorInTheBErrorColour() {
        scene.show(DocumentRemindersBScene.boardItems(), librarySource = flow { throw IOException("synthetic read failure") })
        looks.forEach { look ->
            inMode(look)
            val message = scene.string(R.string.error_load_failed)
            assertEquals("${look.mode} error colour", look.error, textColor(message))
            composeRule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertDoesNotExist()
            composeRule.onNodeWithText(scene.string(R.string.empty_folder_view_all_documents)).assertDoesNotExist()
        }
    }

    // ---- AC2 (c) empty -----------------------------------------------------------------------

    @Test
    fun ac2cAnEmptyLibraryShowsTheTextAndTheButtonInBRoles() {
        scene.show(emptyList())
        assertEmpty()
    }

    @Test
    fun ac2cALibraryWithoutDueDatesShowsTheSameEmptyContent() {
        scene.show(DocumentRemindersBScene.boardItems(), DocumentRemindersBScene.BOARD_FOLDERS)
        assertEmpty()
        assertEquals("one tap, one call", 1, scene.browseClicks)
    }

    private fun assertEmpty() {
        val label = scene.string(R.string.empty_folder_view_all_documents)
        val button = hasText(label) and hasClickAction()
        looks.forEach { look ->
            inMode(look)
            assertEquals("${look.mode} title", look.text, textColor(scene.string(R.string.reminders_empty)))
            val node = composeRule.onNode(button)
            val bounds = node.fetchSemanticsNode().boundsInRoot
            assertTrue("${look.mode} button height ${bounds.height / density} dp", bounds.height / density >= 47.5f)
            val image = node.captureToImage().asAndroidBitmap()
            assertNear("${look.mode} button fill", look.tonal, image.getPixel(8, image.height / 2), 2)
            val label = (0 until image.width).any { x -> (0 until image.height).any { y -> distance(image.getPixel(x, y), look.onTonal) <= 8 } }
            assertTrue("${look.mode} the label reads on-primary-container", label)
        }
        val before = scene.browseClicks
        composeRule.onNode(button).performClick()
        scene.settle()
        assertEquals("the button opens the list once", before + 1, scene.browseClicks)
    }

    // ---- AC2 (d) group headings --------------------------------------------------------------

    @Test
    fun ac2dGroupHeadingsAreTheBSectionStyleInOrder() {
        board()
        val titles = listOf(R.string.reminder_group_overdue, R.string.reminder_group_upcoming, R.string.reminder_group_later)
            .map { scene.string(it) }
        looks.forEach { look ->
            inMode(look)
            val tops = titles.map { composeRule.onNodeWithText(it).fetchSemanticsNode().boundsInRoot.top }
            assertEquals("${look.mode} order Overdue, Upcoming, Later", tops.sorted(), tops)
            titles.forEachIndexed { index, title ->
                val style = layoutOf(composeRule.onNodeWithText(title).fetchSemanticsNode()).layoutInput.style
                assertEquals("$title size", 19.sp, style.fontSize)
                assertEquals("$title line height", 24.sp, style.lineHeight)
                assertEquals("$title weight", FontWeight(700), style.fontWeight)
                assertEquals("$title family", scene.sectionFamily, style.fontFamily)
                assertEquals("${look.mode} $title colour", if (index == 0) look.overdue else look.text, style.color.toArgb() and 0xFFFFFF)
            }
            val heading = composeRule.onNodeWithText(titles[0]).fetchSemanticsNode().boundsInRoot
            val card = card("Faktura za prad").fetchSemanticsNode().boundsInRoot
            assertEquals("${look.mode} heading starts 4 dp inside the cards' edge", 4f * density, heading.left - card.left, 1f)
        }
    }

    // ---- AC2 (e) cards -----------------------------------------------------------------------

    @Test
    fun ac2eCardsAreTheSharedBCards() {
        board()
        looks.forEach { look ->
            inMode(look)
            val first = card("Wizyta kontrolna").fetchSemanticsNode().boundsInRoot
            val second = card("Przeglad techniczny").fetchSemanticsNode().boundsInRoot
            assertEquals("${look.mode} gap between cards", 8f * density, second.top - first.bottom, 1f)
            val tray = composeRule.onNode(hasTestTag(DOCUMENT_CARD_TRAY_TAG) and inCard("Wizyta kontrolna"), useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            assertEquals("${look.mode} tray width", 48f * density, tray.width, 1f)
            assertEquals("${look.mode} tray height", 58f * density, tray.height, 1f)
            val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
            assertNear("${look.mode} outline", look.border, image.getPixel(first.left.toInt() + 1, first.center.y.toInt()), 6)
            val badge = composeRule.onNode(hasTestTag(DOCUMENT_FOLDER_BADGE_TAG) and hasAnyDescendant(hasText("Zdrowie")), useUnmergedTree = true)
            badge.assertExists()
        }
    }

    @Test
    fun ac2eOnlyAFailedOcrShowsTheMarker() {
        val items = DocumentRemindersBScene.boardItems().map {
            when (it.id) {
                2L -> it.copy(ocrStatus = OcrStatus.FAILED)
                3L -> it.copy(ocrStatus = OcrStatus.PROCESSING)
                else -> it
            }
        }
        scene.show(items, DocumentRemindersBScene.BOARD_FOLDERS, DocumentRemindersBScene.boardReminders())
        val marker = hasContentDescription(scene.string(R.string.ocr_status_failed))
        assertEquals("one marker in the list", 1, composeRule.onAllNodes(marker, useUnmergedTree = true).fetchSemanticsNodes().size)
        composeRule.onNode(marker and inCard("Wizyta kontrolna"), useUnmergedTree = true).assertExists()
    }

    @Test
    fun ac2eTheOverdueMarkSpeaksOnceAndHasNoContainer() {
        board()
        val full = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(LocalDate.now().minusDays(1))
        val mark = hasContentDescription(full, substring = true)
        looks.forEach { look ->
            inMode(look)
            assertEquals("${look.mode} one spoken description", 1, composeRule.onAllNodes(mark, useUnmergedTree = true).fetchSemanticsNodes().size)
            val bounds = composeRule.onNode(mark, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
            assertNear("${look.mode} nothing behind the mark", look.surface, image.getPixel(bounds.left.toInt() + 1, bounds.top.toInt() + 1), 0)
        }
    }

    // ---- AC3 hosted surfaces -----------------------------------------------------------------

    @Test
    fun ac3TheDeleteDialogIsTheDialogSurfaceAndTheMenuHasTwoEntries() {
        board()
        looks.forEach { look ->
            inMode(look)
            openMenu("Faktura za prad")
            assertEquals("${look.mode} menu entries", 1, count(hasText(scene.string(R.string.reminder_edit_title))))
            assertEquals(1, count(hasText(scene.string(R.string.reminder_delete))))
            listOf(R.string.action_share, R.string.action_delete, R.string.action_add_to_favorites, R.string.action_sign_now)
                .forEach { assertEquals("${look.mode} no other entry", 0, count(hasText(scene.string(it)))) }
            assertEquals("${look.mode} menu container role (surface-floating)", look.raised, scene.floating.toArgb() and 0xFFFFFF)
            composeRule.onNodeWithText(scene.string(R.string.reminder_delete)).performClick()
            scene.settle()
            val image = composeRule.onAllNodesWithText(scene.string(R.string.reminder_delete_title)).onFirst().captureToImage().asAndroidBitmap()
            assertNear("${look.mode} dialog container", look.dialog, image.getPixel(2, 2), 0)
            composeRule.onNodeWithText(scene.string(R.string.cancel)).performClick()
            scene.settle()
        }
    }

    // ---- AC4 remove flow ---------------------------------------------------------------------

    @Test
    fun ac4aOpeningTheDialogWritesNothingAndNamesTheCurrentTitle() {
        board()
        openMenu("Faktura za prad")
        composeRule.onNodeWithText(scene.string(R.string.reminder_delete)).performClick()
        scene.settle()
        composeRule.onNode(hasText(scene.string(R.string.reminder_delete_body, "Faktura za prad"))).assertExists()
        assertEquals("the saved snapshot title is not named", 0, count(hasText("Snapshot 1", substring = true)))
        assertTrue("no write on open", scene.reminders.deletedReminderIds.isEmpty())
    }

    @Test
    fun ac4bConfirmDeletesExactlyOneReminderAndSaysSo() {
        board()
        confirmDelete("Faktura za prad")
        assertEquals(listOf("reminder-1"), scene.reminders.deletedReminderIds)
        assertEquals("the card left the list", 0, cards("Faktura za prad"))
        assertTrue("the document stays in the library", scene.repository.documents.value.any { it.id == 1L })
        assertEquals("one success message", listOf(scene.string(R.string.reminder_deleted)), scene.shown)
    }

    @Test
    fun ac4cCancelAndSystemBackCloseTheDialogAndKeepTheCard() {
        board()
        openMenu("Faktura za prad")
        composeRule.onNodeWithText(scene.string(R.string.reminder_delete)).performClick()
        scene.settle()
        composeRule.onNodeWithText(scene.string(R.string.cancel)).performClick()
        scene.settle()
        assertDialogClosedCardKept()
        openMenu("Faktura za prad")
        composeRule.onNodeWithText(scene.string(R.string.reminder_delete)).performClick()
        scene.settle()
        Espresso.pressBack()
        scene.settle()
        assertDialogClosedCardKept()
        openMenu("Faktura za prad")
        composeRule.onNodeWithText(scene.string(R.string.reminder_delete)).performClick()
        scene.settle()
        composeRule.onAllNodesWithText(scene.string(R.string.reminder_delete_title)).onFirst().assertExists()
        assertTrue("nothing was written", scene.reminders.deletedReminderIds.isEmpty())
    }

    private fun assertDialogClosedCardKept() {
        assertEquals("dialog closed", 0, count(hasText(scene.string(R.string.reminder_delete_title))))
        assertEquals("card kept", 1, cards("Faktura za prad"))
        assertTrue("nothing was written", scene.reminders.deletedReminderIds.isEmpty())
    }

    @Test
    fun ac4dAFailedDeleteKeepsTheCardAndShowsTheErrorOnly() {
        board()
        scene.reminders.deleteFailure = IOException("synthetic write failure")
        confirmDelete("Faktura za prad")
        assertEquals("dialog closed", 0, count(hasText(scene.string(R.string.reminder_delete_title))))
        assertEquals("card kept", 1, cards("Faktura za prad"))
        assertEquals(listOf(scene.string(R.string.error_delete_failed)), scene.shown)
        assertTrue("the failing write removed nothing", scene.reminders.reminders.value.any { it.reminderId == "reminder-1" })
    }

    @Test
    fun ac4eTapOpensTheDocumentMenuEditOpensTheReminderLongPressSelectsNothing() {
        board()
        card("Faktura za prad").performClick()
        scene.settle()
        assertEquals(listOf(1L to null), scene.opened)
        openMenu("Wizyta kontrolna")
        composeRule.onNodeWithText(scene.string(R.string.reminder_edit_title)).performClick()
        scene.settle()
        assertEquals(listOf(2L to null), scene.edited)
        card("Przeglad techniczny").performTouchInput { longClick() }
        scene.settle()
        assertEquals("long press opens no document", listOf(1L to null), scene.opened)
        assertTrue("long press selects nothing", scene.viewModel.selectedDocumentIds.value.isEmpty())
    }

    private fun frames() = repeat(8) { composeRule.mainClock.advanceTimeByFrame() }

    // ---- helpers -----------------------------------------------------------------------------

    /** The merged card node: it is the clickable that holds the title. */
    private fun card(title: String) = composeRule.onNode(hasClickAction() and hasText(title, substring = true))

    /** In the unmerged tree: below the clickable card that holds [title]. */
    private fun inCard(title: String) = hasAnyAncestor(hasClickAction() and hasAnyDescendant(hasText(title, substring = true)))

    /** Cards holding [title], in the merged tree (the clickable card carries its texts). */
    private fun cards(title: String) =
        composeRule.onAllNodes(hasClickAction() and hasText(title, substring = true)).fetchSemanticsNodes().size

    private fun count(matcher: SemanticsMatcher) = composeRule.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().size

    private fun openMenu(title: String) {
        composeRule.onNode(
            hasContentDescription(scene.string(R.string.cd_document_options)) and inCard(title),
            useUnmergedTree = true
        ).performClick()
        // The menu is a popup window: it is composed a moment after the tap.
        composeRule.waitUntil(5_000) { count(hasText(scene.string(R.string.reminder_delete))) > 0 }
        scene.settle()
    }

    private fun confirmDelete(title: String) {
        openMenu(title)
        composeRule.onNodeWithText(scene.string(R.string.reminder_delete)).performClick()
        scene.settle()
        composeRule.onAllNodesWithText(scene.string(R.string.reminder_delete)).onFirst().performClick()
        scene.settle()
    }

    private fun textColor(text: String): Int =
        layoutOf(composeRule.onNodeWithText(text).fetchSemanticsNode()).layoutInput.style.color.toArgb() and 0xFFFFFF

    private fun layoutOf(node: SemanticsNode) = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        .also { node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(it) }.first()

    private fun distance(actual: Int, want: Int): Int =
        listOf(16, 8, 0).maxOf { shift -> abs((actual shr shift and 0xFF) - (want shr shift and 0xFF)) }

    private fun assertNear(label: String, expected: Int, actual: Int, tolerance: Int) =
        assertTrue("$label: #%06X, expected #%06X".format(actual and 0xFFFFFF, expected), distance(actual, expected) <= tolerance)

}
