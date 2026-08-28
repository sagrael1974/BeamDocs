package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The favorite and signed markers live in the card metadata row, not in the thumbnail corner that
 * the multi-select check owns. These tests pin the two halves of that contract: the markers carry a
 * content description (the signed state used to be a bare colored dot), and they sit beside the
 * thumbnail rather than on top of it.
 */
@RunWith(AndroidJUnit4::class)
class DocumentCardMarkersInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val favoritesLabel: String
        get() = composeRule.activity.getString(R.string.favorites)

    private val signedLabel: String
        get() = composeRule.activity.getString(R.string.signed_status)

    @Test
    fun standardPresentationShowsBothMarkersBesideTheThumbnail() {
        composeRule.setContent { CardScene() }

        marker(favoritesLabel).assertIsDisplayed()
        marker(signedLabel).assertIsDisplayed()

        assertBesideThumbnail(favoritesLabel)
        assertBesideThumbnail(signedLabel)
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
        marker(favoritesLabel).assertIsDisplayed()
        assertBesideThumbnail(favoritesLabel)
        assertBesideThumbnail(signedLabel)
    }

    @Test
    fun favoritesListPresentationDropsTheFavoriteMarkerAndKeepsSigned() {
        composeRule.setContent {
            CardScene(presentation = DocumentCardPresentation.FavoritesList)
        }

        marker(favoritesLabel).assertDoesNotExist()
        marker(signedLabel).assertIsDisplayed()
    }

    @Test
    fun favoritesListPresentationStillHidesTheMarkerOnAFavoriteDocument() {
        composeRule.setContent {
            CardScene(
                document = document(isFavorite = true, isSignedCopy = false),
                presentation = DocumentCardPresentation.FavoritesList
            )
        }

        marker(favoritesLabel).assertDoesNotExist()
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

        marker(favoritesLabel).assertIsDisplayed()
        marker(signedLabel).assertIsDisplayed()
    }

    /**
     * The card root is clickable, so it merges its descendants into one semantics node: a
     * marker is only addressable in the unmerged tree.
     */
    private fun marker(contentDescription: String) =
        composeRule.onNodeWithContentDescription(contentDescription, useUnmergedTree = true)

    /**
     * The card lays the thumbnail out first, after the row's horizontal padding. Anything starting
     * left of that edge is drawn over the thumbnail, which is what the old corner badges did.
     */
    private fun assertBesideThumbnail(contentDescription: String) {
        val markerLeft = marker(contentDescription).getUnclippedBoundsInRoot().left
        val thumbnailRight: Dp = BeamUi.space16 + DocumentCardMetrics().stableThumbnailSize
        assertTrue(
            "$contentDescription starts at $markerLeft, inside the thumbnail " +
                "(ends at $thumbnailRight)",
            markerLeft > thumbnailRight
        )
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
                presentation = presentation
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
}
