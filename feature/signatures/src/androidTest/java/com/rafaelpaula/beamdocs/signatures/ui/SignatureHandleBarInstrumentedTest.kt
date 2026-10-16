package com.rafaelpaula.beamdocs.signatures.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The signature's handle reads as a small pill, not a bar, yet every control keeps a
 * 48 dp target, Change says what it does, and a large label grows the pill instead
 * of being cut by it.
 */
@RunWith(Parameterized::class)
class SignatureHandleBarInstrumentedTest(
    private val languageTag: String,
    private val fontScale: Float
) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val locale: Locale get() = Locale.forLanguageTag(languageTag)
    private val case: String get() = "$languageTag ${fontScale}x"
    private var changeClicks = 0

    private fun string(id: Int): String =
        localizedContext(composeRule.activity, locale).getString(id)

    @Test
    fun everyControlKeepsAFullTouchTarget() {
        setHandle()
        listOf(R.string.signature_shrink, R.string.signature_grow, R.string.signature_change_description)
            .forEach { id ->
                val bounds = composeRule.onNode(hasContentDescription(string(id)) and hasClickAction())
                    .getUnclippedBoundsInRoot()
                assertAtLeast("$case: '${string(id)}' width", BeamUi.minTouchTarget, bounds.width)
                assertAtLeast("$case: '${string(id)}' height", BeamUi.minTouchTarget, bounds.height)
            }
    }

    @Test
    fun thePillIsLowerThanItsTargetsAndGrowsWithTheLabel() {
        setHandle()
        val pill = composeRule.onNodeWithTag(SignatureHandlePillTag).getUnclippedBoundsInRoot()
        val change = composeRule.onNode(
            hasContentDescription(string(R.string.signature_change_description)) and hasClickAction()
        ).getUnclippedBoundsInRoot()

        // The pill is the Change target less the invisible touch inset above and below.
        assertEquals("$case: pill vs target", (change.height - BeamUi.space10 * 2).value, pill.height.value, 1f)
        if (fontScale == 1f) {
            val expected = BeamUi.minTouchTarget - BeamUi.space10 * 2
            assertEquals("$case: pill height", expected.value, pill.height.value, 1f)
        } else {
            assertTrue("$case: pill did not grow with the label (${pill.height})", pill.height > BeamUi.minTouchTarget - BeamUi.space10 * 2)
        }
    }

    @Test
    fun changeReportsItsTap() {
        setHandle()
        composeRule.onNode(
            hasContentDescription(string(R.string.signature_change_description)) and hasClickAction()
        ).performClick()

        composeRule.runOnIdle { assertEquals("$case: Change taps", 1, changeClicks) }
    }

    private fun setHandle() {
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
                    SignatureHandleBar(onResize = {}, onChangeSignature = { changeClicks++ })
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun assertAtLeast(message: String, minimum: Dp, actual: Dp) {
        assertTrue("$message is $actual, under $minimum", actual.value >= minimum.value - 0.5f)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0} {1}x")
        fun cases(): List<Array<Any>> =
            listOf("pl", "de", "en").flatMap { tag ->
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
