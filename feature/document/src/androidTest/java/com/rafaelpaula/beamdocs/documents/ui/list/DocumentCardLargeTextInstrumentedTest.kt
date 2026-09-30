package com.rafaelpaula.beamdocs.documents.ui.list

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardMetrics
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.HomeDocumentCard
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.documentCardTitleForDisplay
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.documentCardTitleMaxLines
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The shared card keeps only minimum heights (64 dp thumbnail, 88 dp card), so at 150 % and 200 %
 * font scale it must grow around its text: every line stays inside the card and above its bottom
 * padding, no text is squeezed below its own layout height, and the name keeps its line budget.
 */
@RunWith(AndroidJUnit4::class)
class DocumentCardLargeTextInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onePixel: Float
        get() = 1f / composeRule.activity.resources.displayMetrics.density

    @Test
    fun theCardGrowsAroundItsTextAt150Percent() = assertNothingIsClipped(fontScale = 1.5f)

    @Test
    fun theCardGrowsAroundItsTextAt200Percent() = assertNothingIsClipped(fontScale = 2f)

    @Test
    fun aLongFolderKeepsItsPageCountAt200Percent() = assertNothingIsClipped(
        fontScale = 2f,
        folderName = LongFolderName,
        captureName = "card-long-folder-200.png"
    )

    private fun assertNothingIsClipped(
        fontScale: Float,
        folderName: String = FolderName,
        captureName: String = "card-font-${(fontScale * 100).toInt()}.png"
    ) {
        composeRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = base.density, fontScale = fontScale)
            ) {
                ScannerAppTheme {
                    Box(modifier = Modifier.width(CardWidth).testTag(SceneTag)) {
                        HomeDocumentCard(
                            document = document(folderName),
                            callbacks = DocumentCardCallbacks(onClick = {}, onLongClick = {}, onAction = {}),
                            modifier = Modifier.testTag(CardTag)
                        )
                    }
                }
            }
        }

        val card = composeRule.onNodeWithTag(CardTag).getUnclippedBoundsInRoot()
        val contentBottom = card.bottom - DocumentCardMetrics().verticalPadding
        val signedCopy = composeRule.activity.getString(R.string.document_card_signed_copy)

        val shownName = documentCardTitleForDisplay(Name)
        val pageCount = composeRule.activity.resources.getQuantityString(R.plurals.page_count, 3, 3)
        listOf(shownName, folderName, pageCount, signedCopy).forEach { text ->
            val node = composeRule.onNodeWithText(text, substring = true, useUnmergedTree = true)
            node.assertIsDisplayed()
            val bounds = node.getUnclippedBoundsInRoot()
            assertInside(text, bounds, card)
            assertTrue(
                "'$text' ends at ${bounds.bottom}, below the card content bottom $contentBottom",
                bounds.bottom.value <= contentBottom.value + onePixel
            )
            val layout = textLayout(node)
            // Folder names keep their existing two-line ellipsis budget; the page count must
            // still move below and remain whole when the folder itself is longer than that.
            if (text != LongFolderName) {
                assertTrue("'$text' is squeezed below its text height", !layout.didOverflowHeight)
            }
        }
        if (folderName == LongFolderName) {
            val folderBottom = composeRule.onNodeWithText(folderName, useUnmergedTree = true)
                .getUnclippedBoundsInRoot().bottom
            val pageTop = composeRule.onNodeWithText(pageCount, substring = true, useUnmergedTree = true)
                .getUnclippedBoundsInRoot().top
            assertTrue("page count must move below the long folder", pageTop >= folderBottom)
        }

        val nameLayout = textLayout(composeRule.onNodeWithText(shownName, useUnmergedTree = true))
        assertTrue(
            "the name took ${nameLayout.lineCount} lines, over its budget",
            nameLayout.lineCount <= documentCardTitleMaxLines(fontScale)
        )
        assertEquals("the name must stay whole", false, nameLayout.hasVisualOverflow)
        assertTrue(
            "a ${fontScale}x card of ${card.bottom - card.top} did not grow past the shared minimum",
            (card.bottom - card.top) > DocumentCardMetrics().outerMinHeight
        )

        saveCapture(captureName)
    }

    private fun assertInside(label: String, bounds: DpRect, card: DpRect) {
        assertTrue(
            "'$label' $bounds leaves the card $card",
            bounds.left.value >= card.left.value - onePixel &&
                bounds.right.value <= card.right.value + onePixel &&
                bounds.top.value >= card.top.value - onePixel &&
                bounds.bottom.value <= card.bottom.value + onePixel
        )
    }

    private fun textLayout(node: SemanticsNodeInteraction): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    /** Synthetic card only; kept in the test app's cache for visual review, gone on uninstall. */
    private fun saveCapture(name: String) {
        val bitmap = composeRule.onNodeWithTag(SceneTag).captureToImage().asAndroidBitmap()
        File(composeRule.activity.cacheDir, name).outputStream().use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
    }

    private fun document(folderName: String) = DocumentUiModel(
        id = 1L,
        fileName = "invoice.pdf",
        displayName = Name,
        formattedDate = "1. Jan 2026",
        pageCount = 3,
        thumbnailUri = null,
        fileUri = "file:///invoice.pdf",
        formattedSize = "1 MB",
        ocrStatus = OcrStatus.DONE,
        extractedText = null,
        folderName = folderName,
        folderId = 7L,
        isSignedCopy = true,
        isFavorite = true
    )

    private companion object {
        const val SceneTag = "large_text_scene"
        const val CardTag = "large_text_card"
        const val Name = "Nordwind Versorgung · Rechnung"
        const val FolderName = "Rechnungen"
        const val LongFolderName = "Rechnungen und Versicherungsunterlagen"
        val CardWidth = 328.dp
    }
}
