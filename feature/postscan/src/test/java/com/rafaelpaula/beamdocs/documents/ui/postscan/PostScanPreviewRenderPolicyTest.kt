package com.rafaelpaula.beamdocs.documents.ui.postscan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostScanPreviewRenderPolicyTest {

    @Test
    fun `success never retries at any attempt`() {
        (1..POST_SCAN_PREVIEW_MAX_ATTEMPTS).forEach { attempt ->
            assertFalse(
                shouldRetryPreview(attempt, PostScanPreviewAttemptResult.SUCCESS)
            )
        }
    }

    @Test
    fun `a transient open failure retries until the attempt cap`() {
        assertTrue(shouldRetryPreview(1, PostScanPreviewAttemptResult.OPEN_FAILED))
        assertTrue(shouldRetryPreview(2, PostScanPreviewAttemptResult.OPEN_FAILED))
        // Third attempt is the last one allowed – no further retry.
        assertFalse(shouldRetryPreview(3, PostScanPreviewAttemptResult.OPEN_FAILED))
    }

    @Test
    fun `a render failure retries on the same schedule`() {
        assertTrue(shouldRetryPreview(1, PostScanPreviewAttemptResult.RENDER_FAILED))
        assertTrue(shouldRetryPreview(2, PostScanPreviewAttemptResult.RENDER_FAILED))
        assertFalse(shouldRetryPreview(3, PostScanPreviewAttemptResult.RENDER_FAILED))
    }

    @Test
    fun `retry cap is exactly three attempts`() {
        assertEquals(3, POST_SCAN_PREVIEW_MAX_ATTEMPTS)
    }

    @Test
    fun `backoff is short and increasing`() {
        val first = postScanPreviewRetryDelayMillis(1)
        val second = postScanPreviewRetryDelayMillis(2)
        assertTrue(first > 0)
        assertTrue(second > first)
    }
}
