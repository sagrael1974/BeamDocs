package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardMetrics
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardPresentation
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardSelection
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.HomeDocumentCard
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The card has two columns: the thumbnail with its corner badges, and one text column for the name,
 * the folder line and the status marks. The favorite star ends the folder line, after the page
 * count (2026-10-01); nothing but the thumbnail sits under the thumbnail, no line is reserved under a
 * short name, and the menu stands on the thumbnail's centre.
 */
@RunWith(AndroidJUnit4::class)
class DocumentCardMarkersInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val favoritesLabel: String
        get() = composeRule.activity.getString(R.string.favorites)

    private val onePixel: Float
        get() = 1f / composeRule.activity.resources.displayMetrics.density

    @Test
    fun theStarFollowsThePageCountOnTheFolderLine() {
        composeRule.setContent { CardScene() }

        val star = star().getUnclippedBoundsInRoot()
        val pages = pageCount().getUnclippedBoundsInRoot()
        assertEquals(pages.right.value + BeamUi.space8.value, star.left.value, 2 * onePixel)
        // Same line: the star is centred on the page-count text, not on a row of its own.
        assertEquals(((pages.top + pages.bottom) / 2).value, ((star.top + star.bottom) / 2).value, 2 * onePixel)
    }

    @Test
    fun theDeadlineMarkLeadsTheStatusRowAtTheNameColumn() {
        composeRule.setContent { CardScene() }

        // The star left the status row, so the bare deadline mark starts at the name column: its
        // text follows the reminder icon and a space4 gap, with no pill padding.
        val nameLeft = name().getUnclippedBoundsInRoot().left
        val textLeft = deadline().getUnclippedBoundsInRoot().left
        val expected = nameLeft + BeamUi.documentChipIcon + BeamUi.space4
        assertEquals(expected.value, textLeft.value, 2 * onePixel)
    }

    @Test
    fun favoritesListPresentationDropsTheStarAndKeepsTheDeadline() {
        composeRule.setContent {
            CardScene(presentation = DocumentCardPresentation.FavoritesList)
        }

        star().assertDoesNotExist()
        deadline().assertIsDisplayed()
    }

    @Test
    fun bothMarkersSurviveTheLargestSupportedFontScale() {
        composeRule.setContent { CardScene(fontScale = 2f) }

        star().assertIsDisplayed()
        deadline().assertIsDisplayed()
    }

    @Test
    fun aCardWithoutStatusesKeepsTheSharedHeight() {
        composeRule.setContent {
            CardScene(document = document(isFavorite = false), reminder = null)
        }

        assertCardHeightIsTheSharedMinimum()
    }

    /**
     * The 80 dp thumbnail holds a short name with a chip at the shared minimum; a two-line name,
     * the folder line and a chip are taller, so the card grows and keeps its padding under the chip.
     */
    @Test
    fun aTwoLineNameWithAChipGrowsToFitItsText() {
        composeRule.setContent {
            Box(modifier = Modifier.width(CardWidth)) {
                CardScene(
                    document = document(isFavorite = false)
                        .copy(displayName = LongName, listTitle = LongName)
                )
            }
        }

        val card = composeRule.onNodeWithTag(CardTag).getUnclippedBoundsInRoot()
        val chipTextBottom = deadline().getUnclippedBoundsInRoot().bottom
        val minimum = DocumentCardMetrics().outerMinHeight
        assertTrue("card is ${card.bottom - card.top}, not above $minimum", card.bottom - card.top > minimum)
        assertTrue(
            "chip text ends at $chipTextBottom, inside the padding of a card ending at ${card.bottom}",
            chipTextBottom + DocumentCardMetrics().verticalPadding <= card.bottom
        )
    }

    @Test
    fun aOneLineNameReservesNoSecondLineAboveTheFolder() {
        composeRule.setContent { CardScene() }

        val layout = textLayout(name())
        assertEquals("the name should take one line", 1, layout.lineCount)
        val nameTextBottom = name().getUnclippedBoundsInRoot().top + (layout.getLineBottom(0) * onePixel).dp
        val folder = composeRule.onNodeWithText(FolderName, useUnmergedTree = true).getUnclippedBoundsInRoot()
        // The folder line is a documentMetadataItemMinHeight row whose text is centred in it. Layout
        // places the gap and the row height in whole pixels (4 dp and 20 dp are 10.5 and 52.5 px at
        // 420 dpi), so the expectation rounds them the same way.
        val expectedFolderCentre = nameTextBottom + with(composeRule.density) {
            (BeamUi.space4.roundToPx() + BeamUi.documentMetadataItemMinHeight.roundToPx() / 2f).toDp()
        }
        assertEquals(expectedFolderCentre.value, ((folder.top + folder.bottom) / 2).value, onePixel)
    }

    @Test
    fun theMenuStandsOnTheThumbnailCentre() {
        composeRule.setContent { CardScene() }

        val thumbnail = thumbnailBounds()
        val menu = composeRule
            .onNodeWithContentDescription(
                composeRule.activity.getString(R.string.cd_document_options),
                useUnmergedTree = true
            )
            .getUnclippedBoundsInRoot()
        assertEquals(
            ((thumbnail.top + thumbnail.bottom) / 2).value,
            ((menu.top + menu.bottom) / 2).value,
            onePixel
        )
    }

    /** The star used to take a slot beside a name that ends in an ellipsis; now the name has it all. */
    @Test
    fun aFavoriteNameGetsTheWholeTextColumn() {
        composeRule.setContent {
            Box(modifier = Modifier.width(CardWidth)) {
                CardScene(
                    document = document(isFavorite = true)
                        .copy(displayName = LongName, listTitle = LongName),
                    reminder = null
                )
            }
        }

        // The thumbnail is flush with the row start; only the end keeps the row padding. Layout places
        // each padding, spacer and slot in whole pixels (12 dp is 31.5 px at 420 dpi), so the
        // expectation subtracts them rounded the same way.
        val column = with(composeRule.density) {
            (
                CardWidth.roundToPx() - BeamUi.space12.roundToPx() -
                    DocumentCardMetrics().stableThumbnailSize.roundToPx() - BeamUi.space12.roundToPx() -
                    BeamUi.minTouchTarget.roundToPx()
                ).toDp()
        }
        val nameBounds = composeRule.onNodeWithText(LongName, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(column.value, (nameBounds.right - nameBounds.left).value, onePixel)
        star().assertIsDisplayed()
    }

    /**
     * The card root is clickable, so it merges its descendants into one semantics node: a
     * marker is only addressable in the unmerged tree.
     */
    private fun star() =
        composeRule.onNodeWithContentDescription(favoritesLabel, useUnmergedTree = true)

    private fun pageCount() =
        composeRule.onNodeWithText(
            composeRule.activity.resources.getQuantityString(R.plurals.page_count, 3, 3),
            substring = true,
            useUnmergedTree = true
        )

    private fun deadline() =
        composeRule.onNodeWithText(DueDate, useUnmergedTree = true)

    private fun name() =
        composeRule.onNodeWithText(ShortName, useUnmergedTree = true)

    private fun textLayout(node: SemanticsNodeInteraction): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    /** The thumbnail comes first, flush with the row start and inside its vertical padding. */
    private fun thumbnailBounds(): DpRect {
        val card = composeRule.onNodeWithTag(CardTag).getUnclippedBoundsInRoot()
        val metrics = DocumentCardMetrics()
        val left: Dp = card.left
        val top: Dp = card.top + metrics.verticalPadding
        return DpRect(left, top, left + metrics.stableThumbnailSize, top + metrics.stableThumbnailSize)
    }

    private fun assertCardHeightIsTheSharedMinimum() {
        val bounds = composeRule.onNodeWithTag(CardTag).getUnclippedBoundsInRoot()
        // Layout rounds to whole pixels, so allow one pixel; a chip under the row would add 28 dp.
        assertEquals(DocumentCardMetrics().outerMinHeight.value, (bounds.bottom - bounds.top).value, onePixel)
    }

    @Composable
    private fun CardScene(
        document: DocumentUiModel = document(isFavorite = true),
        reminder: DocumentReminderUiModel? = upcomingReminder(),
        selection: DocumentCardSelection = DocumentCardSelection(),
        presentation: DocumentCardPresentation = DocumentCardPresentation.Standard,
        fontScale: Float = 1f
    ) {
        // Pin the font scale: the phone's own text-size setting must not move the measured card.
        val base = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density = base.density, fontScale = fontScale)
        ) {
            ScannerAppTheme {
                HomeDocumentCard(
                    document = document,
                    callbacks = DocumentCardCallbacks(
                        onClick = {},
                        onLongClick = {},
                        onAction = {}
                    ),
                    selection = selection,
                    reminder = reminder,
                    presentation = presentation,
                    modifier = Modifier.testTag(CardTag)
                )
            }
        }
    }

    private fun upcomingReminder() = DocumentReminderUiModel(
        reminderId = "reminder-1",
        documentId = 1L,
        title = ShortName,
        documentName = ShortName,
        dueDateIso = "2026-08-30",
        formattedDueDate = "30 Aug 2026",
        compactDueDate = DueDate,
        status = ReminderStatus.UPCOMING
    )

    private fun document(isFavorite: Boolean) = DocumentUiModel(
        id = 1L,
        fileName = "invoice.pdf",
        displayName = ShortName,
        formattedDate = "1. Jan 2026",
        pageCount = 3,
        thumbnailUri = null,
        fileUri = "file:///invoice.pdf",
        formattedSize = "1 MB",
        ocrStatus = OcrStatus.DONE,
        extractedText = null,
        folderName = FolderName,
        folderId = 7L,
        isFavorite = isFavorite
    )

    private companion object {
        const val CardTag = "document_card_under_test"
        const val ShortName = "invoice"
        const val FolderName = "Taxes"
        const val DueDate = "30.08.26"
        const val LongName = "Stadtwerke Musterstadt GmbH Rechnung 2026-09-01 - signiert " +
            "Abrechnung September Kundennummer Vertragskonto Zahlungsbeleg"
        val CardWidth = 360.dp
    }
}
