package com.rafaelpaula.beamdocs.pdf.ui.viewer

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * That the tray is *measured* at the height the rule computes, not merely that the rule is right.
 *
 * The distinction matters because a parent can force a height: `Modifier.weight(1f)` fills by
 * default and `fillMaxSize` fixes both axes, so a child that only asks for less with `heightIn(max)`
 * is overruled and keeps painting background under nothing. These cases put the tray under exactly
 * those parents.
 */
@RunWith(AndroidJUnit4::class)
class PdfWorkspaceTrayGeometryInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun theTrayIsPageTallInsideAParentThatFixesItsHeight() {
        val budgetWidth = 320.dp
        val budgetHeight = 900.dp

        composeRule.setContent {
            Box(modifier = Modifier.size(budgetWidth, budgetHeight)) {
                PdfWorkspaceTrayBox(
                    pageLayout = PdfWorkspacePageLayout.Horizontal,
                    // fillMaxSize fixes both axes: a tray that still shrinks here is shrinking
                    // itself rather than asking its parent to.
                    modifier = Modifier.fillMaxSize()
                ) {
                    Workspace(Modifier.fillMaxSize().testTag(TRAY_TAG))
                }
            }
        }

        val bounds = composeRule.onNodeWithTag(TRAY_TAG).getUnclippedBoundsInRoot()
        val expected = pdfWorkspaceTrayHeight(
            availableWidth = budgetWidth,
            availableHeight = budgetHeight,
            pageLayout = PdfWorkspacePageLayout.Horizontal
        )

