package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanHandoffPreview
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewHandoffSurface
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewSource

private const val REVIEW_HANDOFF_FADE_OUT_MILLIS = 220
internal const val REVIEW_HANDOFF_CLEAR_AFTER_MILLIS = REVIEW_HANDOFF_FADE_OUT_MILLIS + 80L

/** The message card of a scan-flow cover, for tests. */
internal const val ScanCoverMessageTag = "scan_cover_message"

/*
 * The scan-flow covers (`docs/design.md` -> Screen opt-in (step 2), invariant 4). Since step 2 slice
 * 2.3c the four plain covers - the shell's surface without a preview, the external capture cover,
 * the preparing overlay and the exit cover - render the shell's Redesign B through
 * [ScanCoverSurface], the one `ShellTheme` in this file. The review handoff curtain stays with
 * PostScan's design outside it, because it must look exactly like the review it hands over to.
 * Which cover shows, when it goes, Back and touch stay with their owners: the outer `clickable` of
 * [ScanFlowShell] and [PreparingReviewOverlay] eat taps, the other two covers do not.
 */

@Composable
internal fun ScanFlowShell(
    stage: ScanFlowStage,
    handoffPreview: PostScanHandoffPreview?,
    reviewPreparationMessage: String,
    finalReviewReady: Boolean,
    preparingSource: PreparingReviewSource?
) {
    val interactionSource = remember { MutableInteractionSource() }
    val message = when {
        stage.isReviewHandoffStage() && handoffPreview == null -> reviewPreparationMessage
        else -> when (scanFlowShellMessage(stage)) {
            ScanFlowShellMessage.ScannerLoading -> stringResource(CoreUiR.string.scanner_loading)
            null -> null
        }
    }
    val handoffSurfacePreview = handoffPreview

    // The shell eats every tap while it is up, so when it is up - and when it finally goes - is the
    // difference between "the signal never came" and "the signal came and the curtain stayed".
    // Stage and readiness only, never a name or a path.
    DisposableEffect(Unit) {
        DebugTimelineLogger.mark("nav.scan_flow_shell.shown", "stage" to stage.name)
        onDispose { DebugTimelineLogger.mark("nav.scan_flow_shell.hidden") }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {}
            ),
    ) {
        when {
            stage.isReviewHandoffStage() && handoffSurfacePreview != null -> {
                val preview = handoffSurfacePreview
                DisposableEffect(Unit) {
                    DebugTimelineLogger.mark(
                        "nav.review_handoff.curtain_shown",
                        "pageCount" to preview.pageCount,
                        "page" to preview.pageIndex
                    )
                    onDispose { DebugTimelineLogger.mark("nav.review_handoff.curtain_gone") }
                }
                AnimatedVisibility(
                    visible = !finalReviewReady,
                    enter = EnterTransition.None,
                    exit = fadeOut(animationSpec = tween(REVIEW_HANDOFF_FADE_OUT_MILLIS))
                ) {
                    ReviewLikeHandoffSurface(preview = preview, source = preparingSource)
                }
            }
            !finalReviewReady -> {
                ScanCoverSurface {
                    if (message != null) {
                        CenteredScanFlowMessage(message = message)
                    }
                }
            }
        }
    }
}

private fun ScanFlowStage.isReviewHandoffStage(): Boolean =
    this == ScanFlowStage.PreparingReview ||
        this == ScanFlowStage.ReviewRouteLoading

@Composable
private fun ReviewLikeHandoffSurface(
    preview: PostScanHandoffPreview,
    source: PreparingReviewSource?
) {
    PostScanTheme {
        PostScanReviewHandoffSurface(
            preview = preview,
            source = source.toReviewSource(),
            modifier = Modifier.fillMaxSize()
        )
    }
}

/** The curtain's title source: the flow the shell is preparing (B9 when it does not know). */
internal fun PreparingReviewSource?.toReviewSource(): PostScanReviewSource = when (this) {
    PreparingReviewSource.Scan -> PostScanReviewSource.Scan
    PreparingReviewSource.Import -> PostScanReviewSource.Import
    null -> PostScanReviewSource.Unknown
}

/**
 * The full-screen page of a plain scan cover in the shell's design ([ShellTheme]), painted in that
 * design's `background`. It takes no touch of its own: whether a cover eats taps is its caller's
 * [modifier] or its parent's. `BeamScreenThemeCallSiteTest` holds that this is the only `ShellTheme`
 * in the file and that no call of it encloses the review handoff curtain.
 */
@Composable
private fun ScanCoverSurface(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {}
) {
    ShellTheme {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            content = content
        )
    }
}

@Composable
private fun CenteredScanFlowMessage(
    message: String
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .padding(BeamUi.space24)
                .widthIn(max = 360.dp)
                .testTag(ScanCoverMessageTag)
        ) {
            Column(
                modifier = Modifier.padding(BeamUi.space24),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(modifier = Modifier.size(BeamUi.iconLg))
                Spacer(Modifier.height(BeamUi.space16))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
internal fun ExternalCaptureCover() {
    ScanCoverSurface()
}

@Composable
internal fun PostScanExitCover() {
    ScanCoverSurface()
}

@Composable
internal fun PreparingReviewOverlay(
    transition: PreparingReviewTransition
) {
    val interactionSource = remember { MutableInteractionSource() }

    ScanCoverSurface(
        modifier = Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = {}
        )
    ) {
        if (transition.tookLong) {
            CenteredScanFlowMessage(message = stringResource(R.string.preparing_review_taking_longer))
        }
    }
}
