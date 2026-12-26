package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What the Move sheet does: each row's one callback, the order of the rows and the reach of the list. Synthetic folders. */
@RunWith(AndroidJUnit4::class)
class MoveToFolderDialogInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val moves = mutableListOf<Long?>()
    private val created = mutableListOf<String>()
    private var dismisses = 0
    private lateinit var palette: BeamPalette

    @Test
    fun aFolderAndNoFolderEachMoveOnceWithTheirId() {
        host(folderCount = 3, selectedFolderId = 2L)
        row("Folder 02").assertIsSelected()
        row("Folder 03").assertIsNotSelected()
        row(string(R.string.no_folder)).assertIsNotSelected()
        row("Folder 03").performClick()
        composeRule.runOnIdle { assertCalls(moves = listOf(3L)) }
        row(string(R.string.no_folder)).performClick()
        composeRule.runOnIdle { assertCalls(moves = listOf(3L, null)) }
    }

    @Test
    fun withoutAKnownFolderNoRowIsSelected() {
        host(folderCount = 2, showCheck = false)
        listOf(string(R.string.no_folder), "Folder 01", "Folder 02").forEach { row(it).assertIsNotSelected() }
    }

    @Test
    fun newFolderComesFirstAsksForANameAndCreatesOnce() {
        host(folderCount = 2)
        val tops = listOf(string(R.string.new_folder_option), string(R.string.no_folder), "Folder 01", "Folder 02")
            .map { row(it).fetchSemanticsNode().boundsInRoot.top }
        assertEquals("order of the rows", tops.sorted(), tops)

        row(string(R.string.new_folder_option)).performClick()
        composeRule.runOnIdle { assertCalls() }
        composeRule.onNode(hasSetTextAction()).performTextInput(" Gwarancje ")
        row(string(R.string.create_and_move)).performClick()
        composeRule.runOnIdle { assertCalls(created = listOf("Gwarancje")) }
    }

    @Test
    fun theLastOfFortyFoldersIsReachedBySwipingAndMovesOnce() {
        host(folderCount = 40)
        val last = "Folder 40"
        var swipes = 0
        while (!isWhole(last) && swipes++ < MAX_SWIPES) {
            composeRule.onAllNodes(isRoot()).onLast().performTouchInput {
                swipeUp(startY = height * 0.9f, endY = height * 0.4f)
            }
            composeRule.waitForIdle()
        }
        assertTrue("$last after $swipes swipes", isWhole(last))
        row(last).performClick()
        composeRule.runOnIdle { assertCalls(moves = listOf(40L)) }
    }

    @Test
    fun aLongNameWrapsAndTheSelectedRowReadsItsRoles() {
        val name = "Dokumenty ubezpieczeniowe i gwarancje na sprzęt domowy z ostatnich lat"
        host(folderCount = 0, selectedFolderId = 7L, folders = listOf(FolderItem(7L, name, 0L), FolderItem(8L, "Auto", 0L)))
        val long = layout(name)
        assertTrue("$name wraps", long.lineCount > 1)
        assertTrue("$name is whole", !long.hasVisualOverflow)
        assertEquals(palette.onPrimaryCont, long.layoutInput.style.color)
        assertEquals(FontWeight.Bold, long.layoutInput.style.fontWeight)
        val other = layout("Auto").layoutInput.style
        assertEquals(palette.text, other.color)
        assertEquals(FontWeight.SemiBold, other.fontWeight)
        assertTrue("60 dp row", row("Auto").getUnclippedBoundsInRoot().height >= 59.5.dp)
    }

    private fun layout(label: String): TextLayoutResult = mutableListOf<TextLayoutResult>().also { results ->
        composeRule.onNode(hasText(label), useUnmergedTree = true).fetchSemanticsNode()
            .config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
    }.single()

    private fun assertCalls(moves: List<Long?> = emptyList(), created: List<String> = emptyList()) {
        assertEquals("moves", moves, this.moves)
        assertEquals("created", created, this.created)
        assertEquals("dismisses", 0, dismisses)
    }

    /** The row exists and none of it is cut: `boundsInRoot` is the visible part. */
    private fun isWhole(label: String): Boolean {
        val node = composeRule.onAllNodes(isRow(label)).fetchSemanticsNodes().firstOrNull() ?: return false
        val root = composeRule.onAllNodes(isRoot()).fetchSemanticsNodes().last().boundsInRoot
        return node.boundsInRoot.bottom <= root.bottom && node.boundsInRoot.height >= node.size.height - 1
    }

    private fun row(label: String): SemanticsNodeInteraction = composeRule.onNode(isRow(label))

    private fun isRow(label: String): SemanticsMatcher = hasText(label) and hasClickAction()

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun host(
        folderCount: Int,
        selectedFolderId: Long? = null,
        showCheck: Boolean = true,
        folders: List<FolderItem> = (1..folderCount).map { FolderItem(it.toLong(), "Folder %02d".format(it), 0L) }
    ) {
        composeRule.setContent {
            ScannerAppTheme {
                BeamScreenTheme(BeamScreen.Detail) {
                    palette = BeamColors.current
                    MoveToFolderDialog(
                        folders = folders,
                        selectedFolderId = selectedFolderId,
                        showSelectedFolderCheck = showCheck,
                        onMove = { moves += it },
                        onCreateAndMove = { created += it },
                        onDismiss = { dismisses++ }
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private companion object {
        const val MAX_SWIPES = 30
    }
}
