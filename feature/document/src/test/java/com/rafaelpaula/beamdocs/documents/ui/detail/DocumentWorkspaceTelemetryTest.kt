package com.rafaelpaula.beamdocs.documents.ui.detail

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentWorkspaceTelemetryTest {

    @Test
    fun `keeps workspace telemetry names payloads and order while deduplicating each route`() {
        val time = TestTimeSource()
        val events = mutableListOf<DocumentWorkspaceTelemetryEvent>()
        val telemetry = DocumentWorkspaceTelemetry(
            eventSink = DocumentWorkspaceTelemetryEventSink { events += it }
        )

        val enteredA = time.markNow()
        time += 250.milliseconds
        telemetry.onRouteEntered(id = 7L, routeKey = "detail-7-a", enteredAt = enteredA)
        telemetry.onShellComposed(id = 7L, routeKey = "detail-7-a")
        telemetry.onShellComposed(id = 7L, routeKey = "detail-7-a")
        telemetry.onPreviewArtifactShown(id = 7L, artifact = "thumbnail")
        telemetry.onPreviewArtifactShown(id = 7L, artifact = "placeholder")
        telemetry.onPdfPageZeroStateReady(id = 7L)
        telemetry.onPdfPageZeroShown(id = 7L)
        telemetry.onDetailBackTap(id = 7L)
        telemetry.onDetailBackTap(id = 7L)

        telemetry.onRouteEntered(id = 7L, routeKey = "detail-7-a", enteredAt = time.markNow())
        telemetry.onShellComposed(id = 7L, routeKey = "detail-7-a")

        val enteredB = time.markNow()
        time += 300.milliseconds
        telemetry.onRouteEntered(id = 7L, routeKey = "detail-7-b", enteredAt = enteredB)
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

    @Test
    fun `measures each event from the route start mark on the same time source`() {
        val time = TestTimeSource()
        val events = mutableListOf<DocumentWorkspaceTelemetryEvent>()
        val telemetry = DocumentWorkspaceTelemetry(
            eventSink = DocumentWorkspaceTelemetryEventSink { events += it }
        )

        val entered = time.markNow()
        time += 40.milliseconds
        telemetry.onRouteEntered(id = 3L, routeKey = "detail-3", enteredAt = entered)
        time += 60.milliseconds
        telemetry.onShellComposed(id = 3L, routeKey = "detail-3")
        time += 1_137.milliseconds
        telemetry.onPdfPageZeroShown(id = 3L)

        assertEquals(listOf(40L, 100L, 1_237L), events.map(DocumentWorkspaceTelemetryEvent::durationMs))
    }

    @Test
    fun `reports no duration before a route start was recorded`() {
        val events = mutableListOf<DocumentWorkspaceTelemetryEvent>()
        val telemetry = DocumentWorkspaceTelemetry(
            eventSink = DocumentWorkspaceTelemetryEventSink { events += it }
        )

        telemetry.onDetailBackTap(id = 3L)

        assertEquals(listOf(0L), events.map(DocumentWorkspaceTelemetryEvent::durationMs))
    }
}
