package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentsReadiness
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentsStartupReveal
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Reports a laid-out result to the splash, one frame after it was composed.
 *
 * The frame is for the shell: it learns about the result from this surface - an empty Start hides
 * Scan - and it reacts a frame later. Reporting in the result's own frame would reveal Scan for
 * the one frame before it leaves, and its exit would no longer snap. The report goes out when this
 * marker is placed; the splash lifts once that frame is drawn underneath it.
 *
 * Until slice 4 of the cold-start plan counts the first-screen thumbnails, a placed result is
 * also settled.
 */
@Composable
internal fun StartupReadinessReport(startupReveal: DocumentsStartupReveal) {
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
        val reported = remember { AtomicBoolean(false) }
        Spacer(
            modifier = Modifier.onPlaced {
                // Placed again on every layout until the reveal removes it; one report is enough.
                if (reported.getAndSet(true)) return@onPlaced
                DebugTimelineLogger.mark("documents.data_ready")
                onReadiness(DocumentsReadiness.DATA_PLACED)
                DebugTimelineLogger.mark("documents.settled")
                onReadiness(DocumentsReadiness.SETTLED)
            }
        )
    }
}
