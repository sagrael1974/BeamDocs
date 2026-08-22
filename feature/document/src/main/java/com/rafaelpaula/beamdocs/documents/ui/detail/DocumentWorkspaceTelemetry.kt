package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode

internal class DocumentWorkspaceTelemetry(
    private val eventSink: DocumentWorkspaceTelemetryEventSink,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    constructor(
        privacyLogger: PrivacyLogger,
        nowMillis: () -> Long = System::currentTimeMillis
    ) : this(
        eventSink = DocumentWorkspaceTelemetryEventSink { event ->
            privacyLogger.debug(
                SafeErrorCode.of("document_workspace_event"),
                PrivacyMetadata.of(
                    "documentRef" to DocumentRef.fromId(event.documentId).asMetadataValue(),
                    "event" to PrivacySafeString.safe(event.name),
                    "phase" to PrivacySafeString.safe(event.phase),
                    "artifact" to PrivacySafeString.safe(event.artifact),
                    "durationMs" to PrivacySafeString.count(event.durationMs),
                    "dispatcher" to PrivacySafeString.safe("ui")
                )
            )
        },
        nowMillis = nowMillis
    )

    private val trackedEventKeys = mutableSetOf<String>()
    private var activeRouteKey: String? = null
    private var routeEnteredAtMillis: Long = 0L

    fun onRouteEntered(id: Long, routeKey: String, enteredAtMillis: Long) {
        if (!resetForRoute(routeKey, enteredAtMillis)) return
        track(id, "route_entered", phase = "navigation")
    }

    fun onShellComposed(id: Long, routeKey: String) {
        track(id, "shell_composed", phase = "composition", dedupeKey = "route:$routeKey")
    }

    fun onShellPlaced(id: Long) = track(id, "shell_placed", phase = "layout")

    fun onShellFirstDraw(id: Long) = track(id, "shell_first_draw", phase = "draw")

    fun onPreviewArtifactShown(id: Long, artifact: String) =
        track(id, "preview_artifact_shown", phase = "draw", artifact = artifact)

    fun onDetailSuccessComposed(id: Long) =
        track(id, "detail_success_composed", phase = "composition")

    fun onPreviewPanelFirstDraw(id: Long, artifact: String) =
        track(id, "preview_panel_first_draw", phase = "draw", artifact = artifact)

    fun onOpeningControlPanelFirstDraw(id: Long) =
        track(id, "opening_control_panel_first_draw", phase = "draw")

    fun onControlPanelFirstDraw(id: Long) =
        track(id, "control_panel_first_draw", phase = "draw")

    fun onPdfPageZeroStateReady(id: Long) =
        track(id, "pdf_page_0_state_ready", phase = "state", artifact = "pdf_page")

    fun onPdfPageZeroShown(id: Long) =
        track(id, "pdf_page_0_shown", phase = "draw", artifact = "pdf_page")

    fun onDetailBackTap(id: Long) {
        logWorkspaceEvent(id, "detail_back_tap", phase = "input")
    }

    fun resetForRoute(key: String, enteredAtMillis: Long = nowMillis()): Boolean {
        if (activeRouteKey == key) return false
        activeRouteKey = key
        routeEnteredAtMillis = enteredAtMillis
        trackedEventKeys.clear()
        return true
    }

    fun track(id: Long, event: String, phase: String, artifact: String? = null) {
        track(id, event, phase, artifact, dedupeKey = "$event:$id")
    }

    private fun track(
        id: Long,
        event: String,
        phase: String,
        artifact: String? = null,
        dedupeKey: String
    ) {
        if (!trackedEventKeys.add(dedupeKey)) return
        logWorkspaceEvent(id, event, phase, artifact)
    }

    private fun logWorkspaceEvent(
        documentId: Long,
        event: String,
        phase: String,
        artifact: String? = null
    ) {
        val durationMs = (nowMillis() - routeEnteredAtMillis)
            .takeIf { routeEnteredAtMillis > 0L }
            ?: 0L
        eventSink.log(
            DocumentWorkspaceTelemetryEvent(
                documentId = documentId,
                name = event,
                phase = phase,
                artifact = artifact ?: "none",
                durationMs = durationMs
            )
        )
    }
}

internal fun interface DocumentWorkspaceTelemetryEventSink {
    fun log(event: DocumentWorkspaceTelemetryEvent)
}

internal data class DocumentWorkspaceTelemetryEvent(
    val documentId: Long,
    val name: String,
    val phase: String,
    val artifact: String,
    val durationMs: Long
)
