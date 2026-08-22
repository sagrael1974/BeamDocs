package com.rafaelpaula.beamdocs.documents.ui.detail

import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentWorkspaceTelemetryTest {

    @Test
    fun `keeps workspace telemetry names payloads and order while deduplicating each route`() {
        var nowMillis = 1_250L
        val events = mutableListOf<DocumentWorkspaceTelemetryEvent>()
        val telemetry = DocumentWorkspaceTelemetry(
            eventSink = DocumentWorkspaceTelemetryEventSink { events += it },
            nowMillis = { nowMillis }
        )

        telemetry.onRouteEntered(id = 7L, routeKey = "detail-7-a", enteredAtMillis = 1_000L)
        telemetry.onShellComposed(id = 7L, routeKey = "detail-7-a")
        telemetry.onShellComposed(id = 7L, routeKey = "detail-7-a")
        telemetry.onPreviewArtifactShown(id = 7L, artifact = "thumbnail")
        telemetry.onPreviewArtifactShown(id = 7L, artifact = "placeholder")
        telemetry.onPdfPageZeroStateReady(id = 7L)
        telemetry.onPdfPageZeroShown(id = 7L)
        telemetry.onDetailBackTap(id = 7L)
        telemetry.onDetailBackTap(id = 7L)

        telemetry.onRouteEntered(id = 7L, routeKey = "detail-7-a", enteredAtMillis = 1_100L)
        telemetry.onShellComposed(id = 7L, routeKey = "detail-7-a")

        nowMillis = 2_000L
        telemetry.onRouteEntered(id = 7L, routeKey = "detail-7-b", enteredAtMillis = 1_700L)
        telemetry.onShellComposed(id = 7L, routeKey = "detail-7-b")

        assertEquals(
            listOf(
                "route_entered",
                "shell_composed",
                "preview_artifact_shown",
                "pdf_page_0_state_ready",
                "pdf_page_0_shown",
                "detail_back_tap",
                "detail_back_tap",
                "route_entered",
                "shell_composed"
            ),
            events.map(DocumentWorkspaceTelemetryEvent::name)
        )
        assertEquals(
            listOf(
                DocumentWorkspaceTelemetryEvent(7L, "route_entered", "navigation", "none", 250L),
                DocumentWorkspaceTelemetryEvent(7L, "shell_composed", "composition", "none", 250L),
                DocumentWorkspaceTelemetryEvent(7L, "preview_artifact_shown", "draw", "thumbnail", 250L),
                DocumentWorkspaceTelemetryEvent(7L, "pdf_page_0_state_ready", "state", "pdf_page", 250L),
                DocumentWorkspaceTelemetryEvent(7L, "pdf_page_0_shown", "draw", "pdf_page", 250L),
                DocumentWorkspaceTelemetryEvent(7L, "detail_back_tap", "input", "none", 250L),
                DocumentWorkspaceTelemetryEvent(7L, "detail_back_tap", "input", "none", 250L),
                DocumentWorkspaceTelemetryEvent(7L, "route_entered", "navigation", "none", 300L),
                DocumentWorkspaceTelemetryEvent(7L, "shell_composed", "composition", "none", 300L)
            ),
            events
        )
    }
}
