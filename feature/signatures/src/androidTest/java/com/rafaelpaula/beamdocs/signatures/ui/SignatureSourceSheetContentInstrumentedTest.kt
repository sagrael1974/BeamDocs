package com.rafaelpaula.beamdocs.signatures.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The editor's signature sources as tiles (`wypelnij-b-okna`): three in a row without a saved signature,
 * two by two with one, full-width rows when a label does not fit, in the same order; each closes the sheet before it runs.
 */
@RunWith(Parameterized::class)
class SignatureSourceSheetContentInstrumentedTest(private val languageTag: String, private val fontScale: Float) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val events = mutableListOf<String>()

    @Test
    fun withASavedSignatureFourOptionsRunInOrder() = check(
        saved = true,
        options = listOf(
            R.string.signature_draw to "draw",
            R.string.use_saved_signature to "saved",
            R.string.scan_signature to "scan",
            R.string.pick_signature to "photo"
        ),
        columns = 2
    )

    @Test
    fun withoutOneThreeOptionsRunInOrder() = check(
        saved = false,
        options = listOf(R.string.signature_draw to "draw", R.string.scan_signature to "scan", R.string.pick_signature to "photo"),
        columns = 3
    )

    private fun check(saved: Boolean, options: List<Pair<Int, String>>, columns: Int) {
        show(saved)
        val bounds = options.map { (label, _) -> option(label).getUnclippedBoundsInRoot() }
        val case = "$languageTag ${fontScale}x saved=$saved $bounds"
        bounds.forEach { assertTrue(case, it.height >= 48.dp) }
        // At 200% only the three short Polish labels still fit their tiles.
        val expected = if (fontScale == 1f || (languageTag == "pl" && !saved)) columns else 1
        // Reading order: the next option is right of the last one, or below it at the row's start.
        bounds.chunked(expected).forEach { row ->
            row.forEach { assertEquals(case, row.first().top.value, it.top.value, 1f) }
            row.zipWithNext { a, b -> assertTrue(case, a.right < b.left) }
        }
        bounds.chunked(expected).map { it.first() }.zipWithNext { a: DpRect, b: DpRect ->
            assertTrue(case, a.bottom < b.top)
            assertEquals(case, a.left.value, b.left.value, 1f)
        }

        options.forEach { (label, event) ->
            events.clear()
            option(label).performScrollTo().performClick()
            composeRule.runOnIdle { assertEquals(listOf("chosen", event), events) }
        }
    }

    private fun show(saved: Boolean) {
        val session = inertSigningSession(
            state = signedSigningState().copy(hasSavedSignature = saved),
            onSource = { events += it }
        )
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
                        Box(Modifier.width(372.dp).verticalScroll(rememberScrollState())) {
                            SignatureSourceSheetContent(session, onSourceChosen = { events += "chosen" })
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun option(label: Int) = composeRule.onNode(
        hasText(localizedContext(composeRule.activity, Locale.forLanguageTag(languageTag)).getString(label)) and hasClickAction()
    )

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0} {1}x")
        fun cases(): List<Array<Any>> =
            listOf("pl", "de").flatMap { tag -> listOf(1f, 2f).map { arrayOf<Any>(tag, it) } }
    }
}
