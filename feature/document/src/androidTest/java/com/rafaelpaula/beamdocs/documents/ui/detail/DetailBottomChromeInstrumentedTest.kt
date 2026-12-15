package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailDockCapsuleTag
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOcrRowTag
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailSmartTrayTestTag
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The neighbours of the floating capsule (`podglad-b-screen` P2-AC6, scope F13), hosted Detail in B, light and
 * dark, in the device's own window: the OCR row, a snackbar with an action and the Smart suggestion all sit above
 * the live capsule, inside the window; leaving Detail restores the window's navigation-bar contrast. The capsule's own geometry above the navigation bar is
 * `DetailRedesignBInstrumentedTest`'s; the editor with the keyboard open is `DetailEditorImeScreenSizeInstrumentedTest`'s.
 */
@RunWith(Parameterized::class)
class DetailBottomChromeInstrumentedTest(private val dark: Boolean) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val snackbar = SnackbarHostState()
    private val scope = CoroutineScope(Dispatchers.Main)
    private val case: String get() = if (dark) "dark" else "light"

    @After
    fun stopSnackbar() = scope.cancel()

    @Test
    fun theOcrRowAndASnackbarClearTheLiveCapsule() {
        setScreen(DocumentDetailUiState.Success(document = hostedDocument(), isSmartSuggestionHandled = true))
        val capsule = bounds(DetailDockCapsuleTag)
        val row = bounds(DetailOcrRowTag)
        assertAbove("$case: OCR row", row, capsule)

        scope.launch { snackbar.showSnackbar(SyntheticMessage, actionLabel = SyntheticAction, duration = SnackbarDuration.Indefinite) }
        composeRule.waitForIdle()
        val message = composeRule.onNodeWithText(SyntheticMessage, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val action = composeRule.onNodeWithText(SyntheticAction, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertAbove("$case: snackbar message", message, row)
        assertAbove("$case: snackbar action", action, row)
        assertInsideWindow("$case: snackbar", message)
    }

    @Test
    fun theSmartSuggestionSitsAboveTheCapsule() {
        setScreen(DocumentDetailUiState.Success(document = hostedSmartDocument(), isSmartSuggestionHandled = false))
        composeRule.waitUntil(TrayTimeoutMillis) {
            runCatching { composeRule.onNodeWithTag(DetailSmartTrayTestTag, useUnmergedTree = true).fetchSemanticsNode() }.isSuccess
        }
        composeRule.mainClock.advanceTimeBy(TrayTimeoutMillis)
        composeRule.waitForIdle()
        val tray = bounds(DetailSmartTrayTestTag)
        val capsule = bounds(DetailDockCapsuleTag)
        assertAbove("$case: Smart suggestion", tray, capsule)
        assertAbove("$case: OCR row over the suggestion", bounds(DetailOcrRowTag), tray)
        assertInsideWindow("$case: Smart suggestion", tray)
    }

    /** F33: the system contrast scrim stays off under the dark capsule, and leaving Detail restores the window's own value. */
    @Test
    fun leavingDetailRestoresTheNavigationBarContrast() {
        val window = composeRule.activity.window
        val before = window.isNavigationBarContrastEnforced
        var shown by mutableStateOf(true)
        composeRule.setContent {
            if (shown) {
                HostedDetailInB(
                    dark = dark,
                    uiState = DocumentDetailUiState.Success(document = hostedDocument(), isSmartSuggestionHandled = true),
                    snackbarHostState = snackbar
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals("$case: scrim while Detail shows", if (dark) false else before, window.isNavigationBarContrastEnforced)
            shown = false
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals("$case: restored after Detail", before, window.isNavigationBarContrastEnforced) }
    }

    private fun setScreen(state: DocumentDetailUiState) {
        composeRule.setContent { HostedDetailInB(dark = dark, uiState = state, snackbarHostState = snackbar) }
        composeRule.waitForIdle()
    }

    private fun bounds(tag: String): Rect = composeRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun assertAbove(message: String, upper: Rect, lower: Rect) =
        assertTrue("$message: $upper over $lower", upper.bottom <= lower.top + Tolerance)

    private fun assertInsideWindow(message: String, rect: Rect) {
        val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue("$message: $rect inside $root", rect.top >= root.top - Tolerance && rect.bottom <= root.bottom + Tolerance)
    }

    companion object {
        private const val SyntheticMessage = "Synthetic message"
        private const val SyntheticAction = "Undo"
        private const val Tolerance = 1f
        private const val TrayTimeoutMillis = 2_000L

        @JvmStatic
        @Parameterized.Parameters(name = "dark={0}")
        fun cases(): List<Array<Any>> = listOf(arrayOf(false), arrayOf(true))
    }
}
