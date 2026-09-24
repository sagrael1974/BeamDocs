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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The card has two columns: the thumbnail with its corner badges, and one text column for the name,
 * the folder line and the status chips. The favorite star is the thumbnail's bottom-left badge, clear
 * of the selection check; nothing but the thumbnail sits under the thumbnail, no line is reserved
 * under a short name, and the menu stands on the thumbnail's centre.
 */
@RunWith(AndroidJUnit4::class)
class DocumentCardMarkersInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val favoritesLabel: String
        get() = composeRule.activity.getString(R.string.favorites)

    private val signedCopyLabel: String
        get() = composeRule.activity.getString(R.string.document_card_signed_copy)

    private val onePixel: Float
        get() = 1f / composeRule.activity.resources.displayMetrics.density

    @Test
    fun theStarIsTheThumbnailBottomLeftBadgeAndClearOfTheSelectionCheck() {
        composeRule.setContent {
            CardScene(selection = DocumentCardSelection(isSelected = true, isSelectionMode = true))
        }

        val thumbnail = thumbnailBounds()
        val star = star().getUnclippedBoundsInRoot()
        val centreX = (thumbnail.left + thumbnail.right) / 2
        val centreY = (thumbnail.top + thumbnail.bottom) / 2
        assertTrue("star $star is not in the bottom-left quarter of $thumbnail",
            star.left >= thumbnail.left && star.right <= centreX &&
                star.top >= centreY && star.bottom <= thumbnail.bottom
        )
        // The check is the bottom-right badge: iconMd inside a space4 inset.
        val checkLeft = thumbnail.right - BeamUi.space4 - BeamUi.iconMd
        assertTrue("star ends at ${star.right}, into the check starting at $checkLeft", star.right <= checkLeft)
    }

    @Test
    fun theSignedCopyChipStartsAtTheNameColumn() {
        composeRule.setContent { CardScene() }

        val nameLeft = name().getUnclippedBoundsInRoot().left
        // The chip text sits a space8 padding inside the chip.
        val chipLeft = signedCopy().getUnclippedBoundsInRoot().left - BeamUi.space8
        assertEquals(nameLeft.value, chipLeft.value, onePixel)
    }

    @Test
    fun favoritesListPresentationDropsTheStarAndKeepsTheSignedCopy() {
        composeRule.setContent {
            CardScene(presentation = DocumentCardPresentation.FavoritesList)
        }

        star().assertDoesNotExist()
        signedCopy().assertIsDisplayed()
    }

    @Test
    fun bothMarkersSurviveTheLargestSupportedFontScale() {
        composeRule.setContent { CardScene(fontScale = 2f) }

        star().assertIsDisplayed()
        signedCopy().assertIsDisplayed()
    }

    @Test
    fun aCardWithoutStatusesKeepsTheSharedHeight() {
        composeRule.setContent {
            CardScene(document = document(isFavorite = false, isSignedCopy = false))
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
                    document = document(isFavorite = false, isSignedCopy = true)
                        .copy(displayName = LongName, listTitle = LongName)
                )
            }
        }

        val card = composeRule.onNodeWithTag(CardTag).getUnclippedBoundsInRoot()
        val chipTextBottom = signedCopy().getUnclippedBoundsInRoot().bottom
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
                    document = document(isFavorite = true, isSignedCopy = false)
                        .copy(displayName = LongName, listTitle = LongName)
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

    private fun signedCopy() =
        composeRule.onNodeWithText(signedCopyLabel, useUnmergedTree = true)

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
        document: DocumentUiModel = document(isFavorite = true, isSignedCopy = true),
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
                    presentation = presentation,
                    modifier = Modifier.testTag(CardTag)
                )
            }
        }
    }

    private fun document(isFavorite: Boolean, isSignedCopy: Boolean) = DocumentUiModel(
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
        isSignedCopy = isSignedCopy,
        isFavorite = isFavorite
    )

    private companion object {
        const val CardTag = "document_card_under_test"
        const val ShortName = "invoice"
        const val FolderName = "Taxes"
        const val LongName = "Stadtwerke Musterstadt GmbH Rechnung 2026-09-01 - signiert " +
            "Abrechnung September Kundennummer Vertragskonto Zahlungsbeleg"
        val CardWidth = 360.dp
    }
}
