package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * Review finding 3 (postscan-b P4): the single column keeps main's frame. The curtain hands its
 * Scaffold padding to [PostScanReviewLayout] as `contentPadding`; on main it sat inside
 * `BeamAdaptiveContent`, which took the width class and the content cap from the size around the
 * padding and padded inside the capped frame. The oracle here is that composition of main,
 * `BeamAdaptiveContent { Box(Modifier.padding(padding)) }`, drawn over the layout in the same
 * window: the bar, the body's side padding and the screen padding handed to the actions must match
 * it at a phone's 412 dp and at wide portrait windows (Medium near its 600 dp edge, and capped).
 */
class PostScanReviewSingleColumnFrameInstrumentedTest {

    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var density: Density
    private var layoutPadding: Dp = Dp.Unspecified
    private var mainPadding: Dp = Dp.Unspecified

    @Test
    fun aPhoneInPortraitKeepsMainsFrame() = assertMainsFrame(DpSize(412.dp, 892.dp))

    @Test
    fun aMediumPortraitWindowJustOver600KeepsMainsFrame() = assertMainsFrame(DpSize(620.dp, 1000.dp))

    @Test
    fun aWidePortraitWindowKeepsMainsCappedFrame() = assertMainsFrame(DpSize(800.dp, 1280.dp))

    private fun assertMainsFrame(window: DpSize) {
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(window)) {
                ScannerAppTheme {
                    density = LocalDensity.current
                    Box(Modifier.fillMaxSize()) {
                        PostScanReviewLayout(
                            slots = PostScanReviewLayoutSlots(
                                preview = { Box(Modifier.fillMaxWidth().height(BLOCK).testTag(PREVIEW)) },
                                form = { Box(Modifier.fillMaxWidth().height(BLOCK)) },
                                actions = { horizontalPadding, _ ->
                                    layoutPadding = horizontalPadding
                                    Box(Modifier.fillMaxWidth().height(BLOCK).testTag(BAR))
                                }
                            ),
                            contentPadding = SCAFFOLD_PADDING
                        )
                        // Main's curtain frame.
                        BeamAdaptiveContent { metrics ->
                            mainPadding = metrics.screenPaddingHorizontal
                            Box(Modifier.padding(SCAFFOLD_PADDING).fillMaxSize().testTag(MAIN_FRAME))
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val main = bounds(MAIN_FRAME)
        val bar = bounds(BAR)
        val preview = bounds(PREVIEW)
        val side = with(density) { mainPadding.toPx() }
        assertEquals("$window screen padding", mainPadding, layoutPadding)
        assertEquals("$window bar left", main.left, bar.left, PX)
        assertEquals("$window bar right", main.right, bar.right, PX)
        assertEquals("$window bar bottom", main.bottom, bar.bottom, PX)
        assertEquals("$window body left", main.left + side, preview.left, PX)
        assertEquals("$window body right", main.right - side, preview.right, PX)
    }

    private fun bounds(tag: String): Rect = composeRule.onNode(hasTestTag(tag), useUnmergedTree = true)
        .fetchSemanticsNode().boundsInRoot

    private companion object {
        const val PREVIEW = "frame_preview"
        const val BAR = "frame_bar"
        const val MAIN_FRAME = "frame_main"
        const val PX = 1.5f
        val BLOCK = 40.dp

        /** Asymmetric, so a frame centred or padded in the wrong order cannot match by chance. */
        val SCAFFOLD_PADDING = PaddingValues(start = 48.dp, top = 24.dp, end = 8.dp, bottom = 16.dp)
    }
}
