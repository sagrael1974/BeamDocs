package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOcrCircleTag
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOcrRowTag
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The OCR row in Redesign B (`podglad-b-screen` P2-AC5, scope row 14 and F12), hosted Detail, light and
 * dark, for every OCR state: the visible and the spoken label are one string, the circle wears its state's
 * role, text and icon keep their contrast on the rendered fills, and a tap opens the panel at Half with what
 * that state has to say - the text, a local-processing note, the failure, or no text. A tap dispatches no
 * screen action, so no OCR rerun is reachable from the row. Synthetic data only.
 */
@RunWith(Parameterized::class)
class DetailOcrRowInstrumentedTest(private val dark: Boolean, private val fixture: Fixture) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val actions = mutableListOf<DocumentDetailAction>()
    private lateinit var palette: BeamPalette
    private val case: String get() = "${if (dark) "dark" else "light"} $fixture"

    @Test
    fun theRowShowsItsLabelAndItsStateCircle() {
        setScreen()
        val label = expectedLabel()
        val row = composeRule.onNodeWithTag(DetailOcrRowTag).fetchSemanticsNode()
        assertEquals(case, label, row.config[SemanticsProperties.ContentDescription].single())
        val visible = composeRule.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode()
        val layout = mutableListOf<TextLayoutResult>()
        visible.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layout)
        assertFalse("$case: label cut", layout.single().isLineEllipsized(layout.single().lineCount - 1))
        if (fixture.status != OcrStatus.DONE || fixture.text == null) {
            assertFalse("$case: no count without text", label.contains('·'))
        }

        val minimumHeight = with(composeRule.density) { RowMinHeight.toPx() }
        assertTrue("$case: row height ${row.boundsInRoot.height}", row.boundsInRoot.height >= minimumHeight - 1)

        val pixels = composeRule.onNodeWithTag(DetailOcrRowTag).captureToImage().toPixelMap()
        val circleNode = composeRule.onNodeWithTag(DetailOcrCircleTag, useUnmergedTree = true).fetchSemanticsNode()
        val inset = with(composeRule.density) { 4.dp.toPx() }
        val circleX = (circleNode.boundsInRoot.left - row.boundsInRoot.left + inset).toInt()
        val circleY = (circleNode.boundsInRoot.center.y - row.boundsInRoot.top).toInt()
        val circle = expectedCircle()
        assertNear("$case: circle role", circle.container, pixels[circleX, circleY])
        assertTrue("$case: icon ${contrast(circle.content, circle.container)}", contrast(circle.content, circle.container) >= IconContrast)

        val rowFill = pixels[pixels.width - inset.toInt() * 2, pixels.height / 2]
        assertNear("$case: row fill is the surface", palette.surface, rowFill)
        assertTrue("$case: label ${contrast(palette.text, rowFill)}", contrast(palette.text, rowFill) >= TextContrast)
        assertTrue("$case: count ${contrast(palette.textSub, rowFill)}", contrast(palette.textSub, rowFill) >= TextContrast)
    }

    @Test
    fun aTapOpensThePanelAtHalfWithWhatTheStateHasToSay() {
        setScreen()
        composeRule.onNodeWithTag(DetailOcrRowTag).performClick()
        composeRule.waitForIdle()

        val panel = composeRule.onNodeWithContentDescription(string(R.string.ocr_text_title)).fetchSemanticsNode()
        val panelActions = panel.config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }
        assertTrue("$case: Half offers expand, was $panelActions", string(R.string.ocr_panel_expand) in panelActions)
        assertTrue("$case: Half offers close, was $panelActions", string(R.string.ocr_panel_close) in panelActions)
        composeRule.onNodeWithText(expectedPanelText(), substring = true, useUnmergedTree = true).fetchSemanticsNode()
        composeRule.runOnIdle { assertEquals("$case: the row dispatches no screen action", emptyList<Any>(), actions) }
    }

    private fun setScreen() {
        composeRule.setContent {
            HostedDetailInB(
                dark = dark,
                uiState = DocumentDetailUiState.Success(
                    document = hostedDocument(ocrStatus = fixture.status, extractedText = fixture.text),
                    isSmartSuggestionHandled = true
                ),
                snackbarHostState = remember { SnackbarHostState() },
                onAction = { actions += it },
                onPalette = { palette = it }
            )
        }
        composeRule.waitForIdle()
    }

    private fun expectedLabel(): String {
        if (fixture.status != OcrStatus.DONE) return string(detailOcrPreviewCompactLabel(fixture.status))
        val words = fixture.text?.trim()?.split(Regex("\\s+"))?.size ?: return string(R.string.ocr_text_show)
        val count = composeRule.activity.resources.getQuantityString(R.plurals.ocr_word_count, words, words)
        return string(R.string.ocr_text_show) + " · " + count
    }

    private fun expectedCircle(): DetailOcrCircleColors = when (fixture.status) {
        OcrStatus.DONE, OcrStatus.PENDING, OcrStatus.PROCESSING -> DetailOcrCircleColors(palette.primaryCont, palette.onPrimaryCont)
        OcrStatus.FAILED -> DetailOcrCircleColors(palette.errorCont, palette.onErrorCont)
        OcrStatus.NO_TEXT, OcrStatus.NONE -> DetailOcrCircleColors(palette.surfaceRaised, palette.textSub)
    }

    private fun expectedPanelText(): String = when (fixture.status) {
        OcrStatus.DONE -> fixture.text?.substringBefore(' ') ?: string(R.string.ocr_text_empty_body)
        OcrStatus.PENDING -> string(R.string.ocr_status_pending_body)
        OcrStatus.PROCESSING -> string(R.string.ocr_status_processing_body)
        OcrStatus.FAILED -> string(R.string.ocr_status_failed_body)
        OcrStatus.NO_TEXT -> string(R.string.ocr_status_no_text_body)
        OcrStatus.NONE -> string(R.string.ocr_status_none_body)
    }

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun assertNear(message: String, expected: Color, actual: Color) = assertTrue(
        "$message: expected $expected, was $actual",
        abs(expected.red - actual.red) <= ColorTolerance && abs(expected.green - actual.green) <= ColorTolerance &&
            abs(expected.blue - actual.blue) <= ColorTolerance
    )

    private fun contrast(a: Color, b: Color): Float {
        val la = a.luminance() + 0.05f
        val lb = b.luminance() + 0.05f
        return max(la, lb) / min(la, lb)
    }

    /** One OCR state; [text] is the recognized text, `null` when there is none. */
    data class Fixture(val status: OcrStatus, val text: String?) {
        override fun toString(): String = "$status${if (text == null) "" else " with text"}"
    }

    companion object {
        private val RowMinHeight = 60.dp
        private const val TextContrast = 4.5f
        private const val IconContrast = 3f
        private const val ColorTolerance = 0.03f
        private const val SyntheticText = "Synthetic lease text for a test flat with four pages"

        @JvmStatic
        @Parameterized.Parameters(name = "dark={0} {1}")
        fun cases(): List<Array<Any>> {
            val fixtures = listOf(
                Fixture(OcrStatus.DONE, SyntheticText),
                Fixture(OcrStatus.DONE, null),
                Fixture(OcrStatus.PENDING, null),
                Fixture(OcrStatus.PROCESSING, null),
                Fixture(OcrStatus.FAILED, null),
                Fixture(OcrStatus.NO_TEXT, null),
                Fixture(OcrStatus.NONE, null)
            )
            return listOf(false, true).flatMap { dark -> fixtures.map { arrayOf(dark, it) } }
        }
    }
}
