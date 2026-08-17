package com.rafaelpaula.beamdocs.signatures.ui


import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason
import com.rafaelpaula.beamdocs.signatures.policy.SignatureNudgeDirection
import kotlinx.coroutines.flow.Flow

@Composable
internal fun SigningUnavailableContent(
    reason: SigningUnavailableReason,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val title = when (reason) {
        is SigningUnavailableReason.TooManyPages ->
            stringResource(R.string.signature_unavailable_too_many_pages_title)
        SigningUnavailableReason.TooLarge ->
            stringResource(R.string.signature_unavailable_too_large_title)
        SigningUnavailableReason.Unreadable ->
            stringResource(R.string.signature_preview_unavailable_title)
    }
    val body = when (reason) {
        is SigningUnavailableReason.TooManyPages ->
            stringResource(R.string.signature_unavailable_too_many_pages_body, reason.actual, reason.limit)
        SigningUnavailableReason.TooLarge ->
            stringResource(R.string.signature_unavailable_too_large_body)
        SigningUnavailableReason.Unreadable ->
            stringResource(R.string.signature_preview_unavailable_body)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(BeamUi.space24),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(BeamRadius.md),
            color = BeamColors.current.dangerCont,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(BeamUi.space20),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center
                )
                Button(onClick = onBack) {
                    Text(stringResource(R.string.back))
                }
            }
        }
    }
}

@Composable
internal fun SigningPagerPreview(
    state: SignDocumentUiState,
    scrollToPage: Flow<Int>,
    onPlacementChange: (SignaturePlacement) -> Unit,
    onMoveSignature: (SignatureNudgeDirection) -> Unit,
    onResizeSignature: (Float) -> Unit,
    onPageChanged: (Int) -> Unit,
    onPageAspectRatio: (Float) -> Unit,
    renderPage: suspend (Int) -> Bitmap?,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(initialPage = state.currentPageIndex) { state.pageCount }

    // Drive page changes off settledPage (not currentPage) so the counter does not
    // flash intermediate pages during a fling. The pager is created after load with
    // initialPage = restored/default page, so no VM->pager scroll sync is needed for
    // restore (unlike the viewer). See memory: viewer-pager-restore-sync.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect(onPageChanged)
    }

    // Programmatic jumps: the OCR field-detection result (or the "go to found
    // field" action) asks the pager to animate to a specific page.
    LaunchedEffect(pagerState) {
        scrollToPage.collect { page -> pagerState.animateScrollToPage(page) }
    }

    Box(modifier = modifier) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize()
        ) { pageIndex ->
            SigningPage(
                pageIndex = pageIndex,
                isCurrent = pageIndex == state.currentPageIndex,
                signatureBitmap = state.signaturePreview,
                placement = state.currentPlacement,
                onPlacementChange = onPlacementChange,
                onMoveSignature = onMoveSignature,
                onResizeSignature = onResizeSignature,
                onPageAspectRatio = onPageAspectRatio,
                renderPage = renderPage
            )
        }

        if (state.pageCount > 1) {
            // Page counter as a top-right pill, matching the PDF viewer's indicator.
            // Follows currentPage so it tracks the swipe instantly.
            SigningPageIndicator(
                page = pagerState.currentPage,
                pageCount = state.pageCount,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(BeamUi.space8)
            )
        }
    }
}

@Composable
internal fun SigningPageIndicator(
    page: Int,
    pageCount: Int,
    modifier: Modifier = Modifier
) {
    val displayPage = page.coerceIn(0, (pageCount - 1).coerceAtLeast(0)) + 1
    // The pill shows the short form because it sits in the cramped top band; a
    // screen reader has no such constraint and gets the full sentence.
    val accessibilityLabel = stringResource(
        R.string.pdf_viewer_page_indicator_a11y,
        displayPage,
        pageCount
    )
    Surface(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = accessibilityLabel
        },
        shape = RoundedCornerShape(BeamRadius.pill),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(BeamUi.borderThin, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = stringResource(R.string.pdf_viewer_page_indicator, displayPage, pageCount),
            modifier = Modifier.padding(horizontal = BeamUi.space10, vertical = BeamUi.space4),
            style = MaterialTheme.typography.labelMedium
        )
    }
}

@Composable
internal fun SignatureImportingOverlay(modifier: Modifier = Modifier) {
    // Dim scrim over the document card while a photo/scan is being processed, so the
    // screen reads as busy rather than frozen.
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(BeamRadius.lg))
            .background(BeamColors.current.bg.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            CircularProgressIndicator()
            Text(
                text = stringResource(R.string.signature_importing),
                style = MaterialTheme.typography.bodyMedium,
                color = BeamColors.current.text
            )
        }
    }
}