        assertEquals(expected.value, bounds.height.value, 1f)
        assertTrue(
            "the tray filled the whole budget instead of stopping at the page",
            bounds.height < budgetHeight
        )
        assertEquals(budgetWidth.value, bounds.width.value, 1f)
    }

    /** The same, under the weight that Detail's column actually uses. */
    @Test
    fun theTrayIsPageTallInsideAFillingWeight() {
        val budgetWidth = 320.dp
        val budgetHeight = 1_000.dp

        composeRule.setContent {
            Column(modifier = Modifier.size(budgetWidth, budgetHeight)) {
                PdfWorkspaceTrayBox(
                    pageLayout = PdfWorkspacePageLayout.Horizontal,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                ) {
                    Workspace(Modifier.fillMaxSize().testTag(TRAY_TAG))
                }
            }
        }

        val bounds = composeRule.onNodeWithTag(TRAY_TAG).getUnclippedBoundsInRoot()

        assertTrue(
            "the tray filled the weight instead of stopping at the page",
            bounds.height < budgetHeight
        )
        assertEquals(
            pdfWorkspaceTrayHeight(budgetWidth, budgetHeight, PdfWorkspacePageLayout.Horizontal).value,
            bounds.height.value,
            1f
        )
    }

    /** A budget shorter than a page is a cap, and the tray must not overflow it. */
    @Test
    fun aShortBudgetCapsTheTray() {
        val budgetWidth = 320.dp
        val budgetHeight = 200.dp

        composeRule.setContent {
            Box(modifier = Modifier.size(budgetWidth, budgetHeight)) {
                PdfWorkspaceTrayBox(
                    pageLayout = PdfWorkspacePageLayout.Horizontal,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Workspace(Modifier.fillMaxSize().testTag(TRAY_TAG))
                }
            }
        }

        val bounds = composeRule.onNodeWithTag(TRAY_TAG).getUnclippedBoundsInRoot()

        assertEquals(budgetHeight.value, bounds.height.value, 1f)
    }

    /**
     * Reading Detail's board (podglad-b P5): under the weight Detail's column uses, the tray is as tall
     * as the rule computes for the board's insets, and the page inside it is inset by them - not the
     * Standard tray's. The tray sits at the top of the budget, the free height below it (Rafael
     * 2026-12-16: "Tak, popraw 1 i 2").
     */
    @Test
    fun theDetailBoardTrayIsPageTallForItsInsets() {
        val budgetWidth = 372.dp
        val budgetHeight = 900.dp
        val appearance = PdfWorkspaceAppearance.DetailBoard

        composeRule.setContent {
            Column(modifier = Modifier.size(budgetWidth, budgetHeight)) {
                PdfWorkspaceTrayBox(
                    pageLayout = PdfWorkspacePageLayout.Horizontal,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    appearance = appearance
                ) {
                    Workspace(Modifier.fillMaxSize().testTag(TRAY_TAG), appearance)
                }
            }
        }

        val tray = composeRule.onNodeWithTag(TRAY_TAG).getUnclippedBoundsInRoot()
        val expected = pdfWorkspaceTrayHeight(budgetWidth, budgetHeight, PdfWorkspacePageLayout.Horizontal, appearance)
        assertEquals(expected.value, tray.height.value, 1f)
        assertTrue("the board tray is the Standard one", expected != pdfWorkspaceTrayHeight(budgetWidth, budgetHeight, PdfWorkspacePageLayout.Horizontal))
        val page = composeRule.onNodeWithTag(PAGE_TAG).getUnclippedBoundsInRoot()
        val inset = appearance.pageInsets
        assertEquals(inset.horizontal.value, (page.left - tray.left).value, 1f)
        assertEquals(inset.top.value, (page.top - tray.top).value, 1f)
        assertEquals(inset.bottom.value, (tray.bottom - page.bottom).value, 1f)
        assertEquals("the board tray is not at the top of the budget", 0f, tray.top.value, 1f)
    }

    /** Only Detail's board moved to the top: the Standard and PostScan trays stay centred in the budget. */
    @Test
    fun theStandardTrayStaysCentredInItsBudget() = assertCentred(PdfWorkspaceAppearance.Standard)

    @Test
    fun thePostScanBoardTrayStaysCentredInItsBudget() = assertCentred(PdfWorkspaceAppearance.PostScanBoard)

    private fun assertCentred(appearance: PdfWorkspaceAppearance) {
        val budgetWidth = 372.dp
        val budgetHeight = 900.dp
        composeRule.setContent {
            Column(modifier = Modifier.size(budgetWidth, budgetHeight).testTag(BUDGET_TAG)) {
                PdfWorkspaceTrayBox(
                    pageLayout = PdfWorkspacePageLayout.Horizontal,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    appearance = appearance
                ) {
                    Workspace(Modifier.fillMaxSize().testTag(TRAY_TAG), appearance)
                }
            }
        }
        // The window may cap the budget's height, so the measured one is what the tray box got.
        val budget = composeRule.onNodeWithTag(BUDGET_TAG).getUnclippedBoundsInRoot()
        val tray = composeRule.onNodeWithTag(TRAY_TAG).getUnclippedBoundsInRoot()
        val expected = pdfWorkspaceTrayHeight(budget.width, budget.height, PdfWorkspacePageLayout.Horizontal, appearance)
        assertEquals(expected.value, tray.height.value, 1f)
        assumeTrue("no free height to centre in on this window", (budget.height - expected).value > 40f)
        assertEquals("$appearance tray is not centred", (budget.height - expected).value / 2, (tray.top - budget.top).value, 1f)
        val page = composeRule.onNodeWithTag(PAGE_TAG).getUnclippedBoundsInRoot()
        val inset = appearance.pageInsets
        assertEquals(inset.top.value, (page.top - tray.top).value, 1f)
    }

    @androidx.compose.runtime.Composable
    private fun Workspace(modifier: Modifier, appearance: PdfWorkspaceAppearance = PdfWorkspaceAppearance.Standard) {
        PdfWorkspaceContent(
            uiState = PdfViewerUiState(
                pageCount = 3,
                visiblePage = 0,
                slots = mapOf(0 to PdfViewerPageSlot.Loading)
            ),
            callbacks = PdfWorkspaceCallbacks(onVisiblePageChanged = { _, _ -> }),
            modifier = modifier,
            config = PdfWorkspaceConfig(
                pageLayout = PdfWorkspacePageLayout.Horizontal,
                appearance = appearance,
                // The page's own window, tagged where it is drawn: the overlay fills the page.
                pageOverlay = { _, _ -> Box(Modifier.matchParentSize().testTag(PAGE_TAG)) }
            )
        )
    }

    private companion object {
        const val TRAY_TAG = "pdf-workspace-tray"
        const val PAGE_TAG = "pdf-workspace-page"
        const val BUDGET_TAG = "pdf-workspace-budget"
    }
}
