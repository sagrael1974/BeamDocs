package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.CommittedPageLayout
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOcrBottomPanel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * Page tools R3c AC9: the coverage notice names the **displayed** page numbers of the revision
 * shown, switches with the layout in the same frame, and never labels old coverage with a new
 * layout while the plain document waits for its enrichment (variant B of R3C-15). One locale and
 * scale; the language and font-scale matrix is [DetailOcrCoverageNoticeInstrumentedTest].
 * Layout JSON is synthetic.
 */
class DetailOcrCoverageNoticeLayoutInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var document by mutableStateOf(enriched(CommittedPageLayout.Applied(Reversed)))

    @Test
    fun reversedOrderShowsDisplayedNumbersAndSwitchesInTheSameFrame() {
        mount()
        awaitVisible(failed("43"))
        assertVisible(failed("43"), skipped("1–5"))

        composeRule.mainClock.autoAdvance = false
        switchTo(enriched(CommittedPageLayout.Source))
        assertVisible(failed("3"), skipped("41–45"))
        assertAbsent(failed("43"), skipped("1–5"))

        switchTo(enriched(CommittedPageLayout.Unknown))
        assertVisible(title())
        assertAbsent(failed("3"), skipped("41–45"), failed("43"), skipped("1–5"))

        switchTo(enriched(CommittedPageLayout.Applied(Reversed)))
        assertVisible(failed("43"), skipped("1–5"))
        assertAbsent(failed("3"), skipped("41–45"))
    }

    @Test
    fun thePlainDocumentBeforeEnrichmentNeverLabelsOldCoverageWithTheSourceOrder() {
        mount()
        awaitVisible(failed("43"))

        composeRule.mainClock.autoAdvance = false
        switchTo(plain())
        assertVisible(failed("43"), skipped("1–5"))
        repeat(TransitionFrames) {
            assertAbsent(failed("3"), skipped("41–45"))
            Thread.sleep(FramePauseMillis)
            composeRule.mainClock.advanceTimeByFrame()
        }
        assertAbsent(failed("3"), skipped("41–45"))

        composeRule.mainClock.autoAdvance = true
        composeRule.runOnUiThread { document = enriched(CommittedPageLayout.Applied(Reversed)) }
        awaitVisible(failed("43"))
        assertVisible(failed("43"), skipped("1–5"))
        assertAbsent(failed("3"), skipped("41–45"))
    }

    private fun mount() {
        composeRule.setContent {
            ScannerAppTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 640.dp)) {
                    DetailOcrBottomPanel(
                        document = document,
                        text = SyntheticText,
                        dragHandleModifier = Modifier,
                        bodyNestedScrollConnection = object : NestedScrollConnection {},
                        onCopyAll = {},
                        onShareText = {}
                    )
                }
            }
        }
    }

    /** One frame after the change: nothing waits for the off-main text preparation. */
    private fun switchTo(next: DocumentDetailUiModel) {
        composeRule.runOnUiThread { document = next }
        composeRule.mainClock.advanceTimeByFrame()
    }

    private fun title(): String = composeRule.activity.getString(R.string.ocr_coverage_incomplete_title)
    private fun failed(pages: String): String = composeRule.activity.getString(R.string.ocr_coverage_failed_pages, pages)
    private fun skipped(pages: String): String = composeRule.activity.getString(R.string.ocr_coverage_skipped_pages, pages)

    private fun count(text: String): Int =
        composeRule.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().size

    private fun assertVisible(vararg texts: String) = texts.forEach { assertEquals(it, 1, count(it)) }

    private fun assertAbsent(vararg texts: String) = texts.forEach { assertEquals(it, 0, count(it)) }

    private fun awaitVisible(text: String) {
        composeRule.waitUntil(timeoutMillis = PrepareTimeoutMillis) { count(text) == 1 }
    }

    private fun enriched(layout: CommittedPageLayout) = plain().copy(ocrLayoutJson = IncompleteLayoutJson, ocrPageLayout = layout)

    /** The `Loaded` model: the document row without its OCR JSON, default source order. */
    private fun plain() = DocumentDetailUiModel(
        id = 1L,
        fileName = "Synthetic.pdf",
        displayName = "Synthetic",
        formattedDate = "13 Sep 2026, 12:00",
        pageCount = 45,
        thumbnailUri = null,
        fileUri = "",
        ocrStatus = OcrStatus.DONE,
        extractedText = SyntheticText
    )

    private companion object {
        const val PrepareTimeoutMillis = 5_000L
        const val TransitionFrames = 20
        const val FramePauseMillis = 20L

        const val SyntheticText = "Rechnung 2026\n\nBetrag 12,50 EUR"

        val Reversed: PageLayout = requireNotNull(PageLayout.of((44 downTo 0).toList(), List(45) { 0 }))

        const val PageJson =
            """{"pageIndex":0,"width":null,"height":null,"coordUnit":"UNKNOWN","source":"OCR","blocks":[""" +
                """{"id":"p0_b0","text":"Rechnung 2026","bbox":null,"corners":[],"angleDeg":null,""" +
                """"readingOrderIndex":0,"source":"OCR","lines":[{"id":"p0_b0_l0","text":"Rechnung 2026",""" +
                """"bbox":null,"corners":[],"angleDeg":null,"readingOrderIndex":0,"source":"OCR"}]}]}"""

        /** 45 source pages: page 3 failed, pages 41-45 past the bitmap OCR budget. */
        val IncompleteLayoutJson: String = run {
            val outcomes = (0 until 45).joinToString(separator = ",") { index ->
                val outcome = when {
                    index == 2 -> "OCR_FAILED"
                    index >= 40 -> "SKIPPED_BY_BUDGET"
                    else -> "OCR_TEXT"
                }
                """{"pageIndex":$index,"outcome":"$outcome"}"""
            }
            """{"layoutVersion":2,"readingOrderVersion":1,"pages":[$PageJson],""" +
                """"coverage":{"totalPages":45,"pages":[$outcomes]}}"""
        }
    }
}
