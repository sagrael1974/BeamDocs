package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailBottomChrome
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailEmphasizedLabelWeight
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailLayoutMetrics
import com.rafaelpaula.beamdocs.documents.ui.detail.components.LocalDetailLayoutMetrics
import com.rafaelpaula.beamdocs.documents.ui.detail.components.ProvideDetailLayoutMetrics
import com.rafaelpaula.beamdocs.documents.ui.detail.components.detailBottomRailShellHeight
import com.rafaelpaula.beamdocs.documents.ui.detail.components.detailDockLayoutFor
import com.rafaelpaula.beamdocs.documents.ui.detail.components.detailOcrDockSlotHeight
import com.rafaelpaula.beamdocs.documents.ui.detail.components.detailRailInnerWidth
import com.rafaelpaula.beamdocs.documents.ui.detail.components.detailSigningBottomChromeHeight
import com.rafaelpaula.beamdocs.documents.ui.detail.components.detailWorkspaceLayoutFor
import com.rafaelpaula.beamdocs.documents.ui.detail.components.rememberDetailBottomChrome
import com.rafaelpaula.beamdocs.documents.ui.detail.components.rememberDetailWorkspaceLayout
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Exercises the provider in a live composition, including changes without remounting it. */
class DetailLayoutMetricsInstrumentedTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var inputs by mutableStateOf(Inputs())
    private var revision by mutableStateOf(0)
    private lateinit var first: DetailLayoutMetrics
    private lateinit var second: DetailLayoutMetrics
    private lateinit var expected: DetailLayoutMetrics

    @Test
    fun consumersShareTheInstanceAcrossUnrelatedRecompositions() {
        setScene()
        val original = first
        composeRule.runOnIdle { revision++ }
        composeRule.runOnIdle {
            assertSame(original, first)
            assertSame(first, second)
        }
    }

    @Test
    fun fontScaleUpdatesTheDockAndEveryConsumer() {
        setScene()
        val original = first
        update(inputs.copy(fontScale = 2f))
        assertNotSame(original, first)
        assertTrue(first.bottomChrome.ocrDockSlotHeight > original.bottomChrome.ocrDockSlotHeight)
        assertSame(first, second)
    }

    @Test
    fun windowChangesUpdateTheWorkspaceAndDockTogether() {
        setScene()
        val original = first
        update(inputs.copy(width = 919, height = 411))
        assertNotSame(original, first)
        assertTrue(first.workspace.isSideBySide)
        update(inputs.copy(width = 240, height = 919))
        assertTrue(!first.workspace.isSideBySide)
        assertEquals(BeamLabelledBarLayout.TwoRows, first.bottomChrome.dockLayout)
    }

    @Test
    fun changingTheActualLabelsReflowsTheSameMountedProvider() {
        // 330 dp: EN fits one row, PL ("Udostępnij", "Więcej") needs two; probed 325 and 340 hold, 355 does not.
        inputs = inputs.copy(width = 330)
        setScene()
        val english = first
        update(inputs.copy(language = "pl"))
        assertNotSame(english, first)
        assertEquals(BeamLabelledBarLayout.SingleRow, english.bottomChrome.dockLayout)
        assertEquals(BeamLabelledBarLayout.TwoRows, first.bottomChrome.dockLayout)
    }

    @Test
    fun typographyUpdatesWhileEquivalentDensityAndDirectionPreserveGeometry() {
        setScene()
        val original = first
        update(inputs.copy(largeType = true))
        assertNotSame(original, first)
        assertTrue(first.bottomChrome.ocrDockSlotHeight > original.bottomChrome.ocrDockSlotHeight)
        val large = first
        update(inputs.copy(density = 2f, direction = LayoutDirection.Rtl))
        // Equal dp geometry may retain the composition local's structurally equal value.
        assertEquals(large, first)
        assertSame(first, second)
    }

    @Test
    fun geometryMatchesThePreviousPoliciesForEveryLocaleScaleAndArrangement() {
        setScene()
        listOf("pl", "de", "en").forEach { language ->
            listOf(1f, 1.5f, 2f).forEach { fontScale ->
                listOf(411 to 919, 919 to 411).forEach { (width, height) ->
                    update(Inputs(language = language, fontScale = fontScale, width = width, height = height))
                }
            }
        }
    }

    private fun setScene() {
        composeRule.setContent { Scene() }
        composeRule.waitForIdle()
        assertEquals(expected, first)
    }

    private fun update(next: Inputs) {
        composeRule.runOnIdle { inputs = next }
        composeRule.runOnIdle {
            assertEquals("$next", expected, first)
            assertSame(first, second)
        }
    }

    @Composable
    private fun Scene() {
        val base = LocalContext.current
        val baseConfiguration = LocalConfiguration.current
        val configuration = remember(baseConfiguration, inputs) {
            Configuration(baseConfiguration).apply {
                setLocale(Locale.forLanguageTag(inputs.language))
                screenWidthDp = inputs.width
                screenHeightDp = inputs.height
            }
        }
        val context = remember(base, configuration) { base.createConfigurationContext(configuration) }
        ScannerAppTheme {
            val typography = MaterialTheme.typography
            val labelStyle = if (inputs.largeType) {
                typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontSize = 24.sp, lineHeight = 32.sp)
            } else {
                typography.labelMedium
            }
            // The OCR row's label (`titleSmall`) grows with the dock's labels.
            val ocrStyle = if (inputs.largeType) typography.titleSmall.copy(fontSize = 24.sp, lineHeight = 32.sp) else typography.titleSmall
            MaterialTheme(typography = typography.copy(labelMedium = labelStyle, titleSmall = ocrStyle)) {
                CompositionLocalProvider(
                    LocalContext provides context,
                    LocalConfiguration provides configuration,
                    LocalResources provides context.resources,
                    LocalDensity provides Density(inputs.density, inputs.fontScale),
                    LocalLayoutDirection provides inputs.direction
                ) {
                    ProvideDetailLayoutMetrics {
                        Column {
                            Probe { first = it }
                            Probe { second = it }
                            Text("Revision $revision")
                            BaselineProbe()
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Probe(onMetrics: (DetailLayoutMetrics) -> Unit) {
        val metrics = LocalDetailLayoutMetrics.current
        val workspace = rememberDetailWorkspaceLayout()
        val chrome = rememberDetailBottomChrome()
        SideEffect {
            assertSame(metrics.workspace, workspace)
            assertSame(metrics.bottomChrome, chrome)
            onMetrics(metrics)
        }
    }

    /** Independent measurements with the old policy inputs guard geometry parity. */
    @Composable
    private fun BaselineProbe() {
        val density = LocalDensity.current
        val style = MaterialTheme.typography.labelMedium
        val measurer = rememberTextMeasurer()
        val labels = listOf(
            stringResource(R.string.post_scan_action_share),
            stringResource(R.string.fill_sign_action_short),
            stringResource(R.string.post_scan_action_add_reminder),
            stringResource(R.string.post_scan_action_more)
        )
        val widths = labels.mapIndexed { index, label ->
            // Share, the emphasised action, is measured in the weight it is drawn in.
            val measured = if (index == 0) style.copy(fontWeight = DetailEmphasizedLabelWeight) else style
            with(density) {
                measurer.measure(AnnotatedString(label), measured, maxLines = 1, softWrap = false)
                    .size.width.toDp() + BeamUi.space8
            }
        }
        val workspace = detailWorkspaceLayoutFor(inputs.width.dp, inputs.height.dp, inputs.fontScale) { column ->
            detailDockLayoutFor(detailRailInnerWidth(column), widths) == BeamLabelledBarLayout.SingleRow
        }
        val room = if (workspace.isSideBySide) workspace.sideColumnWidth else inputs.width.dp
        val layout = detailDockLayoutFor(detailRailInnerWidth(room), widths)
        val ocrHeight = detailOcrDockSlotHeight(with(density) { MaterialTheme.typography.titleSmall.lineHeight.toDp() })
        val chrome = DetailBottomChrome(
            dockLayout = layout,
            ocrDockSlotHeight = ocrHeight,
            railHeight = detailBottomRailShellHeight(inputs.fontScale, layout),
            signingChromeHeight = detailSigningBottomChromeHeight(inputs.fontScale, layout, ocrHeight)
        )
        SideEffect { expected = DetailLayoutMetrics(workspace, chrome, labels) }
    }

    private data class Inputs(
        val language: String = "en",
        val fontScale: Float = 1f,
        val width: Int = 411,
        val height: Int = 919,
        val density: Float = 1f,
        val direction: LayoutDirection = LayoutDirection.Ltr,
        val largeType: Boolean = false
    )
}
