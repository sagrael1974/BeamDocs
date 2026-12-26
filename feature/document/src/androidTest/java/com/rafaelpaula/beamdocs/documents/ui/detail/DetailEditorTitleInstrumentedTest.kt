package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.Context
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailTopBarTag
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DocumentDetailTopBar
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The editor's title (`wypelnij-b-okna`, criterion 4): the bar is as high as reading Detail's, so the page
 * does not move when editing starts, and at normal text size the whole title shows, on two lines if one
 * is too short, with no word broken.
 */
@RunWith(Parameterized::class)
class DetailEditorTitleInstrumentedTest(private val languageTag: String, private val fontScale: Float) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var editing by mutableStateOf(false)
    private val case get() = "$languageTag ${fontScale}x"

    @Test
    fun theBarKeepsItsHeightAndTheTitleItsWords() {
        show()
        val reading = barHeight()
        composeRule.runOnIdle { editing = true }
        composeRule.waitForIdle()
        assertEquals("$case: bar height", reading, barHeight())

        val title = localizedContext(composeRule.activity, Locale.forLanguageTag(languageTag)).getString(R.string.fill_sign_title)
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(title).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        val lines = 0 until layout.lineCount
        lines.drop(1).forEach { line ->
            assertTrue("$case: a word breaks before line $line", title[layout.getLineStart(line) - 1].isWhitespace())
        }
        if (fontScale == 1f) {
            lines.forEach { assertFalse("$case: line $it ellipsized", layout.isLineEllipsized(it)) }
            assertEquals("$case: the whole title", title.length, layout.getLineEnd(layout.lineCount - 1))
            assertEquals("$case: lines", if (languageTag == "de") 2 else 1, layout.lineCount)
        }
    }

    private fun barHeight(): Int = composeRule.onNodeWithTag(DetailTopBarTag).fetchSemanticsNode().size.height

    private fun show() {
        composeRule.setContent {
            val baseContext = LocalContext.current
            val context = remember { localizedContext(baseContext, Locale.forLanguageTag(languageTag)) }
            ScannerAppTheme {
                BeamScreenTheme(BeamScreen.Detail) {
                    CompositionLocalProvider(
                        LocalContext provides context,
                        LocalConfiguration provides context.resources.configuration,
                        LocalResources provides context.resources,
                        LocalDensity provides Density(LocalDensity.current.density, fontScale)
                    ) {
                        Box(Modifier.width(411.dp)) {
                            if (editing) {
                                DetailEditorTopBar(ChangedSession)
                            } else {
                                DocumentDetailTopBar("Synthetic", detailChromeVisible = true, detailChromeAlpha = 1f, onBack = {})
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    /** A session with something to save, so Save is the filled pill. */
    private object ChangedSession : InPlaceSigningSession {
        override val isLoading = false
        override val isUnavailable = false
        override val canSave = true
        override val isSaving = false
        override val canAddElement = true
        override val armedTool: SigningAddKind? = null
        override val isEditingText = false
        override fun onPageChanged(pageIndex: Int) = Unit
        override fun armTool(kind: SigningAddKind) = Unit
        override fun save() = Unit
        override fun close() = Unit
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0} {1}x")
        fun cases(): List<Array<Any>> =
            listOf("pl", "de").flatMap { tag -> listOf(1f, 2f).map { arrayOf<Any>(tag, it) } }

        private fun localizedContext(base: Context, locale: Locale): Context =
            base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocale(locale) })
    }
}
