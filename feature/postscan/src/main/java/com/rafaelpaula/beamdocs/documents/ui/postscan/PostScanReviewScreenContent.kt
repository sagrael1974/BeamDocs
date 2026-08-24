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
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.ErrorContent
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.LoadingContent
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewSnackbarHost
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewTopBar
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanReviewTopBarTitle
import com.rafaelpaula.beamdocs.documents.ui.postscan.content.PostScanReviewContent
import com.rafaelpaula.beamdocs.documents.ui.postscan.content.rememberPostScanReviewSheetStates

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PostScanReviewScreen(
    state: PostScanReviewScreenState,
    actions: PostScanReviewActions,
    snackbarHostState: SnackbarHostState,
    previewViewModel: PostScanPreviewViewModel
) {
    val palette = postScanPalette()
    val sheets = rememberPostScanReviewSheetStates()
    val document = (state.uiState as? DocumentDetailUiState.Success)?.document
    var draftName by remember(document?.id) { mutableStateOf<String?>(null) }
    var draftNameWasExplicitlySelected by remember(document?.id) { mutableStateOf(false) }
    Scaffold(
        containerColor = palette.bg,
        topBar = {
            PostScanReviewTopBar(
                recognizedName = postScanReviewTopBarTitle(
                    draftName = draftName,
                    draftNameWasExplicitlySelected = draftNameWasExplicitlySelected,
                    baselineName = document?.displayName,
                    fullOcrSuggestedName = document?.suggestedName,
                    preSaveHeaderSuggestedName = state.preSaveHeaderRecognition
                        .result
                        ?.safeSuggestedName
                ),
                showActions = document != null,
                onBack = actions.onBack,
                onAddReminder = {
                    sheets.openReminderSheet(null, DocumentReminderSource.MANUAL)
                },
                onPrint = actions.onPrint,
                onDocumentInfo = { sheets.showDetailsSheet = true },
                onDiscard = actions.onRequestDiscardConfirmation
            )
        },
        snackbarHost = {
            PostScanReviewSnackbarHost(
                hostState = snackbarHostState,
                reserveBottomBar = state.uiState is DocumentDetailUiState.Success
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
                    sheets = sheets,
                    previewViewModel = previewViewModel,
                    onDraftNameChanged = { name, wasExplicitlySelected ->
                        draftName = name
                        draftNameWasExplicitlySelected = wasExplicitlySelected
                    }
                )
            }
        }
    }
}
