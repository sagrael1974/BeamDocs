package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.ui.components.BeamSnackbarHost

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewSummary
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewHeader
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewSource
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanTitleRes
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanDocumentInfo
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanDocumentInfoActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanPreviewSurface
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewLayout
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewLayoutSlots
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.SaveActions
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceCallbacks

/**
 * The still the shell holds over the navigation into the finished review.
 *
 * It opens no session and reads no PDF: [preview] is a page the confirmation screen already
 * rendered, placed on the same surface, at the same page number the review will start on. All
 * three come from one snapshot, so the image, the counter and the pager cannot disagree.
 */
@Composable
fun PostScanReviewHandoffSurface(
    preview: PostScanHandoffPreview,
    source: PostScanReviewSource,
    modifier: Modifier = Modifier
) {
    val palette = postScanPalette()
    val snackbarHostState = remember { SnackbarHostState() }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = palette.bg,
        topBar = {
            // The review's own header with the shell's source, so the title never switches when the
            // curtain lifts. Its Back does nothing: the shell eats every tap while the curtain is up.
            PostScanReviewHeader(
                title = stringResource(postScanTitleRes(source)),
                onBack = {}
            )
        },
        snackbarHost = { BeamSnackbarHost(snackbarHostState) }
    ) { padding ->
        BeamAdaptiveContent { metrics ->
            // Must match the real review screen exactly: this surface is the
            // freeze-frame the review fades in behind, so it goes through the same
            // layout - any other formula makes the preview jump the moment the
            // curtain lifts.
            PostScanReviewLayout(
                slots = PostScanReviewLayoutSlots(
                    preview = {
                        PostScanPreviewSurface(
                            preview = postScanHandoffViewerState(
                                pageIndex = preview.pageIndex,
                                pageCount = preview.pageCount,
                                slot = PdfViewerPageSlot.Ready(preview.bitmap)
                            ),
                            // Nothing to call back to: a still has no session to render on and no
                            // retry to offer - which is also why it must not offer to page or zoom.
                            callbacks = remember { PdfWorkspaceCallbacks(onVisiblePageChanged = { _, _ -> }) },
                            height = Dp.Unspecified,
                            interactive = false
                        )
                    },
                    form = {
                        // The curtain has no document yet, so the summary carries a
                        // placeholder name and the neutral folder. It is drawn anyway:
                        // leaving it out would make the layout pop the moment the real
                        // review takes over.
                        PostScanReviewSummary(
                            info = PostScanDocumentInfo(
                                name = preview.documentName,
                                selectedFolderId = null,
                                selectedFolderName = null
                            ),
                            actions = PostScanDocumentInfoActions(
                                onNameChange = {},
                                onFolderClick = {}
                            )
                        )
                    },
                    actions = {
                        HandoffSaveBar(
                            horizontalPadding = metrics.screenPaddingHorizontal,
                            bottomPadding = metrics.adaptivePolicy.bottomBarContentPadding
                        )
                    }
                ),
                horizontalPadding = metrics.screenPaddingHorizontal,
                modifier = Modifier.padding(padding)
            )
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
