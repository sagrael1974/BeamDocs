package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The App Lock gate over the production [AppShellSurface] (`applock-no-device-lock`, AC3): it fills
 * the window, a tap outside its button reaches nothing under it, and the platform accessibility
 * tree holds no node of the shell or of a scan / import cover. Pinned on the base before the gate
 * got its second state. Every case first runs without the gate (`StartupState.Loading`), where the
 * same probes must find the content underneath. The document destinations themselves are not
 * composed while locked, which is asserted; the snackbar and the review preview carry the names.
 * Every case runs in both states of the gate: with a device lock and without one.
 */
@RunWith(Parameterized::class)
class AppLockGateCoversShellInstrumentedTest(private val deviceHasLock: Boolean) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var starts: NoKeyguardContext
    private val scene = AppShellLockScene().apply {
        deviceCredential = FakeDeviceCredential(available = deviceHasLock)
        wrapContext = { base -> NoKeyguardContext(base).also { starts = it } }
    }
    private val gateBody =
        if (deviceHasLock) CoreUiR.string.app_lock_locked_body else CoreUiR.string.app_lock_device_lock_required
    private val gateAction =
        if (deviceHasLock) CoreUiR.string.app_lock_unlock_action else CoreUiR.string.app_lock_set_device_lock_action

    @Test
    fun gateOverTheShellAndItsSnackbar() = assertGateCovers(
        under = listOf(LockedSnackbarText, LockedSnackbarAction),
        controlTapReaches = true
    ) {}

    /** The capture cover lets taps through, so here only the gate stops them. */
    @Test
    fun gateOverTheExternalCaptureCover() = assertGateCovers(
        under = emptyList(),
        controlTapReaches = true
    ) { it.externalCaptureCoverVisible = true }

    @Test
    fun gateOverTheScanReviewPreview() = assertGateCovers(
        under = listOf(LockedPreviewName),
        controlTapReaches = false
    ) {
        it.beginPreparingReview(PreparingReviewSource.Scan, "synthetic-session")
        it.handoffPreview = syntheticHandoffPreview(LockedPreviewName)
    }

    @Test
    fun gateOverTheScannerCover() = assertGateCovers(
        under = listOf(string(CoreUiR.string.scanner_loading)),
        controlTapReaches = false
    ) { it.stage = ScanFlowStage.WaitingForResult }

    @Test
    fun gateOverTheImportCover() = assertGateCovers(
        under = listOf(string(R.string.preparing_review_taking_longer)),
        controlTapReaches = false
    ) {
        it.beginPreparingReview(PreparingReviewSource.Import, "synthetic-session")
        it.preparingReviewTookLong = true
    }

    private fun assertGateCovers(
        under: List<String>,
        controlTapReaches: Boolean,
        cover: (ScanFlowUiState) -> Unit
    ) {
        val title = string(CoreUiR.string.app_lock_locked_title)
        scene.prepareScanFlow = cover
        scene.startupState = StartupState.Loading
        composeRule.runOnUiThread { composeRule.activity.enableEdgeToEdge() }
        composeRule.setContent { scene.Content() }
        composeRule.waitForIdle()

        // Control: without the gate the same probes see what is underneath.
        waitForAccessibility("control: $under in the platform tree") { texts ->
            under.all { wanted -> texts.any { wanted in it } }
        }
        val snackbarAction = composeRule.onAllNodesWithText(LockedSnackbarAction, useUnmergedTree = true)
            .fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.center

        composeRule.runOnIdle { scene.startupState = StartupState.Locked }
        composeRule.waitForIdle()
        waitForAccessibility("the gate in the platform tree") { texts -> texts.any { title in it } }

        under.forEach {
            assertTrue(
                "$it is still composed under the gate",
                composeRule.onAllNodesWithText(it, substring = true, useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            )
        }
        assertFalse("destinations composed", scene.destinationsComposed())
        assertGateFillsTheWindow(title)
        assertPlatformTreeHasOnlyTheGate()
        assertTapsReachNothing(snackbarAction)
        assertGateFillsTheWindow(title)

        // The same tap does reach the shell once the gate is gone.
        if (controlTapReaches) {
            composeRule.runOnIdle { scene.startupState = StartupState.Loading }
            composeRule.waitForIdle()
            tapInRoot(checkNotNull(snackbarAction) { "no snackbar action" })
            composeRule.waitForIdle()
            assertEquals("control tap", listOf("snackbar"), scene.reached.toList())
        }
    }

    private fun assertGateFillsTheWindow(title: String) {
        val decor = composeRule.runOnIdle {
            composeRule.activity.window.decorView.let { Rect(0f, 0f, it.width.toFloat(), it.height.toFloat()) }
        }
        assertEquals("gate bounds in the window", decor, gate(title).boundsInWindow)
    }

    private fun gate(title: String): SemanticsNode =
        composeRule.onNode(hasText(title) and hasClickAction()).fetchSemanticsNode()

    /** Nothing but the gate's own three texts, whatever else is composed. */
    private fun assertPlatformTreeHasOnlyTheGate() {
        val own = listOf(
            CoreUiR.string.app_lock_locked_title,
            gateBody,
            gateAction
        ).map(::string)
        val foreign = platformAccessibilityTexts().filter { text ->
            own.fold(text) { rest, part -> rest.replace(part, "") }.any(Char::isLetterOrDigit)
        }
        assertEquals("platform accessibility texts beside the gate", emptyList<String>(), foreign)
    }

    private fun assertTapsReachNothing(snackbarAction: Offset?) {
        val title = string(CoreUiR.string.app_lock_locked_title)
        val button = composeRule.onNode(
            hasText(string(gateAction)) and hasClickAction() and !hasText(title)
        ).fetchSemanticsNode().boundsInRoot
        val window = gate(title).boundsInRoot
        val grid = listOf(0.08f, 0.3f, 0.5f, 0.7f, 0.92f).flatMap { x ->
            listOf(0.08f, 0.2f, 0.35f, 0.5f, 0.65f, 0.8f, 0.9f).map { y ->
                Offset(window.width * x, window.height * y)
            }
        }
        val points = (grid + listOfNotNull(snackbarAction)).filterNot { button.inflate(TOUCH_SLACK_PX).contains(it) }
        points.forEach(::tapInRoot)
        composeRule.waitForIdle()
        assertTrue("only ${points.size} taps outside the button", points.size > 25)
        assertEquals("reached under the gate", emptyList<String>(), scene.reached.toList())
        assertEquals("activity-result launches", emptyList<Any?>(), scene.registry.launches.toList())
        assertEquals("plain activity starts", 0, starts.started.size)
        assertTrue("still locked", scene.viewModel.uiState.value.isLocked)
        assertFalse("prompt pending", scene.viewModel.uiState.value.authenticationPromptPending)
    }

    /** The Compose root is the whole edge-to-edge window here. */
    private fun tapInRoot(point: Offset) {
        val location = IntArray(2)
        composeRule.runOnUiThread { composeRule.activity.window.decorView.getLocationOnScreen(location) }
        tapOnScreen(location[0] + point.x, location[1] + point.y)
    }

    private fun waitForAccessibility(what: String, condition: (List<String>) -> Boolean) {
        var last = emptyList<String>()
        val seen = runCatching {
            composeRule.waitUntil(WAIT_MILLIS) {
                last = platformAccessibilityTexts()
                condition(last)
            }
        }.isSuccess
        assertTrue("$what, got $last", seen)
    }

    private fun string(id: Int): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "deviceHasLock={0}")
        fun states() = listOf(true, false)

        private const val WAIT_MILLIS = 5_000L

        /** Past the button's minimum touch target. */
        private const val TOUCH_SLACK_PX = 60f
    }
}
