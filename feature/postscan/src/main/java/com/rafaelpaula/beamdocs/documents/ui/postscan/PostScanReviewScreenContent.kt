package com.rafaelpaula.beamdocs.documents.ui.postscan

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.ErrorContent
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.LoadingContent
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewSnackbarHost
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewHeader
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewSource
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanTitleRes
import com.rafaelpaula.beamdocs.documents.ui.postscan.content.PostScanReviewContent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PostScanReviewScreen(
    state: PostScanReviewScreenState,
    actions: PostScanReviewActions,
    snackbarHostState: SnackbarHostState,
    previewViewModel: PostScanPreviewViewModel
) {
    val palette = postScanPalette()
    // Measured by the review layout, read by the snackbar: the Save bar is
    // scaffold content, so the Scaffold cannot offset the snackbar for it.
    var actionsHeight by remember { mutableStateOf(0.dp) }
    Scaffold(
        containerColor = palette.bg,
        topBar = {
            PostScanReviewHeader(
                title = stringResource(postScanTitleRes(state.uiState.reviewSource())),
                onBack = actions.onBack
            )
        },
        snackbarHost = {
            PostScanReviewSnackbarHost(
                hostState = snackbarHostState,
                bottomReserve = if (state.uiState is DocumentDetailUiState.Success) actionsHeight else 0.dp
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val current = state.uiState) {
                is DocumentDetailUiState.Loading -> LoadingContent()
                is DocumentDetailUiState.FileNotFound -> if (state.isSaving) {
                    LoadingContent()
                } else {
                    ErrorContent(stringResource(R.string.error_file_missing))
                }
                is DocumentDetailUiState.Error -> if (state.isSaving) {
                    LoadingContent()
                } else {
                    ErrorContent(current.message)
                }
                is DocumentDetailUiState.Success -> PostScanReviewContent(
                    document = current.document,
                    state = state,
                    actions = actions,
                    previewViewModel = previewViewModel,
                    onActionsHeightChanged = { actionsHeight = it }
                )
            }
        }
    }
}

/** The live review's source: known once its document has loaded (B9 before that). */
internal fun DocumentDetailUiState.reviewSource(): PostScanReviewSource = when (this) {
    is DocumentDetailUiState.Success ->
        if (document.sourceType == SOURCE_TYPE_IMPORT) PostScanReviewSource.Import else PostScanReviewSource.Scan
    else -> PostScanReviewSource.Unknown
}
