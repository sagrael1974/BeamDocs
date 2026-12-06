package com.rafaelpaula.beamdocs.documents.ui.list

import android.graphics.Bitmap
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A Start leaving while the next surface takes the shared state over, the two routes composed
 * together as in the shell's `AnimatedContent`, through the production binding. The thumbnail gate
 * of App Flow "Return to Start" (iii) is observed where it acts: whether a preview emission reaches
 * `resolveReadableThumbnail`. Each frame pushes one preview emission with a new ref, so the last
 * frame whose ref is requested is the last frame at which the leaving Start still collected
 * `homeUiState`. Synthetic documents and one synthetic image only.
 */
@RunWith(AndroidJUnit4::class)
class StartReturnOverlapInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = StartReturnScene(composeRule)
    private var showStart by mutableStateOf(true)
    private var showUnfiled by mutableStateOf(false)
    private val image: File by lazy { syntheticImage() }

    @After
    fun tearDown() {
        scene.tearDown()
        image.delete()
    }

    /**
     * AC4: (a) the leaving Start stops asking for preview thumbnails at the frame it did before this
     * slice; (b) after that frame a late preview emission with an old ref does not take the ref back
     * from the visible list, which gets its new thumbnail; (c) once Start has left, a preview
     * emission asks for no thumbnail at all.
     */
    @Test
    fun aLeavingStartHandsTheThumbnailsToTheListAtTheSameFrame() {
        val documents = StartReturnScene.documents(8)
        show(documents)

        val requested = mutableListOf<Boolean>()
        scene.stepFrames("overlap", OVERLAP_FRAMES, change = { showUnfiled = true }) { frame ->
            requested += previewEmissionIsRequested(documents, "preview-$frame")
        }
        val boundary = requested.lastIndexOf(true)
        Log.i(TAG, "AC4 preview requests per frame: ${requested.joinToString { if (it) "1" else "0" }}")
        assertEquals("last frame with a preview thumbnail request", BASE_BOUNDARY_FRAME, boundary)
        assertTrue("frames after the boundary ask for nothing", requested.drop(boundary + 1).none { it })

        // Past the boundary, with the leaving Start still composed.
        assertLateEmissionKeepsTheListRef(documents)

        scene.stepFrames("start leaves", LEFT_FRAMES, change = { showStart = false }) {}
        assertFalse("after Start left", previewEmissionIsRequested(documents, "after-start-left"))
    }

    /**
     * AC5(e), diagnostic: Back from "Bez folderu" while the leaving Start is still composed, so the
     * same Start instance comes back. Logs what Start presents from f0, its preview reads and whether
     * its entry is still pending. The return's promise (the same Start claims the state again) is
     * asserted through a real `NavHost` in `BackDuringTransitionInstrumentedTest`.
     */
    @Test
    fun backDuringTheTransitionBeforeStartLeftIsMeasured() {
        show(StartReturnScene.documents(8))
        scene.stepFrames("overlap", TAKEOVER_FRAMES, change = { showUnfiled = true }) {}
        val readsBefore = scene.previewReads
        val pages = mutableListOf<String>()
        val pending = mutableListOf<Boolean>()
        scene.stepFrames("reversed", DIAGNOSTIC_FRAMES, change = { showUnfiled = false }) {
            pages += scene.pageOf(startEntry).kind()
            pending += scene.viewModel.entryResetGuard.isResetPending(startEntry.surfaceKey)
        }
        Log.i(
            TAG,
            "AC5(e) pages=${pages.joinToString()} startEntryPending=${pending.joinToString()} " +
                "previewReadsAfterBack=${scene.previewReads - readsBefore} " +
                "cards=${scene.composedCards().size} header=${scene.startHeader()}"
        )
    }

    private fun show(documents: List<DocumentItem>) {
        scene.start(documents, recent = StartReturnScene.RecentRead.Documents(documents)) { Host() }
        scene.settle()
        assertEquals("settled Start", "Success(HomePreview)", scene.pageOf(startEntry).kind())
    }

    @Composable
    private fun Host() {
        Box(modifier = Modifier.fillMaxSize()) {
            if (showStart) key("start") { scene.ProductionBindingRoute(startEntry, isCurrentBackStackEntry = !showUnfiled) }
            if (showUnfiled) key("unfiled") { scene.ProductionBindingRoute(unfiledEntry, isCurrentBackStackEntry = true) }
        }
    }

    /**
     * Pushes one preview emission in which the newest document carries [ref], runs it and reports
     * whether it reached the resolver; then lets the preview's bounded wait for it end.
     */
    private fun previewEmissionIsRequested(documents: List<DocumentItem>, ref: String): Boolean {
        idle()
        val before = scene.repository.resolveRequests.count { it == ref }
        scene.recentReads.value = StartReturnScene.RecentRead.Documents(withNewestRef(documents, ref))
        scene.scheduler.runCurrent()
        idle()
        val requested = scene.repository.resolveRequests.count { it == ref } > before
        scene.repository.completeResolve(ref, null)
        scene.scheduler.advanceTimeBy(PREVIEW_THUMBNAIL_WAIT_MILLIS + 1)
        scene.scheduler.runCurrent()
        idle()
        return requested
    }

    /**
     * AC4(b), in this order: the library gets a new ref for the newest document and the visible
     * list asks for it; a late preview emission still carries the old ref; the new image is read.
     * The list keeps its ref, so the read result is its thumbnail.
     */
    private fun assertLateEmissionKeepsTheListRef(documents: List<DocumentItem>) {
        scene.repository.documents.value = withNewestRef(documents, LIBRARY_REF)
        scene.scheduler.runCurrent()
        idle()
        composeRule.runOnUiThread { scene.viewModel.requestThumbnail(NEWEST, LIBRARY_REF) }
        idle()
        assertTrue("the list asked for its new ref", LIBRARY_REF in scene.repository.resolveRequests)

        assertFalse("late preview emission with the old ref", previewEmissionIsRequested(documents, "preview-0"))

        scene.repository.completeResolve(LIBRARY_REF, image.absolutePath)
        scene.scheduler.runCurrent()
        idle()
        assertEquals("the list's thumbnail", LIBRARY_REF, scene.viewModel.resolvedThumbnails.value[NEWEST]?.ref)
    }

    private fun withNewestRef(documents: List<DocumentItem>, ref: String): List<DocumentItem> =
        documents.map { if (it.id == NEWEST) it.copy(thumbnailRef = ref) else it }

    private fun idle() = InstrumentationRegistry.getInstrumentation().waitForIdleSync()

    /** A tiny synthetic image the list's image loader can read. */
    private fun syntheticImage(): File {
        val file = File(composeRule.activity.cacheDir, "start-return-overlap-test.png")
        val bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return file
    }

    private companion object {
        const val TAG = "StartReturnDiag"
        const val NEWEST = 8L
        const val LIBRARY_REF = "library-new"
        val unfiledEntry = DocumentsRouteEntry(DocumentsTopLevelMode.Home, documentListFilter = DocumentListFilter.UNASSIGNED)

        /**
         * The last frame at which the leaving Start asked for a preview thumbnail, measured with
         * this test on the base a3272629 (PR body): the list takes the state over in its f0 entry
         * effect, and the leaving Start reads the library from f1.
         */
        const val BASE_BOUNDARY_FRAME = 0
        const val OVERLAP_FRAMES = 8
        const val LEFT_FRAMES = 3
        const val TAKEOVER_FRAMES = 4
        const val DIAGNOSTIC_FRAMES = 21
    }
}
