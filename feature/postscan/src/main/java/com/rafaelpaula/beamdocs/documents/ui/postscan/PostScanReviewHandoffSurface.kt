package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewSummary
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanDocumentInfo
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanDocumentInfoActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PreviewBox
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.SaveActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanBottomBarHeight
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanPreviewHeight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostScanReviewHandoffSurface(
    bitmap: Bitmap,
    pageCount: Int,
    modifier: Modifier = Modifier
) {
    val palette = postScanPalette()
    val snackbarHostState = remember { SnackbarHostState() }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = palette.bg,
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.post_scan_review_short_title))
                },
                navigationIcon = {
                    IconButton(onClick = {}) {
                        Icon(
                            imageVector = BeamIcons.Back,
                            contentDescription = stringResource(R.string.cd_back_button)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.bg,
                    titleContentColor = palette.text,
                    navigationIconContentColor = palette.text
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        BeamAdaptiveContent { metrics ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Must match the real review screen exactly: this surface is the
                // freeze-frame the review fades in behind, so any other formula
                // makes the preview jump the moment the curtain lifts.
                val bottomBarHeight = postScanBottomBarHeight(metrics.adaptivePolicy)
                val previewHeight = postScanPreviewHeight(
                    availableContentHeight = (maxHeight - bottomBarHeight).coerceAtLeast(0.dp),
                    minimumPreviewHeight = BeamUi.Preview.postScanHeight
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = bottomBarHeight)
                        .verticalScroll(rememberScrollState())
                        .padding(
                            horizontal = metrics.screenPaddingHorizontal,
                            vertical = BeamUi.space8
                        ),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
                ) {
                    PreviewBox(
                        document = handoffDocument(pageCount),
                        height = previewHeight,
                        pageBitmap = bitmap
                    )
                    // The curtain has no document yet, so the summary carries the
                    // same placeholder the top bar does. It is drawn anyway:
                    // leaving it out would make the layout pop the moment the real
                    // review takes over.
                    PostScanReviewSummary(
                        info = PostScanDocumentInfo(
                            name = stringResource(R.string.post_scan_review_short_title),
                            selectedFolderName = null,
                            proposedFolderName = null,
                            dueDateValue = null,
                            dueDateIsSuggested = false
                        ),
                        showSuggestionMarkers = false,
                        actions = PostScanDocumentInfoActions(
                            onNameChange = {},
                            onFolderClick = {},
                            onDueDateClick = {}
                        )
                    )
                    Spacer(Modifier.height(BeamUi.space8))
                }
                HandoffSaveBar(
                    horizontalPadding = metrics.screenPaddingHorizontal,
                    bottomPadding = metrics.adaptivePolicy.bottomBarContentPadding,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

private fun handoffDocument(pageCount: Int): DocumentDetailUiModel =
    DocumentDetailUiModel(
        id = 0L,
        fileName = "",
        displayName = "",
        formattedDate = "",
        pageCount = pageCount.coerceAtLeast(1),
        thumbnailUri = null,
        fileUri = "",
        ocrStatus = OcrStatus.PENDING,
        extractedText = null,
        isPending = true
    )

/**
 * The curtain's copy of the Save bar. It has to match [PostScanReviewFormColumn]'s
 * pill, geometry included: this surface is the freeze-frame the real review fades
 * in behind.
 */
@Composable
private fun HandoffSaveBar(
    horizontalPadding: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    val palette = postScanPalette()
    val shellShape = RoundedCornerShape(BeamUi.bottomNavShellRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = horizontalPadding,
                end = horizontalPadding,
                top = BeamUi.space8,
                bottom = BeamUi.space12 + bottomPadding
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(BeamElevation.raised, shellShape, clip = false)
                .background(palette.surface, shellShape)
                .border(BeamUi.borderHairline, palette.borderSoft, shellShape)
                .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SaveActions(
                isNameValid = true,
                isSaving = false,
                onSave = {},
                onDiscard = {}
            )
        }
    }
}
