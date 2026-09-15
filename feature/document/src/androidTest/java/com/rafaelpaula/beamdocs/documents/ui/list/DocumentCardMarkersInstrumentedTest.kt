package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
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
 * The card's two markers live outside the thumbnail corner that the multi-select check owns. The
 * favorite star sits beside the name, right of the thumbnail; the signed copy is a labelled chip in
 * the status region under the whole main row. A card without statuses has no empty region.
 */
@RunWith(AndroidJUnit4::class)
class DocumentCardMarkersInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val favoritesLabel: String
        get() = composeRule.activity.getString(R.string.favorites)

    private val signedCopyLabel: String
        get() = composeRule.activity.getString(R.string.document_card_signed_copy)

    @Test
    fun standardPresentationShowsTheStarBesideTheNameAndTheSignedCopyUnderTheRow() {
        composeRule.setContent { CardScene() }

        star().assertIsDisplayed()
        signedCopy().assertIsDisplayed()

        assertRightOfThumbnail(star().getUnclippedBoundsInRoot().left)
        assertBelowMainRow(signedCopy().getUnclippedBoundsInRoot().top)
    }

    @Test
    fun selectionModeKeepsTheMarkersOutOfTheCheckCorner() {
        composeRule.setContent {
            CardScene(
                selection = DocumentCardSelection(isSelected = true, isSelectionMode = true)
            )
        }

        // The check owns the thumbnail bottom-right. Both markers must still be readable, and
        // neither may share that corner.
        star().assertIsDisplayed()
        assertRightOfThumbnail(star().getUnclippedBoundsInRoot().left)
        assertBelowMainRow(signedCopy().getUnclippedBoundsInRoot().top)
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
    fun favoritesListPresentationStillHidesTheStarOnAFavoriteDocument() {
        composeRule.setContent {
            CardScene(
                document = document(isFavorite = true, isSignedCopy = false),
                presentation = DocumentCardPresentation.FavoritesList
            )
        }

        star().assertDoesNotExist()
    }

    @Test
    fun bothMarkersSurviveTheLargestSupportedFontScale() {
        composeRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = base.density, fontScale = 2f)
            ) {
                CardScene()
            }
        }

        star().assertIsDisplayed()
        signedCopy().assertIsDisplayed()
    }

    @Test
    fun aCardWithoutStatusesKeepsTheSharedHeight() {
        composeRule.setContent {
            CardScene(document = document(isFavorite = false, isSignedCopy = false))
        }

        val bounds = composeRule.onNodeWithTag(CardTag).getUnclippedBoundsInRoot()
        val height = bounds.bottom - bounds.top
        // Layout rounds to whole pixels, so allow one pixel; a status region would add 28 dp or more.
        val onePixel = 1f / composeRule.activity.resources.displayMetrics.density
        assertEquals(DocumentCardMetrics().outerMinHeight.value, height.value, onePixel)
    }

    /**
     * The card root is clickable, so it merges its descendants into one semantics node: a
     * marker is only addressable in the unmerged tree.
     */
    private fun star() =
        composeRule.onNodeWithContentDescription(favoritesLabel, useUnmergedTree = true)

    private fun signedCopy() =
        composeRule.onNodeWithText(signedCopyLabel, useUnmergedTree = true)

    /** The thumbnail comes first, after the row's horizontal padding. */
    private fun assertRightOfThumbnail(left: Dp) {
        val thumbnailRight: Dp = BeamUi.space16 + DocumentCardMetrics().stableThumbnailSize
        assertTrue("marker starts at $left, inside the thumbnail (ends at $thumbnailRight)", left > thumbnailRight)
    }

    /** The status region starts under the thumbnail, after the row's top padding. */
    private fun assertBelowMainRow(top: Dp) {
        val metrics = DocumentCardMetrics()
        val thumbnailBottom: Dp = metrics.verticalPadding + metrics.stableThumbnailSize
        assertTrue("status starts at $top, beside the thumbnail (ends at $thumbnailBottom)", top >= thumbnailBottom)
    }

    @Composable
    private fun CardScene(
        document: DocumentUiModel = document(isFavorite = true, isSignedCopy = true),
        selection: DocumentCardSelection = DocumentCardSelection(),
        presentation: DocumentCardPresentation = DocumentCardPresentation.Standard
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

    private fun document(isFavorite: Boolean, isSignedCopy: Boolean) = DocumentUiModel(
        id = 1L,
        fileName = "invoice.pdf",
        displayName = "invoice",
        formattedDate = "1. Jan 2026",
        pageCount = 3,
        thumbnailUri = null,
        fileUri = "file:///invoice.pdf",
        formattedSize = "1 MB",
        ocrStatus = OcrStatus.DONE,
        extractedText = null,
        folderName = "Taxes",
        folderId = 7L,
        isSignedCopy = isSignedCopy,
        isFavorite = isFavorite
    )

    private companion object {
        const val CardTag = "document_card_under_test"
    }
}
