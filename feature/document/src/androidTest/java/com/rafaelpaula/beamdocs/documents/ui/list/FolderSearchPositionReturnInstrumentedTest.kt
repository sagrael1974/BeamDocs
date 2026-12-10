package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Anchor
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.DOM_COUNT
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.DOM_NAME
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.Q11
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.seedS1
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderInteriorTestTags
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.transform
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * C7: the ways out of a folder's inline Search all return to the anchor before Search (scope AC2,
 * AC6, AC7 (a)-(c) in `tmp/c7-folder-search-position/scope.md`): one hit, no hit, `clear_search`,
 * a Back before the debounce, Detail and back, a saved-instance-state recreation, a failed read.
 * Hosted Dokumenty tab, synthetic names only.
 */
@RunWith(AndroidJUnit4::class)
class FolderSearchPositionReturnInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val steps = FolderSearchPositionSteps(composeRule)
    private val scene get() = steps.scene
    private val probe get() = steps.probe

    @After
    fun tearDown() = steps.tearDown()

    /** AC2 (a): one hit, left by Back. */
    @Test
    fun ac2aOneHitLeftByBackReturnsToTheAnchor() {
        val before = steps.scrolledDom()
        steps.openSearch()
        steps.typeQuery(ONE_HIT)
        assertEquals("only the one hit", listOf(20L), probe.composedCards())
        steps.leaveByBack()
        steps.assertAtRest("AC2 (a)", before, title = DOM_NAME)
    }

    /** AC2 (b): the one hit extended to a query without hits, left by Back. */
    @Test
    fun ac2bNoHitLeftByBackReturnsToTheAnchor() {
        val before = steps.scrolledDom()
        noHitState()
        steps.leaveByBack()
        steps.assertAtRest("AC2 (b)", before, title = DOM_NAME)
    }

    /** AC2 (c): `clear_search` from the no-hit state, the blank result presented, left by Back. */
    @Test
    fun ac2cClearSearchThenBackReturnsToTheAnchor() {
        val before = steps.scrolledDom()
        noHitState()
        clearSearch()
        scene.settle()
        assertEquals("no hero in Search", 0, scene.count(hasTestTag(FolderInteriorTestTags.Hero)))
        val rows = probe.composedCards()
        assertTrue("the folder's rows: $rows", rows.isNotEmpty() && rows.all { it <= DOM_COUNT })
        steps.leaveByBack()
        steps.assertAtRest("AC2 (c)", before, title = DOM_NAME)
    }

    /** AC2 (d): as (c), but Back before the stream has passed the debounce of the cleared query. */
    @Test
    fun ac2dClearSearchThenBackBeforeTheDebounceReturnsToTheAnchor() {
        val before = steps.scrolledDom()
        noHitState()
        clearSearch()
        steps.leaveByBackHoldingStream()
        scene.settle()
        steps.assertAtRest("AC2 (d)", before, title = DOM_NAME)
    }

    /** AC6 (a): the hits keep their anchor through Detail and back; Back then returns to the folder's. */
    @Test
    fun ac6aDetailAndBackKeepTheHitsAnchorThenTheFolders() {
        val before = steps.scrolledDomWithQ11()
        val hits = steps.scrollHits()
        composeRule.onNodeWithTag(DocumentListTestTags.card(probe.cardsFromTop()[1])).performClick()
        scene.settle()
        assertEquals(DocumentsHostedRouteScene.DETAIL, scene.currentRoute())
        composeRule.runOnUiThread { scene.nav.popBackStack() }
        scene.settle()
        assertHitsKept("AC6 (a)", hits)
        steps.leaveByBack()
        steps.assertAtRest("AC6 (a)", before, title = DOM_NAME)
    }

    /** AC6 (b): the same through a saved-instance-state recreation of the content. */
    @Test
    fun ac6bRecreationKeepsTheHitsAnchorThenTheFolders() {
        val restoration = StateRestorationTester(composeRule)
        val before = steps.scrolledDomWithQ11(restoration = restoration)
        val hits = steps.scrollHits()
        restoration.emulateSavedInstanceStateRestore()
        scene.settle()
        assertHitsKept("AC6 (b)", hits)
        steps.leaveByBack()
        steps.assertAtRest("AC6 (b)", before, title = DOM_NAME)
    }

    /** AC7 (a): the read fails during Search; Back while the error is shown; Retry: the folder's anchor. */
    @Test
    fun ac7aBackDuringAFailedReadThenRetryReturnsToTheAnchor() {
        val reads = MutableStateFlow<List<DocumentItem>?>(seedS1())
        val before = steps.scrolledDomWithQ11(prepare = failingReads(reads))
        failRead(reads)
        steps.leaveByBack()
        retry(reads)
        steps.assertAtRest("AC7 (a)", before, title = DOM_NAME)
    }

    /** AC7 (b): the read fails during Search; Retry first, then Back: the folder's anchor. */
    @Test
    fun ac7bRetryThenBackReturnsToTheAnchor() {
        val reads = MutableStateFlow<List<DocumentItem>?>(seedS1())
        val before = steps.scrolledDomWithQ11(prepare = failingReads(reads))
        failRead(reads)
        retry(reads)
        steps.assertSearchOpen()
        steps.assertQ11Presented()
        steps.leaveByBack()
        steps.assertAtRest("AC7 (b)", before, title = DOM_NAME)
    }

    /** AC7 (c): a query typed and left by Back before the debounce: the anchor at once and after. */
    @Test
    fun ac7cAQueryLeftBeforeTheDebounceKeepsTheAnchor() {
        val before = steps.scrolledDom()
        steps.openSearch()
        steps.typeQueryHoldingStream(Q11)
        steps.leaveByBackHoldingStream()
        probe.assertSameAnchor("AC7 (c) at once", before, probe.anchor())
        scene.settle()
        steps.assertAtRest("AC7 (c)", before, title = DOM_NAME)
    }

    private fun noHitState() {
        steps.openSearch()
        steps.typeQuery(ONE_HIT)
        steps.typeQuery(NO_HIT_SUFFIX)
        assertEquals("the no-hit state", 1, scene.count(hasText(scene.string(R.string.clear_search))))
    }

    /** Taps `clear_search`: the field stays shown with an empty query. */
    private fun clearSearch() {
        composeRule.onNode(hasText(scene.string(R.string.clear_search))).performClick()
        composeRule.waitForIdle()
        steps.assertSearchOpen()
        assertEquals("the query is empty", "", scene.viewModel.searchQuery.value)
    }

    private fun assertHitsKept(trial: String, hits: Anchor) {
        steps.assertSearchOpen()
        assertEquals("$trial: the query", Q11, scene.viewModel.searchQuery.value)
        probe.assertSameAnchor("$trial: the hits", hits, probe.anchor())
    }

    private fun failingReads(reads: MutableStateFlow<List<DocumentItem>?>): (FolderLibraryFake) -> Unit = { library ->
        library.documents.librarySource = reads.transform { read -> emit(read ?: throw IOException("synthetic read failure")) }
    }

    private fun failRead(reads: MutableStateFlow<List<DocumentItem>?>) {
        reads.value = null
        scene.settle()
        assertEquals("the error with Retry", 1, scene.count(hasText(scene.string(R.string.retry))))
    }

    private fun retry(reads: MutableStateFlow<List<DocumentItem>?>) {
        assertEquals("the error with Retry", 1, scene.count(hasText(scene.string(R.string.retry))))
        reads.value = seedS1()
        composeRule.onNode(hasText(scene.string(R.string.retry))).performClick()
        scene.settle()
    }

    private companion object {
        const val ONE_HIT = "Document 20"
        const val NO_HIT_SUFFIX = " zzqx"
    }
}
