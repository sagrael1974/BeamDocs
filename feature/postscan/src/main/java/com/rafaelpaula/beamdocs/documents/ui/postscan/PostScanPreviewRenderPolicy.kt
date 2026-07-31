package com.rafaelpaula.beamdocs.documents.ui.postscan

/**
 * Render width for the PostScan first-page preview.
 *
 * F12 (plan §11) — raising this to Detail's 1200 px would share the first-page
 * cache bucket (`w1200`) so a PostScan warm-up also serves Detail. That change is
 * **measurement-gated** (§11 protocol, §16.6): it only lands if p50 of
 * `postscan.preview_ready` stays in budget (≤ +15 % and ≤ +150 ms) while p50 of
 * Detail's first page drops ≥ 100 ms. Until that benchmark is run, it stays 720.
 */
const val POST_SCAN_PREVIEW_RENDER_WIDTH = 720

/** Result of one attempt to open + render the PostScan preview. */
enum class PostScanPreviewAttemptResult {
    /** Page opened and rendered. */
    SUCCESS,

    /** The document could not be opened yet (e.g. still being copied after import). */
    OPEN_FAILED,

    /** The document opened but page 0 failed to render. */
    RENDER_FAILED
}

/**
 * Total attempts allowed for the first-page preview, including the first one.
 * Caps the retry loop so a genuinely broken file does not spin forever (F11).
 */
const val POST_SCAN_PREVIEW_MAX_ATTEMPTS = 3

/**
 * Whether to retry after [attempt] (1-based) produced [lastResult].
 *
 * A retry only makes sense while the failure could be transient (the imported
 * file is still landing on disk) and we have attempts left. Success never
 * retries. Pure so it can be tested without Compose.
 */
fun shouldRetryPreview(attempt: Int, lastResult: PostScanPreviewAttemptResult): Boolean =
    lastResult != PostScanPreviewAttemptResult.SUCCESS &&
        attempt in 1 until POST_SCAN_PREVIEW_MAX_ATTEMPTS

/**
 * Backoff before the attempt that follows a failed [attempt] (1-based). Short and
 * increasing: a freshly imported file usually lands within a frame or two, so the
 * first retry is quick and only the last one waits noticeably.
 */
fun postScanPreviewRetryDelayMillis(attempt: Int): Long = when (attempt) {
    1 -> 150L
    else -> 400L
}
