package com.rafaelpaula.beamdocs.navigation

import android.content.ActivityNotFoundException
import androidx.compose.runtime.mutableStateOf
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The PDF import picker launch. With no app for the picker intent the launch throws
 * [ActivityNotFoundException] synchronously: the flow must return to idle by clearing only
 * the pending-launch flag, tell the user, and never arm the App Lock trusted-external marker.
 * Runs on a device because [ActivityNotFoundException] is a stub on the JVM.
 */
@RunWith(AndroidJUnit4::class)
class ImportPickerLaunchInstrumentedTest {

    private val calls = mutableListOf<String>()

    @Test
    fun launchWithoutPickerClearsOnlyThePendingFlagAndArmsNothing() {
        val scanFlow = seededScanFlow()
        val before = snapshotOf(scanFlow)

        launchImportPicker(
            scanFlow = scanFlow,
            launch = {
                calls += "launch"
                throw ActivityNotFoundException("synthetic: no picker")
            },
            onLaunched = { calls += "onLaunched" },
            onNoPicker = { calls += "onNoPicker" }
        )

        assertEquals(listOf("launch", "onNoPicker"), calls)
        assertFalse(scanFlow.pendingImportLaunch)
        assertEquals(before, snapshotOf(scanFlow))
    }

    @Test
    fun otherLaunchFailurePropagatesTheSameInstanceAndCallsNoCallback() {
        val scanFlow = seededScanFlow()
        val failure = IllegalStateException("synthetic launch failure")

        try {
            launchImportPicker(
                scanFlow = scanFlow,
                launch = { throw failure },
                onLaunched = { calls += "onLaunched" },
                onNoPicker = { calls += "onNoPicker" }
            )
            fail("The launch failure must propagate")
        } catch (thrown: IllegalStateException) {
            assertSame(failure, thrown)
        }

        assertTrue(calls.isEmpty())
        assertTrue(scanFlow.pendingImportLaunch)
    }

    @Test
    fun launchThatReturnsArmsTheMarkerOnceAfterLaunch() {
        val scanFlow = seededScanFlow()
        var pendingInsideLaunch = false

        launchImportPicker(
            scanFlow = scanFlow,
            launch = {
                pendingInsideLaunch = scanFlow.pendingImportLaunch
                calls += "launch"
            },
            onLaunched = { calls += "onLaunched" },
            onNoPicker = { calls += "onNoPicker" }
        )

        assertTrue(pendingInsideLaunch)
        assertEquals(listOf("launch", "onLaunched"), calls)
        // The picker result clears the flag, as before the slice.
        assertTrue(scanFlow.pendingImportLaunch)
    }

    /** Non-default values in every field `resetToIdle` would clear, plus the rest. */
    private fun seededScanFlow(): ScanFlowUiState =
        ScanFlowUiState(
            stageState = mutableStateOf(ScanFlowStage.WaitingForResult),
            externalCaptureCoverVisibleState = mutableStateOf(true),
            pendingScanLaunchState = mutableStateOf(true),
            pendingImportLaunchState = mutableStateOf(false),
            preparingReviewSourceState = mutableStateOf(PreparingReviewSource.Import),
            preparingReviewSessionIdState = mutableStateOf("synthetic-session"),
            preparingReviewTookLongState = mutableStateOf(true),
            handoffPreviewState = mutableStateOf(null),
            pendingPdfPreviewState = mutableStateOf(null),
            finalContentReadyState = mutableStateOf(true),
            finalReadyState = mutableStateOf(true),
            postScanExitCoverVisibleState = mutableStateOf(true)
        ).apply { slowImportReviewExposed = true }

    /** Every field except [ScanFlowUiState.pendingImportLaunch]. */
    private fun snapshotOf(scanFlow: ScanFlowUiState): List<Any?> = listOf(
        scanFlow.stage,
        scanFlow.externalCaptureCoverVisible,
        scanFlow.pendingScanLaunch,
        scanFlow.preparingReviewSource,
        scanFlow.preparingReviewSessionId,
        scanFlow.preparingReviewTookLong,
        scanFlow.handoffPreview,
        scanFlow.pendingPdfPreview,
        scanFlow.finalContentReady,
        scanFlow.finalReady,
        scanFlow.postScanExitCoverVisible,
        scanFlow.slowImportReviewExposed
    )
}
