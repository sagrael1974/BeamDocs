package com.rafaelpaula.beamdocs.documents.ui.list

import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardMatchTestTags
import java.io.IOException
import kotlinx.coroutines.flow.map
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * P5-AC5 on the device: an invented sentinel token in a synthetic document's recognised text, shown in
 * Start's Search line, reaches neither logcat nor the saved state. Each case clears logcat first and
 * then counts the whole buffer's lines holding the token; only the count is logged, never the text.
 */
internal class SearchMatchPrivacyInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val steps = SearchBackKeySteps(composeRule)
    private val scene = steps.scene

    @Volatile private var failing = false

    @After
    fun tearDown() = steps.tearDown()

    /** (a) success, then the saved state of the whole content while the line is drawn. */
    @Test
    fun aSuccessfulSearchShowingTheLineLogsAndSavesNoRecognisedText() {
        var registry: SaveableStateRegistry? = null
        // The counter is not vacuous: a probe line with the bare token (no document text) is counted.
        clearLogcat()
        Log.i(TAG, "probe $SENTINEL")
        val probe = hits()
        Log.i(TAG, "RESULT case=probe sentinel-lines=$probe")
        assertTrue("the logcat counter sees a logged token", probe >= 1)
        clearLogcat()
        scene.start(folders = emptyList(), documents = DOCUMENTS, startOnHome = true, wrap = { content ->
            val parent = LocalSaveableStateRegistry.current
            val own = androidx.compose.runtime.remember {
                SaveableStateRegistry(restoredValues = null) { parent?.canBeSaved(it) ?: true }
            }
            registry = own
            CompositionLocalProvider(LocalSaveableStateRegistry provides own) { ScannerAppTheme { content() } }
        })
        search(QUERY)
        assertEquals("the line is drawn", 1, lines())
        assertCase("success", hits())

        var saved: Map<String, List<Any?>> = emptyMap()
        composeRule.runOnUiThread { saved = registry!!.performSave() }
        val holds = saved.toString().contains(SENTINEL)
        results += "probe=$probe saved-state-entries=${saved.size} saved-state-sentinel=$holds"
        Log.i(TAG, "RESULT cases=${results.size} ${results.joinToString(" ")}")
        assertTrue("something is saved", saved.isNotEmpty())
        assertFalse("the saved state holds the recognised text", holds)
    }

    /** (b) a search cancelled by a new query before its result arrived. */
    @Test
    fun aSearchCancelledByANewQueryLogsNoRecognisedText() {
        scene.start(folders = emptyList(), documents = DOCUMENTS, startOnHome = true)
        steps.clickAndSettle(composeRule.onNode(steps.opener(SearchHost.Start), useUnmergedTree = true))
        clearLogcat()
        steps.field().performTextInput(QUERY)
        composeRule.runOnIdle { scene.scheduler.advanceTimeBy(HALF_DEBOUNCE_MILLIS) }
        steps.field().performTextReplacement(OTHER_QUERY)
        scene.settle()
        assertEquals("the new query draws its line", 1, lines())
        assertCase("cancel", hits())
    }

    /** (c) a failing read on Start after the line was shown: today's error, no line. */
    @Test
    fun aFailingReadOnStartLogsNoRecognisedText() {
        scene.start(folders = emptyList(), documents = DOCUMENTS, startOnHome = true, prepare = { library ->
            library.documents.librarySource = library.documents.documents.map {
                if (failing) throw IOException("synthetic read failure") else it
            }
        })
        search(QUERY)
        assertEquals("the line is drawn", 1, lines())
        clearLogcat()
        failing = true
        composeRule.runOnUiThread { scene.library.documents.documents.value = DOCUMENTS.map { it.copy(pageCount = 2) } }
        scene.settle()
        assertTrue("the read failed", scene.viewModel.uiState.value is DocumentsUiState.Error)
        assertEquals("no line after the failure", 0, lines())
        assertCase("failure", hits())
    }

    /** (d) the activity's content recreated from saved instance state with Search open. */
    @Test
    fun aRecreationWithSearchOpenLogsNoRecognisedText() {
        val restoration = StateRestorationTester(composeRule)
        scene.start(folders = emptyList(), documents = DOCUMENTS, startOnHome = true, restoration = restoration)
        search(QUERY)
        assertEquals("the line is drawn", 1, lines())
        clearLogcat()
        restoration.emulateSavedInstanceStateRestore()
        scene.settle()
        Log.i(TAG, "RESULT case=recreation lines-after=${lines()}")
        assertCase("recreation", hits())
    }

    private fun search(query: String) {
        steps.clickAndSettle(composeRule.onNode(steps.opener(SearchHost.Start), useUnmergedTree = true))
        steps.field().performTextInput(query)
        scene.settle()
    }

    private fun lines(): Int = scene.count(hasTestTag(DocumentCardMatchTestTags.TextLine))

    private fun assertCase(case: String, hits: Int) {
        results += "$case=$hits"
        // Every case so far, so the last case's buffer (which a host reads) still holds them all.
        Log.i(TAG, "RESULT cases=${results.size} ${results.joinToString(" ")}")
        assertEquals("$case: logcat lines holding the sentinel", 0, hits)
    }

    /** Waits for the clear to end (EOF): a clear still running would wipe the lines of the case after it. */
    private fun clearLogcat() {
        shell("logcat -c").use { it.readBytes() }
    }

    /** Lines of the whole logcat buffer that hold the sentinel; the lines themselves are never kept. */
    private fun hits(): Int = shell("logcat -d").bufferedReader().useLines { lines -> lines.count { it.contains(SENTINEL) } }

    private fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
    )

    private companion object {
        const val TAG = "P5Ac5Privacy"
        const val SENTINEL = "ZZSENTINEL7741"
        const val QUERY = "kaucja"
        const val OTHER_QUERY = "zwrotna"
        const val HALF_DEBOUNCE_MILLIS = 150L

        /** The logcat count per case in this process, in run order. */
        val results = mutableListOf<String>()

        /** One synthetic document: the query is in its text only, beside the invented sentinel. */
        val DOCUMENTS = listOf(
            viewModelTestDocument(id = 1L, thumbnailRef = null, folderId = null)
                .copy(fileName = "Synthetic note.pdf", extractedText = "Strona $SENTINEL kaucja zwrotna umowy.")
        )
    }
}
