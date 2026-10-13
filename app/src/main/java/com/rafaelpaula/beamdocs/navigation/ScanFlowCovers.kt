package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanHandoffPreview
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewHandoffSurface

private const val REVIEW_HANDOFF_FADE_OUT_MILLIS = 220
internal const val REVIEW_HANDOFF_CLEAR_AFTER_MILLIS = REVIEW_HANDOFF_FADE_OUT_MILLIS + 80L

@Composable
internal fun ScanFlowShell(
    stage: ScanFlowStage,
    handoffPreview: PostScanHandoffPreview?,
    reviewPreparationMessage: String,
    finalReviewReady: Boolean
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
                    ReviewLikeHandoffSurface(preview = preview)
                }
            }
            !finalReviewReady -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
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
    preview: PostScanHandoffPreview
) {
    PostScanReviewHandoffSurface(
        preview = preview,
        modifier = Modifier.fillMaxSize()
    )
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
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    )
}

@Composable
internal fun PostScanExitCover() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    )
}

@Composable
internal fun PreparingReviewOverlay(
    transition: PreparingReviewTransition
) {
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        if (transition.tookLong) {
            CenteredScanFlowMessage(message = stringResource(R.string.preparing_review_taking_longer))
        }
    }
}
