package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import javax.inject.Inject

/**
 * Route-level timing of the documents list.
 *
 * Only the shape of the route is recorded — which top-level mode and which filter key — never a
 * folder name, a search query or a document title.
 */
class DocumentsListTelemetry @Inject constructor(
    private val privacyLogger: PrivacyLogger
) {

    fun routeEntered(mode: DocumentsTopLevelMode, filterKey: String?) {
        logRouteEvent(
            event = "route_entered",
            mode = mode,
            filterKey = filterKey,
            phase = "navigation"
        )
    }

    fun listFirstDraw(mode: DocumentsTopLevelMode, filterKey: String?) {
        logRouteEvent(
            event = "list_first_draw",
            mode = mode,
            filterKey = filterKey,
            phase = "draw"
        )
    }

    /** L0 list motion timeline; see [ListMotionTimeline]. */
    internal fun listMotion(event: ListMotionEvent) {
        privacyLogger.debug(SafeErrorCode.of("documents_list_motion"), event.toPrivacyMetadata())
    }

    private fun logRouteEvent(
        event: String,
        mode: DocumentsTopLevelMode,
        filterKey: String?,
        phase: String
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("documents_route_event"),
            PrivacyMetadata.of(
                "event" to PrivacySafeString.safe(event),
                "mode" to PrivacySafeString.safe(mode.name.lowercase()),
                "filter" to PrivacySafeString.safe(filterKey ?: "root"),
                "phase" to PrivacySafeString.safe(phase),
                "dispatcher" to PrivacySafeString.safe("ui")
            )
        )
    }
}
