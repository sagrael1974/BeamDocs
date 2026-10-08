package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailCollapsedOcrDock
import com.rafaelpaula.beamdocs.documents.ui.detail.components.ProvideDetailLayoutMetrics
import java.util.Locale
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The OCR action says what it does and how much text it holds - "Show text · 26 words" -
 * with the localized plural, and announces exactly that. It keeps a 48 dp touch target,
 * wraps instead of cutting the action or the count at large text, and stays inside the
 * slot the Detail metrics reserve for it. Other statuses keep their own message.
 */
@RunWith(Parameterized::class)
class DetailOcrActionChipInstrumentedTest(
    private val languageTag: String,
    private val fontScale: Float
) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val locale: Locale get() = Locale.forLanguageTag(languageTag)

    private val resources: Resources
        get() = localizedContext(composeRule.activity, locale).resources

    private var status by mutableStateOf(OcrStatus.DONE)
    private var wordCount by mutableStateOf(1)

    @Test
    fun theActionShowsTheWordCountWholeAndReachable() {
        composeRule.setContent { DockScene() }

        WordCounts.forEach { count ->
            wordCount = count
            composeRule.waitForIdle()
            val label = resources.getString(R.string.ocr_text_show) + " · " +
                resources.getQuantityString(R.plurals.ocr_word_count, count, count)
            val case = "$languageTag ${fontScale}x $count words"

            val action = composeRule.onNode(hasContentDescription(label) and hasClickAction())
            val touch = action.fetchSemanticsNode().touchBoundsInRoot
            with(composeRule.density) {
                assertTrue("$case: touch height ${touch.height}", touch.height >= BeamUi.minTouchTarget.toPx() - 1f)
                assertTrue("$case: touch width ${touch.width}", touch.width >= BeamUi.minTouchTarget.toPx() - 1f)
            }
            val text = composeRule.onNodeWithText(label, useUnmergedTree = true)
            assertNull(case, text.cutDescription())

            val chip = action.fetchSemanticsNode().boundsInRoot
            val slot = composeRule.onNodeWithTag(DockTag).fetchSemanticsNode().boundsInRoot
            assertTrue(
                "$case: chip $chip outside the reserved slot $slot",
                chip.top >= slot.top - 1f && chip.bottom <= slot.bottom + 1f
            )
        }
    }

    @Test
    fun otherStatusesKeepTheirMessageAndNeverOfferText() {
        composeRule.setContent { DockScene() }
        val show = resources.getString(R.string.ocr_text_show)

        mapOf(
            OcrStatus.PROCESSING to R.string.detail_meta_ocr_running,
            OcrStatus.FAILED to R.string.detail_meta_ocr_failed,
            OcrStatus.NO_TEXT to R.string.detail_meta_no_text
        ).forEach { (ocrStatus, messageId) ->
            status = ocrStatus
            composeRule.waitForIdle()
            val message = resources.getString(messageId)
            composeRule.onNode(hasContentDescription(message) and hasClickAction()).fetchSemanticsNode()
            composeRule
                .onAllNodesWithText(show, substring = true, useUnmergedTree = true)
                .assertCountEquals(0)
        }
    }

    @Composable
    private fun DockScene() {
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
                ProvideDetailLayoutMetrics {
                    Box(modifier = Modifier.width(360.dp)) {
                        DetailCollapsedOcrDock(
                            document = document(status, wordCount),
                            interactive = true,
                            focusRequester = remember { FocusRequester() },
                            onClick = {},
                            modifier = Modifier.testTag(DockTag)
                        )
                    }
                }
            }
        }
    }

    private fun document(ocrStatus: OcrStatus, words: Int) = DocumentDetailUiModel(
        id = 1L,
        fileName = "Synthetic.pdf",
        displayName = "Synthetic",
        formattedDate = "25 Sep 2026, 12:00",
        pageCount = 1,
        thumbnailUri = null,
        fileUri = "",
        ocrStatus = ocrStatus,
        extractedText = if (ocrStatus == OcrStatus.DONE) List(words) { "word" }.joinToString(" ") else null
    )

    /** Null when the whole label fits; otherwise which line is cut and how. */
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
        private const val DockTag = "ocrDock"

        /** One, few, many, the everyday case, and a count long enough to force a wrap. */
        private val WordCounts = listOf(1, 2, 5, 26, 12_345)

        @JvmStatic
        @Parameterized.Parameters(name = "{0} {1}x")
        fun cases(): List<Array<Any>> =
            listOf("pl", "de", "en").flatMap { tag ->
                listOf(1f, 1.5f, 2f).map { scale -> arrayOf<Any>(tag, scale) }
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
