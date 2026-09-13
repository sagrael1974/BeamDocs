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
 * The recognized-text panel offers copy and share, and nothing that reruns OCR:
 * the manual rerun and the "more" menu that held it are gone (Slice 16a). Both
 * remaining labels stay whole in Polish and German at 100% and 200% font scale,
 * and a failed recognition still explains itself.
 */
@RunWith(Parameterized::class)
class DetailOcrPanelActionsInstrumentedTest(
    private val languageTag: String,
    private val fontScale: Float,
    private val status: OcrStatus
) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val locale: Locale get() = Locale.forLanguageTag(languageTag)

    private fun string(id: Int): String =
        localizedContext(composeRule.activity, locale).getString(id)

    @Test
    fun thePanelOffersCopyAndShareAndNoMoreMenu() {
        composeRule.setContent { PanelScene() }

        listOf(R.string.ocr_text_copy_all, R.string.ocr_text_share_text).forEach { id ->
            val label = composeRule.onNodeWithText(string(id), useUnmergedTree = true)
            label.assertIsDisplayed()
            assertNull("$languageTag ${fontScale}x $status", label.cutDescription())
        }
        composeRule
            .onAllNodesWithText(string(R.string.post_scan_action_more), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun aFailedRecognitionStillExplainsItself() {
        if (status != OcrStatus.FAILED) return
        composeRule.setContent { PanelScene() }

        composeRule
            .onNodeWithText(string(R.string.ocr_status_failed_body), useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Composable
    private fun PanelScene() {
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
                        document = document(),
                        text = if (status == OcrStatus.DONE) SyntheticText else null,
                        dragHandleModifier = Modifier,
                        bodyNestedScrollConnection = object : NestedScrollConnection {},
                        onCopyAll = {},
                        onShareText = {}
                    )
                }
            }
        }
    }

    private fun document() = DocumentDetailUiModel(
        id = 1L,
        fileName = "Synthetic.pdf",
        displayName = "Synthetic",
        formattedDate = "13 Sep 2026, 12:00",
        pageCount = 1,
        thumbnailUri = null,
        fileUri = "",
        ocrStatus = status,
        extractedText = if (status == OcrStatus.DONE) SyntheticText else null
    )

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
        private const val SyntheticText = "Rechnung 2026\n\nBetrag 12,50 EUR"

        @JvmStatic
        @Parameterized.Parameters(name = "{0} {1}x {2}")
        fun cases(): List<Array<Any>> =
            listOf("pl", "de").flatMap { tag ->
                listOf(1f, 2f).flatMap { scale ->
                    listOf(OcrStatus.DONE, OcrStatus.FAILED).map { status ->
                        arrayOf<Any>(tag, scale, status)
                    }
                }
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
