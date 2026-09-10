package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.ui.components.BeamSnackbarHost
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewSummary
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanDocumentInfo
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanDocumentInfoActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanPreviewSurface
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.SaveActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanBottomBarHeight
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanPreviewHeight
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceCallbacks

/**
 * The still the shell holds over the navigation into the finished review.
 *
 * It opens no session and reads no PDF: [preview] is a page the confirmation screen already
 * rendered, placed on the same surface, at the same page number the review will start on. All
 * three come from one snapshot, so the image, the counter and the pager cannot disagree.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostScanReviewHandoffSurface(
    preview: PostScanHandoffPreview,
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
        snackbarHost = { BeamSnackbarHost(snackbarHostState) }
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
                    PostScanPreviewSurface(
                        preview = postScanHandoffViewerState(
                            pageIndex = preview.pageIndex,
                            pageCount = preview.pageCount,
                            slot = PdfViewerPageSlot.Ready(preview.bitmap)
                        ),
                        // Nothing to call back to: a still has no session to render on and no
                        // retry to offer - which is also why it must not offer to page or zoom.
                        callbacks = remember { PdfWorkspaceCallbacks(onVisiblePageChanged = { _, _ -> }) },
                        height = previewHeight,
                        interactive = false
                    )
                    // The curtain has no document yet, so the summary carries the
                    // same placeholder the top bar does. It is drawn anyway:
                    // leaving it out would make the layout pop the moment the real
                    // review takes over.
                    PostScanReviewSummary(
                        info = PostScanDocumentInfo(
                            name = preview.documentName,
                            selectedFolderName = null,
                            proposedFolderName = null
                        ),
                        actions = PostScanDocumentInfoActions(
                            onNameChange = {},
                            onFolderClick = {}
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

/**
 * The curtain's copy of the Save bar. It has to match [PostScanReviewFormColumn]'s
 * action geometry included: this surface is the freeze-frame the real review fades
 * in behind.
 */
@Composable
private fun HandoffSaveBar(
    horizontalPadding: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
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
        // Busy, not idle. The curtain is the moment the document is being written, and its
        // buttons cannot do anything - showing them ready to press is what made a slow save look
        // like a screen that had stopped responding.
        SaveActions(
            isNameValid = true,
            isSaving = true,
            onSave = {},
            onDiscard = {}
        )
    }
}
