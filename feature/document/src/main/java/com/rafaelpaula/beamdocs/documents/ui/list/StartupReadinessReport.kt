package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentsReadiness
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentsStartupReveal

/**
 * Reports a laid-out result to the splash, one frame after it was composed: [DocumentsReadiness.DATA_PLACED]
 * once it is placed, [DocumentsReadiness.SETTLED] once [firstScreenThumbnailsSettled] holds as well.
 *
 * The frame is for the shell: it learns about the result from this surface - an empty Start hides
 * Scan - and it reacts a frame later. Reporting in the result's own frame would reveal Scan for
 * the one frame before it leaves, and its exit would no longer snap. The report goes out when this
 * marker is placed; the splash lifts once that frame is drawn underneath it.
 */
@Composable
internal fun StartupReadinessReport(
    startupReveal: DocumentsStartupReveal,
    firstScreenThumbnailsSettled: State<Boolean>
) {
    if (!startupReveal.pending) return
    val onReadiness by rememberUpdatedState(startupReveal.onReadiness)
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        DebugTimelineLogger.mark("documents.result_composed")
        withFrameNanos { }
        DebugTimelineLogger.mark("documents.readiness_armed")
        armed = true
    }
    if (armed) {
        val progress = remember { ReadinessProgress() }
        // Read in composition, so a thumbnail that settles later recomposes this marker.
        val thumbnailsSettled = firstScreenThumbnailsSettled.value
        Spacer(
            modifier = Modifier.onPlaced {
                progress.placed(firstScreenThumbnailsSettled.value) { onReadiness(it) }
            }
        )
        SideEffect { progress.thumbnailsSettled(thumbnailsSettled) { onReadiness(it) } }
    }
}

/**
 * [DocumentsStartupReveal.pending] without subscribing to it: for decisions taken once - how a
 * result enters, whether a welcome starts in place - which the reveal must not recompose.
 */
internal val DocumentsStartupReveal.pendingNow: Boolean
    get() = Snapshot.withoutReadObservation { pending }

/** Each readiness goes out once, and [DocumentsReadiness.SETTLED] never before the result is placed. */
private class ReadinessProgress {
    private var placed = false
    private var settled = false

    fun placed(thumbnailsSettled: Boolean, report: (DocumentsReadiness) -> Unit) {
        // Placed again on every layout until the reveal removes it.
        if (placed) return
        placed = true
        DebugTimelineLogger.mark("documents.data_ready")
        report(DocumentsReadiness.DATA_PLACED)
        thumbnailsSettled(thumbnailsSettled, report)
    }

    fun thumbnailsSettled(thumbnailsSettled: Boolean, report: (DocumentsReadiness) -> Unit) {
        if (!placed || settled || !thumbnailsSettled) return
        settled = true
        DebugTimelineLogger.mark("documents.settled")
        report(DocumentsReadiness.SETTLED)
    }
}
