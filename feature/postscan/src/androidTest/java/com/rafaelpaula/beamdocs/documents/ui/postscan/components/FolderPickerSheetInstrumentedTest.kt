package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Synthetic folders only. 40 rows overflow the sheet at any density, because the
 * modal sheet's window may ignore a test-provided density.
 */
class FolderPickerSheetInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val picks = mutableListOf<Long?>()
    private var createClicks = 0
    private var dismisses = 0

    private fun str(id: Int) = composeRule.activity.getString(id)

    private fun host(folderCount: Int, selectedFolderId: Long? = null) {
        val folders = (1..folderCount).map { FolderItem(it.toLong(), "Folder %02d".format(it), 0L) }
        composeRule.setContent {
            ScannerAppTheme {
                // Like production (PostScanReviewOverlays): pick, create and dismiss remove the sheet.
                var show by remember { mutableStateOf(true) }
                if (show) {
                    FolderPickerSheet(
                        folders = folders,
                        selectedFolderId = selectedFolderId,
                        canCreateFolder = true,
                        onPick = { picks += it; show = false },
                        onCreateFolderClick = { createClicks++; show = false },
                        onDismiss = { dismisses++; show = false }
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun boundsOf(text: String): Rect? {
        composeRule.waitForIdle()
        return composeRule.onAllNodesWithText(text).fetchSemanticsNodes().firstOrNull()?.boundsInRoot
    }

    /**
     * True when a node with this text exists and is not clipped: `boundsInRoot` is the visible part,
     * so a row cut off by the list or the sheet is smaller than its laid-out size.
     */
    private fun isVisible(text: String): Boolean {
        composeRule.waitForIdle()
        val node = composeRule.onAllNodesWithText(text).fetchSemanticsNodes().firstOrNull() ?: return false
        val root = composeRule.onAllNodes(isRoot()).fetchSemanticsNodes().last().boundsInRoot
        val b = node.boundsInRoot
        return b.top >= root.top && b.bottom <= root.bottom &&
            b.height >= node.size.height - 1 && b.width >= node.size.width - 1
    }

    private fun swipeSheetUp() {
        composeRule.onAllNodes(isRoot()).onLast().performTouchInput {
            swipeUp(startY = height * 0.85f, endY = height * 0.35f)
        }
        composeRule.waitForIdle()
    }

    /**
     * Drags the list down by at most [distance] and holds still before lifting, so there is no fling:
     * an overshoot at the top then drags the sheet a little and releases it instead of dismissing it.
     */
    private fun dragSheetDown(distance: Dp) {
        composeRule.onAllNodes(isRoot()).onLast().performTouchInput {
            down(Offset(width / 2f, height * 0.5f))
            moveBy(Offset(0f, distance.toPx()), delayMillis = 400)
            advanceEventTime(300)
            up()
        }
        composeRule.waitForIdle()
    }

    private fun swipeUpUntilVisible(text: String): Boolean {
        repeat(MAX_SWIPES) {
            if (isVisible(text)) return true
            swipeSheetUp()
        }
        return isVisible(text)
    }

    /**
     * Scroll position of the sheet's list, or null while the list has no scroll semantics. Zero is the
     * top; any other value counts rows, not px, so it does not say how far a drag may go.
     */
    private fun listScrollOffset(): Float? {
        composeRule.waitForIdle()
        return composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .fetchSemanticsNodes().firstOrNull()
            ?.config?.get(SemanticsProperties.VerticalScrollAxisRange)?.value?.invoke()
    }

    private fun topShown(): Boolean =
        isVisible(str(R.string.review_folder_picker_title)) && isVisible(str(R.string.no_folder))

    private fun assertSheetGone() {
        composeRule.waitForIdle()
        val title = str(R.string.review_folder_picker_title)
        assertEquals(0, composeRule.onAllNodesWithText(title).fetchSemanticsNodes().size)
    }

    @Test
    fun lastFolderIsReachableByScrollingAndPicksOnce() {
        host(folderCount = 40)
        assertFalse("folder40HiddenAtOpen", isVisible("Folder 40"))
        assertTrue("folder40VisibleAfterSwipes", swipeUpUntilVisible("Folder 40"))
        assertFalse("titleScrolledAway", isVisible(str(R.string.review_folder_picker_title)))
        assertFalse("noFolderScrolledAway", isVisible(str(R.string.no_folder)))
        composeRule.onNodeWithText("Folder 40").performClick()
        composeRule.runOnIdle {
            assertEquals(listOf<Long?>(40L), picks)
            assertEquals(0, createClicks)
            assertEquals(0, dismisses)
        }
        assertSheetGone()
    }

    @Test
    fun newFolderIsReachableByScrollingAndScrollingBackRestoresTop() {
        host(folderCount = 40)
        val newFolder = str(R.string.new_folder_option)
        assertFalse("newFolderHiddenAtOpen", isVisible(newFolder))
        assertTrue("newFolderVisibleAfterSwipes", swipeUpUntilVisible(newFolder))
        var back = 0
        while (checkNotNull(listScrollOffset()) > 0f && back++ < 6 * MAX_SWIPES) {
            dragSheetDown(if (boundsOf("Folder 03") == null) FAR_DRAG else NEAR_DRAG)
        }
        assertEquals("listBackAtTopAfterSwipeDown", 0f, checkNotNull(listScrollOffset()), 0f)
        assertTrue("titleAndNoFolderBackAfterSwipeDown", topShown())
        assertTrue("newFolderVisibleAgain", swipeUpUntilVisible(newFolder))
        composeRule.onNodeWithText(newFolder).performClick()
        composeRule.runOnIdle {
            assertEquals(1, createClicks)
            assertTrue(picks.isEmpty())
            assertEquals(0, dismisses)
        }
        assertSheetGone()
    }

    @Test
    fun noFolderRowPicksNullWhenAnotherFolderIsSelected() {
        host(folderCount = 40, selectedFolderId = 5L)
        composeRule.onNodeWithText(str(R.string.no_folder)).performClick()
        composeRule.runOnIdle {
            assertEquals(listOf<Long?>(null), picks)
            assertEquals(0, createClicks)
            assertEquals(0, dismisses)
        }
        assertSheetGone()
    }

    @Test
    fun fewFoldersKeepTheLayoutAllRowsVisibleInOrder() {
        host(folderCount = 2)
        val labels = listOf(
            str(R.string.review_folder_picker_title), str(R.string.no_folder),
            "Folder 01", "Folder 02", str(R.string.new_folder_option)
        )
        labels.forEach { assertTrue("visibleAtOpen:$it", isVisible(it)) }
        val bounds = labels.map { checkNotNull(boundsOf(it)) }
        bounds.zipWithNext().forEach { (a, b) -> assertTrue("rowsAscending", a.top < b.top) }
        listOf("Folder 01", "Folder 02").forEach {
            composeRule.onNodeWithText(it).assertHeightIsAtLeast(BeamUi.inputHeight)
        }
    }

    private companion object {
        const val MAX_SWIPES = 30

        /** Less than the four rows of at least 60 dp still above the list while "Folder 03" is not shown. */
        val FAR_DRAG = 150.dp

        /** Less than the 56 dp past the top at which Material dismisses a sheet, wherever the list is. */
        val NEAR_DRAG = 48.dp
    }
}
