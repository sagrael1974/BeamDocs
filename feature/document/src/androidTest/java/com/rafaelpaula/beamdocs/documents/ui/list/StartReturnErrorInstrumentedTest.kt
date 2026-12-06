package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.list.StartReturnScene.RecentRead
import com.rafaelpaula.beamdocs.documents.ui.list.StartReturnScene.StartHeader
import com.rafaelpaula.beamdocs.documents.ui.list.home.HOME_SKELETON_DELAY_MS
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * App Flow "Return to Start" (iv) and Start's loading through the production binding
 * ([StartReturnScene.ProductionBindingRoute]): a held first read, Retry, and preview failures while
 * Start is away. Start's preview reads are driven by the test ([RecentRead]). Synthetic documents.
 */
@RunWith(AndroidJUnit4::class)
class StartReturnErrorInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = StartReturnScene(composeRule)
    private var screen by mutableStateOf(Screen.Start)
    private val documents = StartReturnScene.documents(8)

    @After
    fun tearDown() = scene.tearDown()

    /** AC5(a): a held first read shows the title alone, the skeleton only after its delay, then Start. */
    @Test
    fun aHeldFirstReadShowsTheTitleThenTheSkeletonThenStart() {
        composeRule.mainClock.autoAdvance = false
        scene.start(documents, recent = RecentRead.Hold) { Host() }
        assertLoadingFrames("first read", change = {})

        scene.recentReads.value = RecentRead.Documents(documents)
        scene.settle()
        assertSettledStart()
    }

    /** AC5(b): Retry after an error loads exactly as the first read does. */
    @Test
    fun retryAfterAnErrorShowsTheTitleThenTheSkeletonThenStart() {
        scene.start(documents, recent = RecentRead.Fail) { Host() }
        scene.settle()
        assertEquals("page", "Error", scene.pageOf(startEntry).kind())

        scene.recentReads.value = RecentRead.Hold
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithText(scene.string(R.string.retry)).performClick()
        assertLoadingFrames("retry", change = {})

        scene.recentReads.value = RecentRead.Documents(documents)
        scene.settle()
        assertSettledStart()
    }

    /**
     * AC5(c): a preview read fails while Start is away behind a filtered tab. The return shows the
     * last good result from f0 and reads the preview exactly once more; when that read fails too,
     * Start shows the error and reads no more.
     */
    @Test
    fun aFailureWhileAwayKeepsTheLastResultAndReadsOnceOnReturn() {
        showStart()
        awayBehindAFilteredTabWhileThePreviewFails()
        scene.recentReads.value = RecentRead.Documents(documents)
        val reads = scene.previewReads

        assertLastGoodResultFromTheFirstFrame("first return")
        assertEquals("preview reads after the return", reads + 1, scene.previewReads)
        assertEquals("page after the read", "Success(HomePreview)", scene.pageOf(startEntry).kind())

        awayBehindAFilteredTabWhileThePreviewFails()
        val readsBeforeSecond = scene.previewReads
        assertLastGoodResultFromTheFirstFrame("second return")
        repeat(LOOP_CHECKS) { scene.settle() }
        assertEquals("page after the second failure", "Error", scene.pageOf(startEntry).kind())
        assertEquals("preview reads after the second return", readsBeforeSecond + 1, scene.previewReads)
    }

    /**
     * AC5(d): the read after a failure is held, and Start leaves before it has a result. Leaving
     * cancels it (its reads stop collecting), its late result is never published, and the next
     * return reads once more, showing the last good result from f0.
     */
    @Test
    fun leavingDuringTheReadAfterAFailureCancelsItAndTheNextReturnReadsOnce() {
        showStart()
        awayBehindAFilteredTabWhileThePreviewFails()
        scene.recentReads.value = RecentRead.Hold
        val reads = scene.previewReads

        composeRule.runOnUiThread { screen = Screen.Start }
        scene.settle()
        assertEquals("read after the failure started", reads + 1, scene.previewReads)
        assertTrue("its reads collect", scene.recentReads.subscriptionCount.value > 0)
        val lastGood = scene.viewModel.homeUiState.value

        composeRule.runOnUiThread { screen = Screen.Away }
        scene.settle()
        assertEquals("cancelled when Start left", 0, scene.recentReads.subscriptionCount.value)
        scene.recentReads.value = RecentRead.Documents(documents.filterNot { it.id == NEWEST })
        scene.settle()
        assertSame("no late result", lastGood, scene.viewModel.homeUiState.value)

        val readsBeforeReturn = scene.previewReads
        scene.stepFrames("return after the cancelled read", FRAMES, change = { screen = Screen.Start }) {
            assertEquals("page", "Success(HomePreview)", scene.pageOf(startEntry).kind())
            assertEquals("card of the last good result", 1, scene.cardCount(NEWEST))
        }
        assertEquals("one read on the return", readsBeforeReturn + 1, scene.previewReads)
        assertEquals("the new result", 0, scene.cardCount(NEWEST))
    }

    private fun showStart() {
        scene.start(documents, recent = RecentRead.Documents(documents)) { Host() }
        scene.settle()
        assertSettledStart()
    }

    /** Ulubione with "Ostatnie" in front, then a failing preview read Start does not see. */
    private fun awayBehindAFilteredTabWhileThePreviewFails() {
        composeRule.runOnUiThread { screen = Screen.Favorites }
        scene.settle()
        composeRule.runOnUiThread { scene.viewModel.onAction(DocumentsAction.SetQuickFilter(QuickFilter.Recent)) }
        scene.settle()
        scene.recentReads.value = RecentRead.Fail
        scene.settle()
        assertTrue("Start keeps its last result", scene.viewModel.homeUiState.value is DocumentsUiState.Success)
        assertTrue("Start's entry is pending", scene.viewModel.entryResetGuard.isResetPending(startEntry.surfaceKey))
    }

    private fun assertLastGoodResultFromTheFirstFrame(phase: String) {
        scene.stepFrames(phase, FRAMES, change = { screen = Screen.Start }) {
            assertEquals("page", "Success(HomePreview)", scene.pageOf(startEntry).kind())
            assertEquals("header", SETTLED_HEADER, scene.startHeader())
        }
    }

    /**
     * From the first frame on which Start presents its loading page: the title without the field
     * and `Dodaj plik`, no skeleton before its delay, the skeleton after it.
     */
    private fun assertLoadingFrames(phase: String, change: () -> Unit) {
        var firstLoading = -1
        scene.stepFrames(phase, FRAMES, change) { frame ->
            val page = scene.pageOf(startEntry).kind()
            if (firstLoading < 0 && page == "Loading") firstLoading = frame
            if (firstLoading < 0) {
                assertTrue("page before loading: $page", frame <= 1 && page == "Error")
                return@stepFrames
            }
            assertEquals("page", "Loading", page)
            val header = scene.startHeader()
            assertEquals("title", 1, scene.count(hasText(scene.string(R.string.bottom_nav_home))))
            assertEquals("header actions", StartHeader(topBar = 1, searchField = 0, addFile = 0, skeleton = header.skeleton), header)
            val elapsed = (frame - firstLoading) * FRAME_MILLIS
            if (elapsed < HOME_SKELETON_DELAY_MS - FRAME_MILLIS) assertEquals("skeleton at $elapsed ms", 0, header.skeleton)
            if (elapsed >= HOME_SKELETON_DELAY_MS + 2 * FRAME_MILLIS) assertEquals("skeleton at $elapsed ms", 1, header.skeleton)
        }
        assertTrue("$phase: loading shown", firstLoading in 0..1)
    }

    private fun assertSettledStart() {
        assertEquals("page", "Success(HomePreview)", scene.pageOf(startEntry).kind())
        assertEquals("header", SETTLED_HEADER, scene.startHeader())
        assertEquals("newest card", 1, scene.cardCount(NEWEST))
    }

    @Composable
    private fun Host() {
        Box(modifier = Modifier.fillMaxSize()) {
            when (screen) {
                Screen.Start -> scene.ProductionBindingRoute(startEntry, isCurrentBackStackEntry = true)
                Screen.Favorites -> scene.ProductionBindingRoute(DocumentsRouteEntry(DocumentsTopLevelMode.Favorites), isCurrentBackStackEntry = true)
                Screen.Away -> Text("Another tab")
            }
        }
    }

    private enum class Screen { Start, Favorites, Away }

    private companion object {
        const val NEWEST = 8L
        const val FRAMES = 21
        const val FRAME_MILLIS = 16L
        const val LOOP_CHECKS = 3
        val SETTLED_HEADER = StartHeader(topBar = 1, searchField = 1, addFile = 1, skeleton = 0)
    }
}
