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

    @androidx.compose.runtime.Composable
    private fun Workspace(modifier: Modifier) {
        PdfWorkspaceContent(
            uiState = PdfViewerUiState(
                pageCount = 3,
                visiblePage = 0,
                slots = mapOf(0 to PdfViewerPageSlot.Loading)
            ),
            callbacks = PdfWorkspaceCallbacks(onVisiblePageChanged = { _, _ -> }),
            modifier = modifier,
            config = PdfWorkspaceConfig(pageLayout = PdfWorkspacePageLayout.Horizontal)
        )
    }

    private companion object {
        const val TRAY_TAG = "pdf-workspace-tray"
    }
}
