package com.rafaelpaula.beamdocs.pdf.ui.viewer

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * "Fit page" (plan 2.4, R6e, O13): a page the user zoomed in offers it in the tray's top-left
 * corner, a tap puts the page back at its fitted size, and the keyboard's compensation stays. The
 * pill takes a 48 dp tap, says what it does to TalkBack, and keeps its whole label in Polish and
 * German at 200 % text. A host that does not ask for it (PostScan, the plain viewer) never shows it.
 */
@RunWith(AndroidJUnit4::class)
class PdfWorkspaceFitPageInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var languageTag by mutableStateOf("en")
    private var fontScale by mutableStateOf(1f)
    private var room by mutableStateOf(RestingRoom)
    private var keyboard = false
    private var drawnScale = 1f

    private val resources: Resources
        get() = localizedContext(composeRule.activity, Locale.forLanguageTag(languageTag)).resources

    @Test
    fun aZoomedPageOffersFitWhichPutsItBackWhole() {
        setScene(offersFitPage = true)

        Cases.forEach { (tag, scale) ->
            languageTag = tag
            fontScale = scale
            composeRule.waitForIdle()
            val case = "$tag ${scale}x"
            val label = resources.getString(R.string.fill_sign_fit_page)
            composeRule.onAllNodesWithText(label, useUnmergedTree = true).assertCountEquals(0)

            pinch()
            assertTrue("$case: zoomed to $drawnScale", composeRule.runOnIdle { drawnScale } > 1.5f)
            val pill = composeRule.onNode(hasText(label) and hasClickAction())
            val node = pill.fetchSemanticsNode()
            assertEquals("$case: role", Role.Button, node.config[SemanticsProperties.Role])
            with(composeRule.density) {
                val touch = node.touchBoundsInRoot
                assertTrue("$case: touch height ${touch.height}", touch.height >= BeamUi.minTouchTarget.toPx() - 1f)
                assertTrue("$case: touch width ${touch.width}", touch.width >= BeamUi.minTouchTarget.toPx() - 1f)
            }
            assertNull(case, composeRule.onNodeWithText(label, useUnmergedTree = true).cutDescription())
            val tray = composeRule.onNodeWithTag(ContainerTag).fetchSemanticsNode().boundsInRoot
            // At its widest the tap area reaches the middle exactly, give or take the pixel rounding.
            assertTrue(
                "$case: pill ${node.boundsInRoot} past the tray's middle",
                node.boundsInRoot.right <= tray.center.x + Rounding
            )

            pill.performClick()
            composeRule.waitForIdle()
            assertEquals("$case: fitted", 1f, composeRule.runOnIdle { drawnScale }, Exact)
            composeRule.onAllNodesWithText(label, useUnmergedTree = true).assertCountEquals(0)
        }
    }

    @Test
    fun fitKeepsTheKeyboardsCompensation() {
        setScene(offersFitPage = true)
        val label = resources.getString(R.string.fill_sign_fit_page)

        keyboard = true
        room = KeyboardRoom
        composeRule.waitForIdle()
        val compensation = composeRule.runOnIdle { drawnScale }
        assertTrue("compensated to $compensation", compensation > 1.2f)

        pinch()
        assertTrue("zoomed past the compensation", composeRule.runOnIdle { drawnScale } > compensation * 1.5f)
        composeRule.onNode(hasText(label) and hasClickAction()).performClick()
        composeRule.waitForIdle()

        assertEquals("only the user's zoom goes", compensation, composeRule.runOnIdle { drawnScale }, Exact)
    }

    /**
     * wypelnij-b A: the fitted page shrinks with the keyboard's short tray while the paper keeps the
     * width it had, so the counter and Fit page stay in the paper's corners instead of moving over it.
     */
    @Test
    fun whileTypingTheCornerPillsStayInThePapersCorners() {
        setScene(offersFitPage = true)
        pinch()
        val fit = hasText(resources.getString(R.string.fill_sign_fit_page)) and hasClickAction()
        val counter = hasContentDescription(resources.getString(R.string.pdf_viewer_page_indicator_a11y, 1, PageCount))
        fun bounds(matcher: SemanticsMatcher) = composeRule.onNode(matcher).fetchSemanticsNode().boundsInRoot
        val tray = composeRule.onNodeWithTag(ContainerTag)
        val restTray = tray.fetchSemanticsNode().boundsInRoot
        val restFit = bounds(fit)
        val restCounter = bounds(counter)

        keyboard = true
        room = KeyboardRoom
        composeRule.waitForIdle()

        val typingTray = tray.fetchSemanticsNode().boundsInRoot
        assertEquals("Fit page's side", restFit.left - restTray.left, bounds(fit).left - typingTray.left, Rounding)
        assertEquals("the counter's side", restTray.right - restCounter.right, typingTray.right - bounds(counter).right, Rounding)
        assertEquals("Fit page's top", restFit.top - restTray.top, bounds(fit).top - typingTray.top, Rounding)
        assertEquals("the counter's top", restCounter.top - restTray.top, bounds(counter).top - typingTray.top, Rounding)
    }

    /** wypelnij-b A: the paper is drawn larger while typing, its 12 dp corners are not. */
    @Test
    fun whileTypingThePapersCornersKeepTheirSize() {
        setScene(offersFitPage = true)
        assertEquals("at rest", Color.White, insideThePapersCorner())
        keyboard = true
        room = KeyboardRoom
        composeRule.waitForIdle()
        assertEquals("while typing", Color.White, insideThePapersCorner())
    }

    /** Just inside a 12 dp arc (3.5 dp deep on the diagonal), well outside the arc of a scaled one. */
    private fun insideThePapersCorner(): Color {
        val image = composeRule.onNodeWithTag(ContainerTag).captureToImage().toPixelMap()
        val middle = image.width / 2
        fun white(x: Int, y: Int) = image[x, y] == Color.White
        val top = (0 until image.height).first { white(middle, it) }
        val left = (0 until image.width).first { white(it, top + (image.height - top) / 2) }
        val inside = with(composeRule.density) { 4.5.dp.roundToPx() }
        return image[left + inside, top + inside]
    }

    @Test
    fun aHostThatDoesNotAskNeverShowsFit() {
        setScene(offersFitPage = false)
        val label = resources.getString(R.string.fill_sign_fit_page)

        pinch()

        assertTrue("zoomed to $drawnScale", composeRule.runOnIdle { drawnScale } > 1.5f)
        composeRule.onAllNodesWithText(label, useUnmergedTree = true).assertCountEquals(0)
    }

    private fun setScene(offersFitPage: Boolean) {
        val bitmap = Bitmap.createBitmap(PageWidthPx, PageHeightPx, Bitmap.Config.ARGB_8888)
            .apply { eraseColor(android.graphics.Color.WHITE) }
        composeRule.setContent {
            ScannerAppTheme {
                Localized {
                    Box(Modifier.requiredSize(room.width, room.height).testTag(ContainerTag)) {
                        PdfWorkspaceContent(
                            uiState = PdfViewerUiState(
                                pageCount = PageCount,
                                slots = mapOf(0 to PdfViewerPageSlot.Ready(bitmap))
                            ),
                            callbacks = PdfWorkspaceCallbacks(onVisiblePageChanged = { _, _ -> }),
                            modifier = Modifier.fillMaxSize(),
                            config = PdfWorkspaceConfig(
                                pageLayout = PdfWorkspacePageLayout.Horizontal,
                                pageOverlay = { _, scale -> drawnScale = scale },
                                keepPageScreenSize = { keyboard },
                                pageFocus = { TopOfPage },
                                offersFitPage = offersFitPage,
                                // The editor's look, the one host that offers it.
                                appearance = PdfWorkspaceAppearance.DetailBoard
                            )
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun Localized(content: @Composable () -> Unit) {
        val baseContext = LocalContext.current
        val tag = languageTag
        val context = remember(baseContext, tag) { localizedContext(baseContext, Locale.forLanguageTag(tag)) }
        val base = LocalDensity.current
        CompositionLocalProvider(
            LocalContext provides context,
            LocalConfiguration provides context.resources.configuration,
            LocalResources provides context.resources,
            LocalDensity provides Density(base.density, fontScale),
            content = content
        )
    }

    private fun pinch() {
        composeRule.onNodeWithTag(ContainerTag).performTouchInput { pinchAboutCenter(60f, 160f) }
        composeRule.waitForIdle()
    }

    private fun TouchInjectionScope.pinchAboutCenter(fromHalfSpan: Float, toHalfSpan: Float) {
        val c = center
        down(0, c + Offset(-fromHalfSpan, 0f))
        down(1, c + Offset(fromHalfSpan, 0f))
        repeat(PinchSteps) { step ->
            val half = fromHalfSpan + (toHalfSpan - fromHalfSpan) * (step + 1) / PinchSteps
            moveTo(0, c + Offset(-half, 0f))
            moveTo(1, c + Offset(half, 0f))
        }
        up(1)
        up(0)
    }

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

    private companion object {
        const val ContainerTag = "fit-page-tray"
        const val PageCount = 3
        const val PageWidthPx = 600
        const val PageHeightPx = 848
        const val PinchSteps = 10
        const val Exact = 0.01f
        const val Rounding = 2f

        /** What is typed, near the top: the paper's top corners stay in the window. */
        val TopOfPage = Rect(0.4f, 0.1f, 0.6f, 0.14f)

        // A portrait phone's tray at rest, and with the keyboard up.
        val RestingRoom = DpSize(360.dp, 500.dp)
        val KeyboardRoom = DpSize(360.dp, 300.dp)

        val Cases = listOf("en", "pl", "de").flatMap { tag -> listOf(1f, 2f).map { tag to it } }

        /** The activity with its resources in another locale, still wrapping the activity. */
        fun localizedContext(base: Context, locale: Locale): Context {
            val configuration = Configuration(base.resources.configuration).apply { setLocale(locale) }
            val localized: Resources = base.createConfigurationContext(configuration).resources
            return object : ContextWrapper(base) {
                override fun getResources(): Resources = localized
            }
        }
    }
}
