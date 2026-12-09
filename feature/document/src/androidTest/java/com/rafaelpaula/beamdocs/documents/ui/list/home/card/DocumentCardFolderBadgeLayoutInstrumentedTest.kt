package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import kotlin.math.ceil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * S3-B3a1, A6: the folder badge with the longest folder name (32 characters) at 360 dp and 412 dp,
 * font scale 1.0, 1.5 and 2.0, Polish and German, stays inside the card, takes one line and ends in
 * an ellipsis when it does not fit, and the page count moves under it when both do not share a line;
 * the short `Dom` keeps badge and count on one line at 1.0. Configurations are forced with
 * `DeviceConfigurationOverride`; run on `BeamDocs_D1` and again on `BeamDocs_D2` for the 2.0 cells.
 */
@RunWith(AndroidJUnit4::class)
class DocumentCardFolderBadgeLayoutInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var fontScale by mutableFloatStateOf(1f)
    private var locale by mutableStateOf("pl-PL")
    private var screenWidth by mutableStateOf(360.dp)
    private var folderName by mutableStateOf(LONG_NAME)
    private var started = false
    private val density: Float get() = composeRule.density.density

    @Test
    fun theLongestFolderNameKeepsOneEllipsizedLineAndPushesThePageCountUnderTheBadge() {
        listOf(360.dp, 412.dp).forEach { width ->
            LOCALES.forEach { tag ->
                SCALES.forEach { scale ->
                    configure(width = width, localeTag = tag, scale = scale, name = LONG_NAME)
                    val label = "$tag ${width.value.toInt()} dp x$scale"
                    val card = bounds(CARD)
                    val badge = badgeBounds()
                    assertInside("$label badge", badge, card)
                    val layout = badgeTextLayout()
                    val ellipsized = layout.isLineEllipsized(0)
                    assertEquals(
                        "$label badge lines=${layout.lineCount} ellipsized=$ellipsized width=${layout.size.width} px",
                        1,
                        layout.lineCount
                    )
                    // Whether the name fits is measured, not guessed per width: its one-line width
                    // against the room the badge's text was given.
                    val nameWidth = layout.multiParagraph.intrinsics.maxIntrinsicWidth
                    val textRoom = layout.layoutInput.constraints.maxWidth
                    val nameFits = ceil(nameWidth) <= textRoom
                    assertEquals(
                        "$label ellipsis: name needs $nameWidth px, the badge text has $textRoom px " +
                            "(fits=$nameFits), ellipsized=$ellipsized",
                        !nameFits,
                        ellipsized
                    )
                    val pages = pageCountBounds()
                    assertInside("$label page count", pages, card)
                    // Badge and count share a line only while both fit the meta row (the title's width).
                    val rowWidth = titleBounds().width
                    val countWidth = pageCountLayout().multiParagraph.intrinsics.maxIntrinsicWidth
                    val oneLine = ceil(nameWidth) + ceil(countWidth) + (2 * 10f + 8f) * density
                    val stacked = pages.top >= badge.bottom - 0.5f
                    assertEquals(
                        "$label count under the badge: one line needs $oneLine px (name $nameWidth + count " +
                            "$countWidth + chrome), the row has $rowWidth px; count top ${pages.top}, " +
                            "badge bottom ${badge.bottom}",
                        oneLine > rowWidth,
                        stacked
                    )
                }
            }
        }
    }

    @Test
    fun aShortFolderNameKeepsBadgeAndPageCountOnOneLineAt100Percent() {
        LOCALES.forEach { tag ->
            configure(width = 360.dp, localeTag = tag, scale = 1f, name = SHORT_NAME)
            val label = "$tag 360 dp x1.0"
            val badge = badgeBounds()
            val pages = pageCountBounds()
            val layout = badgeTextLayout()
            assertEquals("$label short badge lines", 1, layout.lineCount)
            assertEquals("$label short badge ellipsized", false, layout.isLineEllipsized(0))
            assertTrue(
                "$label count ${pages.top}..${pages.bottom} must share the badge's line ${badge.top}..${badge.bottom}",
                pages.top < badge.bottom && pages.bottom > badge.top
            )
            val gap = (pages.left - badge.right) / density
            assertTrue("$label gap badge -> count $gap dp, expected 8", kotlin.math.abs(gap - 8f) <= 1.5f)
        }
    }

    private fun configure(width: Dp, localeTag: String, scale: Float, name: String) {
        screenWidth = width
        locale = localeTag
        fontScale = scale
        folderName = name
        if (!started) {
            started = true
            composeRule.setContent {
                DeviceConfigurationOverride(
                    DeviceConfigurationOverride.FontScale(fontScale) then
                        DeviceConfigurationOverride.Locales(LocaleList(locale))
                ) {
                    ScannerAppTheme {
                        BeamScreenTheme(BeamScreen.Folders) {
                            // The screen's width with the list's 16 dp page margins.
                            Box(modifier = Modifier.width(screenWidth).padding(horizontal = 16.dp)) {
                                HomeDocumentCard(
                                    document = document(folderName),
                                    callbacks = DocumentCardCallbacks(onClick = {}, onLongClick = {}, onAction = {}),
                                    modifier = Modifier.testTag(CARD)
                                )
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun document(folder: String) = DocumentUiModel(
        id = 31L,
        fileName = "$TITLE.pdf",
        displayName = TITLE,
        formattedDate = "9 gru 2026",
        pageCount = 12,
        thumbnailUri = null,
        fileUri = "file:///synthetic/31.pdf",
        formattedSize = "1 MB",
        ocrStatus = OcrStatus.DONE,
        extractedText = null,
        folderName = folder,
        folderId = 4L,
        isFavorite = false
    )

    private fun badgeBounds(): Rect = composeRule.onNode(
        hasTestTag(DOCUMENT_FOLDER_BADGE_TAG) and hasAnyAncestor(hasTestTag(CARD)),
        useUnmergedTree = true
    ).fetchSemanticsNode().boundsInRoot

    private fun badgeText(): SemanticsNodeInteraction = composeRule.onNode(
        hasText(folderName) and hasAnyAncestor(hasTestTag(DOCUMENT_FOLDER_BADGE_TAG)),
        useUnmergedTree = true
    )

    private fun badgeTextLayout(): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        badgeText().fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    /** "12 stron" / "12 Seiten": the one text of the card that starts with the page count. */
    private fun pageCountNode(): SemanticsNode = composeRule.onAllNodes(
        hasText("12 ", substring = true) and hasAnyAncestor(hasTestTag(CARD)),
        useUnmergedTree = true
    ).fetchSemanticsNodes().single { it.config[SemanticsProperties.Text].first().text.startsWith("12 ") }

    private fun pageCountBounds(): Rect = pageCountNode().boundsInRoot

    private fun pageCountLayout(): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        pageCountNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    /** The title fills the text column's width, which the meta row shares. */
    private fun titleBounds(): Rect = composeRule.onNode(
        hasText(TITLE) and hasAnyAncestor(hasTestTag(CARD)),
        useUnmergedTree = true
    ).fetchSemanticsNode().boundsInRoot

    private fun bounds(tag: String): Rect = composeRule.onNode(hasTestTag(tag), useUnmergedTree = true)
        .fetchSemanticsNode().boundsInRoot

    private fun assertInside(label: String, inner: Rect, outer: Rect) {
        assertTrue(
            "$label $inner leaves the card $outer",
            inner.left >= outer.left - 1f && inner.right <= outer.right + 1f &&
                inner.top >= outer.top - 1f && inner.bottom <= outer.bottom + 1f
        )
    }

    private companion object {
        const val CARD = "badge_layout_card"
        const val TITLE = "Zeznanie roczne"
        const val LONG_NAME = "Dokumenty podatkowe za rok 2025!"
        const val SHORT_NAME = "Dom"
        val LOCALES = listOf("pl-PL", "de-DE")
        val SCALES = listOf(1f, 1.5f, 2f)
    }
}
