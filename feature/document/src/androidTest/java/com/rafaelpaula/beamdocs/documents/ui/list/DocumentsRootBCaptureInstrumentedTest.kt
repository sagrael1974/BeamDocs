package com.rafaelpaula.beamdocs.documents.ui.list

import android.graphics.Bitmap
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * S3-B2a, E1: the captures of the Dokumenty root controls, taken by Compose (`captureToImage` of the
 * production composables over synthetic fixtures, never a device screenshot), light and dark x PL and
 * DE, at the window width and at a forced 360 dp, at the system font scale the emulator has. Each
 * cell also checks that the touched controls sit inside the screen and do not overlap. The PNGs are
 * written to `s3b2a/captures/` in the test app's external files directory; the host pulls them.
 */
@RunWith(AndroidJUnit4::class)
class DocumentsRootBCaptureInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val r = DocumentsRootBScene(composeRule)
    private val percent: Int get() = Math.round(composeRule.activity.resources.configuration.fontScale * 100)
    private val out: File by lazy {
        File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "s3b2a/captures")
            .apply { mkdirs() }
    }

    @After
    fun tearDown() = r.scene.tearDown()

    @Test
    fun rootAllAndFoldersAndSelectedChip() {
        r.show(items = DocumentsRootBScene.many(64))
        sweep("all")
        composeRule.onNodeWithTag(DocumentListTestTags.chip(DocumentsChip.Important.name)).performClick()
        r.scene.settle()
        sweep("chip-selected")
        composeRule.onNodeWithTag(DocumentListTestTags.card(63L)).performTouchInput { longClick() }
        r.scene.settle()
        sweep("selection-selected-chip-disabled")
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        r.scene.settle()
        composeRule.onNodeWithTag(DocumentListTestTags.chip(DocumentsChip.Important.name)).performClick()
        r.scene.settle()
        composeRule.onNodeWithTag(DocumentListTestTags.card(64L)).performTouchInput { longClick() }
        r.scene.settle()
        sweep("selection")
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        r.scene.settle()
        composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders).performClick()
        r.scene.settle()
        sweep("folders")
    }

    @Test
    fun rootLoading() {
        r.show(librarySource = flow { awaitCancellation() })
        sweep("loading")
    }

    @Test
    fun rootEmptyLibrary() {
        r.show(items = emptyList())
        sweep("empty-library")
    }

    @Test
    fun rootEmptyChipResult() {
        r.show(items = DocumentsRootBScene.seed().map { it.copy(isFavorite = false) })
        composeRule.onNodeWithTag(DocumentListTestTags.chip(DocumentsChip.Important.name)).performClick()
        r.scene.settle()
        sweep("empty-chip")
    }

    @Test
    fun rootError() {
        val failing = MutableStateFlow<List<DocumentItem>?>(DocumentsRootBScene.seed())
        r.show(librarySource = failing.map { it ?: throw IOException("synthetic read failure") })
        failing.value = null
        r.scene.settle()
        composeRule.onNodeWithText(r.string(R.string.retry)).assertExists()
        sweep("error")
    }

    @Test
    fun rootFourDigitCounts() {
        r.show(items = DocumentsRootBScene.many(1234))
        sweep("four-digit")
        composeRule.onNodeWithTag(DocumentListTestTags.chip(DocumentsChip.Important.name)).performClick()
        r.scene.settle()
        sweep("four-digit-chip-selected")
    }

    private fun sweep(state: String) {
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
            listOf("pl-PL" to "pl", "de-DE" to "de").forEach { (tag, short) ->
                listOf<Int?>(null, 360).forEach { width ->
                    r.update { r.mode = mode; r.localeTag = tag; r.widthDp = width }
                    val cell = "${state}__${mode.name.lowercase()}_${short}_${width?.let { "w$it" } ?: "win"}_fs$percent"
                    assertControlsInside(cell)
                    val bitmap: Bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
                    FileOutputStream(File(out, "api${Build.VERSION.SDK_INT}_$cell.png")).use {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                }
            }
        }
    }

    /** E1's pass condition for the controls: inside the screen, not overlapping each other. */
    private fun assertControlsInside(cell: String) {
        val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val tags = listOf(DocumentListTestTags.SegmentAll, DocumentListTestTags.SegmentFolders) +
            DocumentsChip.entries.map { DocumentListTestTags.chip(it.name) }
        val boxes = tags.filter { composeRule.onAllNodesWithTag(it).fetchSemanticsNodes().isNotEmpty() }
            .associateWith { composeRule.onNodeWithTag(it).fetchSemanticsNode().boundsInRoot }
        boxes.forEach { (tag, box) ->
            assertTrue("$cell: $tag $box outside the screen $root", box.left >= root.left - 0.5f && box.right <= root.right + 0.5f)
        }
        val list = boxes.entries.toList()
        list.forEachIndexed { i, a ->
            list.drop(i + 1).forEach { b ->
                assertTrue("$cell: ${a.key} ${a.value} overlaps ${b.key} ${b.value}", !a.value.overlapsInterior(b.value))
            }
        }
    }

    private fun Rect.overlapsInterior(other: Rect): Boolean =
        left < other.right - 0.5f && other.left < right - 0.5f && top < other.bottom - 0.5f && other.top < bottom - 0.5f
}
