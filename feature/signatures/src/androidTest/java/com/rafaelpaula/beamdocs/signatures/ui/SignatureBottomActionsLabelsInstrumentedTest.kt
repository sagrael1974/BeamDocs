package com.rafaelpaula.beamdocs.signatures.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import java.util.Locale
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Cancel and Save never break a label across lines, whatever the row width, the
 * locale or the text scale. 320 dp is the signing bar in the column beside a
 * landscape page on A065 (and a 360 dp phone in portrait); 371 dp is A065 in
 * portrait. The font-scale policy is left off, so the measured fit alone decides.
 */
@RunWith(Parameterized::class)
class SignatureBottomActionsLabelsInstrumentedTest(
    private val languageTag: String,
    private val fontScale: Float,
    private val rowWidthDp: Int
) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val locale: Locale get() = Locale.forLanguageTag(languageTag)

    private fun string(id: Int): String =
        localizedContext(composeRule.activity, locale).getString(id)

    @Test
    fun cancelAndSaveKeepTheirLabelsOnOneLine() {
        composeRule.setContent {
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
                    Box(modifier = Modifier.width(rowWidthDp.dp)) {
                        SignatureBottomActions(
                            state = SignDocumentUiState(),
                            useStackedActions = false,
                            onCancel = {},
                            onCancelSave = {},
                            onSave = {},
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        listOf(R.string.cancel, R.string.save_signed_copy).forEach { id ->
            val label = composeRule.onNodeWithText(string(id), useUnmergedTree = true)
            label.assertIsDisplayed()
            assertNull(
                "$languageTag ${fontScale}x ${rowWidthDp}dp: '${string(id)}'",
                label.brokenWordDescription()
            )
        }
    }

    /**
     * Null when the label is whole: nothing ellipsized, and every line but the last
     * ends on whitespace. A long label may wrap between words once the actions are
     * stacked full width - that is the last layout - but a break inside a word
     * ("Abbrech/en") means the row kept a button too narrow for its label.
     */
    private fun SemanticsNodeInteraction.brokenWordDescription(): String? {
        val layouts = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.firstOrNull() ?: return "no text layout"
        val text = layout.layoutInput.text.text
        (0 until layout.lineCount).forEach { line ->
            if (layout.isLineEllipsized(line)) return "line $line is ellipsized"
            val end = layout.getLineEnd(line, visibleEnd = false)
            if (line < layout.lineCount - 1 && !text[end - 1].isWhitespace()) {
                return "word broken after '${text.substring(0, end)}'"
            }
        }
        return null
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0} {1}x {2}dp")
        fun cases(): List<Array<Any>> =
            listOf("pl", "de").flatMap { tag ->
                listOf(1f, 2f).flatMap { scale ->
                    listOf(320, 371).map { width -> arrayOf<Any>(tag, scale, width) }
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
