package com.rafaelpaula.beamdocs.signatures.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The text dialog and a text element's handle stay reachable at 200% text in Polish and
 * German at the narrowest editing width: every control keeps a 48 dp target and nothing
 * leaves the 320 dp column. 320 dp is the column beside a landscape page on A065 and a
 * 360 dp phone in portrait. The tools themselves are Detail's, and tested there.
 */
@RunWith(Parameterized::class)
class SigningAddElementReachabilityInstrumentedTest(
    private val languageTag: String,
    private val fontScale: Float
) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val locale: Locale get() = Locale.forLanguageTag(languageTag)
    private val case: String get() = "$languageTag ${fontScale}x"

    private fun string(id: Int): String = localizedContext(composeRule.activity, locale).getString(id)

    @Test
    fun theTextDialogKeepsItsButtonsReachable() {
        setContent {
            StampTextDialog(
                title = string(R.string.stamp_dialog_edit_title),
                initialText = "Zażółć gęślą jaźń",
                onConfirm = {},
                onDismiss = {}
            )
        }

        composeRule.onNodeWithText(string(R.string.stamp_dialog_edit_title)).assertIsDisplayed()
        listOf(R.string.stamp_dialog_confirm, R.string.cancel).forEach { id ->
            val button = composeRule.onNode(hasText(string(id)) and hasClickAction())
            button.assertIsDisplayed()
            assertTarget("dialog '${string(id)}'", button)
        }
    }

    @Test
    fun aTextHandleFitsTheNarrowPage() {
        setContent {
            Box(modifier = Modifier.testTag(HandleTag)) {
                SigningHandleBar(
                    onResize = {},
                    growLabel = string(R.string.stamp_grow),
                    shrinkLabel = string(R.string.stamp_shrink),
                    textActions = listOf(
                        SigningHandleAction(string(R.string.stamp_edit), string(R.string.stamp_edit_description)) {},
                        SigningHandleAction(string(R.string.stamp_remove), string(R.string.stamp_remove_description)) {}
                    )
                )
            }
        }

        listOf(R.string.stamp_shrink, R.string.stamp_grow, R.string.stamp_edit_description, R.string.stamp_remove_description)
            .forEach { id -> assertTarget("handle '${string(id)}'", composeRule.onNode(hasContentDescription(string(id)) and hasClickAction())) }
        assertInsideColumn("handle", composeRule.onNodeWithTag(HandleTag))
    }

    private fun setContent(content: @Composable () -> Unit) {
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
                    Box(modifier = Modifier.width(ColumnWidth)) { content() }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun assertTarget(name: String, node: SemanticsNodeInteraction) {
        val bounds = node.getUnclippedBoundsInRoot()
        assertAtLeast("$case: $name width", BeamUi.minTouchTarget, bounds.width)
        assertAtLeast("$case: $name height", BeamUi.minTouchTarget, bounds.height)
    }

    private fun assertInsideColumn(name: String, node: SemanticsNodeInteraction) {
        val bounds = node.getUnclippedBoundsInRoot()
        assertTrue("$case: $name ends at ${bounds.right}, past $ColumnWidth", bounds.right.value <= ColumnWidth.value + 0.5f)
    }

    private fun assertAtLeast(message: String, minimum: Dp, actual: Dp) {
        assertTrue("$message is $actual, under $minimum", actual.value >= minimum.value - 0.5f)
    }

    companion object {
        private val ColumnWidth = 320.dp
        private const val HandleTag = "text_handle"

        @JvmStatic
        @Parameterized.Parameters(name = "{0} {1}x")
        fun cases(): List<Array<Any>> =
            listOf("pl", "de").flatMap { tag ->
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
