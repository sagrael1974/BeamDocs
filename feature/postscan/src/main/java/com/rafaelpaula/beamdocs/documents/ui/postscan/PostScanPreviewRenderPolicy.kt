package com.rafaelpaula.beamdocs.documents.ui.postscan

/**
 * Render width for the PostScan first-page preview.
 *
 * F12 (plan §11) — raising this to Detail's 1200 px would share the first-page
 * cache bucket (`w1200`, vs `w800` at 720) so a PostScan warm-up also serves
 * Detail's first page. **Measured and rejected (2026-07-31, Nothing Phone 2,
 * 10× p50 per variant, import from cold start):**
 *
 *   | metric                    | 720 px | 1200 px | Δ      |
 *   | PostScan preview cost (A) | 106 ms | 104 ms  | −2 ms  |
 *   | Detail first page  (B)    | 250 ms | 229 ms  | −21 ms |
 *
 * Cost stayed in budget (no regression, ≤ +15 %/+150 ms), but the Detail win was
 * only 21 ms — far below the §11 acceptance threshold of ≥ 100 ms. The cache hit
 * works, yet Detail's first-page render is cheap enough on-device that sharing the
 * bucket barely helps, while a 1200 px cached bitmap costs ~2.8× the memory/disk
 * of an 800 px one. So it stays 720. Metrics from timeline markers
 * `postscan.enter`→`postscan.preview_ready` (A) and
 * `detail.enter`→`detail.pdf_first_page_rendered` (B).
 */
const val POST_SCAN_PREVIEW_RENDER_WIDTH = 720

/**
 * Where the finished review opens its preview.
 *
 * [handedPage] is the page the confirmation screen was on, which is a claim about the *staged*
 * file. The document that was saved decides how many pages there really are, so the claim is
 * clamped to it rather than trusted.
 */
fun postScanInitialPreviewPage(handedPage: Int, documentPageCount: Int): Int =
    handedPage.coerceIn(0, (documentPageCount - 1).coerceAtLeast(0))

/**
 * How long the finished review may hold the host's curtain waiting for its preview.
 *
 * Measured on device (A065, 2026-09-09): every healthy run answered 130-200 ms after the document
 * loaded, across one, two and thirty-six page imports. This is far above that, and it is a fuse,
 * not a schedule - the preview keeps loading behind the form after it blows.
 *
 * It can only ever be reached with the form already usable: the composable that waits exists only
 * once the document loaded, which is also when its name, folder and both actions are live. A
 * document that never loads is a different state, and the host still shows its own message for it.
 */
const val POST_SCAN_PREVIEW_READY_TIMEOUT_MILLIS = 3_000L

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
