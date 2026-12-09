package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamFolderTone
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentCardBFixtures
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.FolderTonePixels.anyPixel
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.FolderTonePixels.assertPixel
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.FolderTonePixels.close
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.FolderTonePixels.hex
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.FolderTonePixels.pageBox
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * S3-B3a1, A3 and A4: under the Redesign B card style the tray takes the document's folder tone
 * (folder id 2 = `finanse`, unfiled = the neutral pair) at the unchanged 48x58 tray and 40x52 page, and
 * the folder is a tagged badge with the tone's fill and ink, no folder icon and no separator dot before
 * the page count; the card's merged semantics keep the folder name. Light and dark, Polish, synthetic
 * documents, Compose instrumentation on `BeamDocs_D1`.
 */
@RunWith(AndroidJUnit4::class)
class DocumentCardFolderToneInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    /** What the composition resolved, read back by the assertions. */
    private class Resolved(
        val finanse: Pair<Color, Color>,
        val neutral: Pair<Color, Color>,
        val surfaceRaised: Color,
        val unfiledName: String
    )

    private var mode by mutableStateOf(ThemeMode.LIGHT)
    private var content by mutableStateOf<@Composable () -> Unit>({})
    private var started = false
    private lateinit var resolved: Resolved
    private val density: Float get() = composeRule.density.density
    private val Dp.px: Float get() = value * density
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val filed: DocumentUiModel
        get() = document(id = 21L, title = "Umowa leasingu", folderId = 2L, folderName = FOLDER_NAME, image = 1)
    private val unfiled: DocumentUiModel
        get() = document(id = 22L, title = "Paragon sklepowy", folderId = null, folderName = null, image = 2)

    // ---- A3 -----------------------------------------------------------------------------------

    @Test
    fun aFiledTrayTakesItsFolderToneAndAnUnfiledTrayTheNeutralPairAtTheUnchangedSizes() {
        listOf(false, true).forEach { dark ->
            show(dark) {
                Card(filed, FILED)
                Card(unfiled, UNFILED, gapAbove = true)
            }
            val label = if (dark) "dark" else "light"
            val expected = mapOf(FILED to resolved.finanse.first, UNFILED to resolved.neutral.first)
            // The test can only fail on the old tray if the tones differ from the old role.
            expected.forEach { (tag, fill) ->
                assertFalse("$label $tag tone ${hex(fill)} equals surfaceRaised", close(fill, resolved.surfaceRaised, 2))
            }
            expected.forEach { (tag, fill) -> waitForPage(tag, fill) }
            val image = capture()
            expected.forEach { (tag, fill) ->
                val tray = bounds(DOCUMENT_CARD_TRAY_TAG, within = tag)
                assertDp("$label $tag tray width", 48.dp, tray.width)
                assertDp("$label $tag tray height", 58.dp, tray.height)
                // The page covers the middle and the bottom: sample the 4 dp side bands at mid-height.
                assertPixel("$label $tag tray start band", fill, image, tray.left + 2.dp.px, tray.center.y)
                assertPixel("$label $tag tray end band", fill, image, tray.right - 2.dp.px, tray.center.y)
                val page = pageBox(image, tray, fill, radiusPx = 12.dp.px)
                assertDp("$label $tag page width", 40.dp, page.width, 1.5f)
                assertDp("$label $tag page height", 52.dp, page.height, 1.5f)
            }
        }
    }

    // ---- A4 -----------------------------------------------------------------------------------

    @Test
    fun theFolderIsATaggedBadgeInItsToneWithoutIconOrSeparatorAndStaysInSemantics() {
        listOf(false, true).forEach { dark ->
            show(dark) {
                Card(filed, FILED)
                Card(unfiled, UNFILED, gapAbove = true)
            }
            val label = if (dark) "dark" else "light"
            assertEquals("Polish unfiled name", "Bez folderu", resolved.unfiledName)
            val image = capture()
            listOf(
                Triple(FILED, FOLDER_NAME, resolved.finanse),
                Triple(UNFILED, resolved.unfiledName, resolved.neutral)
            ).forEach { (tag, name, tone) ->
                val badge = bounds(DOCUMENT_FOLDER_BADGE_TAG, within = tag)
                val nameNode = composeRule.onNode(
                    hasText(name) and hasAnyAncestor(hasTestTag(DOCUMENT_FOLDER_BADGE_TAG)) and hasAnyAncestor(hasTestTag(tag)),
                    useUnmergedTree = true
                )
                nameNode.assertExists("$label $tag: '$name' is not text inside the badge")
                // Fill: the 10 dp start padding of the badge at mid-height, clear of the text and the 10 dp radius.
                assertPixel("$label $tag badge fill", tone.first, image, badge.left + 4.dp.px, badge.center.y)
                // Ink: the bold name has fully covered pixels in the tone's content colour.
                val text = nameNode.fetchSemanticsNode().boundsInRoot
                assertTrue(
                    "$label $tag badge ink ${hex(tone.second)} not found in $text",
                    anyPixel(image, text, tone.second, tolerance = 6)
                )
                // No folder icon before it: the badge starts the meta line at the text column's edge,
                // as the title does.
                val title = composeRule.onNode(
                    hasText(if (tag == FILED) filed.listTitle else unfiled.listTitle) and hasAnyAncestor(hasTestTag(tag)),
                    useUnmergedTree = true
                ).fetchSemanticsNode().boundsInRoot
                assertNear("$label $tag badge starts at the text column", title.left, badge.left, 1.5f * density)
                // No separator dot anywhere in the card; the page count follows the badge on its line.
                assertEquals(
                    "$label $tag separator dots",
                    0,
                    composeRule.onAllNodes(hasText("·", substring = true) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)
                        .fetchSemanticsNodes().size
                )
                val pages = composeRule.onNode(
                    hasText(pageText(tag)) and hasAnyAncestor(hasTestTag(tag)),
                    useUnmergedTree = true
                ).fetchSemanticsNode().boundsInRoot
                assertNear("$label $tag count 8 dp after the badge", badge.right + 8.dp.px, pages.left, 1.5f * density)
                // Merged semantics: the clickable card reads the folder name.
                composeRule.onNode(hasClickAction() and hasAnyAncestor(hasTestTag(tag)) and hasText(name, substring = true))
                    .assertExists("$label $tag: the card's merged semantics lack '$name'")
            }
        }
    }

    // ---- scene ----------------------------------------------------------------------------------

    private fun show(dark: Boolean, body: @Composable () -> Unit) {
        mode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT
        content = body
        if (!started) {
            started = true
            composeRule.setContent {
                DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList("pl-PL"))) {
                    ScannerAppTheme(themeMode = mode) {
                        BeamScreenTheme(BeamScreen.Folders) { Page() }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun Page() {
        val palette = BeamColors.current
        val finanse = BeamFolderTone.Finanse.container to BeamFolderTone.Finanse.content
        val neutral = BeamFolderTone.Neutral.container to BeamFolderTone.Neutral.content
        val unfiledName = stringResource(R.string.unfiled_documents)
        SideEffect { resolved = Resolved(finanse, neutral, palette.surfaceRaised, unfiledName) }
        Box(modifier = Modifier.fillMaxSize().background(palette.bg)) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) { content() }
        }
    }

    @Composable
    private fun Card(document: DocumentUiModel, tag: String, gapAbove: Boolean = false) {
        HomeDocumentCard(
            document = document,
            callbacks = DocumentCardCallbacks(onClick = {}, onLongClick = {}, onAction = {}),
            showSeparatorAbove = gapAbove,
            modifier = Modifier.testTag(tag)
        )
    }

    private fun document(id: Long, title: String, folderId: Long?, folderName: String?, image: Int) = DocumentUiModel(
        id = id,
        fileName = "$title.pdf",
        displayName = title,
        createdAtMillis = DocumentCardBFixtures.BASE_MILLIS,
        formattedDate = "9 gru 2026",
        pageCount = 3,
        thumbnailUri = DocumentCardBFixtures.pageImage(context, image),
        fileUri = "file:///synthetic/$id.pdf",
        formattedSize = "1 MB",
        ocrStatus = OcrStatus.DONE,
        extractedText = null,
        folderName = folderName,
        folderId = folderId,
        isFavorite = false
    )

    /** The Polish "3 strony", read from the card itself so the test does not depend on the system locale. */
    private fun pageText(tag: String): String = composeRule.onAllNodes(
        hasText("3 ", substring = true) and hasAnyAncestor(hasTestTag(tag)),
        useUnmergedTree = true
    ).fetchSemanticsNodes().first().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text

    private fun waitForPage(tag: String, fill: Color) {
        composeRule.waitUntil(5_000) {
            val tray = bounds(DOCUMENT_CARD_TRAY_TAG, within = tag)
            !close(FolderTonePixels.pixel(capture(), tray.center.x, tray.center.y), fill, 3)
        }
    }

    private fun capture(): Bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()

    private fun bounds(tag: String, within: String): Rect = node(tag, within).fetchSemanticsNode().boundsInRoot

    private fun node(tag: String, within: String): SemanticsNodeInteraction = composeRule.onNode(
        hasTestTag(tag) and hasAnyAncestor(hasTestTag(within)),
        useUnmergedTree = true
    )

    private fun assertDp(label: String, expected: Dp, actualPx: Float, tolerance: Float = 1f) =
        assertNear(label, expected.px, actualPx, tolerance * density)

    private fun assertNear(label: String, expected: Float, actual: Float, tolerancePx: Float = 1.5f) =
        assertTrue("$label: $actual px, expected $expected (+-$tolerancePx)", abs(actual - expected) <= tolerancePx)

    private companion object {
        const val FILED = "filed"
        const val UNFILED = "unfiled"
        const val FOLDER_NAME = "Finanse"
    }
}
