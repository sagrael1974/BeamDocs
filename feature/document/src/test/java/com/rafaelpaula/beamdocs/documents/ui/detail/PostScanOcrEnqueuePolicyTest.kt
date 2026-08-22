package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.usecase.PostScanOcrEnqueuePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostScanOcrEnqueuePolicyTest {

    @Test
    fun `fresh scan or import still queues ocr on save`() {
        // The state every scanned and imported document is actually in when the
        // user reaches PostScan. Suppressing this would disable OCR entirely.
        assertTrue(shouldEnqueue(OcrStatus.NONE, hasExtractedText = false))
    }

    @Test
    fun `work already scheduled or running is left alone`() {
        assertFalse(shouldEnqueue(OcrStatus.PENDING, hasExtractedText = false))
        assertFalse(shouldEnqueue(OcrStatus.PROCESSING, hasExtractedText = false))
    }

    @Test
    fun `finished document with text keeps its analysis`() {
        assertFalse(shouldEnqueue(OcrStatus.DONE, hasExtractedText = true))
    }

    @Test
    fun `finished document without text is retried`() {
        assertTrue(shouldEnqueue(OcrStatus.DONE, hasExtractedText = false))
    }

    @Test
    fun `terminal states without analysis are retried`() {
        assertTrue(shouldEnqueue(OcrStatus.NO_TEXT, hasExtractedText = false))
        assertTrue(shouldEnqueue(OcrStatus.FAILED, hasExtractedText = false))
    }

    @Test
    fun `extracted text only matters for the done state`() {
        // Guards against a future refactor collapsing the branches into a single
        // `hasExtractedText` check, which would suppress the NONE enqueue.
        val statesIgnoringText = OcrStatus.entries - OcrStatus.DONE
        statesIgnoringText.forEach { status ->
            assertEquals(
                "hasExtractedText must not change the decision for $status",
                shouldEnqueue(status, hasExtractedText = false),
                shouldEnqueue(status, hasExtractedText = true)
            )
        }
    }

    @Test
    fun `every ocr status is covered without falling back to a default`() {
        // The previous version of this policy enumerated four of six states.
        // Enumerating them here fails compilation-adjacent drift if a new
        // status is introduced and silently lands in a catch-all branch.
        val decisions = OcrStatus.entries.associateWith { status ->
            shouldEnqueue(status, hasExtractedText = false)
        }

        assertEquals(
            mapOf(
                OcrStatus.NONE to true,
                OcrStatus.PENDING to false,
                OcrStatus.PROCESSING to false,
                OcrStatus.DONE to true,
                OcrStatus.NO_TEXT to true,
                OcrStatus.FAILED to true
            ),
            decisions
        )
    }

    private fun shouldEnqueue(status: OcrStatus, hasExtractedText: Boolean): Boolean =
        PostScanOcrEnqueuePolicy.shouldEnqueuePostScanOcr(status, hasExtractedText)
}
