package com.rafaelpaula.beamdocs.documents.ui.list

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.list.components.TopActionPill
import com.rafaelpaula.beamdocs.documents.ui.list.components.TopActionPillAction
import java.io.File
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * S3-B2a, A1: the Dokumenty root title and its reflow. (i) the header under the system font scale of
 * the emulator (`settings put system font_scale`, run at 1.0, 1.5 and 2.0 on D1 and D2) for all
 * eight `documents_header` locales, 360 and 412 dp (412 laid out unbounded: the window is 411.43 dp),
 * one and two buttons; (ii) the production root bar; (iii) the Quiet Professional headers of
 * Terminy, Opcje and the Search overlay, which call the same composable. Every measured cell is
 * appended to `s3b2a/header_<api>_<percent>.txt` in the test app's external files directory.
 */
@RunWith(AndroidJUnit4::class)
class DocumentsRootBHeaderInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private class Cell(val locale: String, val width: Int, val buttons: Int, val design: Boolean)

    private class Measured {
        var naturalPx = 0
        var expectedStyleFamily: FontFamily? = null
    }

    private var cell by mutableStateOf<Cell?>(null)
    private val measured = Measured()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val rootBScene = DocumentsRootBScene(composeRule)

    @After
    fun tearDown() {
        if (rootBSceneStarted) rootBScene.scene.tearDown()
    }

    private var rootBSceneStarted = false

    @Composable
    private fun Host() {
        val c = cell ?: return
        DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList(c.locale))) {
            ScannerAppTheme {
                val content: @Composable () -> Unit = { Header(c) }
                if (c.design) BeamScreenTheme(BeamScreen.Folders) { content() } else content()
            }
        }
    }

    @Composable
    private fun Header(c: Cell) {
        val title = stringResource(R.string.documents_header)
        val measurer = rememberTextMeasurer()
        val style = BeamType.screenTitle
        SideEffect {
            measured.naturalPx = measurer.measure(title, style, maxLines = 1, softWrap = false).size.width
            measured.expectedStyleFamily = style.fontFamily
        }
        Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).width(c.width.dp).background(BeamColors.current.bg)) {
            Box(Modifier.padding(horizontal = 16.dp)) {
                BeamTopLevelHeader(
                    title = title,
                    action = if (c.design) {
                        { TopActionPill(actions(c.buttons)) }
                    } else {
                        { Text("act", modifier = Modifier.testTag(ACTION)) }
                    }
                )
            }
        }
    }

    private fun actions(count: Int) = listOf(
        TopActionPillAction(BeamIcons.Search, SEARCH, onClick = {}),
        TopActionPillAction(BeamIcons.Sort, SORT, onClick = {})
    ).take(count)

    private fun show(c: Cell) {
        composeRule.runOnUiThread { cell = c }
        composeRule.waitForIdle()
    }

    // ---- (i) component measurement ------------------------------------------------------------

    @Test
    fun theTitleIsTheBStyleNeverEllipsizedAndReflowsExactlyWhenItDoesNotFit() {
        composeRule.setContent { Host() }
        val density = composeRule.density
        val percent = Math.round(composeRule.activity.resources.configuration.fontScale * 100)
        val log = File(context.getExternalFilesDir(null), "s3b2a").apply { mkdirs() }
            .resolve("header_${Build.VERSION.SDK_INT}_$percent.txt").also { it.writeText("") }
        val gap = with(density) { 8.dp.roundToPx() }
        val below = with(density) { 4.dp.roundToPx() }
        val failures = mutableListOf<String>()
        LOCALES.forEach { locale ->
            WIDTHS.forEach { width ->
                listOf(1, 2).forEach { buttons ->
                    show(Cell(locale, width, buttons, design = true))
                    val title = composeRule.onNodeWithText(composeRule.activity.titleFor(locale), useUnmergedTree = true)
                    val all = composeRule.onAllNodesWithText(composeRule.activity.titleFor(locale), useUnmergedTree = true)
                    val node = title.fetchSemanticsNode()
                    val layout = layoutOf(node)
                    val style = layout.layoutInput.style
                    val buttonsPx = with(density) { (buttons * 48).dp.roundToPx() + (buttons - 1) * gap }
                    val rowPx = with(density) { width.dp.roundToPx() - 2 * 16.dp.roundToPx() - 4.dp.roundToPx() }
                    val expectedSame = measured.naturalPx + gap + buttonsPx <= rowPx
                    val titleBounds = node.boundsInRoot
                    val first = composeRule.onNodeWithContentDescription(SEARCH).fetchSemanticsNode().boundsInRoot
                    val last = composeRule.onNodeWithContentDescription(if (buttons == 2) SORT else SEARCH)
                        .fetchSemanticsNode().boundsInRoot
                    val actualSame = first.top < titleBounds.bottom - 1f
                    val ellipsized = (0 until layout.lineCount).any { layout.isLineEllipsized(it) }
                    val label = "$locale ${width}dp x$buttons fs=$percent%"
                    log.appendText(
                        "api=${Build.VERSION.SDK_INT} fontScale=${density.fontScale} locale=$locale width=$width buttons=$buttons " +
                            "fontPx=${with(density) { style.fontSize.toPx() }} naturalPx=${measured.naturalPx} rowPx=$rowPx " +
                            "expectedSameLine=$expectedSame sameLine=$actualSame ellipsized=$ellipsized lines=${layout.lineCount}\n"
                    )
                    fun check(ok: Boolean, what: String) { if (!ok) failures += "$label: $what" }
                    check(all.fetchSemanticsNodes().size == 1, "title nodes ${all.fetchSemanticsNodes().size}")
                    check(style.fontSize == 40.sp && style.fontWeight == FontWeight(800), "style ${style.fontSize} ${style.fontWeight}")
                    check(style.fontFamily == measured.expectedStyleFamily, "font family ${style.fontFamily}")
                    check(!ellipsized && layout.lineCount == 1 && !layout.didOverflowHeight, "ellipsized/lines ${layout.lineCount}")
                    check(expectedSame == actualSame, "sameLine expected=$expectedSame actual=$actualSame natural=${measured.naturalPx} row=$rowPx")
                    check(!titleBounds.overlaps(first) && !titleBounds.overlaps(last), "overlap $titleBounds $first $last")
                    if (actualSame) {
                        check(first.left >= titleBounds.right + gap - 1f, "gap ${first.left - titleBounds.right}")
                    } else {
                        check(abs(first.left - titleBounds.left) <= 1f, "buttons not start-aligned ${first.left} vs ${titleBounds.left}")
                        check(abs(first.top - titleBounds.bottom - below) <= 2f, "gap below ${first.top - titleBounds.bottom} vs $below")
                    }
                }
            }
        }
        assertTrue("A1 (i) cells failed:\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    // ---- (ii) production root bar ---------------------------------------------------------------

    @Test
    fun theProductionRootBarFitsAt360AndTheWindowOnBothSegments() {
        rootBSceneStarted = true
        listOf(360, null).forEach { width ->
            listOf("pl-PL", "de-DE").forEach { locale ->
                if (width == 360 && locale == "pl-PL") {
                    rootBScene.localeTag = locale
                    rootBScene.widthDp = width
                    rootBScene.show()
                } else {
                    rootBScene.update { rootBScene.localeTag = locale; rootBScene.widthDp = width }
                }
                listOf(DocumentListTestTags.SegmentAll, DocumentListTestTags.SegmentFolders).forEach { segment ->
                    composeRule.onNodeWithTag(segment).tap()
                    val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
                    val title = rootBScene.string(R.string.documents_header)
                    val titleBounds = composeRule.onNodeWithText(title, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                    val buttons = listOf(
                        composeRule.onNodeWithContentDescription(rootBScene.string(R.string.folder_search_placeholder))
                            .fetchSemanticsNode(),
                        composeRule.onNodeWithContentDescription(
                            rootBScene.string(
                                if (segment == DocumentListTestTags.SegmentAll) R.string.sort_title else R.string.folder_filter_sort
                            )
                        ).fetchSemanticsNode()
                    )
                    val label = "$locale width=$width $segment"
                    (listOf(titleBounds) + buttons.map { it.boundsInRoot }).forEach {
                        assertTrue("$label bounds $it outside $root", it.left >= root.left - 0.5f && it.right <= root.right + 0.5f)
                    }
                    val switchTop = composeRule.onNodeWithTag(segment).fetchSemanticsNode().boundsInRoot.top
                    val headerBottom = (buttons.map { it.boundsInRoot.bottom } + titleBounds.bottom).max()
                    assertTrue("$label controls $switchTop start under the header $headerBottom", switchTop >= headerBottom - 0.5f)
                    val order = flatten(composeRule.onRoot(useUnmergedTree = true).fetchSemanticsNode())
                    val titleIndex = order.indexOfFirst { it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text == title } == true }
                    val buttonIndex = order.indexOfFirst { it.id == buttons.first().id }
                    assertTrue("$label traversal: title $titleIndex before actions $buttonIndex", titleIndex in 0 until buttonIndex)
                }
            }
        }
    }

    // ---- (iii) Quiet Professional callers keep their style and layout --------------------------

    @Test
    fun theQuietProfessionalHeadersKeepTheBoldTitleAndTheirRow() {
        composeRule.setContent { Host() }
        show(Cell("pl-PL", 360, 1, design = false))
        val node = composeRule.onNodeWithText(composeRule.activity.titleFor("pl-PL"), useUnmergedTree = true).fetchSemanticsNode()
        val style = layoutOf(node).layoutInput.style
        assertEquals("QP title size", BeamScreenTitleStyle.fontSize, style.fontSize)
        assertEquals("QP title weight", FontWeight.Bold, style.fontWeight)
        assertTrue("QP title is not the B style", style.fontSize != 40.sp)
        val action = composeRule.onNodeWithTag(ACTION).fetchSemanticsNode().boundsInRoot
        val title = node.boundsInRoot
        val padding = with(composeRule.density) { 16.dp.toPx() }
        assertEquals("QP title keeps the caller's edge, no B inset", padding, title.left, 1f)
        assertTrue("QP action on the title's line: $action vs $title", action.top < title.bottom && action.bottom > title.top)
        assertEquals(
            "QP action keeps its 48 dp slot at the row end",
            with(composeRule.density) { (360.dp - 16.dp - 48.dp).toPx() },
            action.left,
            1f
        )
        // The heading node keeps the weighted slot of the row (row width - action - 12 dp), not the text width.
        val heading = composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading) and hasAnyDescendant(hasText(composeRule.activity.titleFor("pl-PL"))),
            useUnmergedTree = true
        ).fetchSemanticsNode().boundsInRoot
        assertEquals(
            "QP heading width = row width - action slot - 12 dp padding: $heading",
            with(composeRule.density) { (360.dp - 32.dp - 48.dp - 12.dp).toPx() },
            heading.width,
            1f
        )
    }

    // ---- helpers ------------------------------------------------------------------------------

    private fun layoutOf(node: SemanticsNode): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
        return results.first()
    }

    private fun flatten(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::flatten)

    private fun SemanticsNodeInteraction.tap() {
        performClick()
        rootBScene.scene.settle()
    }

    private fun ComponentActivity.titleFor(locale: String): String {
        val configuration = android.content.res.Configuration(resources.configuration)
            .apply { setLocale(java.util.Locale.forLanguageTag(locale)) }
        return createConfigurationContext(configuration).resources.getString(R.string.documents_header)
    }

    private companion object {
        const val ACTION = "qp_action"
        const val SEARCH = "Search"
        const val SORT = "Sort"
        val WIDTHS = listOf(360, 412)
        val LOCALES = listOf("en-US", "de-DE", "es-ES", "fr-FR", "it-IT", "nl-NL", "pl-PL", "pt-PT")
    }
}
