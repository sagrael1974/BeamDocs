package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOcrBottomPanel
import java.util.Locale
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The recognized-text panel names failed and skipped pages when the stored coverage lists them
 * (Slice 16c), in every app language at 100% and 200% font scale without cutting a line, and says
 * nothing for an older artifact whose coverage is unknown. Layout JSON is synthetic.
 */
@RunWith(Parameterized::class)
class DetailOcrCoverageNoticeInstrumentedTest(
    private val languageTag: String,
    private val fontScale: Float
) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val locale: Locale get() = Locale.forLanguageTag(languageTag)

    private fun context(): Context = localizedContext(composeRule.activity, locale)

    @Test
    fun incompleteCoverageNamesFailedAndSkippedPagesWithoutCuttingText() {
        composeRule.setContent { PanelScene(layoutJson = IncompleteLayoutJson) }
        awaitPreparedText()

        listOf(
            context().getString(R.string.ocr_coverage_incomplete_title),
            context().getString(R.string.ocr_coverage_failed_pages, "3"),
            context().getString(R.string.ocr_coverage_skipped_pages, "41–45")
        ).forEach { text ->
            val node = composeRule.onNodeWithText(text, useUnmergedTree = true)
            node.assertIsDisplayed()
            assertNull("$languageTag ${fontScale}x: $text", node.cutDescription())
        }
    }

    @Test
    fun unknownCoverageOfAnOlderArtifactShowsNoNotice() {
        composeRule.setContent { PanelScene(layoutJson = LegacyLayoutJson) }
        awaitPreparedText()

        composeRule
            .onAllNodesWithText(context().getString(R.string.ocr_coverage_incomplete_title), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Composable
    private fun PanelScene(layoutJson: String) {
        ScannerAppTheme {
            val baseContext = LocalContext.current
            val context = remember(baseContext) { localizedContext(baseContext, locale) }
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalContext provides context,
                LocalConfiguration provides context.resources.configuration,
                LocalResources provides context.resources,
                LocalDensity provides Density(base.density, fontScale)
            ) {
                Box(modifier = Modifier.size(width = 360.dp, height = 640.dp)) {
                    DetailOcrBottomPanel(
                        document = document(layoutJson),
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

    private fun document(layoutJson: String) = DocumentDetailUiModel(
        id = 1L,
        fileName = "Synthetic.pdf",
        displayName = "Synthetic",
        formattedDate = "13 Sep 2026, 12:00",
        pageCount = 45,
        thumbnailUri = null,
        fileUri = "",
        ocrStatus = OcrStatus.DONE,
        extractedText = SyntheticText,
        ocrLayoutJson = layoutJson
    )

    /**
     * The panel prepares the text it renders off the main thread, so both the notice and its
     * absence are only meaningful once the recognized text is on screen.
     */
    private fun awaitPreparedText() {
        composeRule.waitUntil(timeoutMillis = PrepareTimeoutMillis) {
            composeRule
                .onAllNodesWithText(FirstBlockText, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    /** Null when the whole text fits; otherwise which line is cut and how. */
    private fun SemanticsNodeInteraction.cutDescription(): String? {
        val layouts = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.firstOrNull() ?: return "no text layout"
        val cutLine = (0 until layout.lineCount).firstOrNull { line ->
            layout.isLineEllipsized(line) ||
                layout.getLineRight(line) - layout.getLineLeft(line) > layout.size.width + 1f
        }
        if (cutLine == null && !layout.didOverflowHeight) return null
        return "line $cutLine of ${layout.lineCount}, height overflow ${layout.didOverflowHeight}"
    }

    companion object {
        private const val FirstBlockText = "Rechnung 2026"
        private const val PrepareTimeoutMillis = 5_000L

        private const val SyntheticText = "Rechnung 2026\n\nBetrag 12,50 EUR"

        private const val PageJson =
            """{"pageIndex":0,"width":null,"height":null,"coordUnit":"UNKNOWN","source":"OCR","blocks":[""" +
                """{"id":"p0_b0","text":"Rechnung 2026","bbox":null,"corners":[],"angleDeg":null,""" +
                """"readingOrderIndex":0,"source":"OCR","lines":[{"id":"p0_b0_l0","text":"Rechnung 2026",""" +
                """"bbox":null,"corners":[],"angleDeg":null,"readingOrderIndex":0,"source":"OCR"}]}]}"""

        /** 45 pages: page 3 failed, pages 41-45 past the bitmap OCR budget. */
        private val IncompleteLayoutJson: String = run {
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

        private val LegacyLayoutJson: String =
            """{"layoutVersion":1,"readingOrderVersion":1,"pages":[$PageJson]}"""

        @JvmStatic
        @Parameterized.Parameters(name = "{0} {1}x")
        fun cases(): List<Array<Any>> =
            listOf("en", "pl", "de", "es", "fr", "it", "nl", "pt").flatMap { tag ->
                listOf(1f, 2f).map { scale -> arrayOf<Any>(tag, scale) }
            }

        /** The activity with its resources in another locale, still wrapping the activity. */
        private fun localizedContext(base: Context, locale: Locale): Context {
            val configuration = Configuration(base.resources.configuration).apply { setLocale(locale) }
            val localized: Resources = base.createConfigurationContext(configuration).resources
            return object : ContextWrapper(base) {
                override fun getResources(): Resources = localized
            }
        }
    }
}
