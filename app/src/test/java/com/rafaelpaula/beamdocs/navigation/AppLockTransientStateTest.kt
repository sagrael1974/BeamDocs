package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentThumbnailHandoff
import com.rafaelpaula.beamdocs.documents.ui.contract.NormalizedBoundsUi
import com.rafaelpaula.beamdocs.documents.ui.contract.documentThumbnailCacheKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

/**
 * The lock gate replaces the app, so nothing the shell was painting over the
 * app may survive it. An import that lands while the lock arms is the case that
 * strands the app: the overlay stays up, and only the review screen — which the
 * gate has just removed from composition — could ever take it down.
 */
class AppLockTransientStateTest {
    @Test
    fun `locking clears an import that was still preparing its review`() {
        // Set field-wise, not through beginPreparingReview: its telemetry mark reaches
        // SystemClock, which no pure-JVM test in this module can call.
        val scanFlow = scanFlowUiState()
        scanFlow.preparingReviewSource = PreparingReviewSource.Import
        scanFlow.preparingReviewSessionId = "session-1"

        clearTransientStateForAppLock(
            documentTransitionCoordinator = DocumentTransitionCoordinator(),
            scanFlow = scanFlow
        )

        assertNull(scanFlow.preparingReviewTransition)
        assertFalse(scanFlow.hasPendingTransition)
    }

    @Test
    fun `locking clears every scan-flow cover, not only the preparing overlay`() {
        val scanFlow = scanFlowUiState()
        scanFlow.stage = ScanFlowStage.PreparingReview
        scanFlow.externalCaptureCoverVisible = true
        scanFlow.postScanExitCoverVisible = true
        scanFlow.pendingImportLaunch = true
        scanFlow.finalContentReady = true
        scanFlow.finalReady = true

        clearTransientStateForAppLock(
            documentTransitionCoordinator = DocumentTransitionCoordinator(),
            scanFlow = scanFlow
        )

        assertEquals(ScanFlowStage.Idle, scanFlow.stage)
        assertFalse(scanFlow.externalCaptureCoverVisible)
        assertFalse(scanFlow.postScanExitCoverVisible)
        assertFalse(scanFlow.pendingImportLaunch)
        assertFalse(scanFlow.finalContentReady)
        assertFalse(scanFlow.finalReady)
        assertFalse(scanFlow.active)
        assertFalse(scanFlow.hasPendingTransition)
    }

    @Test
    fun `locking still clears the document transition`() {
        val coordinator = DocumentTransitionCoordinator()
        coordinator.begin(origin(documentId = 7L), handoff(documentId = 7L))
        assertEquals(DocumentFlowChromeState.EnteringDetail, coordinator.chromeState)

        clearTransientStateForAppLock(
            documentTransitionCoordinator = coordinator,
            scanFlow = scanFlowUiState()
        )

        assertEquals(DocumentFlowChromeState.List, coordinator.chromeState)
        assertNull(coordinator.origin)
    }

    private fun origin(documentId: Long) = DocumentTransitionOrigin(
        documentId = documentId,
        sourceBackStackEntry = sourceEntry(documentId),
        sourceItemKey = "start-document-$documentId",
        contentScale = ContentScale.Crop,
        topLevelDestinationKey = TopLevelDestinationKey.Home
    )

    private fun handoff(documentId: Long) = DocumentThumbnailHandoff(
        cacheKey = documentThumbnailCacheKey(documentId),
        thumbnailUri = "secure/thumbnail-$documentId.jpg",
        crop = NormalizedBoundsUi(0f, 0f, 1f, 1f)
    )

    private fun sourceEntry(documentId: Long): NavBackStackEntry {
        val lifecycle = mock<Lifecycle> {
            on { currentState } doReturn Lifecycle.State.CREATED
        }
        return mock {
            on { id } doReturn "document-source-$documentId"
            on { this.lifecycle } doReturn lifecycle
        }
    }

    private fun scanFlowUiState() = ScanFlowUiState(
        stageState = mutableStateOf(ScanFlowStage.Idle),
        externalCaptureCoverVisibleState = mutableStateOf(false),
        pendingScanLaunchState = mutableStateOf(false),
        pendingImportLaunchState = mutableStateOf(false),
        preparingReviewSourceState = mutableStateOf(null),
        preparingReviewSessionIdState = mutableStateOf(null),
        preparingReviewTookLongState = mutableStateOf(false),
        handoffPreviewState = mutableStateOf(null),
        pendingPdfPreviewState = mutableStateOf(null),
        finalContentReadyState = mutableStateOf(false),
        finalReadyState = mutableStateOf(false),
        postScanExitCoverVisibleState = mutableStateOf(false)
    )
}
