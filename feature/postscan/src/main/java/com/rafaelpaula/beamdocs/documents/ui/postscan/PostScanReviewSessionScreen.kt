package com.rafaelpaula.beamdocs.documents.ui.postscan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSnackbarHost
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSessionDiscardDialog
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.SessionButtonLabel
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanPreviewSurface
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewHeader
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewSource
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanTitleRes
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceCallbacks

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PostScanReviewSessionScreen(
    uiState: PostScanReviewSessionUiState,
    snackbarHostState: SnackbarHostState,
    previewCallbacks: PdfWorkspaceCallbacks,
    onBack: () -> Unit,
    onRetryFinalize: () -> Unit,
    onDiscard: () -> Unit
) {
    var showDiscardDialog by remember(uiState.session?.sessionId) { mutableStateOf(false) }
    BackHandler(enabled = uiState.mode.requiresDiscardConfirmation()) {
        showDiscardDialog = true
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { BeamSnackbarHost(snackbarHostState) },
        topBar = {
            PostScanSessionTopBar(
                source = uiState.reviewSource(),
                // Only a session that already failed can be left without a
                // decision; otherwise back has to ask, because leaving discards.
                onBack = { if (uiState.error != null) onBack() else showDiscardDialog = true }
            )
        }
    ) { padding ->
        PostScanSessionBody(
            uiState = uiState,
            padding = padding,
            previewCallbacks = previewCallbacks,
            onRetryFinalize = onRetryFinalize,
            onRequestDiscard = { showDiscardDialog = true }
        )
    }

    if (showDiscardDialog) {
        PostScanSessionDiscardDialog(
            isImport = uiState.session?.sourceType == PendingScanSessionSourceType.IMPORT,
            isDiscarding = uiState.isDiscarding,
            onDismiss = { showDiscardDialog = false },
            onConfirm = {
                showDiscardDialog = false
                onDiscard()
            }
        )
    }
}

/** The review's header with the title of the session's source (R5): the recovery screen follows it. */
@Composable
private fun PostScanSessionTopBar(source: PostScanReviewSource, onBack: () -> Unit) {
    PostScanReviewHeader(
        title = stringResource(postScanTitleRes(source)),
        onBack = onBack
    )
}

private fun PostScanReviewSessionUiState.reviewSource(): PostScanReviewSource {
    val current = session ?: return PostScanReviewSource.Unknown
    return if (current.sourceType == PendingScanSessionSourceType.IMPORT) {
        PostScanReviewSource.Import
    } else {
        PostScanReviewSource.Scan
    }
}

@Composable
private fun PostScanSessionBody(
    uiState: PostScanReviewSessionUiState,
    padding: PaddingValues,
    previewCallbacks: PdfWorkspaceCallbacks,
    onRetryFinalize: () -> Unit,
    onRequestDiscard: () -> Unit
) {
    // The same screen padding the finished review uses. A second hard-coded value here made the
    // preview a different width on the two halves of one flow.
    BeamAdaptiveContent { metrics ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = metrics.screenPaddingHorizontal, vertical = BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
    ) {
        PostScanPreviewSurface(
            preview = uiState.preview,
            callbacks = previewCallbacks
        )

        val session = uiState.session
        Text(
            text = when {
                uiState.error != null -> stringResource(R.string.error_file_missing)
                session != null -> session.displayName
                else -> stringResource(R.string.loading)
            },
            style = MaterialTheme.typography.titleMedium,
            color = if (uiState.error != null) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            fontWeight = FontWeight.SemiBold
        )

        if (uiState.mode.showsReviewContent()) {
            Text(
                text = stringResource(R.string.post_scan_preview_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (uiState.mode == PostScanReviewSessionMode.FinalizeFailed) {
            Button(
                onClick = onRetryFinalize,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.minTouchTarget)
            ) {
                SessionButtonLabel(stringResource(R.string.retry))
            }
        }

        // Save stays present but disabled: the document it would save does not
        // exist until the session finalizes.
        Button(
            onClick = {},
            enabled = false,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
        ) {
            SessionButtonLabel(stringResource(R.string.post_scan_save))
        }
        OutlinedButton(
            onClick = onRequestDiscard,
            enabled = !uiState.isDiscarding,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = BeamColors.current.primaryLabel),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
        ) {
            SessionButtonLabel(stringResource(R.string.post_scan_action_discard))
        }
    }
    }
}

private fun PostScanReviewSessionMode.requiresDiscardConfirmation(): Boolean =
    this == PostScanReviewSessionMode.ReadyForReview ||
        this == PostScanReviewSessionMode.Finalizing ||
        this == PostScanReviewSessionMode.FinalizeFailed
